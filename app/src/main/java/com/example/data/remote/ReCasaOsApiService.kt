package com.example.data.remote

import com.example.data.repository.ServerAuthCredentials
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Credentials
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

    // Métricas
    @GET("v1/sys/utilization")
    suspend fun casaOsUtilization(): Response<ResponseBody>

    @GET("api/metrics")
    suspend fun metrics(): Response<ResponseBody>

    // Armazenamento e arquitetura de discos (CasaOS LocalStorage)
    @GET("v1/disks")
    suspend fun casaOsDisks(): Response<ResponseBody>

    @GET("v1/storage")
    suspend fun casaOsStorage(): Response<ResponseBody>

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
        @Query("tail") tail: Int = 150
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
                if (credentials != null) {
                    val token = credentials.bearerToken
                    if (!token.isNullOrBlank()) {
                        requestBuilder.header("Authorization", "Bearer $token")
                    } else if (credentials.username.isNotBlank()) {
                        val basic = Credentials.basic(credentials.username, credentials.password)
                        requestBuilder.header("Authorization", basic)
                    }
                }
                chain.proceed(requestBuilder.build())
            }
            .build()

        return Retrofit.Builder()
            .baseUrl(safeBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ReCasaOsApiService::class.java)
    }
}
