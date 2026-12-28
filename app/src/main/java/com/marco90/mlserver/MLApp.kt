package com.marco90.mlserver

import android.app.Application
import com.marco90.mlserver.foto.data.AppLog
import com.marco90.mlserver.foto.data.AppSettings
import com.marco90.mlserver.foto.data.Volumes
import com.marco90.mlserver.foto.net.Net

/** Preparazione comune: vale anche quando parte solo un servizio (es. all'accensione). */
class MLApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.init(this, AppSettings.get(this).verboseLog)
        Volumes.init(this)
        Net.init(this)
    }
}
