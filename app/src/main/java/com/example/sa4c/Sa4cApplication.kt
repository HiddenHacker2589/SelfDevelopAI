package com.example.sa4c

import android.app.Application
import com.example.sa4c.core.CoreEngineManager

class Sa4cApplication : Application() {
    val coreEngine: CoreEngineManager by lazy {
        CoreEngineManager(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        coreEngine.bootIfNeeded()
    }
}
