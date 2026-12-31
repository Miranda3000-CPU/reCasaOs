package br.com.jeielmiranda.recasaos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM servers ORDER BY isActive DESC, createdAt ASC")
    fun observeAll(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM servers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ServerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ServerEntity): Long

    @Update
    suspend fun update(entity: ServerEntity)

    @Query("DELETE FROM servers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE servers SET isActive = 0")
    suspend fun clearAllActive()

    @Query("UPDATE servers SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    @Transaction
    suspend fun setActiveServer(id: Long) {
        clearAllActive()
        markActive(id)
    }

    @Query("UPDATE servers SET lastLatencyMs = :latencyMs, lastConnectedAt = :connectedAt WHERE id = :id")
    suspend fun updateHealth(id: Long, latencyMs: Long, connectedAt: Long)
}
