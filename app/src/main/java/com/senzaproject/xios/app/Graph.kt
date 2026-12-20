package com.senzaproject.xios.app

import android.app.Application
import android.appwidget.AppWidgetHost
import android.content.Context
import com.senzaproject.xios.core.apps.AppRepository
import com.senzaproject.xios.core.apps.IconLoader
import com.senzaproject.xios.core.common.Haptics
import com.senzaproject.xios.core.data.LayoutRepository
import com.senzaproject.xios.core.data.SettingsStore
import com.senzaproject.xios.core.data.WallpaperRepository
import com.senzaproject.xios.core.data.XiosDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** DI sederhana. Hanya memegang applicationContext (bukan Activity) agar tidak bocor memori. */
object Graph {
    lateinit var appContext: Context
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var icons: IconLoader
        private set
    lateinit var layout: LayoutRepository
        private set
    lateinit var wallpaper: WallpaperRepository
        private set
    lateinit var widgetHost: AppWidgetHost
        private set
    val haptics = Haptics()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun init(app: Application) {
        appContext = app.applicationContext
        settings = SettingsStore(appContext)
        apps = AppRepository(appContext)
        icons = IconLoader(apps)
        layout = LayoutRepository(appContext, XiosDatabase.create(appContext))
        wallpaper = WallpaperRepository(appContext)
        widgetHost = AppWidgetHost(appContext, 1024)
        scope.launch { wallpaper.reload() }
        scope.launch {
            apps.changedPackages.filter { it.isNotEmpty() }.collect { pkgs -> pkgs.forEach { icons.invalidate(it) } }
        }
    }
}
