package com.senzaproject.xios.core.apps

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import com.senzaproject.xios.core.model.AppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/** Sumber daftar aplikasi. Mendengarkan LauncherApps.Callback dan mengabarkan perubahan paket. */
class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _apps = MutableStateFlow<List<AppInfo>?>(null)
    /** null = belum selesai dimuat. Penting agar layout tidak dibersihkan sebelum daftar siap. */
    val apps: StateFlow<List<AppInfo>?> = _apps

    private val _changedPackages = MutableStateFlow<Set<String>>(emptySet())
    val changedPackages: StateFlow<Set<String>> = _changedPackages

    @Volatile private var activityInfos: Map<String, LauncherActivityInfo> = emptyMap()
    private var refreshJob: Job? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            changed(*packageNames)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
            changed(*packageNames)
    }

    init {
        launcherApps.registerCallback(callback)
        scheduleRefresh(0)
    }

    private fun changed(vararg packages: String) {
        _changedPackages.value = packages.toSet()
        scheduleRefresh()
    }

    fun scheduleRefresh(delayMs: Long = 300L) {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            delay(delayMs)
            _apps.value = query()
        }
    }

    private fun query(): List<AppInfo> {
        val list = launcherApps.getActivityList(null, Process.myUserHandle())
        val map = LinkedHashMap<String, LauncherActivityInfo>()
        val infos = ArrayList<AppInfo>(list.size)
        for (item in list) {
            val pkg = item.componentName.packageName
            val info = AppInfo(
                packageName = pkg,
                activityName = item.componentName.className,
                label = item.label?.toString().orEmpty().ifBlank { pkg },
                category = Categorizer.categorize(pkg, item.applicationInfo.category)
            )
            if (map.putIfAbsent(info.key, item) == null) infos += info
        }
        activityInfos = map
        return infos.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    fun iconDrawable(key: String): Drawable? = try {
        activityInfos[key]?.getIcon(0)
    } catch (_: Exception) {
        null
    }

    fun launch(app: AppInfo, bounds: Rect?, options: Bundle?): Boolean = try {
        launcherApps.startMainActivity(app.component, Process.myUserHandle(), bounds, options)
        true
    } catch (_: Exception) {
        false
    }

    /** Pintasan aplikasi untuk menu konteks. Hanya tersedia jika launcher ini adalah Home default. */
    fun shortcuts(packageName: String): List<ShortcutInfo> = try {
        val query = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
        launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty().take(4)
    } catch (_: Exception) {
        emptyList()
    }

    fun startShortcut(shortcut: ShortcutInfo, bounds: Rect?, options: Bundle?) {
        try {
            launcherApps.startShortcut(shortcut, bounds, options)
        } catch (_: Exception) {
        }
    }
}
