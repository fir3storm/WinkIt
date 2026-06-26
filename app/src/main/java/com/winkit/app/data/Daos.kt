package com.winkit.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class GestureWithActions(
    val gesture: GestureEntity,
    val actions: List<ActionMappingEntity>
)

@Dao
interface GestureDao {
    @Query("SELECT * FROM gestures ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GestureEntity>>

    @Query("SELECT * FROM gestures ORDER BY createdAt DESC")
    suspend fun getAll(): List<GestureEntity>

    @Query("SELECT * FROM gestures WHERE id = :id")
    suspend fun getById(id: Long): GestureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(gesture: GestureEntity): Long

    @Query("DELETE FROM gestures WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE gestures SET threshold = :threshold WHERE id = :id")
    suspend fun updateThreshold(id: Long, threshold: Float)
}

@Dao
interface ActionMappingDao {
    @Query("SELECT * FROM action_mappings WHERE gestureId = :gestureId")
    fun observeForGesture(gestureId: Long): Flow<List<ActionMappingEntity>>

    @Query("SELECT * FROM action_mappings WHERE gestureId = :gestureId")
    suspend fun getForGesture(gestureId: Long): List<ActionMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mapping: ActionMappingEntity): Long

    @Query("DELETE FROM action_mappings WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM action_mappings WHERE gestureId = :gestureId")
    suspend fun deleteForGesture(gestureId: Long)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
