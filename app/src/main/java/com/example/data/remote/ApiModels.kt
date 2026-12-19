package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val username: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class ContainerInfo(
    val id: String,
    val name: String,
    val image: String,
    val state: String,
    val status: String
)

@JsonClass(generateAdapter = true)
data class SystemMetrics(
    val cpuUsage: Double,
    val memoryTotal: Long,
    val memoryUsed: Long,
    val memoryUsage: Double,
    val diskTotal: Long,
    val diskUsed: Long,
    val diskUsage: Double
)

@JsonClass(generateAdapter = true)
data class ApiMessage(
    val message: String
)

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : ApiResult<T>
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isUnsupportedEndpoint: Boolean = false
    ) : ApiResult<Nothing>
}
