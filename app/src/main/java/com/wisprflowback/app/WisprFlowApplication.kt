package com.wisprflowback.app

import android.app.Application
import com.wisprflowback.app.di.AppContainer
import com.wisprflowback.app.di.DefaultAppContainer

class WisprFlowApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(applicationContext)
    }
}
