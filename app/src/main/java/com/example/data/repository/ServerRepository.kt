package com.example.data.repository

import com.example.data.local.ServerDao
import com.example.data.local.ServerEntity
import com.example.security.KeystoreCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ServerProfile(
    val id: Long,
    val name: String,
    val baseUrl: String,
    val username: String,
    val isHttps: Boolean,
    val lastLatencyMs: Long?,
    val lastConnectedAt: Long?,
    val isActive: Boolean
)

data class ServerAuthCredentials(
    val username: String,
    val password: String,
    val bearerToken: String?
)

class ServerRepository(
    private val serverDao: ServerDao
) {
    val servers: Flow<List<ServerProfile>> = serverDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun saveNewServer(
        name: String,
        normalizedUrl: String,
        isHttps: Boolean,
        username: String,
        password: String,
        bearerToken: String?,
        activateImmediately: Boolean,
        initialLatencyMs: Long? = null
    ): Long {
        val encPass = KeystoreCrypto.encrypt(password)
        val encToken = bearerToken?.takeIf { it.isNotBlank() }?.let { KeystoreCrypto.encrypt(it) }
        val now = System.currentTimeMillis()
        val id = serverDao.insert(
            ServerEntity(
                name = name.trim(),
                baseUrl = normalizedUrl,
                username = username.trim(),
                encryptedPassword = encPass.ciphertextBase64,
                passwordIv = encPass.ivBase64,
                encryptedToken = encToken?.ciphertextBase64,
                tokenIv = encToken?.ivBase64,
                isHttps = isHttps,
                lastLatencyMs = initialLatencyMs,
                lastConnectedAt = if (initialLatencyMs != null) now else null,
                isActive = false,
                createdAt = now
            )
        )
        if (activateImmediately) {
            serverDao.setActiveServer(id)
        }
        return id
    }

    suspend fun updateServer(
        id: Long,
        name: String,
        normalizedUrl: String,
        isHttps: Boolean,
        username: String,
        newPassword: String?,
        newBearerToken: String? = null
    ) {
        val existing = serverDao.getById(id) ?: return
        val encPass = if (!newPassword.isNullOrEmpty()) {
            KeystoreCrypto.encrypt(newPassword)
        } else {
            null
        }
        val encToken = if (!newBearerToken.isNullOrBlank()) {
            KeystoreCrypto.encrypt(newBearerToken)
        } else {
            null
        }
        serverDao.update(
            existing.copy(
                name = name.trim(),
                baseUrl = normalizedUrl,
                isHttps = isHttps,
                username = username.trim(),
                encryptedPassword = encPass?.ciphertextBase64 ?: existing.encryptedPassword,
                passwordIv = encPass?.ivBase64 ?: existing.passwordIv,
                encryptedToken = encToken?.ciphertextBase64 ?: existing.encryptedToken,
                tokenIv = encToken?.ivBase64 ?: existing.tokenIv
            )
        )
    }

    suspend fun saveSessionToken(id: Long, token: String) {
        val existing = serverDao.getById(id) ?: return
        val encToken = KeystoreCrypto.encrypt(token)
        serverDao.update(
            existing.copy(
                encryptedToken = encToken.ciphertextBase64,
                tokenIv = encToken.ivBase64
            )
        )
    }

    suspend fun setActiveServer(id: Long) {
        serverDao.setActiveServer(id)
    }

    suspend fun updateHealth(id: Long, latencyMs: Long) {
        serverDao.updateHealth(id, latencyMs, System.currentTimeMillis())
    }

    suspend fun deleteServer(id: Long) {
        serverDao.deleteById(id)
    }

    suspend fun getCredentials(id: Long): ServerAuthCredentials? {
        val entity = serverDao.getById(id) ?: return null
        val password = KeystoreCrypto.decrypt(entity.encryptedPassword, entity.passwordIv) ?: return null
        val token = if (entity.encryptedToken != null && entity.tokenIv != null) {
            KeystoreCrypto.decrypt(entity.encryptedToken, entity.tokenIv)
        } else {
            null
        }
        return ServerAuthCredentials(
            username = entity.username,
            password = password,
            bearerToken = token
        )
    }

    private fun ServerEntity.toDomain() = ServerProfile(
        id = id,
        name = name,
        baseUrl = baseUrl,
        username = username,
        isHttps = isHttps,
        lastLatencyMs = lastLatencyMs,
        lastConnectedAt = lastConnectedAt,
        isActive = isActive
    )
}
