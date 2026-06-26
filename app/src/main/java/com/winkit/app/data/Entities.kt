package com.winkit.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.winkit.app.model.ActionType
import com.winkit.app.model.GestureProfileData
import com.winkit.app.model.GestureType

@Entity(tableName = "gestures")
data class GestureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: GestureType,
    val profileData: GestureProfileData,
    val threshold: Float = 0.15f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "action_mappings",
    foreignKeys = [
        ForeignKey(
            entity = GestureEntity::class,
            parentColumns = ["id"],
            childColumns = ["gestureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("gestureId")]
)
data class ActionMappingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gestureId: Long,
    val actionType: ActionType,
    val packageName: String? = null,
    val extraJson: String? = null
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val cooldownMs: Long = 2000L,
    val globalSensitivity: Float = 0.15f,
    val monitoringEnabled: Boolean = false
)
