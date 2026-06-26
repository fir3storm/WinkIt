package com.winkit.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [GestureEntity::class, ActionMappingEntity::class, AppSettingsEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class WinkItDatabase : RoomDatabase() {
    abstract fun gestureDao(): GestureDao
    abstract fun actionMappingDao(): ActionMappingDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var instance: WinkItDatabase? = null

        fun get(context: Context): WinkItDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WinkItDatabase::class.java,
                    "winkit.db"
                ).build().also { instance = it }
            }
        }
    }
}
