package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.remote.ApiResult
import com.example.data.remote.ContainerInfo
import com.example.data.remote.SystemMetrics
import com.example.data.repository.ReCasaOsRepository
import com.example.data.repository.ServerProfile
import com.example.data.repository.ServerRepository
import com.example.util.Formatters
import com.example.util.UrlValidationResult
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
    val loginAttempt: LoginAttemptState = LoginAttemptState.Idle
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
                        globalError = "Não foi possível ler suas credenciais salvas. Edite o servidor e informe usuário e senha novamente."
                    )
                }
                return@launch
            }

            val healthDeferred = async { apiRepository.checkHealth(server.baseUrl, creds) }
            val metricsDeferred = async { apiRepository.fetchMetrics(server.baseUrl, creds) }
            val containersDeferred = async { apiRepository.fetchContainers(server.baseUrl, creds) }

            val healthResult = healthDeferred.await()
            val metricsResult = metricsDeferred.await()
            val containersResult = containersDeferred.await()

            val now = System.currentTimeMillis()
            val anySuccess = healthResult is ApiResult.Success ||
                metricsResult is ApiResult.Success ||
                containersResult is ApiResult.Success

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
                val newMetrics = if (metricsResult is ApiResult.Success) metricsResult.data else current.metrics
                val newHistory = if (metricsResult is ApiResult.Success) {
                    val m = metricsResult.data
                    MetricHistory(
                        cpu = (current.history.cpu + m.cpuUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS),
                        ram = (current.history.ram + m.memoryUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS),
                        disk = (current.history.disk + m.diskUsage.toFloat().coerceIn(0f, 100f)).takeLast(MAX_HISTORY_POINTS)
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
                            ?: "Servidor inacessível."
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
            "start" -> "iniciado"
            "stop" -> "parado"
            "restart" -> "reiniciado"
            else -> "atualizado"
        }

        viewModelScope.launch {
            _uiState.update { it.copy(inFlightContainerId = container.id, inFlightAction = action) }
            val creds = serverRepository.getCredentials(server.id)
            if (creds == null) {
                _uiState.update { it.copy(inFlightContainerId = null, inFlightAction = null) }
                _snackbarEvents.emit("Credenciais indisponíveis neste aparelho.")
                return@launch
            }

            when (val result = apiRepository.performContainerAction(server.baseUrl, creds, container.id, action)) {
                is ApiResult.Success -> {
                    _snackbarEvents.emit("${container.name} $label com sucesso.")
                    refreshNow(silent = true)
                }
                is ApiResult.Error -> {
                    _snackbarEvents.emit(result.message)
                }
            }
            _uiState.update { it.copy(inFlightContainerId = null, inFlightAction = null) }
        }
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
                    logsError = "Credenciais indisponíveis neste aparelho."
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
                it.copy(loginAttempt = LoginAttemptState.Failed("Informe seu usuário."))
            }
            return
        }
        if (editingId == null && password.isEmpty()) {
            _uiState.update {
                it.copy(loginAttempt = LoginAttemptState.Failed("Informe sua senha."))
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
                    it.copy(loginAttempt = LoginAttemptState.Failed("Informe sua senha."))
                }
                return@launch
            }

            when (val loginResult = apiRepository.loginAndVerify(valid.normalizedUrl, cleanUser, passwordToUse)) {
                is ApiResult.Success -> {
                    val data = loginResult.data
                    if (editingId == null) {
                        serverRepository.saveNewServer(
                            name = finalName,
                            normalizedUrl = valid.normalizedUrl,
                            isHttps = valid.isHttps,
                            username = cleanUser,
                            password = passwordToUse,
                            bearerToken = data.bearerToken,
                            activateImmediately = activateImmediately,
                            initialLatencyMs = loginResult.latencyMs
                        )
                        _snackbarEvents.emit("Conectado a \"$finalName\" como $cleanUser.")
                    } else {
                        serverRepository.updateServer(
                            id = editingId,
                            name = finalName,
                            normalizedUrl = valid.normalizedUrl,
                            isHttps = valid.isHttps,
                            username = cleanUser,
                            newPassword = password.takeIf { it.isNotEmpty() },
                            newBearerToken = data.bearerToken
                        )
                        if (activateImmediately) {
                            serverRepository.setActiveServer(editingId)
                        }
                        _snackbarEvents.emit("Servidor \"$finalName\" atualizado.")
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

    fun activateServer(server: ServerProfile) {
        viewModelScope.launch {
            serverRepository.setActiveServer(server.id)
            _snackbarEvents.emit("Conectando a \"${server.name}\"…")
        }
    }

    fun deleteServer(server: ServerProfile) {
        viewModelScope.launch {
            serverRepository.deleteServer(server.id)
            _snackbarEvents.emit("Servidor \"${server.name}\" removido.")
        }
    }

    // Preferências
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
        viewModelScope.launch { _snackbarEvents.emit("Histórico de métricas limpo.") }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }

    companion object {
        private const val MAX_HISTORY_POINTS = 30
    }
}
