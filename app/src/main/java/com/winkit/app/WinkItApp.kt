package com.winkit.app

import android.app.Application
import com.winkit.app.data.GestureRepository
import com.winkit.app.data.WinkItDatabase

class WinkItApp : Application() {
    lateinit var repository: GestureRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = GestureRepository(WinkItDatabase.get(this))
    }
}
