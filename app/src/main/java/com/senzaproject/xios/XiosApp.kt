package com.senzaproject.xios

import android.app.Application
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.common.CrashLogger

class XiosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        Graph.init(this)
    }
}
