package com.uhlalari.rabisco

import android.app.Application

class RabiscoApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
