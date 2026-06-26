package com.winkit.app.ui

object Routes {
    const val HOME = "home"
    const val PERMISSIONS = "permissions"
    const val RECORD = "record"
    const val MAPPING = "mapping/{gestureId}"
    const val SETTINGS = "settings"

    fun mapping(gestureId: Long) = "mapping/$gestureId"
}
