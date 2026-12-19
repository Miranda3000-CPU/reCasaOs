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

class ReCasaOsRepository {

    private var cachedKey: String? = null
    private var cachedService: ReCasaOsApiService? = null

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
            // Primeiro testa a raiz (funciona com CasaOS /#/login, proxies e backends Ktor)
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

            // 2. Se não obteve token, tenta rota Ktor /api/auth/login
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

            // 3. Verifica acesso aos containers (CasaOS /v1/containers ou Ktor /api/containers)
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

            // Tenta CasaOS /v1/sys/utilization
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

            // Tenta Ktor /api/containers
            val apiResp = service.containers()
            val apiBody = apiResp.body()?.string().orEmpty()
            apiResp.errorBody()?.close()
            if (apiResp.isSuccessful && isJsonPayload(apiBody)) {
                val list = parseContainersJson(apiBody)
                if (list != null) {
                    val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                    return@executeSafely ApiResult.Success(list, latency)
                }
            }
            if (apiResp.code() == 401 || apiResp.code() == 403) {
                return@executeSafely httpError(apiResp.code(), "containers")
            }

            // Fallback CasaOS /v1/containers
            val casaResp = service.casaOsContainers()
            val casaBody = casaResp.body()?.string().orEmpty()
            casaResp.errorBody()?.close()
            val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            if (casaResp.isSuccessful && isJsonPayload(casaBody)) {
                val list = parseContainersJson(casaBody)
                if (list != null) {
                    return@executeSafely ApiResult.Success(list, latency)
                }
            }
            httpError(casaResp.code(), "containers")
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
            val apiResp = service.containerAction(containerId, action)
            apiResp.body()?.close()
            apiResp.errorBody()?.close()
            if (apiResp.isSuccessful) {
                return@executeSafely ApiResult.Success(ApiMessage("Operação executada"))
            }
            val casaResp = service.casaOsContainerAction(containerId, action)
            casaResp.body()?.close()
            casaResp.errorBody()?.close()
            if (casaResp.isSuccessful) {
                ApiResult.Success(ApiMessage("Operação executada"))
            } else {
                httpError(casaResp.code(), "action")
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
            val apiResp = service.containerLogs(containerId, tail)
            val apiBody = apiResp.body()?.string().orEmpty()
            apiResp.errorBody()?.close()
            if (apiResp.isSuccessful && !apiBody.trimStart().startsWith("<!doctype", ignoreCase = true) && !apiBody.trimStart().startsWith("<html", ignoreCase = true)) {
                return@executeSafely ApiResult.Success(parseLogLines(apiBody))
            }

            val casaResp = service.casaOsContainerLogs(containerId, tail)
            val casaBody = casaResp.body()?.string().orEmpty()
            casaResp.errorBody()?.close()
            if (casaResp.isSuccessful && !casaBody.trimStart().startsWith("<!doctype", ignoreCase = true) && !casaBody.trimStart().startsWith("<html", ignoreCase = true)) {
                ApiResult.Success(parseLogLines(casaBody))
            } else {
                val code = casaResp.code()
                if (code == 404 || code == 405 || code == 501 || casaBody.trimStart().startsWith("<")) {
                    ApiResult.Error(
                        message = "O backend ainda não expõe a rota de logs para este container.",
                        httpCode = code,
                        isUnsupportedEndpoint = true
                    )
                } else {
                    httpError(code, "logs")
                }
            }
        }
    }

    private fun isJsonPayload(raw: String): Boolean {
        val t = raw.trimStart()
        return t.startsWith("{") || t.startsWith("[")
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
            // Formato Ktor: {"cpuUsage": ..., "memoryTotal": ..., "memoryUsed": ..., ...}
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
            // Formato CasaOS: {"data": {"cpu": {"percent": ...}, "mem": {"total": ..., "used": ..., "usedPercent": ...}}}
            val data = root.optJSONObject("data") ?: root
            val cpuObj = data.optJSONObject("cpu")
            val memObj = data.optJSONObject("mem")
            val storageArr = data.optJSONArray("storage")
            val firstStorage = if (storageArr != null && storageArr.length() > 0) storageArr.optJSONObject(0) else null
            if (cpuObj != null || memObj != null) {
                val memTotal = memObj?.optLong("total", 0L) ?: 0L
                val memUsed = memObj?.optLong("used", 0L) ?: 0L
                val memPct = memObj?.optDouble("usedPercent", if (memTotal > 0) memUsed * 100.0 / memTotal else 0.0) ?: 0.0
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

    private fun parseContainersJson(raw: String): List<ContainerInfo>? {
        val trimmed = raw.trim()
        return try {
            val array = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("data") ?: obj.optJSONArray("containers") ?: return null
                }
                else -> return null
            }
            List(array.length()) { index ->
                val item = array.optJSONObject(index) ?: return@List null
                val rawName = item.optString("name").ifBlank {
                    item.optJSONArray("names")?.optString(0).orEmpty()
                }.removePrefix("/")
                val id = item.optString("id").ifBlank { item.optString("Id") }
                ContainerInfo(
                    id = id,
                    name = rawName.ifBlank { id.take(12) },
                    image = item.optString("image").ifBlank { item.optString("Image") },
                    state = item.optString("state").ifBlank { item.optString("State", "unknown") },
                    status = item.optString("status").ifBlank { item.optString("Status") }
                )
            }.filterNotNull()
        } catch (_: Exception) {
            null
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
                    "Tempo esgotado ao alcançar ${Formatters.displayHost(baseUrl)}. Se estiver testando no emulador na nuvem, ele não acessa sua rede Wi-Fi local — instale o APK no celular na mesma rede ou use o endereço Tailscale/HTTPS."
                )
            } else {
                ApiResult.Error("Tempo esgotado ao aguardar o servidor. Verifique se o endereço e o Tailscale estão ativos.")
            }
        } catch (_: ConnectException) {
            if (Formatters.isPrivateLanHost(baseUrl)) {
                ApiResult.Error(
                    "Não foi possível alcançar ${Formatters.displayHost(baseUrl)} daqui. No emulador na nuvem não há acesso ao Wi-Fi local — teste instalando o APK no seu celular ou usando Tailscale/HTTPS."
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
                "containers" -> "Endpoint de containers não encontrado (HTTP 404)."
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
