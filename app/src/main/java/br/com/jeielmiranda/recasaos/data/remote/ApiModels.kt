package br.com.jeielmiranda.recasaos.data.remote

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
    val diskUsage: Double,
    val cpuModel: String? = null,
    val cpuCores: Int? = null,
    val cpuTempCelsius: Double? = null,
    val memoryFree: Long = 0L,
    val diskFree: Long = 0L,
    val netRxBytes: Long? = null,
    val netTxBytes: Long? = null
)

data class DiskPartition(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val fsType: String,
    val mountPoint: String,
    val uuid: String? = null,
    val usedBytes: Long? = null,
    val availBytes: Long? = null
)

data class DiskDevice(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val model: String,
    val vendor: String,
    val serial: String?,
    val removable: Boolean,
    val isUsb: Boolean,
    val readOnly: Boolean,
    val type: String,
    val health: String? = null,
    val smartHealthy: Boolean? = null,
    val smartStatus: String? = null,
    val smartSupported: Boolean? = null,
    val temperatureCelsius: Int? = null,
    val transport: String? = null,
    val isRotational: Boolean? = null,
    val powerOnHours: Long? = null,
    val partitions: List<DiskPartition> = emptyList()
)

data class StorageVolume(
    val name: String,
    val path: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val usagePercent: Double,
    val fsType: String,
    val diskList: List<String> = emptyList()
)

data class StorageArchitecture(
    val disks: List<DiskDevice> = emptyList(),
    val volumes: List<StorageVolume> = emptyList()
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
