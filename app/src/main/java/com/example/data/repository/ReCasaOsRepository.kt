package com.example.data.repository

import android.os.SystemClock
import com.example.data.remote.ApiMessage
import com.example.data.remote.ApiResult
import com.example.data.remote.ContainerInfo
import com.example.data.remote.LoginRequest
import com.example.data.remote.ReCasaOsApiFactory
import com.example.data.remote.ReCasaOsApiService
import com.example.data.remote.SystemMetrics
import com.example.util.Formatters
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
    val containerCount: Int?,
    val warning: String? = null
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
            "${it.username.hashCode()}|${it.password.hashCode()}|${it.bearerToken?.hashCode() ?: 0}"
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

            var extractedToken: String? = null

            // 1. Tenta login nativo CasaOS /v1/users/login primeiro
            val casaLogin = anonService.loginCasaOs(req)
            val casaBody = casaLogin.body()?.string().orEmpty()
            casaLogin.errorBody()?.close()
            if (casaLogin.isSuccessful) {
                extractedToken = extractToken(casaBody)
            } else if (casaLogin.code() == 401 || casaLogin.code() == 403) {
                return@executeSafely ApiResult.Error(
                    message = "Usuário ou senha incorretos.",
                    httpCode = casaLogin.code()
                )
            }

            // 2. Fallback para rota Ktor /api/auth/login
            if (extractedToken == null) {
                val apiLogin = anonService.loginApi(req)
                val apiBody = apiLogin.body()?.string().orEmpty()
                apiLogin.errorBody()?.close()
                if (apiLogin.isSuccessful) {
                    extractedToken = extractToken(apiBody)
                } else if (apiLogin.code() == 401 || apiLogin.code() == 403) {
                    return@executeSafely ApiResult.Error(
                        message = "Usuário ou senha incorretos.",
                        httpCode = apiLogin.code()
                    )
                }
            }

            val creds = ServerAuthCredentials(
                username = username.trim(),
                password = password,
                bearerToken = extractedToken
            )

            // 3. Verifica acesso aos containers/apps (detecta automaticamente CasaOS v2, v1 ou Ktor)
            val containersCheck = fetchContainers(baseUrl, creds)
            val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            when (containersCheck) {
                is ApiResult.Success -> {
                    ApiResult.Success(
                        LoginSuccessResult(
                            bearerToken = extractedToken,
                            containerCount = containersCheck.data.size
                        ),
                        latency
                    )
                }
                is ApiResult.Error -> {
                    if (containersCheck.httpCode in setOf(401, 403)) {
                        ApiResult.Error(
                            message = "Usuário ou senha inválidos (HTTP ${containersCheck.httpCode}).",
                            httpCode = containersCheck.httpCode
                        )
                    } else if (extractedToken != null) {
                        ApiResult.Success(
                            LoginSuccessResult(
                                bearerToken = extractedToken,
                                containerCount = null,
                                warning = containersCheck.message
                            ),
                            latency
                        )
                    } else {
                        ApiResult.Error(
                            message = "Servidor alcançável, mas não aceitou login automático. Confira usuário e senha.",
                            httpCode = containersCheck.httpCode
                        )
                    }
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
                    message = "Métricas não disponíveis neste servidor.",
                    httpCode = apiResp.code(),
                    isUnsupportedEndpoint = true
                )
            }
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
                    message = "Nenhum endpoint de apps/containers encontrado neste servidor (tentei /v2/app_management/web/appgrid, /v2/app_management/compose, /v1/container, /v1/apps e /api/containers).",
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
            return ApiResult.Error("Ação de container não permitida.")
        }
        return executeSafely(baseUrl) {
            val service = serviceFor(baseUrl, credentials)
            val jsonMedia = "application/json; charset=utf-8".toMediaType()
            val v2Body = "\"$action\"".toRequestBody(jsonMedia)
            val v1Body = JSONObject().put("state", action).toString().toRequestBody(jsonMedia)

            // 1. CasaOS v2 compose status (PUT com "start" | "stop" | "restart")
            val v2Status = service.casaOsV2ComposeStatus(containerId, v2Body)
            v2Status.body()?.close()
            v2Status.errorBody()?.close()
            if (v2Status.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Operação executada"))
            }

            // 2. CasaOS v2 compose action POST
            val v2Action = service.casaOsV2ComposeAction(containerId, action)
            v2Action.body()?.close()
            v2Action.errorBody()?.close()
            if (v2Action.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Operação executada"))
            }

            // 3. CasaOS v1 container state (PUT {"state": ...})
            val v1State = service.casaOsV1ContainerState(containerId, v1Body)
            v1State.body()?.close()
            v1State.errorBody()?.close()
            if (v1State.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Operação executada"))
            }

            // 4. CasaOS v1 container action POST
            val v1Action = service.casaOsV1ContainerAction(containerId, action)
            v1Action.body()?.close()
            v1Action.errorBody()?.close()
            if (v1Action.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Operação executada"))
            }

            // 5. Ktor /api/containers/{id}/{action}
            val apiResp = service.containerAction(containerId, action)
            apiResp.body()?.close()
            apiResp.errorBody()?.close()
            if (apiResp.isSuccessful) {
                ApiResult.Success(ApiMessage("Operação executada"))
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
                message = "Este servidor não expõe logs para este app/container (HTTP $lastCode).",
                httpCode = lastCode,
                isUnsupportedEndpoint = true
            )
        }
    }

    private fun isJsonPayload(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("{") || t.startsWith("[")
    }

    private fun looksLikeHtml(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("<!doctype", ignoreCase = true) || t.startsWith("<html", ignoreCase = true)
    }

    private fun extractToken(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val obj = JSONObject(trimmed)
            obj.optString("token").takeIf { it.isNotBlank() }
                ?: obj.optString("accessToken").takeIf { it.isNotBlank() }
                ?: obj.optString("access_token").takeIf { it.isNotBlank() }
                ?: obj.optJSONObject("data")
                    ?.optJSONObject("token")
                    ?.optString("access_token")
                    ?.takeIf { it.isNotBlank() }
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
                    cpuUsage = root.optDouble("cpuUsage", 0.0),
                    memoryTotal = root.optLong("memoryTotal", 0L),
                    memoryUsed = root.optLong("memoryUsed", 0L),
                    memoryUsage = root.optDouble("memoryUsage", 0.0),
                    diskTotal = root.optLong("diskTotal", 0L),
                    diskUsed = root.optLong("diskUsed", 0L),
                    diskUsage = root.optDouble("diskUsage", 0.0)
                )
            }
            val data = root.optJSONObject("data") ?: root
            val cpuObj = data.optJSONObject("cpu")
            val memObj = data.optJSONObject("mem")
            val storageArr = data.optJSONArray("storage")
            val firstStorage = if (storageArr != null && storageArr.length() > 0) storageArr.optJSONObject(0) else null
            if (cpuObj != null || memObj != null) {
                val memTotal = memObj?.optLong("total", 0L) ?: 0L
                val memUsed = memObj?.optLong("used", 0L) ?: 0L
                val memPct = memObj?.optDouble(
                    "usedPercent",
                    if (memTotal > 0) memUsed * 100.0 / memTotal else 0.0
                ) ?: 0.0
                val diskTotal = firstStorage?.optLong("size", 0L) ?: 0L
                val diskUsed = firstStorage?.optLong("used", 0L) ?: 0L
                val diskPct = if (diskTotal > 0) diskUsed * 100.0 / diskTotal else 0.0
                SystemMetrics(
                    cpuUsage = cpuObj?.optDouble("percent", 0.0) ?: 0.0,
                    memoryTotal = memTotal,
                    memoryUsed = memUsed,
                    memoryUsage = memPct,
                    diskTotal = diskTotal,
                    diskUsed = diskUsed,
                    diskUsage = diskPct
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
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
                    "Tempo esgotado ao alcançar ${Formatters.displayHost(baseUrl)}. Confirme se o celular está na mesma rede Wi-Fi ou se o Tailscale está ativo."
                )
            } else {
                ApiResult.Error("Tempo esgotado ao aguardar o servidor. Verifique se o endereço e o Tailscale estão ativos.")
            }
        } catch (_: ConnectException) {
            if (Formatters.isPrivateLanHost(baseUrl)) {
                ApiResult.Error(
                    "Não foi possível alcançar ${Formatters.displayHost(baseUrl)}. Confirme o Wi-Fi local ou o Tailscale."
                )
            } else {
                ApiResult.Error("Não foi possível alcançar o endereço e a porta informados.")
            }
        } catch (_: UnknownHostException) {
            ApiResult.Error("Host não encontrado. Confira o endereço ou DNS (ex.: .ts.net / .local).")
        } catch (_: SSLException) {
            ApiResult.Error("Falha na negociação HTTPS/SSL. Confirme o certificado ou use http:// na rede local.")
        } catch (_: IllegalArgumentException) {
            ApiResult.Error("Endereço de servidor inválido.")
        } catch (_: Exception) {
            ApiResult.Error("Falha de comunicação com o servidor ReCasaOS.")
        }
    }

    private fun httpError(code: Int, context: String): ApiResult.Error {
        val message = when (code) {
            401, 403 -> "Usuário ou senha recusados pelo servidor (HTTP $code)."
            404 -> when (context) {
                "metrics" -> "Endpoint de métricas não encontrado (HTTP 404)."
                "containers" -> "Endpoint de apps/containers não encontrado (HTTP 404)."
                else -> "Recurso não encontrado no servidor (HTTP 404)."
            }
            502, 503 -> "Servidor respondeu, mas houve falha na comunicação com o Docker (HTTP $code)."
            else -> "Servidor retornou erro HTTP $code."
        }
        return ApiResult.Error(
            message = message,
            httpCode = code,
            isUnsupportedEndpoint = (code == 404 || code == 501) && context == "metrics"
        )
    }
}
