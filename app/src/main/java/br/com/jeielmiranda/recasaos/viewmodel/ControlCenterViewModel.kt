package br.com.jeielmiranda.recasaos.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.jeielmiranda.recasaos.data.local.AppDatabase
import br.com.jeielmiranda.recasaos.data.preferences.AppPreferences
import br.com.jeielmiranda.recasaos.data.preferences.PreferencesRepository
import br.com.jeielmiranda.recasaos.data.remote.ApiResult
import br.com.jeielmiranda.recasaos.data.remote.ContainerInfo
import br.com.jeielmiranda.recasaos.data.remote.StorageArchitecture
import br.com.jeielmiranda.recasaos.data.remote.SystemMetrics
import br.com.jeielmiranda.recasaos.data.repository.ReCasaOsRepository
import br.com.jeielmiranda.recasaos.data.repository.ServerProfile
import br.com.jeielmiranda.recasaos.data.repository.ServerRepository
import br.com.jeielmiranda.recasaos.util.Formatters
import br.com.jeielmiranda.recasaos.util.UrlValidationResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ConnectionStatus {
    NO_SERVER,
    CONNECTING,
    ONLINE,
    OFFLINE
}

enum class ContainerFilter {
    ALL,
    RUNNING,
    STOPPED
}

data class MetricHistory(
    val cpu: List<Float> = emptyList(),
    val ram: List<Float> = emptyList(),
    val disk: List<Float> = emptyList()
)

sealed interface AddressCheckState {
    data object Idle : AddressCheckState
    data object Checking : AddressCheckState
    data class Reachable(
        val normalizedUrl: String,
        val isHttps: Boolean,
        val host: String,
        val latencyMs: Long
    ) : AddressCheckState

    data class Unreachable(val message: String) : AddressCheckState
}

sealed interface LoginAttemptState {
    data object Idle : LoginAttemptState
    data object Authenticating : LoginAttemptState
    data class Failed(val message: String) : LoginAttemptState
    /** Servidor pediu código 2FA (ou recovery code). */
    data class TwoFactorRequired(val error: String? = null) : LoginAttemptState
}

data class ComposeEditorState(
    val container: ContainerInfo? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val originalYaml: String = "",
    val draftYaml: String = "",
    val error: String? = null,
    val isUnsupported: Boolean = false,
    val validationError: String? = null,
    val validationWarning: String? = null
) {
    val isDirty: Boolean
        get() = draftYaml != originalYaml

    val hasCasaOsMetadata: Boolean
        get() = originalYaml.contains("x-casaos:")
}

data class ControlCenterUiState(
    val serversLoaded: Boolean = false,
    val servers: List<ServerProfile> = emptyList(),
    val activeServer: ServerProfile? = null,
    val preferences: AppPreferences = AppPreferences(),

    // Estado de conexão & telemetria
    val connectionStatus: ConnectionStatus = ConnectionStatus.NO_SERVER,
    val isRefreshing: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    val lastLatencyMs: Long? = null,
    val globalError: String? = null,
    val metricsError: String? = null,
    val metricsUnsupported: Boolean = false,
    val metrics: SystemMetrics? = null,
    val history: MetricHistory = MetricHistory(),
    val storage: StorageArchitecture = StorageArchitecture(),

    // Containers
    val containers: List<ContainerInfo> = emptyList(),
    val containerSearch: String = "",
    val containerFilter: ContainerFilter = ContainerFilter.ALL,
    val inFlightContainerId: String? = null,
    val inFlightAction: String? = null,

    // Logs
    val selectedLogContainerId: String? = null,
    val logLines: List<String> = emptyList(),
    val logSearch: String = "",
    val logsLoading: Boolean = false,
    val logsError: String? = null,
    val logsUnsupported: Boolean = false,
    val logsAutoRefresh: Boolean = true,

    // Fluxo em 2 etapas: 1) Endereço alcançável -> 2) Usuário e senha
    val addressCheck: AddressCheckState = AddressCheckState.Idle,
    val loginAttempt: LoginAttemptState = LoginAttemptState.Idle,

    // Editor Docker Compose YAML
    val composeEditor: ComposeEditorState = ComposeEditorState()
) {
    val activeContainersCount: Int
        get() = containers.count { it.state.equals("running", ignoreCase = true) }

    val stoppedContainersCount: Int
        get() = containers.count { !it.state.equals("running", ignoreCase = true) }

    val filteredContainers: List<ContainerInfo>
        get() = containers.filter { c ->
            val matchesFilter = when (containerFilter) {
                ContainerFilter.ALL -> true
                ContainerFilter.RUNNING -> c.state.equals("running", ignoreCase = true)
                ContainerFilter.STOPPED -> !c.state.equals("running", ignoreCase = true)
            }
            val q = containerSearch.trim()
            val matchesQuery = q.isEmpty() ||
                c.name.contains(q, ignoreCase = true) ||
                c.image.contains(q, ignoreCase = true) ||
                c.status.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }

    val filteredLogLines: List<String>
        get() {
            val q = logSearch.trim()
            return if (q.isEmpty()) logLines else logLines.filter { it.contains(q, ignoreCase = true) }
        }
}

class ControlCenterViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val serverRepository = ServerRepository(database.serverDao())
    private val preferencesRepository = PreferencesRepository(application)
    private val apiRepository = ReCasaOsRepository()

    private val _uiState = MutableStateFlow(ControlCenterUiState())
    val uiState: StateFlow<ControlCenterUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var pollingJob: Job? = null
    private var logPollingJob: Job? = null
    private var isForeground: Boolean = true
    private var isLogsScreenVisible: Boolean = false
    private var lastActiveServerId: Long? = null

    private data class PendingTwoFactor(
        val editingId: Long?,
        val name: String,
        val normalizedUrl: String,
        val isHttps: Boolean,
        val username: String,
        val password: String,
        val activateImmediately: Boolean,
        val preAuthToken: String,
        val expiresAtMillis: Long,
        val onSaved: () -> Unit
    )

    private var pendingTwoFactor: PendingTwoFactor? = null

    init {
        observePreferences()
        observeServers()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                val intervalChanged = _uiState.value.preferences.pollingIntervalSec != prefs.pollingIntervalSec
                _uiState.update { it.copy(preferences = prefs) }
                if (intervalChanged) {
                    restartPollingLoop()
                    restartLogPollingLoop()
                }
            }
        }
    }

    private fun observeServers() {
        viewModelScope.launch {
            serverRepository.servers.collect { servers ->
                val chosenActive = servers.firstOrNull { it.isActive } ?: servers.firstOrNull()
                if (servers.isNotEmpty() && servers.none { it.isActive } && chosenActive != null) {
                    serverRepository.setActiveServer(chosenActive.id)
                }

                val activeChanged = chosenActive?.id != lastActiveServerId
                lastActiveServerId = chosenActive?.id

                _uiState.update { state ->
                    if (chosenActive == null) {
                        apiRepository.clearClientCache()
                        state.copy(
                            serversLoaded = true,
                            servers = emptyList(),
                            activeServer = null,
                            connectionStatus = ConnectionStatus.NO_SERVER,
                            isRefreshing = false,
                            metrics = null,
                            history = MetricHistory(),
                            storage = StorageArchitecture(),
                            containers = emptyList(),
                            globalError = null,
                            metricsError = null,
                            metricsUnsupported = false,
                            selectedLogContainerId = null,
                            logLines = emptyList(),
                            logsError = null,
                            logsUnsupported = false,
                            lastLatencyMs = null,
                            lastUpdatedMillis = null
                        )
                    } else if (activeChanged) {
                        apiRepository.clearClientCache()
                        state.copy(
                            serversLoaded = true,
                            servers = servers,
                            activeServer = chosenActive,
                            connectionStatus = ConnectionStatus.CONNECTING,
                            metrics = null,
                            history = MetricHistory(),
                            storage = StorageArchitecture(),
                            containers = emptyList(),
                            globalError = null,
                            metricsError = null,
                            metricsUnsupported = false,
                            selectedLogContainerId = null,
                            logLines = emptyList(),
                            logsError = null,
                            logsUnsupported = false,
                            lastLatencyMs = chosenActive.lastLatencyMs,
                            lastUpdatedMillis = chosenActive.lastConnectedAt
                        )
                    } else {
                        state.copy(
                            serversLoaded = true,
                            servers = servers,
                            activeServer = chosenActive
                        )
                    }
                }

                if (chosenActive == null) {
                    stopPollingLoops()
                } else if (activeChanged) {
                    refreshNow()
                    restartPollingLoop()
                    restartLogPollingLoop()
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        if (isForeground == active) return
        isForeground = active
        if (active) {
            if (_uiState.value.activeServer != null) {
                refreshNow()
                restartPollingLoop()
                restartLogPollingLoop()
            }
        } else {
            stopPollingLoops()
        }
    }

    fun setLogsScreenVisible(visible: Boolean) {
        isLogsScreenVisible = visible
        if (visible) {
            val state = _uiState.value
            val targetId = state.selectedLogContainerId ?: state.containers.firstOrNull()?.id
            if (targetId != null) {
                selectLogContainer(targetId)
            }
            restartLogPollingLoop()
        } else {
            logPollingJob?.cancel()
        }
    }

    private fun stopPollingLoops() {
        pollingJob?.cancel()
        pollingJob = null
        logPollingJob?.cancel()
        logPollingJob = null
    }

    private fun restartPollingLoop() {
        pollingJob?.cancel()
        val intervalSec = _uiState.value.preferences.pollingIntervalSec
        if (!isForeground || _uiState.value.activeServer == null || intervalSec <= 0) return

        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (isForeground && _uiState.value.activeServer != null) {
                    refreshNow(silent = true)
                }
            }
        }
    }

    private fun restartLogPollingLoop() {
        logPollingJob?.cancel()
        val state = _uiState.value
        val intervalSec = state.preferences.pollingIntervalSec.coerceAtLeast(3)
        if (!isForeground || !isLogsScreenVisible || !state.logsAutoRefresh || state.logsUnsupported) return
        val containerId = state.selectedLogContainerId ?: return

        logPollingJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                if (isForeground && isLogsScreenVisible && _uiState.value.logsAutoRefresh) {
                    fetchLogsInternal(containerId, silent = true)
                }
            }
        }
    }

    fun refreshNow(silent: Boolean = false) {
        val server = _uiState.value.activeServer ?: return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isRefreshing = true) }
            }

            val creds = serverRepository.getCredentials(server.id)
            if (creds == null) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        connectionStatus = ConnectionStatus.OFFLINE,
                        globalError = "Could not read saved credentials. Edit the server and re-enter your username and password."
                    )
                }
                return@launch
            }

            val healthDeferred = async { apiRepository.checkHealth(server.baseUrl, creds) }
            val metricsDeferred = async { apiRepository.fetchMetrics(server.baseUrl, creds) }
            val containersDeferred = async { apiRepository.fetchContainers(server.baseUrl, creds) }
            val storageDeferred = async { apiRepository.fetchStorageArchitecture(server.baseUrl, creds) }

            val healthResult = healthDeferred.await()
            val metricsResult = metricsDeferred.await()
            val containersResult = containersDeferred.await()
            val storageResult = storageDeferred.await()

            val now = System.currentTimeMillis()
            val anySuccess = healthResult is ApiResult.Success ||
                metricsResult is ApiResult.Success ||
                containersResult is ApiResult.Success ||
                storageResult is ApiResult.Success

            val measuredLatency = when {
                healthResult is ApiResult.Success -> healthResult.latencyMs
                metricsResult is ApiResult.Success -> metricsResult.latencyMs
                containersResult is ApiResult.Success -> containersResult.latencyMs
                else -> null
            }

            if (measuredLatency != null) {
                serverRepository.updateHealth(server.id, measuredLatency)
            }

            _uiState.update { current ->
                val newStorage = if (storageResult is ApiResult.Success) {
                    storageResult.data
                } else {
                    current.storage
                }

                val rawMetrics = if (metricsResult is ApiResult.Success) metricsResult.data else current.metrics
                // Se /v1/sys/utilization não trouxe sys_disk (total == 0), agrega pelos volumes reais de /v1/storage
                val newMetrics = if (rawMetrics != null && rawMetrics.diskTotal <= 0L && newStorage.volumes.isNotEmpty()) {
                    val aggTotal = newStorage.volumes.sumOf { it.totalBytes }
                    val aggUsed = newStorage.volumes.sumOf { it.usedBytes }
                    val aggFree = newStorage.volumes.sumOf { it.freeBytes }.takeIf { it > 0L }
                        ?: (aggTotal - aggUsed).coerceAtLeast(0L)
                    val aggPct = if (aggTotal > 0L) (aggUsed * 100.0 / aggTotal).coerceIn(0.0, 100.0) else 0.0
                    rawMetrics.copy(
                        diskTotal = aggTotal,
                        diskUsed = aggUsed,
                        diskFree = aggFree,
                        diskUsage = aggPct
                    )
                } else {
                    rawMetrics
                }

                val newHistory = if (newMetrics != null && (metricsResult is ApiResult.Success || rawMetrics?.diskTotal == 0L)) {
                    MetricHistory(
                        cpu = (current.history.cpu + newMetrics.cpuUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS),
                        ram = (current.history.ram + newMetrics.memoryUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS),
                        disk = (current.history.disk + newMetrics.diskUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS)
                    )
                } else {
                    current.history
                }

                val newContainers = if (containersResult is ApiResult.Success) {
                    containersResult.data.sortedWith(
                        compareByDescending<ContainerInfo> { it.state.equals("running", ignoreCase = true) }
                            .thenBy { it.name.lowercase() }
                    )
                } else {
                    current.containers
                }

                val isAuthFailed = containersResult is ApiResult.Error && containersResult.httpCode in setOf(401, 403)
                val globalErr = when {
                    !anySuccess -> {
                        (containersResult as? ApiResult.Error)?.message
                            ?: (healthResult as? ApiResult.Error)?.message
                            ?: (metricsResult as? ApiResult.Error)?.message
                            ?: "Server unreachable."
                    }
                    isAuthFailed -> (containersResult as ApiResult.Error).message
                    containersResult is ApiResult.Error && !containersResult.isUnsupportedEndpoint -> {
                        containersResult.message
                    }
                    else -> null
                }

                val metricsErr = (metricsResult as? ApiResult.Error)?.message
                val metricsUnsupported = (metricsResult as? ApiResult.Error)?.isUnsupportedEndpoint == true

                val selectedLogId = current.selectedLogContainerId
                    ?.takeIf { id -> newContainers.any { it.id == id } }
                    ?: newContainers.firstOrNull()?.id

                current.copy(
                    isRefreshing = false,
                    connectionStatus = when {
                        !anySuccess || isAuthFailed -> ConnectionStatus.OFFLINE
                        else -> ConnectionStatus.ONLINE
                    },
                    lastUpdatedMillis = if (anySuccess) now else current.lastUpdatedMillis,
                    lastLatencyMs = measuredLatency ?: current.lastLatencyMs,
                    globalError = globalErr,
                    metricsError = if (anySuccess) metricsErr else null,
                    metricsUnsupported = metricsUnsupported,
                    metrics = newMetrics,
                    history = newHistory,
                    storage = newStorage,
                    containers = newContainers,
                    selectedLogContainerId = selectedLogId
                )
            }
        }
    }

    // Containers
    fun updateContainerSearch(query: String) {
        _uiState.update { it.copy(containerSearch = query) }
    }

    fun updateContainerFilter(filter: ContainerFilter) {
        _uiState.update { it.copy(containerFilter = filter) }
    }

    fun executeContainerAction(container: ContainerInfo, action: String) {
        val server = _uiState.value.activeServer ?: return
        val label = when (action) {
            "start" -> "started"
            "stop" -> "stopped"
            "restart" -> "restarted"
            else -> "updated"
        }

        viewModelScope.launch {
            _uiState.update { it.copy(inFlightContainerId = container.id, inFlightAction = action) }
            val creds = serverRepository.getCredentials(server.id)
            if (creds == null) {
                _uiState.update { it.copy(inFlightContainerId = null, inFlightAction = null) }
                _snackbarEvents.emit("Credentials unavailable on this device.")
                return@launch
            }

            when (val result = apiRepository.performContainerAction(server.baseUrl, creds, container.id, action)) {
                is ApiResult.Success -> {
                    _snackbarEvents.emit("${container.name} $label successfully.")
                    refreshNow(silent = true)
                }
                is ApiResult.Error -> {
                    _snackbarEvents.emit(result.message)
                }
            }
            _uiState.update { it.copy(inFlightContainerId = null, inFlightAction = null) }
        }
    }

    // Editor Docker Compose YAML
    fun openComposeEditor(container: ContainerInfo) {
        _uiState.update {
            it.copy(
                composeEditor = ComposeEditorState(
                    container = container,
                    loading = true
                )
            )
        }
        viewModelScope.launch {
            fetchComposeInternal(container)
        }
    }

    fun closeComposeEditor() {
        _uiState.update { it.copy(composeEditor = ComposeEditorState()) }
    }

    fun reloadComposeYaml() {
        val target = _uiState.value.composeEditor.container ?: return
        _uiState.update {
            it.copy(
                composeEditor = it.composeEditor.copy(
                    loading = true,
                    error = null,
                    isUnsupported = false
                )
            )
        }
        viewModelScope.launch {
            fetchComposeInternal(target)
        }
    }

    fun updateComposeDraft(newYaml: String) {
        _uiState.update { state ->
            val current = state.composeEditor
            val (valErr, valWarn) = validateComposeDraft(current.originalYaml, newYaml)
            state.copy(
                composeEditor = current.copy(
                    draftYaml = newYaml,
                    error = null,
                    validationError = valErr,
                    validationWarning = valWarn
                )
            )
        }
    }

    fun discardComposeChanges() {
        _uiState.update { state ->
            val current = state.composeEditor
            state.copy(
                composeEditor = current.copy(
                    draftYaml = current.originalYaml,
                    error = null,
                    validationError = null,
                    validationWarning = null
                )
            )
        }
    }

    fun saveComposeYaml() {
        val server = _uiState.value.activeServer ?: return
        val editor = _uiState.value.composeEditor
        val container = editor.container ?: return
        val (valErr, valWarn) = validateComposeDraft(editor.originalYaml, editor.draftYaml)
        if (valErr != null) {
            _uiState.update {
                it.copy(
                    composeEditor = it.composeEditor.copy(
                        validationError = valErr,
                        validationWarning = valWarn
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(composeEditor = it.composeEditor.copy(saving = true, error = null))
            }
            val creds = serverRepository.getCredentials(server.id)
            if (creds == null) {
                _uiState.update {
                    it.copy(
                        composeEditor = it.composeEditor.copy(
                            saving = false,
                            error = "Credentials unavailable on this device."
                        )
                    )
                }
                return@launch
            }

            when (val res = apiRepository.updateComposeYaml(server.baseUrl, creds, container.id, editor.draftYaml)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            composeEditor = it.composeEditor.copy(
                                saving = false,
                                originalYaml = editor.draftYaml,
                                error = null,
                                validationError = null,
                                validationWarning = null
                            )
                        )
                    }
                    _snackbarEvents.emit("Stack \"${container.name}\" updated successfully.")
                    refreshNow(silent = true)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            composeEditor = it.composeEditor.copy(
                                saving = false,
                                error = res.message
                            )
                        )
                    }
                    _snackbarEvents.emit(res.message)
                }
            }
        }
    }

    private suspend fun fetchComposeInternal(container: ContainerInfo) {
        val server = _uiState.value.activeServer ?: return
        val creds = serverRepository.getCredentials(server.id)
        if (creds == null) {
            _uiState.update {
                it.copy(
                    composeEditor = it.composeEditor.copy(
                        loading = false,
                        error = "Credentials unavailable on this device."
                    )
                )
            }
            return
        }

        when (val res = apiRepository.fetchComposeYaml(server.baseUrl, creds, container.id)) {
            is ApiResult.Success -> {
                _uiState.update {
                    it.copy(
                        composeEditor = it.composeEditor.copy(
                            loading = false,
                            originalYaml = res.data,
                            draftYaml = res.data,
                            error = null,
                            isUnsupported = false,
                            validationError = null,
                            validationWarning = null
                        )
                    )
                }
            }
            is ApiResult.Error -> {
                _uiState.update {
                    it.copy(
                        composeEditor = it.composeEditor.copy(
                            loading = false,
                            error = res.message,
                            isUnsupported = res.isUnsupportedEndpoint
                        )
                    )
                }
            }
        }
    }

    private fun validateComposeDraft(original: String, draft: String): Pair<String?, String?> {
        if (draft.isBlank()) {
            return "Docker Compose file cannot be empty." to null
        }
        val lines = draft.lines()
        val tabLineIndex = lines.indexOfFirst { it.contains('\t') }
        if (tabLineIndex >= 0) {
            return "Invalid YAML on line ${tabLineIndex + 1}: use spaces instead of TAB characters." to null
        }
        val warnings = mutableListOf<String>()
        if (original.contains("x-casaos:") && !draft.contains("x-casaos:")) {
            warnings.add("The \"x-casaos:\" block was removed. Without it, the app may lose its icon or integration on the CasaOS dashboard.")
        }
        if (!draft.contains(Regex("(?m)^services\\s*:"))) {
            warnings.add("The \"services:\" section was not found at the root of the file.")
        }
        return null to warnings.joinToString(" ").takeIf { it.isNotBlank() }
    }

    // Logs
    fun selectLogContainer(containerId: String) {
        _uiState.update {
            it.copy(
                selectedLogContainerId = containerId,
                logLines = emptyList(),
                logsError = null,
                logsUnsupported = false
            )
        }
        viewModelScope.launch {
            fetchLogsInternal(containerId, silent = false)
            restartLogPollingLoop()
        }
    }

    fun refreshLogs() {
        val id = _uiState.value.selectedLogContainerId ?: return
        viewModelScope.launch {
            fetchLogsInternal(id, silent = false)
        }
    }

    fun updateLogSearch(query: String) {
        _uiState.update { it.copy(logSearch = query) }
    }

    fun toggleLogsAutoRefresh(enabled: Boolean) {
        _uiState.update { it.copy(logsAutoRefresh = enabled) }
        restartLogPollingLoop()
    }

    private suspend fun fetchLogsInternal(containerId: String, silent: Boolean) {
        val server = _uiState.value.activeServer ?: return
        if (!silent) {
            _uiState.update { it.copy(logsLoading = true, logsError = null) }
        }

        val creds = serverRepository.getCredentials(server.id) ?: run {
            _uiState.update {
                it.copy(
                    logsLoading = false,
                    logsError = "Credentials unavailable on this device."
                )
            }
            return
        }

        when (val result = apiRepository.fetchContainerLogs(server.baseUrl, creds, containerId)) {
            is ApiResult.Success -> {
                _uiState.update {
                    it.copy(
                        logsLoading = false,
                        logLines = result.data,
                        logsError = null,
                        logsUnsupported = false
                    )
                }
            }
            is ApiResult.Error -> {
                _uiState.update {
                    it.copy(
                        logsLoading = false,
                        logsError = result.message,
                        logsUnsupported = result.isUnsupportedEndpoint
                    )
                }
                if (result.isUnsupportedEndpoint) {
                    logPollingJob?.cancel()
                }
            }
        }
    }

    // Etapa 1: verificar se o endereço é alcançável
    fun resetServerFormState() {
        pendingTwoFactor = null
        _uiState.update {
            it.copy(
                addressCheck = AddressCheckState.Idle,
                loginAttempt = LoginAttemptState.Idle
            )
        }
    }

    fun resetLoginError() {
        _uiState.update { it.copy(loginAttempt = LoginAttemptState.Idle) }
    }

    fun checkServerAddress(rawUrl: String) {
        val validation = Formatters.normalizeAndValidateUrl(rawUrl)
        if (validation is UrlValidationResult.Invalid) {
            _uiState.update {
                it.copy(
                    addressCheck = AddressCheckState.Unreachable(validation.message),
                    loginAttempt = LoginAttemptState.Idle
                )
            }
            return
        }
        val valid = validation as UrlValidationResult.Valid

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    addressCheck = AddressCheckState.Checking,
                    loginAttempt = LoginAttemptState.Idle
                )
            }
            when (val result = apiRepository.checkReachable(valid.normalizedUrl)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            addressCheck = AddressCheckState.Reachable(
                                normalizedUrl = valid.normalizedUrl,
                                isHttps = valid.isHttps,
                                host = valid.host,
                                latencyMs = result.latencyMs
                            )
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(addressCheck = AddressCheckState.Unreachable(result.message))
                    }
                }
            }
        }
    }

    // Etapa 2: autenticar com usuário e senha e salvar servidor
    fun loginAndSaveServer(
        editingId: Long?,
        name: String,
        rawUrl: String,
        username: String,
        password: String,
        activateImmediately: Boolean,
        onSaved: () -> Unit
    ) {
        val validation = Formatters.normalizeAndValidateUrl(rawUrl)
        if (validation is UrlValidationResult.Invalid) {
            _uiState.update {
                it.copy(addressCheck = AddressCheckState.Unreachable(validation.message))
            }
            return
        }
        val valid = validation as UrlValidationResult.Valid
        val cleanUser = username.trim()
        val finalName = name.trim().ifEmpty { valid.host }

        if (cleanUser.isEmpty()) {
            _uiState.update {
                it.copy(loginAttempt = LoginAttemptState.Failed("Enter your username."))
            }
            return
        }
        if (editingId == null && password.isEmpty()) {
            _uiState.update {
                it.copy(loginAttempt = LoginAttemptState.Failed("Enter your password."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(loginAttempt = LoginAttemptState.Authenticating) }

            val passwordToUse = if (editingId != null && password.isEmpty()) {
                serverRepository.getCredentials(editingId)?.password ?: ""
            } else {
                password
            }

            if (passwordToUse.isEmpty()) {
                _uiState.update {
                    it.copy(loginAttempt = LoginAttemptState.Failed("Enter your password."))
                }
                return@launch
            }

            when (val loginResult = apiRepository.loginAndVerify(valid.normalizedUrl, cleanUser, passwordToUse)) {
                is ApiResult.Success -> {
                    val data = loginResult.data
                    if (data.twoFactorPreAuthToken != null) {
                        pendingTwoFactor = PendingTwoFactor(
                            editingId = editingId,
                            name = finalName,
                            normalizedUrl = valid.normalizedUrl,
                            isHttps = valid.isHttps,
                            username = cleanUser,
                            password = passwordToUse,
                            activateImmediately = activateImmediately,
                            preAuthToken = data.twoFactorPreAuthToken,
                            expiresAtMillis = System.currentTimeMillis() + 5 * 60 * 1000L,
                            onSaved = onSaved
                        )
                        _uiState.update { it.copy(loginAttempt = LoginAttemptState.TwoFactorRequired()) }
                        return@launch
                    }
                    if (editingId == null) {
                        serverRepository.saveNewServer(
                            name = finalName,
                            normalizedUrl = valid.normalizedUrl,
                            isHttps = valid.isHttps,
                            username = cleanUser,
                            password = passwordToUse,
                            bearerToken = data.bearerToken,
                            refreshToken = data.refreshToken,
                            activateImmediately = activateImmediately,
                            initialLatencyMs = loginResult.latencyMs
                        )
                        _snackbarEvents.emit("Connected to \"$finalName\" as $cleanUser.")
                    } else {
                        serverRepository.updateServer(
                            id = editingId,
                            name = finalName,
                            normalizedUrl = valid.normalizedUrl,
                            isHttps = valid.isHttps,
                            username = cleanUser,
                            newPassword = password.takeIf { it.isNotEmpty() },
                            newBearerToken = data.bearerToken,
                            newRefreshToken = data.refreshToken
                        )
                        if (activateImmediately) {
                            serverRepository.setActiveServer(editingId)
                        }
                        _snackbarEvents.emit("Server \"$finalName\" updated.")
                        refreshNow()
                    }
                    resetServerFormState()
                    onSaved()
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(loginAttempt = LoginAttemptState.Failed(loginResult.message))
                    }
                }
            }
        }
    }

    fun submitTwoFactorCode(code: String) {
        val pending = pendingTwoFactor ?: run {
            _uiState.update {
                it.copy(loginAttempt = LoginAttemptState.Failed("Two-factor session expired. Sign in again."))
            }
            return
        }
        if (code.isBlank()) {
            _uiState.update {
                it.copy(loginAttempt = LoginAttemptState.Failed("Enter the two-factor code."))
            }
            return
        }
        if (System.currentTimeMillis() > pending.expiresAtMillis) {
            pendingTwoFactor = null
            _uiState.update {
                it.copy(
                    loginAttempt = LoginAttemptState.Failed(
                        "Two-factor code expired (5 minutes). Sign in again to get a new one."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loginAttempt = LoginAttemptState.Authenticating) }
            when (val result = apiRepository.verifyTwoFactorAndFinish(
                baseUrl = pending.normalizedUrl,
                username = pending.username,
                password = pending.password,
                preAuthToken = pending.preAuthToken,
                code = code
            )) {
                is ApiResult.Success -> {
                    val data = result.data
                    if (pending.editingId == null) {
                        serverRepository.saveNewServer(
                            name = pending.name,
                            normalizedUrl = pending.normalizedUrl,
                            isHttps = pending.isHttps,
                            username = pending.username,
                            password = pending.password,
                            bearerToken = data.bearerToken,
                            refreshToken = data.refreshToken,
                            activateImmediately = pending.activateImmediately,
                            initialLatencyMs = result.latencyMs
                        )
                        _snackbarEvents.emit("Connected to \"${pending.name}\" as ${pending.username}.")
                    } else {
                        serverRepository.updateServer(
                            id = pending.editingId,
                            name = pending.name,
                            normalizedUrl = pending.normalizedUrl,
                            isHttps = pending.isHttps,
                            username = pending.username,
                            newPassword = null,
                            newBearerToken = data.bearerToken,
                            newRefreshToken = data.refreshToken
                        )
                        if (pending.activateImmediately) {
                            serverRepository.setActiveServer(pending.editingId)
                        }
                        _snackbarEvents.emit("Server \"${pending.name}\" updated.")
                        refreshNow()
                    }
                    pendingTwoFactor = null
                    resetServerFormState()
                    pending.onSaved()
                }
                is ApiResult.Error -> {
                    // Mantém o estado 2FA para nova tentativa enquanto o token valer.
                    _uiState.update {
                        it.copy(loginAttempt = LoginAttemptState.TwoFactorRequired(result.message))
                    }
                }
            }
        }
    }

    fun activateServer(server: ServerProfile) {
        viewModelScope.launch {
            serverRepository.setActiveServer(server.id)
            _snackbarEvents.emit("Connecting to \"${server.name}\"…")
        }
    }

    fun deleteServer(server: ServerProfile) {
        viewModelScope.launch {
            serverRepository.deleteServer(server.id)
            _snackbarEvents.emit("Server \"${server.name}\" removed.")
        }
    }

    // Preferences
    fun setPollingInterval(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setPollingInterval(seconds) }
    }

    fun setConfirmBeforeStop(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setConfirmBeforeStop(enabled) }
    }

    fun setCompactCards(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCompactCards(enabled) }
    }

    fun setAutoScrollLogs(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoScrollLogs(enabled) }
    }

    fun clearMetricHistory() {
        _uiState.update { it.copy(history = MetricHistory()) }
        viewModelScope.launch { _snackbarEvents.emit("Metrics history cleared.") }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }

    companion object {
        private const val MAX_HISTORY_POINTS = 30
    }
}
