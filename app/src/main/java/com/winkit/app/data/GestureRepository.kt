package com.winkit.app.data

import com.winkit.app.model.ActionType
import com.winkit.app.model.GestureProfileData
import com.winkit.app.model.GestureType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class GestureRepository(private val db: WinkItDatabase) {
    private val gestureDao = db.gestureDao()
    private val actionDao = db.actionMappingDao()
    private val settingsDao = db.appSettingsDao()

    fun observeGestures(): Flow<List<GestureEntity>> = gestureDao.observeAll()

    fun observeSettings(): Flow<AppSettingsEntity?> = settingsDao.observe()

    fun observeGesturesWithActions(): Flow<List<GestureWithActions>> = flow {
        gestureDao.observeAll().collect { gestures ->
            emit(
                gestures.map { g ->
                    GestureWithActions(g, actionDao.getForGesture(g.id))
                }
            )
        }
    }

    suspend fun getAllGestures(): List<GestureEntity> = gestureDao.getAll()

    suspend fun getGesture(id: Long): GestureEntity? = gestureDao.getById(id)

    suspend fun getActionsForGesture(gestureId: Long): List<ActionMappingEntity> =
        actionDao.getForGesture(gestureId)

    suspend fun saveGesture(
        name: String,
        type: GestureType,
        profileData: GestureProfileData,
        threshold: Float = profileData.threshold
    ): Long {
        return gestureDao.insert(
            GestureEntity(
                name = name,
                type = type,
                profileData = profileData,
                threshold = threshold
            )
        )
    }

    suspend fun deleteGesture(id: Long) {
        actionDao.deleteForGesture(id)
        gestureDao.deleteById(id)
    }

    suspend fun updateGestureThreshold(id: Long, threshold: Float) {
        gestureDao.updateThreshold(id, threshold)
    }

    suspend fun saveActionMapping(
        gestureId: Long,
        actionType: ActionType,
        packageName: String? = null
    ): Long {
        return actionDao.insert(
            ActionMappingEntity(
                gestureId = gestureId,
                actionType = actionType,
                packageName = packageName
            )
        )
    }

    suspend fun deleteActionMapping(id: Long) = actionDao.deleteById(id)

    suspend fun getSettings(): AppSettingsEntity {
        return settingsDao.get() ?: AppSettingsEntity().also { settingsDao.upsert(it) }
    }

    suspend fun updateSettings(settings: AppSettingsEntity) {
        settingsDao.upsert(settings)
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        val current = getSettings()
        settingsDao.upsert(current.copy(monitoringEnabled = enabled))
    }
}
