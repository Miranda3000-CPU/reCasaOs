package br.com.jeielmiranda.recasaos.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "servers")
data class ServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val baseUrl: String,
    val username: String,
    val encryptedPassword: String,
    val passwordIv: String,
    val encryptedToken: String? = null,
    val tokenIv: String? = null,
    val encryptedRefreshToken: String? = null,
    val refreshTokenIv: String? = null,
    val isHttps: Boolean,
    val lastLatencyMs: Long? = null,
    val lastConnectedAt: Long? = null,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
