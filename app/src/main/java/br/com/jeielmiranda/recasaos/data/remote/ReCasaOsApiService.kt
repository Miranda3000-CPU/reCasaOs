package br.com.jeielmiranda.recasaos.data.remote

import br.com.jeielmiranda.recasaos.data.repository.ServerAuthCredentials
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Route
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ReCasaOsApiService {

    @GET("/")
    suspend fun pingRoot(): Response<ResponseBody>

    @GET("api/health")
    suspend fun health(): Response<ResponseBody>

    // Autenticação
    @POST("v1/users/login")
    suspend fun loginCasaOs(@Body body: LoginRequest): Response<ResponseBody>

    @POST("api/auth/login")
    suspend fun loginApi(@Body body: LoginRequest): Response<ResponseBody>

    @POST("v1/users/refresh")
    suspend fun refreshToken(@Body body: RequestBody): Response<ResponseBody>

    @POST("v1/users/2fa/verify")
    suspend fun verifyTwoFactor(@Body body: RequestBody): Response<ResponseBody>

    // Métricas
    @GET("v1/sys/utilization")
    suspend fun casaOsUtilization(): Response<ResponseBody>

    @GET("api/metrics")
    suspend fun metrics(): Response<ResponseBody>

    // Armazenamento e arquitetura de discos (CasaOS LocalStorage)
    @GET("v1/disks")
    suspend fun casaOsDisks(): Response<ResponseBody>

    // system=show inclui o disco do sistema; sem isso ele some da lista de volumes.
    @GET("v1/storage")
    suspend fun casaOsStorage(@Query("system") system: String = "show"): Response<ResponseBody>

    @GET("v2/local_storage/mount")
    suspend fun casaOsV2Mount(): Response<ResponseBody>

    @GET("api/disks")
    suspend fun apiDisks(): Response<ResponseBody>

    // Listagem de apps / containers (CasaOS v2, CasaOS v1 singular/plural, e Ktor)
    @GET("v2/app_management/web/appgrid")
    suspend fun casaOsV2AppGrid(): Response<ResponseBody>

    @GET("v2/app_management/compose")
    suspend fun casaOsV2Compose(): Response<ResponseBody>

    @GET("v1/container")
    suspend fun casaOsV1Container(): Response<ResponseBody>

    @GET("v1/containers")
    suspend fun casaOsV1ContainersPlural(): Response<ResponseBody>

    @GET("v1/apps")
    suspend fun casaOsV1Apps(): Response<ResponseBody>

    @GET("api/containers")
    suspend fun containers(): Response<ResponseBody>

    // Ações de container / compose app
    @PUT("v2/app_management/compose/{id}/status")
    suspend fun casaOsV2ComposeStatus(
        @Path("id") id: String,
        @Body actionBody: RequestBody
    ): Response<ResponseBody>

    @POST("v2/app_management/compose/{id}/{action}")
    suspend fun casaOsV2ComposeAction(
        @Path("id") id: String,
        @Path("action") action: String
    ): Response<ResponseBody>

    // Visualização e edição de stacks Docker Compose (YAML)
    @GET("v2/app_management/compose/{id}")
    suspend fun getCasaOsV2ComposeYaml(
        @Path("id") id: String,
        @Header("Accept") accept: String = "application/yaml"
    ): Response<ResponseBody>

    @PUT("v2/app_management/compose/{id}")
    suspend fun updateCasaOsV2ComposeYaml(
        @Path("id") id: String,
        @Body yamlBody: RequestBody
    ): Response<ResponseBody>

    @GET("api/compose/{id}")
    suspend fun getApiComposeYaml(
        @Path("id") id: String,
        @Header("Accept") accept: String = "application/yaml"
    ): Response<ResponseBody>

    @PUT("api/compose/{id}")
    suspend fun updateApiComposeYaml(
        @Path("id") id: String,
        @Body yamlBody: RequestBody
    ): Response<ResponseBody>

    @PUT("v1/container/{id}/state")
    suspend fun casaOsV1ContainerState(
        @Path("id") id: String,
        @Body actionBody: RequestBody
    ): Response<ResponseBody>

    @POST("v1/container/{id}/{action}")
    suspend fun casaOsV1ContainerAction(
        @Path("id") id: String,
        @Path("action") action: String
    ): Response<ResponseBody>

    @POST("api/containers/{id}/{action}")
    suspend fun containerAction(
        @Path("id") id: String,
        @Path("action") action: String
    ): Response<ResponseBody>

    // Logs
    @GET("v2/app_management/compose/{id}/logs")
    suspend fun casaOsV2ComposeLogs(
        @Path("id") id: String,
        @Query("lines") lines: Int = 150
    ): Response<ResponseBody>

    @GET("v1/container/{id}/logs")
    suspend fun casaOsV1ContainerLogs(
        @Path("id") id: String,
        @Query("tail") tail: Int = 150
    ): Response<ResponseBody>

    @GET("v1/containers/{id}/logs")
    suspend fun casaOsV1ContainersPluralLogs(
        @Path("id") id: String,
        @Query("tail") tail: Int = 150
    ): Response<ResponseBody>

    @GET("api/containers/{id}/logs")
    suspend fun containerLogs(
        @Path("id") id: String,
        @Query("tail") tail: Int = 150
    ): Response<ResponseBody>
}

object ReCasaOsApiFactory {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun create(baseUrl: String, credentials: ServerAuthCredentials?): ReCasaOsApiService {
        val safeBaseUrl = baseUrl.trimEnd('/') + "/"

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val requestBuilder = original.newBuilder()
                if (original.header("Accept") == null) {
                    requestBuilder.header("Accept", "*/*")
                }
                // Somente Bearer. Sem fallback Basic: ReCasaOS/CasaOS não usa Basic
                // no login e reenviar a senha (ainda mais em HTTP) mascara falhas reais.
                val token = credentials?.bearerToken
                if (!token.isNullOrBlank() && !isAuthPath(original.url.encodedPath)) {
                    requestBuilder.header("Authorization", "Bearer $token")
                }
                chain.proceed(requestBuilder.build())
            }
            .apply {
                if (credentials != null) {
                    authenticator(TokenRefreshAuthenticator(safeBaseUrl, credentials))
                }
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(safeBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ReCasaOsApiService::class.java)
    }

    internal fun isAuthPath(path: String): Boolean =
        path.endsWith("/v1/users/login") ||
            path.endsWith("/v1/users/refresh") ||
            path.endsWith("/v1/users/2fa/verify") ||
            path.endsWith("/api/auth/login")
}

/**
 * Em 401, tenta POST /v1/users/refresh com o refresh_token (válido por 7 dias;
 * o access_token dura 3h). Se o refresh também falhar, faz login completo com
 * as credenciais salvas. Persiste os tokens rotacionados via callback.
 */
private class TokenRefreshAuthenticator(
    private val baseUrl: String,
    private val credentials: ServerAuthCredentials
) : Authenticator {

    private val plainClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Synchronized
    override fun authenticate(route: Route?, response: okhttp3.Response): Request? {
        if (ReCasaOsApiFactory.isAuthPath(response.request.url.encodedPath)) return null
        if (responseCount(response) >= 3) return null

        // Outra thread pode já ter renovado o token.
        val current = credentials.bearerToken
        val sent = response.request.header("Authorization")?.removePrefix("Bearer ")
        if (!current.isNullOrBlank() && current != sent) {
            return response.request.newBuilder()
                .header("Authorization", "Bearer $current")
                .build()
        }

        val refreshed = credentials.refreshToken?.takeIf { it.isNotBlank() }?.let { refresh(it) }
            ?: fullLogin()
            ?: return null

        credentials.bearerToken = refreshed.first
        refreshed.second?.let { credentials.refreshToken = it }
        credentials.onTokensUpdated?.let { callback ->
            runBlocking { callback(refreshed.first, credentials.refreshToken) }
        }
        return response.request.newBuilder()
            .header("Authorization", "Bearer ${refreshed.first}")
            .build()
    }

    private fun refresh(refreshToken: String): Pair<String, String?>? =
        postJson("v1/users/refresh", """{"refresh_token":${jsonString(refreshToken)}}""")

    private fun fullLogin(): Pair<String, String?>? {
        if (credentials.username.isBlank() || credentials.password.isEmpty()) return null
        val body = """{"username":${jsonString(credentials.username)},"password":${jsonString(credentials.password)}}"""
        return postJson("v1/users/login", body)
    }

    private fun postJson(path: String, json: String): Pair<String, String?>? {
        val request = Request.Builder()
            .url(baseUrl + path)
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            plainClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val text = resp.body?.string().orEmpty()
                val access = extractJsonString(text, "access_token") ?: return null
                access to extractJsonString(text, "refresh_token")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun responseCount(response: okhttp3.Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private fun jsonString(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun extractJsonString(json: String, key: String): String? =
        Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"([^\"]+)\"")
            .find(json)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
}
