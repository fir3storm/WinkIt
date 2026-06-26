package com.winkit.app.data

import androidx.room.TypeConverter
import com.winkit.app.model.ActionType
import com.winkit.app.model.GestureProfileData
import com.winkit.app.model.GestureType
import org.json.JSONArray
import org.json.JSONObject

class Converters {
    @TypeConverter
    fun fromGestureType(value: GestureType): String = value.name

    @TypeConverter
    fun toGestureType(value: String): GestureType = GestureType.valueOf(value)

    @TypeConverter
    fun fromActionType(value: ActionType): String = value.name

    @TypeConverter
    fun toActionType(value: String): ActionType = ActionType.valueOf(value)

    @TypeConverter
    fun fromProfileData(data: GestureProfileData): String = data.toJson()

    @TypeConverter
    fun toProfileData(json: String): GestureProfileData = GestureProfileData.fromJson(json)

    @TypeConverter
    fun fromFloatList(list: List<Float>): String = JSONArray(list).toString()

    @TypeConverter
    fun toFloatList(json: String): List<Float> {
        val array = JSONArray(json)
        return List(array.length()) { i -> array.getDouble(i).toFloat() }
    }
}
