package com.example.data.remote

import com.example.data.repository.ServerAuthCredentials
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ReCasaOsApiService {

    @GET("/")
    suspend fun pingRoot(): Response<ResponseBody>

    @GET("api/health")
    suspend fun health(): Response<ResponseBody>

    @POST("api/auth/login")
    suspend fun loginApi(@Body body: LoginRequest): Response<ResponseBody>

    @POST("v1/users/login")
    suspend fun loginCasaOs(@Body body: LoginRequest): Response<ResponseBody>

    @GET("api/metrics")
    suspend fun metrics(): Response<ResponseBody>

    @GET("v1/sys/utilization")
    suspend fun casaOsUtilization(): Response<ResponseBody>

    @GET("api/containers")
    suspend fun containers(): Response<ResponseBody>

    @GET("v1/containers")
    suspend fun casaOsContainers(): Response<ResponseBody>

    @POST("api/containers/{id}/{action}")
    suspend fun containerAction(
        @Path("id") id: String,
        @Path("action") action: String
    ): Response<ResponseBody>

    @POST("v1/containers/{id}/{action}")
    suspend fun casaOsContainerAction(
        @Path("id") id: String,
        @Path("action") action: String
    ): Response<ResponseBody>

    @GET("api/containers/{id}/logs")
    suspend fun containerLogs(
        @Path("id") id: String,
        @Query("tail") tail: Int = 150
    ): Response<ResponseBody>

    @GET("v1/containers/{id}/logs")
    suspend fun casaOsContainerLogs(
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
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val requestBuilder = chain.request().newBuilder()
                    .header("Accept", "*/*")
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
