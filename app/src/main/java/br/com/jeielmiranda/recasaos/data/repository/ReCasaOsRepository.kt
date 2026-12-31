package br.com.jeielmiranda.recasaos.data.repository

import android.os.SystemClock
import br.com.jeielmiranda.recasaos.data.remote.ApiMessage
import br.com.jeielmiranda.recasaos.data.remote.ApiResult
import br.com.jeielmiranda.recasaos.data.remote.ContainerInfo
import br.com.jeielmiranda.recasaos.data.remote.DiskDevice
import br.com.jeielmiranda.recasaos.data.remote.DiskPartition
import br.com.jeielmiranda.recasaos.data.remote.LoginRequest
import br.com.jeielmiranda.recasaos.data.remote.ReCasaOsApiFactory
import br.com.jeielmiranda.recasaos.data.remote.ReCasaOsApiService
import br.com.jeielmiranda.recasaos.data.remote.StorageArchitecture
import br.com.jeielmiranda.recasaos.data.remote.StorageVolume
import br.com.jeielmiranda.recasaos.data.remote.SystemMetrics
import br.com.jeielmiranda.recasaos.util.Formatters
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

data class LoginSuccessResult(
    val bearerToken: String?,
    val refreshToken: String? = null,
    val containerCount: Int? = null,
    val warning: String? = null,
    /** Preenchido quando o servidor pede 2FA (success 10014); válido por 5 min. */
    val twoFactorPreAuthToken: String? = null
)

private enum class DetectedBackendMode {
    UNKNOWN,
    CASAOS_V2_APPGRID,
    CASAOS_V2_COMPOSE,
    CASAOS_V1_CONTAINER,
    CASAOS_V1_CONTAINERS_PLURAL,
    CASAOS_V1_APPS,
    KTOR_API
}

class ReCasaOsRepository {

    private var cachedKey: String? = null
    private var cachedService: ReCasaOsApiService? = null
    private var detectedModeByUrl: MutableMap<String, DetectedBackendMode> = mutableMapOf()

    private fun serviceFor(baseUrl: String, credentials: ServerAuthCredentials?): ReCasaOsApiService {
        val credHash = credentials?.let {
            "${it.username.hashCode()}|${it.password.hashCode()}|${it.bearerToken?.hashCode() ?: 0}|${it.refreshToken?.hashCode() ?: 0}"
        } ?: "anon"
        val cacheToken = "$baseUrl|$credHash"
        val existing = cachedService
        if (existing != null && cachedKey == cacheToken) {
            return existing
        }
        return ReCasaOsApiFactory.create(baseUrl, credentials).also {
            cachedKey = cacheToken
            cachedService = it
        }
    }

    fun clearClientCache() {
        cachedKey = null
        cachedService = null
    }

    suspend fun checkReachable(baseUrl: String): ApiResult<Long> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val anonService = serviceFor(baseUrl, null)
            val rootResp = anonService.pingRoot()
            rootResp.body()?.close()
            rootResp.errorBody()?.close()
            val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            ApiResult.Success(latency, latency)
        }
    }

    suspend fun loginAndVerify(
        baseUrl: String,
        username: String,
        password: String
    ): ApiResult<LoginSuccessResult> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val anonService = serviceFor(baseUrl, null)
            val req = LoginRequest(username = username.trim(), password = password)

            var tokens: Pair<String, String?>? = null

            // 1. Login nativo CasaOS/ReCasaOS /v1/users/login
            val casaLogin = anonService.loginCasaOs(req)
            val casaBody = casaLogin.body()?.string().orEmpty()
                .ifBlank { casaLogin.errorBody()?.string().orEmpty() }
            if (casaLogin.isSuccessful) {
                // 2FA: HTTP 200, success 10014, data.pre_auth_token, sem access token.
                val preAuth = extractTwoFactorPreAuthToken(casaBody)
                if (preAuth != null) {
                    val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                    return@executeSafely ApiResult.Success(
                        LoginSuccessResult(bearerToken = null, twoFactorPreAuthToken = preAuth),
                        latency
                    )
                }
                tokens = extractTokens(casaBody)
            } else if (casaLogin.code() == 401 || casaLogin.code() == 403) {
                return@executeSafely ApiResult.Error(
                    message = extractServerMessage(casaBody) ?: "Incorrect username or password.",
                    httpCode = casaLogin.code()
                )
            }

            // 2. Fallback Ktor /api/auth/login (Bearer; sem Basic auth)
            if (tokens == null) {
                val apiLogin = anonService.loginApi(req)
                val apiBody = apiLogin.body()?.string().orEmpty()
                    .ifBlank { apiLogin.errorBody()?.string().orEmpty() }
                if (apiLogin.isSuccessful) {
                    tokens = extractTokens(apiBody)
                } else if (apiLogin.code() == 401 || apiLogin.code() == 403) {
                    return@executeSafely ApiResult.Error(
                        message = extractServerMessage(apiBody) ?: "Incorrect username or password.",
                        httpCode = apiLogin.code()
                    )
                }
            }

            finishLogin(baseUrl, username.trim(), password, tokens, start)
        }
    }

    /** Segunda etapa do 2FA: POST /v1/users/2fa/verify (code ou recovery_code). */
    suspend fun verifyTwoFactorAndFinish(
        baseUrl: String,
        username: String,
        password: String,
        preAuthToken: String,
        code: String
    ): ApiResult<LoginSuccessResult> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val anonService = serviceFor(baseUrl, null)
            val cleanCode = code.trim()
            // Código TOTP tem 6 dígitos; qualquer outro formato é tratado como recovery_code.
            val field = if (cleanCode.length == 6 && cleanCode.all { it.isDigit() }) "code" else "recovery_code"
            val payload = JSONObject()
                .put("pre_auth_token", preAuthToken)
                .put(field, cleanCode)
                .toString()
            val resp = anonService.verifyTwoFactor(
                payload.toRequestBody("application/json".toMediaType())
            )
            val body = resp.body()?.string().orEmpty()
            val errBody = resp.errorBody()?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@executeSafely ApiResult.Error(
                    message = extractServerMessage(errBody.ifBlank { body })
                        ?: "Two-factor verification failed (HTTP ${resp.code()}).",
                    httpCode = resp.code()
                )
            }
            val tokens = extractTokens(body)
                ?: return@executeSafely ApiResult.Error(
                    message = "Two-factor verification returned no access token.",
                    httpCode = resp.code()
                )
            finishLogin(baseUrl, username.trim(), password, tokens, start)
        }
    }

    private suspend fun finishLogin(
        baseUrl: String,
        username: String,
        password: String,
        tokens: Pair<String, String?>?,
        start: Long
    ): ApiResult<LoginSuccessResult> {
        val creds = ServerAuthCredentials(
            username = username,
            password = password,
            bearerToken = tokens?.first,
            refreshToken = tokens?.second
        )
        val containersCheck = fetchContainers(baseUrl, creds)
        val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
        return when (containersCheck) {
            is ApiResult.Success -> ApiResult.Success(
                LoginSuccessResult(
                    bearerToken = creds.bearerToken,
                    refreshToken = creds.refreshToken,
                    containerCount = containersCheck.data.size
                ),
                latency
            )
            is ApiResult.Error -> {
                if (containersCheck.httpCode in setOf(401, 403)) {
                    ApiResult.Error(
                        message = "Invalid username or password (HTTP ${containersCheck.httpCode}).",
                        httpCode = containersCheck.httpCode
                    )
                } else if (creds.bearerToken != null) {
                    ApiResult.Success(
                        LoginSuccessResult(
                            bearerToken = creds.bearerToken,
                            refreshToken = creds.refreshToken,
                            containerCount = null,
                            warning = containersCheck.message
                        ),
                        latency
                    )
                } else {
                    ApiResult.Error(
                        message = "Server is reachable, but automatic login was rejected. Check your username and password.",
                        httpCode = containersCheck.httpCode
                    )
                }
            }
        }
    }

    suspend fun checkHealth(baseUrl: String, credentials: ServerAuthCredentials): ApiResult<ApiMessage> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val resp = service.pingRoot()
            resp.body()?.close()
            resp.errorBody()?.close()
            val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            if (resp.isSuccessful || resp.code() in 200..499) {
                ApiResult.Success(ApiMessage("Online"), latency)
            } else {
                httpError(resp.code(), "health")
            }
        }
    }

    suspend fun fetchMetrics(baseUrl: String, credentials: ServerAuthCredentials): ApiResult<SystemMetrics> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)

            // CasaOS /v1/sys/utilization
            val casaResp = service.casaOsUtilization()
            val casaBody = casaResp.body()?.string().orEmpty()
            casaResp.errorBody()?.close()
            if (casaResp.isSuccessful && casaBody.isNotBlank()) {
                val parsed = parseMetricsJson(casaBody)
                if (parsed != null) {
                    val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                    return@executeSafely ApiResult.Success(parsed, latency)
                }
            }

            // Fallback Ktor /api/metrics
            val apiResp = service.metrics()
            val apiBody = apiResp.body()?.string().orEmpty()
            apiResp.errorBody()?.close()
            val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            if (apiResp.isSuccessful && apiBody.isNotBlank()) {
                val parsed = parseMetricsJson(apiBody)
                if (parsed != null) {
                    return@executeSafely ApiResult.Success(parsed, latency)
                }
            }

            if (apiResp.code() in setOf(401, 403) || casaResp.code() in setOf(401, 403)) {
                httpError(401, "metrics")
            } else {
                ApiResult.Error(
                    message = "Metrics are unavailable on this server.",
                    httpCode = apiResp.code(),
                    isUnsupportedEndpoint = true
                )
            }
        }
    }

    suspend fun fetchStorageArchitecture(
        baseUrl: String,
        credentials: ServerAuthCredentials
    ): ApiResult<StorageArchitecture> {
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val disks = mutableListOf<DiskDevice>()
            val volumes = mutableListOf<StorageVolume>()

            // 1. Discos físicos e partições (/v1/disks)
            val disksResp = try { service.casaOsDisks() } catch (_: Exception) { null }
            if (disksResp != null) {
                val body = disksResp.body()?.string().orEmpty()
                disksResp.errorBody()?.close()
                if (disksResp.isSuccessful && isJsonPayload(body)) {
                    disks.addAll(parseDisksJson(body))
                }
            }

            // 2. Fallback /api/disks (Ktor custom)
            if (disks.isEmpty()) {
                val apiDisksResp = try { service.apiDisks() } catch (_: Exception) { null }
                if (apiDisksResp != null) {
                    val body = apiDisksResp.body()?.string().orEmpty()
                    apiDisksResp.errorBody()?.close()
                    if (apiDisksResp.isSuccessful && isJsonPayload(body)) {
                        disks.addAll(parseDisksJson(body))
                    }
                }
            }

            // 3. Volumes / pools montados (/v1/storage)
            val storageResp = try { service.casaOsStorage() } catch (_: Exception) { null }
            if (storageResp != null) {
                val body = storageResp.body()?.string().orEmpty()
                storageResp.errorBody()?.close()
                if (storageResp.isSuccessful && isJsonPayload(body)) {
                    volumes.addAll(parseVolumesJson(body))
                }
            }

            // 4. Fallback CasaOS v2 mounts (/v2/local_storage/mount)
            if (volumes.isEmpty()) {
                val v2Resp = try { service.casaOsV2Mount() } catch (_: Exception) { null }
                if (v2Resp != null) {
                    val body = v2Resp.body()?.string().orEmpty()
                    v2Resp.errorBody()?.close()
                    if (v2Resp.isSuccessful && isJsonPayload(body)) {
                        volumes.addAll(parseVolumesJson(body))
                    }
                }
            }

            ApiResult.Success(StorageArchitecture(disks = disks, volumes = volumes))
        }
    }

    suspend fun fetchContainers(baseUrl: String, credentials: ServerAuthCredentials): ApiResult<List<ContainerInfo>> {
        val start = SystemClock.elapsedRealtime()
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val knownMode = detectedModeByUrl[baseUrl]

            // Se já descobrimos o modo antes, tenta ele primeiro para evitar 404s no polling
            val orderedModes = buildList {
                if (knownMode != null && knownMode != DetectedBackendMode.UNKNOWN) {
                    add(knownMode)
                }
                addAll(
                    listOf(
                        DetectedBackendMode.CASAOS_V2_APPGRID,
                        DetectedBackendMode.CASAOS_V2_COMPOSE,
                        DetectedBackendMode.CASAOS_V1_CONTAINER,
                        DetectedBackendMode.CASAOS_V1_APPS,
                        DetectedBackendMode.KTOR_API,
                        DetectedBackendMode.CASAOS_V1_CONTAINERS_PLURAL
                    ).filter { it != knownMode }
                )
            }

            var authErrorCode: Int? = null
            var lastCode: Int? = null

            for (mode in orderedModes) {
                val resp = when (mode) {
                    DetectedBackendMode.CASAOS_V2_APPGRID -> service.casaOsV2AppGrid()
                    DetectedBackendMode.CASAOS_V2_COMPOSE -> service.casaOsV2Compose()
                    DetectedBackendMode.CASAOS_V1_CONTAINER -> service.casaOsV1Container()
                    DetectedBackendMode.CASAOS_V1_APPS -> service.casaOsV1Apps()
                    DetectedBackendMode.KTOR_API -> service.containers()
                    DetectedBackendMode.CASAOS_V1_CONTAINERS_PLURAL -> service.casaOsV1ContainersPlural()
                    DetectedBackendMode.UNKNOWN -> continue
                }
                val body = resp.body()?.string().orEmpty()
                resp.errorBody()?.close()
                lastCode = resp.code()

                if (resp.code() == 401 || resp.code() == 403) {
                    authErrorCode = resp.code()
                    continue
                }

                if (resp.isSuccessful && isJsonPayload(body)) {
                    val parsed = parseContainersJson(body, mode)
                    if (parsed != null) {
                        detectedModeByUrl[baseUrl] = mode
                        val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                        return@executeSafely ApiResult.Success(parsed, latency)
                    }
                }
            }

            if (authErrorCode != null) {
                return@executeSafely httpError(authErrorCode, "containers")
            }
            if (lastCode == 404 || lastCode == null) {
                ApiResult.Error(
                    message = "No compatible apps/containers endpoint found (tried /v2/app_management/web/appgrid, /v2/app_management/compose, /v1/container, /v1/apps, and /api/containers).",
                    httpCode = lastCode ?: 404,
                    isUnsupportedEndpoint = true
                )
            } else {
                httpError(lastCode, "containers")
            }
        }
    }

    suspend fun performContainerAction(
        baseUrl: String,
        credentials: ServerAuthCredentials,
        containerId: String,
        action: String
    ): ApiResult<ApiMessage> {
        val allowed = setOf("start", "stop", "restart")
        if (action !in allowed) {
            return ApiResult.Error("Container action not allowed.")
        }
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val jsonMedia = "application/json; charset=utf-8".toMediaType()
            val v2Body = "\"$action\"".toRequestBody(jsonMedia)
            val v1Body = JSONObject().put("state", action).toString().toRequestBody(jsonMedia)

            // 1. CasaOS v2 compose status (PUT with "start" | "stop" | "restart")
            val v2Status = service.casaOsV2ComposeStatus(containerId, v2Body)
            v2Status.body()?.close()
            v2Status.errorBody()?.close()
            if (v2Status.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Action completed"))
            }

            // 2. CasaOS v2 compose action POST
            val v2Action = service.casaOsV2ComposeAction(containerId, action)
            v2Action.body()?.close()
            v2Action.errorBody()?.close()
            if (v2Action.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Action completed"))
            }

            // 3. CasaOS v1 container state (PUT {"state": ...})
            val v1State = service.casaOsV1ContainerState(containerId, v1Body)
            v1State.body()?.close()
            v1State.errorBody()?.close()
            if (v1State.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Action completed"))
            }

            // 4. CasaOS v1 container action POST
            val v1Action = service.casaOsV1ContainerAction(containerId, action)
            v1Action.body()?.close()
            v1Action.errorBody()?.close()
            if (v1Action.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Action completed"))
            }

            // 5. Ktor /api/containers/{id}/{action}
            val apiResp = service.containerAction(containerId, action)
            apiResp.body()?.close()
            apiResp.errorBody()?.close()
            if (apiResp.isSuccessful) {
                ApiResult.Success(ApiMessage("Action completed"))
            } else {
                httpError(apiResp.code(), "action")
            }
        }
    }

    suspend fun fetchContainerLogs(
        baseUrl: String,
        credentials: ServerAuthCredentials,
        containerId: String,
        tail: Int = 150
    ): ApiResult<List<String>> {
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val candidates: List<suspend () -> retrofit2.Response<okhttp3.ResponseBody>> = listOf(
                { service.casaOsV2ComposeLogs(containerId, tail) },
                { service.casaOsV1ContainerLogs(containerId, tail) },
                { service.containerLogs(containerId, tail) },
                { service.casaOsV1ContainersPluralLogs(containerId, tail) }
            )

            var lastCode = 404
            for (call in candidates) {
                val resp = call()
                val body = resp.body()?.string().orEmpty()
                resp.errorBody()?.close()
                lastCode = resp.code()

                if (resp.isSuccessful && !looksLikeHtml(body)) {
                    return@executeSafely ApiResult.Success(parseLogLines(body))
                }
                if (lastCode == 401 || lastCode == 403) {
                    return@executeSafely httpError(lastCode, "logs")
                }
            }

            ApiResult.Error(
                message = "This server does not expose logs for this app/container (HTTP $lastCode).",
                httpCode = lastCode,
                isUnsupportedEndpoint = true
            )
        }
    }

    suspend fun fetchComposeYaml(
        baseUrl: String,
        credentials: ServerAuthCredentials,
        appId: String
    ): ApiResult<String> {
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val candidates: List<suspend () -> retrofit2.Response<okhttp3.ResponseBody>> = listOf(
                { service.getCasaOsV2ComposeYaml(appId) },
                { service.getApiComposeYaml(appId) }
            )

            var lastCode = 404
            for (call in candidates) {
                val resp = call()
                val body = resp.body()?.string().orEmpty()
                val errBody = resp.errorBody()?.string().orEmpty()
                lastCode = resp.code()

                if (lastCode == 401 || lastCode == 403) {
                    return@executeSafely httpError(lastCode, "compose")
                }

                if (resp.isSuccessful && !looksLikeHtml(body) && body.isNotBlank()) {
                    val extracted = extractComposeYamlFromResponse(body)
                    if (extracted != null) {
                        return@executeSafely ApiResult.Success(extracted)
                    }
                }

                if (lastCode !in setOf(404, 405, 501)) {
                    val detail = extractServerMessage(errBody)
                    return@executeSafely ApiResult.Error(
                        message = detail ?: "Could not load Docker Compose (HTTP $lastCode).",
                        httpCode = lastCode
                    )
                }
            }

            ApiResult.Error(
                message = "This server does not expose Docker Compose for \"$appId\" (HTTP $lastCode).",
                httpCode = lastCode,
                isUnsupportedEndpoint = true
            )
        }
    }

    suspend fun updateComposeYaml(
        baseUrl: String,
        credentials: ServerAuthCredentials,
        appId: String,
        yamlContent: String
    ): ApiResult<ApiMessage> {
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            // Exatamente application/yaml, sem charset: o ReCasaOS rejeita o parâmetro.
            val body = yamlContent.toByteArray(Charsets.UTF_8)
                .toRequestBody("application/yaml".toMediaType())
            val candidates: List<suspend () -> retrofit2.Response<okhttp3.ResponseBody>> = listOf(
                { service.updateCasaOsV2ComposeYaml(appId, body) },
                { service.updateApiComposeYaml(appId, body) }
            )

            var lastCode = 404
            for (call in candidates) {
                val resp = call()
                resp.body()?.close()
                val errBody = resp.errorBody()?.string().orEmpty()
                lastCode = resp.code()

                if (resp.isSuccessful) {
                    return@executeSafely ApiResult.Success(ApiMessage("Stack updated successfully."))
                }

                if (lastCode == 401 || lastCode == 403) {
                    return@executeSafely httpError(lastCode, "compose")
                }

                if (lastCode !in setOf(404, 405, 501)) {
                    val detail = extractServerMessage(errBody)
                    return@executeSafely ApiResult.Error(
                        message = detail ?: "Failed to apply Docker Compose (HTTP $lastCode).",
                        httpCode = lastCode
                    )
                }
            }

            ApiResult.Error(
                message = "This server does not support Docker Compose updates (HTTP $lastCode).",
                httpCode = lastCode,
                isUnsupportedEndpoint = true
            )
        }
    }

    private fun extractComposeYamlFromResponse(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("{")) return raw.trimEnd()
        return try {
            val obj = JSONObject(trimmed)
            val yamlField = obj.optString("yaml").takeIf { it.isNotBlank() }
                ?: obj.optString("compose").takeIf { it.isNotBlank() }
                ?: obj.optJSONObject("data")?.optString("yaml")?.takeIf { it.isNotBlank() }
                ?: obj.optJSONObject("data")?.optString("compose")?.takeIf { it.isNotBlank() }
                ?: (obj.opt("data") as? String)?.takeIf { it.isNotBlank() }
            yamlField?.trimEnd()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractServerMessage(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (looksLikeHtml(trimmed)) return null
        if (trimmed.startsWith("{")) {
            return try {
                val obj = JSONObject(trimmed)
                obj.optString("message").takeIf { it.isNotBlank() }
                    ?: obj.optString("error").takeIf { it.isNotBlank() }
                    ?: obj.optString("detail").takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
        return trimmed.take(240).takeIf { it.isNotBlank() }
    }

    private fun isJsonPayload(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("{") || t.startsWith("[")
    }

    private fun looksLikeHtml(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("<!doctype", ignoreCase = true) || t.startsWith("<html", ignoreCase = true)
    }

    /** Retorna (access_token, refresh_token?) dos formatos conhecidos de login/refresh/2FA. */
    private fun extractTokens(raw: String): Pair<String, String?>? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val obj = JSONObject(trimmed)
            val data = obj.optJSONObject("data")
            val tokenObj = data?.optJSONObject("token") ?: obj.optJSONObject("token")
            val access = tokenObj?.optString("access_token")?.takeIf { it.isNotBlank() }
                ?: data?.optString("access_token")?.takeIf { it.isNotBlank() }
                ?: obj.optString("access_token").takeIf { it.isNotBlank() }
                ?: obj.optString("accessToken").takeIf { it.isNotBlank() }
                ?: obj.optString("token").takeIf { it.isNotBlank() }
                ?: return null
            val refresh = tokenObj?.optString("refresh_token")?.takeIf { it.isNotBlank() }
                ?: data?.optString("refresh_token")?.takeIf { it.isNotBlank() }
                ?: obj.optString("refresh_token").takeIf { it.isNotBlank() }
            access to refresh
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTwoFactorPreAuthToken(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val obj = JSONObject(trimmed)
            if (obj.optInt("success", -1) != 10014) return null
            obj.optJSONObject("data")?.optString("pre_auth_token")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseMetricsJson(raw: String): SystemMetrics? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val root = JSONObject(trimmed)
            if (root.has("cpuUsage")) {
                return SystemMetrics(
                    cpuUsage = safeDouble(root, "cpuUsage"),
                    memoryTotal = safeLong(root, "memoryTotal"),
                    memoryUsed = safeLong(root, "memoryUsed"),
                    memoryUsage = safeDouble(root, "memoryUsage"),
                    diskTotal = safeLong(root, "diskTotal"),
                    diskUsed = safeLong(root, "diskUsed"),
                    diskUsage = safeDouble(root, "diskUsage"),
                    memoryFree = (safeLong(root, "memoryTotal") - safeLong(root, "memoryUsed")).coerceAtLeast(0L),
                    diskFree = (safeLong(root, "diskTotal") - safeLong(root, "diskUsed")).coerceAtLeast(0L)
                )
            }
            val data = root.optJSONObject("data") ?: root

            // CPU: CasaOS envia "cpu" como número direto (12.5) OU objeto {"percent": 12.5, "num": 4, "temperature": 48}
            val cpuObj = data.optJSONObject("cpu")
            val cpuPercentRaw = when {
                cpuObj != null -> firstPositiveOrPresentDouble(cpuObj, "percent", "usage", "usedPercent", "load")
                data.has("cpu") && !data.isNull("cpu") -> safeDouble(data, "cpu")
                else -> 0.0
            }
            val cpuCores = cpuObj?.let { safeLong(it, "num").takeIf { n -> n > 0 } ?: safeLong(it, "cores").takeIf { n -> n > 0 } }?.toInt()
            val cpuTemp = cpuObj?.let {
                val t = firstPositiveOrPresentDouble(it, "temperature", "temp")
                t.takeIf { v -> v > 0.0 }
            }
            val cpuModel = cpuObj?.optString("model")?.takeIf { it.isNotBlank() }

            // MEM: CasaOS envia "mem" (ou "sys_mem") com total, used, free, available, usage/usedPercent
            val memObj = data.optJSONObject("mem") ?: data.optJSONObject("sys_mem")
            val memTotalRaw = memObj?.let { safeLong(it, "total") } ?: 0L
            val memUsedRaw = memObj?.let { safeLong(it, "used") } ?: 0L
            val memFreeRaw = memObj?.let {
                val avail = safeLong(it, "available")
                val free = safeLong(it, "free")
                if (avail > 0L) avail else free
            } ?: 0L
            val memPctExplicit = memObj?.let {
                firstPositiveOrPresentDouble(it, "usage", "usedPercent", "used_percent", "percentage")
            } ?: -1.0

            val memTotal = memTotalRaw
            val memUsed = when {
                memUsedRaw > 0L && memUsedRaw <= memTotalRaw -> memUsedRaw
                memTotalRaw > 0L && memFreeRaw in 1..memTotalRaw -> memTotalRaw - memFreeRaw
                memTotalRaw > 0L && memPctExplicit in 0.0..100.0 -> (memTotalRaw * (memPctExplicit / 100.0)).toLong()
                else -> memUsedRaw
            }
            val memFree = if (memFreeRaw > 0L) memFreeRaw else (memTotal - memUsed).coerceAtLeast(0L)
            val memPct = when {
                memTotal > 0L && memUsed > 0L -> (memUsed * 100.0 / memTotal).coerceIn(0.0, 100.0)
                memPctExplicit >= 0.0 -> normalizePercent(memPctExplicit)
                else -> 0.0
            }

            // DISCO: CasaOS envia "sys_disk" (objeto), "disk" (objeto) ou "storage" (objeto/array)
            val diskObj = data.optJSONObject("sys_disk")
                ?: data.optJSONObject("disk")
                ?: data.optJSONObject("storage")
                ?: data.optJSONArray("storage")?.let { arr ->
                    if (arr.length() > 0) arr.optJSONObject(0) else null
                }

            val diskTotal = diskObj?.let {
                safeLong(it, "total").takeIf { v -> v > 0L } ?: safeLong(it, "size")
            } ?: 0L
            val diskFreeExplicit = diskObj?.let {
                safeLong(it, "free").takeIf { v -> v > 0L }
                    ?: safeLong(it, "avail").takeIf { v -> v > 0L }
                    ?: safeLong(it, "available")
            } ?: 0L
            val diskUsedExplicit = diskObj?.let { safeLong(it, "used") } ?: 0L
            val diskPctExplicit = diskObj?.let {
                firstPositiveOrPresentDouble(it, "usage", "usedPercent", "used_percent", "percentage")
            } ?: -1.0

            val diskUsed = when {
                diskUsedExplicit > 0L -> diskUsedExplicit
                diskTotal > 0L && diskFreeExplicit in 1..diskTotal -> diskTotal - diskFreeExplicit
                diskTotal > 0L && diskPctExplicit in 0.0..100.0 -> (diskTotal * (diskPctExplicit / 100.0)).toLong()
                else -> 0L
            }
            val diskFree = if (diskFreeExplicit > 0L) diskFreeExplicit else (diskTotal - diskUsed).coerceAtLeast(0L)
            val diskPct = when {
                diskTotal > 0L && diskUsed > 0L -> (diskUsed * 100.0 / diskTotal).coerceIn(0.0, 100.0)
                diskPctExplicit >= 0.0 -> normalizePercent(diskPctExplicit)
                else -> 0.0
            }

            // Rede (opcional: soma bytes_recv e bytes_sent entre interfaces)
            var netRx: Long? = null
            var netTx: Long? = null
            val netObj = data.optJSONObject("net")
            if (netObj != null) {
                var rxSum = 0L
                var txSum = 0L
                val keys = netObj.keys()
                while (keys.hasNext()) {
                    val ifObj = netObj.optJSONObject(keys.next()) ?: continue
                    rxSum += safeLong(ifObj, "bytes_recv").takeIf { it > 0 } ?: safeLong(ifObj, "rx")
                    txSum += safeLong(ifObj, "bytes_sent").takeIf { it > 0 } ?: safeLong(ifObj, "tx")
                }
                if (rxSum > 0L || txSum > 0L) {
                    netRx = rxSum
                    netTx = txSum
                }
            }

            if (cpuObj != null || data.has("cpu") || memObj != null || diskObj != null) {
                SystemMetrics(
                    cpuUsage = normalizePercent(cpuPercentRaw),
                    memoryTotal = memTotal,
                    memoryUsed = memUsed,
                    memoryUsage = memPct,
                    diskTotal = diskTotal,
                    diskUsed = diskUsed,
                    diskUsage = diskPct,
                    cpuModel = cpuModel,
                    cpuCores = cpuCores,
                    cpuTempCelsius = cpuTemp,
                    memoryFree = memFree,
                    diskFree = diskFree,
                    netRxBytes = netRx,
                    netTxBytes = netTx
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDisksJson(raw: String): List<DiskDevice> {
        val result = mutableListOf<DiskDevice>()
        try {
            val array = when {
                raw.trimStart().startsWith("[") -> JSONArray(raw)
                raw.trimStart().startsWith("{") -> {
                    val obj = JSONObject(raw)
                    obj.optJSONArray("data")
                        ?: obj.optJSONArray("disks")
                        ?: obj.optJSONObject("data")?.optJSONArray("disks")
                        ?: return emptyList()
                }
                else -> return emptyList()
            }

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val partitions = mutableListOf<DiskPartition>()
                val children = item.optJSONArray("children") ?: item.optJSONArray("partitions")
                if (children != null) {
                    for (j in 0 until children.length()) {
                        val ch = children.optJSONObject(j) ?: continue
                        val partName = ch.optString("name").ifBlank { "part$j" }
                        val partPath = ch.optString("path").ifBlank { "/dev/$partName" }
                        val partMount = ch.optString("mountpoint").ifBlank { ch.optString("mount_point") }
                        val partFs = ch.optString("format").ifBlank { ch.optString("fstype") }.ifBlank { ch.optString("fs_type") }
                        val partUsed = safeLong(ch, "used").takeIf { it > 0L }
                        val partAvail = safeLong(ch, "avail").takeIf { it > 0L } ?: safeLong(ch, "free").takeIf { it > 0L }
                        partitions.add(
                            DiskPartition(
                                name = partName,
                                path = partPath,
                                sizeBytes = safeLong(ch, "size").takeIf { it > 0L } ?: safeLong(ch, "total"),
                                fsType = partFs.ifBlank { "—" },
                                mountPoint = partMount,
                                uuid = ch.optString("uuid").takeIf { it.isNotBlank() },
                                usedBytes = partUsed,
                                availBytes = partAvail
                            )
                        )
                    }
                }
                val name = item.optString("name").ifBlank { "disk$i" }
                val path = item.optString("path").ifBlank { "/dev/$name" }
                val temp = safeLong(item, "temperature").takeIf { it > 0L }?.toInt()
                    ?: safeLong(item, "temp").takeIf { it > 0L }?.toInt()
                val model = item.optString("model").trim()
                val vendor = item.optString("vendor").trim()

                // smart_status (passed/failed/unavailable) tem prioridade: health="true"
                // também quando o S.M.A.R.T. nem pôde ser lido, então não prova saúde.
                val smartStatus = item.optString("smart_status").trim().lowercase()
                    .takeIf { it in setOf("passed", "failed", "unavailable") }
                val rawHealth = if (item.has("health") && !item.isNull("health")) item.opt("health") else null
                val (healthLabel, smartHealthy) = when (smartStatus) {
                    "passed" -> "OK" to true
                    "failed" -> "FALHA" to false
                    "unavailable" -> null to null
                    else -> when (rawHealth) {
                        is Boolean -> (if (rawHealth) "OK" else "FALHA") to rawHealth
                        is String -> {
                            val clean = rawHealth.trim()
                            if (clean.isEmpty()) {
                                null to null
                            } else {
                                val lower = clean.lowercase()
                                when {
                                    lower == "true" || lower in setOf("ok", "passed", "healthy", "good") -> "OK" to true
                                    lower == "false" || lower.contains("fail") || lower.contains("crit") || lower.contains("bad") || lower.contains("error") -> "FALHA" to false
                                    else -> clean to null
                                }
                            }
                        }
                        else -> null to null
                    }
                }

                val smartSupported: Boolean? = when {
                    item.has("smart_support") && !item.isNull("smart_support") -> parseOptionalBoolean(item.opt("smart_support"))
                    item.has("smartSupported") && !item.isNull("smartSupported") -> parseOptionalBoolean(item.opt("smartSupported"))
                    smartHealthy != null || temp != null -> true
                    else -> null
                }

                val transport = item.optString("tran")
                    .ifBlank { item.optString("transport") }
                    .trim()
                    .takeIf { it.isNotBlank() }

                val isRotational: Boolean? = when {
                    item.has("rota") && !item.isNull("rota") -> parseOptionalBoolean(item.opt("rota"))
                    item.has("rotational") && !item.isNull("rotational") -> parseOptionalBoolean(item.opt("rotational"))
                    else -> null
                }

                val powerOnHours = safeLong(item, "power_on_hours").takeIf { it > 0L }
                    ?: safeLong(item, "power_on_time").takeIf { it > 0L }
                    ?: safeLong(item, "powerOnHours").takeIf { it > 0L }

                result.add(
                    DiskDevice(
                        name = name,
                        path = path,
                        sizeBytes = safeLong(item, "size").takeIf { it > 0L } ?: safeLong(item, "total"),
                        model = model.ifBlank { vendor.ifBlank { "Storage drive" } },
                        vendor = vendor,
                        serial = item.optString("serial").takeIf { it.isNotBlank() },
                        removable = item.optBoolean("removable", false) || item.optString("rm") == "1",
                        isUsb = item.optBoolean("usb", false) || transport.equals("usb", true),
                        readOnly = item.optBoolean("ro", false),
                        type = item.optString("disk_type").ifBlank { item.optString("type") }.ifBlank { "disk" },
                        health = healthLabel,
                        smartHealthy = smartHealthy,
                        smartStatus = smartStatus,
                        smartSupported = smartSupported,
                        temperatureCelsius = temp,
                        transport = transport,
                        isRotational = isRotational,
                        powerOnHours = powerOnHours,
                        partitions = partitions
                    )
                )
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    private fun parseOptionalBoolean(raw: Any?): Boolean? {
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when (raw.trim().lowercase()) {
                "1", "true", "yes", "sim" -> true
                "0", "false", "no", "nao", "não" -> false
                else -> null
            }
            else -> null
        }
    }

    private fun parseVolumesJson(raw: String): List<StorageVolume> {
        val result = mutableListOf<StorageVolume>()
        try {
            val array = when {
                raw.trimStart().startsWith("[") -> JSONArray(raw)
                raw.trimStart().startsWith("{") -> {
                    val obj = JSONObject(raw)
                    obj.optJSONArray("data")
                        ?: obj.optJSONArray("list")
                        ?: obj.optJSONObject("data")?.optJSONArray("list")
                        ?: obj.optJSONObject("data")?.optJSONArray("mount_list")
                        ?: return emptyList()
                }
                else -> return emptyList()
            }

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                // /v1/storage: cada item é um disco; os volumes são os children
                // (label, mount_point, size/used/avail como strings, type = filesystem).
                val children = item.optJSONArray("children")
                if (children != null && children.length() > 0) {
                    for (j in 0 until children.length()) {
                        val child = children.optJSONObject(j) ?: continue
                        parseVolumeItem(child, "volume_${i}_$j")?.let { result.add(it) }
                    }
                } else {
                    parseVolumeItem(item, "volume_$i")?.let { result.add(it) }
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    private fun parseVolumeItem(item: JSONObject, fallbackName: String): StorageVolume? {
        val path = item.optString("mount_point")
            .ifBlank { item.optString("path") }
            .ifBlank { item.optString("mountpoint") }
        val name = item.optString("label")
            .ifBlank { item.optString("name") }
            .ifBlank { path.ifBlank { fallbackName } }
        val total = safeLong(item, "size").takeIf { it > 0L } ?: safeLong(item, "total")
        val free = safeLong(item, "avail").takeIf { it > 0L } ?: safeLong(item, "free")
        val usedExplicit = safeLong(item, "used")
        val used = when {
            usedExplicit > 0L -> usedExplicit
            total > 0L && free in 1..total -> total - free
            else -> 0L
        }
        val finalFree = if (free > 0L) free else (total - used).coerceAtLeast(0L)
        val pctExplicit = firstPositiveOrPresentDouble(item, "percentage", "usedPercent", "usage")
        val pct = when {
            total > 0L && used > 0L -> (used * 100.0 / total).coerceIn(0.0, 100.0)
            pctExplicit >= 0.0 -> normalizePercent(pctExplicit)
            else -> 0.0
        }
        val diskListArr = item.optJSONArray("disk_list") ?: item.optJSONArray("source")
        val diskList = if (diskListArr != null) {
            List(diskListArr.length()) { diskListArr.optString(it) }.filter { it.isNotBlank() }
        } else {
            val srcStr = item.optString("source").ifBlank { item.optString("device") }
            if (srcStr.isNotBlank()) listOf(srcStr) else emptyList()
        }
        if (total <= 0L && path.isBlank()) return null
        return StorageVolume(
            name = name,
            path = path.ifBlank { "/" },
            totalBytes = total,
            usedBytes = used,
            freeBytes = finalFree,
            usagePercent = pct,
            fsType = item.optString("type")
                .ifBlank { item.optString("fstype") }
                .ifBlank { item.optString("fs_type", "—") },
            diskList = diskList
        )
    }

    private fun safeLong(obj: JSONObject, key: String): Long {
        if (!obj.has(key) || obj.isNull(key)) return 0L
        return try {
            val raw = obj.opt(key)
            when (raw) {
                is Number -> raw.toLong()
                is String -> raw.trim().toDoubleOrNull()?.toLong() ?: 0L
                else -> 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun safeDouble(obj: JSONObject, key: String): Double {
        if (!obj.has(key) || obj.isNull(key)) return 0.0
        return try {
            val raw = obj.opt(key)
            when (raw) {
                is Number -> raw.toDouble()
                is String -> raw.trim().removeSuffix("%").replace(",", ".").toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
        } catch (_: Exception) {
            0.0
        }
    }

    private fun firstPositiveOrPresentDouble(obj: JSONObject, vararg keys: String): Double {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                return safeDouble(obj, key)
            }
        }
        return -1.0
    }

    private fun normalizePercent(value: Double): Double {
        return value.coerceIn(0.0, 100.0)
    }

    private fun parseContainersJson(raw: String, mode: DetectedBackendMode): List<ContainerInfo>? {
        val trimmed = raw.trim()
        return try {
            // /v2/app_management/compose às vezes retorna mapa {"data": {"appname": {...}}}
            if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                val dataObj = obj.optJSONObject("data")
                if (dataObj != null) {
                    val listFromMap = dataObj.optJSONArray("list")
                        ?: dataObj.optJSONArray("containers")
                        ?: dataObj.optJSONArray("apps")
                    if (listFromMap != null) {
                        return parseContainerArray(listFromMap, mode)
                    }
                    // Mapa chaveado por nome do compose app
                    if (mode == DetectedBackendMode.CASAOS_V2_COMPOSE) {
                        val keys = dataObj.keys()
                        val result = mutableListOf<ContainerInfo>()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val appObj = dataObj.optJSONObject(key) ?: continue
                            result.add(parseSingleItem(appObj, fallbackId = key))
                        }
                        return result
                    }
                }
                val directArr = obj.optJSONArray("data")
                    ?: obj.optJSONArray("containers")
                    ?: obj.optJSONArray("apps")
                    ?: return null
                return parseContainerArray(directArr, mode)
            } else if (trimmed.startsWith("[")) {
                return parseContainerArray(JSONArray(trimmed), mode)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseContainerArray(array: JSONArray, mode: DetectedBackendMode): List<ContainerInfo> {
        val result = mutableListOf<ContainerInfo>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            result.add(parseSingleItem(item, fallbackId = "app_$i"))
        }
        return result
    }

    private fun parseSingleItem(item: JSONObject, fallbackId: String): ContainerInfo {
        val id = item.optString("name")
            .ifBlank { item.optString("id") }
            .ifBlank { item.optString("Id") }
            .ifBlank { fallbackId }

        val localizedTitle = extractLocalizedTitle(item.opt("title"))
        val rawName = localizedTitle
            ?: item.optString("name").takeIf { it.isNotBlank() }
            ?: item.optJSONArray("names")?.optString(0)?.removePrefix("/")?.takeIf { it.isNotBlank() }
            ?: id

        val image = item.optString("image")
            .ifBlank { item.optString("Image") }
            .ifBlank { item.optString("app_type").takeIf { it.isNotBlank() }?.let { "CasaOS ($it)" } ?: "Docker Compose" }

        val rawState = item.optString("status")
            .ifBlank { item.optString("state") }
            .ifBlank { item.optString("State") }
            .ifBlank { "unknown" }

        val normalizedState = when {
            rawState.contains("running", ignoreCase = true) || rawState.equals("up", ignoreCase = true) -> "running"
            rawState.contains("exit", ignoreCase = true) || rawState.contains("stop", ignoreCase = true) -> "stopped"
            else -> rawState.lowercase()
        }

        val statusText = item.optString("status")
            .ifBlank { item.optString("Status") }
            .ifBlank { normalizedState }

        return ContainerInfo(
            id = id,
            name = rawName.removePrefix("/"),
            image = image,
            state = normalizedState,
            status = statusText
        )
    }

    private fun extractLocalizedTitle(raw: Any?): String? {
        return when (raw) {
            is String -> raw.takeIf { it.isNotBlank() }
            is JSONObject -> {
                raw.optString("pt_br").takeIf { it.isNotBlank() }
                    ?: raw.optString("pt_BR").takeIf { it.isNotBlank() }
                    ?: raw.optString("en_us").takeIf { it.isNotBlank() }
                    ?: raw.optString("en_US").takeIf { it.isNotBlank() }
                    ?: raw.keys().asSequence().mapNotNull { k ->
                        raw.optString(k).takeIf { it.isNotBlank() }
                    }.firstOrNull()
            }
            else -> null
        }
    }

    private fun parseLogLines(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{")) {
            try {
                val obj = JSONObject(trimmed)
                val array = obj.optJSONArray("logs")
                if (array != null) {
                    return List(array.length()) { array.optString(it) }.filter { it.isNotBlank() }
                }
                val text = obj.optString("message").ifBlank { obj.optString("data") }
                if (text.isNotBlank()) return text.lines().filter { it.isNotBlank() }
            } catch (_: Exception) {
                // fallback para texto puro
            }
        } else if (trimmed.startsWith("[")) {
            try {
                val array = JSONArray(trimmed)
                return List(array.length()) { array.optString(it) }.filter { it.isNotBlank() }
            } catch (_: Exception) {
                // fallback para texto puro
            }
        }
        return trimmed.lines().filter { it.isNotBlank() }
    }

    private suspend fun <T> executeSafely(baseUrl: String, block: suspend () -> ApiResult<T>): ApiResult<T> {
        return try {
            block()
        } catch (_: SocketTimeoutException) {
            if (Formatters.isPrivateLanHost(baseUrl)) {
                ApiResult.Error(
                    "Timed out reaching ${Formatters.displayHost(baseUrl)}. Verify your phone is on the same Wi-Fi network or Tailscale is enabled."
                )
            } else {
                ApiResult.Error("Timed out waiting for the server. Check the address and VPN/Tailscale connection.")
            }
        } catch (_: ConnectException) {
            if (Formatters.isPrivateLanHost(baseUrl)) {
                ApiResult.Error(
                    "Unable to reach ${Formatters.displayHost(baseUrl)}. Verify local Wi-Fi or Tailscale."
                )
            } else {
                ApiResult.Error("Unable to reach the specified address and port.")
            }
        } catch (_: UnknownHostException) {
            ApiResult.Error("Host not found. Check the address or DNS (e.g. .ts.net / .local).")
        } catch (_: SSLException) {
            ApiResult.Error("HTTPS/SSL handshake failed. Check the certificate or use http:// on a local network.")
        } catch (_: IllegalArgumentException) {
            ApiResult.Error("Invalid server address.")
        } catch (_: Exception) {
            ApiResult.Error("Communication error with the ReCasaOS server.")
        }
    }

    private fun httpError(code: Int, context: String): ApiResult.Error {
        val message = when (code) {
            401, 403 -> "Username or password rejected by the server (HTTP $code)."
            404 -> when (context) {
                "metrics" -> "Metrics endpoint not found (HTTP 404)."
                "containers" -> "Apps/containers endpoint not found (HTTP 404)."
                else -> "Resource not found on server (HTTP 404)."
            }
            502, 503 -> "Server responded, but failed to communicate with Docker (HTTP $code)."
            else -> "Server returned HTTP error $code."
        }
        return ApiResult.Error(
            message = message,
            httpCode = code,
            isUnsupportedEndpoint = (code == 404 || code == 501) && context == "metrics"
        )
    }
}
