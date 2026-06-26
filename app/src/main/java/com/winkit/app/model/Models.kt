package com.winkit.app.model

import org.json.JSONArray
import org.json.JSONObject

enum class GestureType {
    FACE,
    HAND
}

enum class ActionType {
    LOCK_SCREEN,
    GO_HOME,
    OPEN_APP,
    FORCE_STOP_APP,
    TOGGLE_FLASHLIGHT
}

data class GestureProfileData(
    val type: GestureType,
    val prototypes: List<FloatArray> = emptyList(),
    val baseline: FloatArray? = null,
    val winkSamples: List<WinkSample> = emptyList(),
    val threshold: Float = 0.15f
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("type", type.name)
        obj.put("threshold", threshold.toDouble())
        if (prototypes.isNotEmpty()) {
            obj.put("prototypes", JSONArray().apply {
                prototypes.forEach { proto ->
                    put(JSONArray().apply { proto.forEach { put(it.toDouble()) } })
                }
            })
        }
        baseline?.let { base ->
            obj.put("baseline", JSONArray().apply { base.forEach { put(it.toDouble()) } })
        }
        if (winkSamples.isNotEmpty()) {
            obj.put("winkSamples", JSONArray().apply {
                winkSamples.forEach { sample ->
                    put(JSONObject().apply {
                        put("asymmetry", sample.asymmetry.toDouble())
                        put("durationMs", sample.durationMs)
                        put("dominantEye", sample.dominantEye)
                    })
                }
            })
        }
        return obj.toString()
    }

    companion object {
        fun fromJson(json: String): GestureProfileData {
            val obj = JSONObject(json)
            val type = GestureType.valueOf(obj.getString("type"))
            val threshold = obj.optDouble("threshold", 0.15).toFloat()

            val prototypes = mutableListOf<FloatArray>()
            if (obj.has("prototypes")) {
                val arr = obj.getJSONArray("prototypes")
                for (i in 0 until arr.length()) {
                    val inner = arr.getJSONArray(i)
                    prototypes.add(FloatArray(inner.length()) { j -> inner.getDouble(j).toFloat() })
                }
            }

            val baseline = if (obj.has("baseline")) {
                val arr = obj.getJSONArray("baseline")
                FloatArray(arr.length()) { i -> arr.getDouble(i).toFloat() }
            } else null

            val winkSamples = mutableListOf<WinkSample>()
            if (obj.has("winkSamples")) {
                val arr = obj.getJSONArray("winkSamples")
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    winkSamples.add(
                        WinkSample(
                            asymmetry = s.getDouble("asymmetry").toFloat(),
                            durationMs = s.getLong("durationMs"),
                            dominantEye = s.getString("dominantEye")
                        )
                    )
                }
            }

            return GestureProfileData(type, prototypes, baseline, winkSamples, threshold)
        }
    }
}

data class WinkSample(
    val asymmetry: Float,
    val durationMs: Long,
    val dominantEye: String
)

data class ActionConfig(
    val type: ActionType,
    val packageName: String? = null,
    val flashlightOn: Boolean = false
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("type", type.name)
        packageName?.let { obj.put("packageName", it) }
        obj.put("flashlightOn", flashlightOn)
        return obj.toString()
    }

    companion object {
        fun fromJson(json: String): ActionConfig {
            val obj = JSONObject(json)
            return ActionConfig(
                type = ActionType.valueOf(obj.getString("type")),
                packageName = obj.optString("packageName").takeIf { it.isNotEmpty() },
                flashlightOn = obj.optBoolean("flashlightOn", false)
            )
        }
    }
}
