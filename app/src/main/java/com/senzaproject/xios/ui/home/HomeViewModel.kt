package com.senzaproject.xios.ui.home

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.data.LayoutData
import com.senzaproject.xios.core.data.LayoutOps
import com.senzaproject.xios.core.data.XiosSettings
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.WidgetEntity
import com.senzaproject.xios.feature.backup.LayoutBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MenuState(val item: HomeItem, val anchor: Rect, val inDock: Boolean)

data class PendingWidget(val appWidgetId: Int, val provider: ComponentName, val configure: ComponentName?)

/** Memegang satu-satunya sumber kebenaran layout; UI hanya menampilkan dan mengirim intent. */
class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val layoutRepo = Graph.layout

    val settings: StateFlow<XiosSettings> =
        Graph.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, XiosSettings())
    val apps: StateFlow<List<AppInfo>?> = Graph.apps.apps
    val appMap: StateFlow<Map<String, AppInfo>> =
        apps.map { list -> list.orEmpty().associateBy { it.key } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val widgets: StateFlow<List<WidgetEntity>> =
        layoutRepo.widgets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var layout by mutableStateOf(LayoutData())
        private set
    var loaded by mutableStateOf(false)
        private set

    var editMode by mutableStateOf(false)
    var openFolderId by mutableStateOf<Long?>(null)
    var showSettings by mutableStateOf(false)
    var spotlightOpen by mutableStateOf(false)
    var menu by mutableStateOf<MenuState?>(null)
    var pendingDelete by mutableStateOf<HomeItem?>(null)
    var launching by mutableStateOf(false)
    var pendingWidget by mutableStateOf<PendingWidget?>(null)

    val homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            layout = layoutRepo.load()
            apps.filterNotNull().collect { list ->
                val dock = if (layout.isEmpty) layoutRepo.defaultDock(list) else emptyList()
                mutate { LayoutOps.sync(it, list, dock) }
                loaded = true
            }
        }
        viewModelScope.launch {
            settings.map { it.gridCols to it.gridRows }.distinctUntilChanged().drop(1).collect { persist() }
        }
    }

    fun mutate(change: (LayoutData) -> LayoutData) {
        val next = change(layout)
        if (next != layout) {
            layout = next
            persist()
        }
    }

    private fun persist() {
        val data = layout
        val s = settings.value
        saveJob?.cancel()
        saveJob = viewModelScope.launch(Dispatchers.IO) { layoutRepo.save(data, s.gridCols, s.gridRows) }
    }

    fun <T> setSetting(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { Graph.settings.set(key, value) }
    }

    /** Tombol Home ditekan: tutup semua lapisan dan kembali ke halaman utama. */
    fun goHome() {
        menu = null
        pendingDelete = null
        showSettings = false
        spotlightOpen = false
        openFolderId = null
        editMode = false
        homeEvents.tryEmit(Unit)
    }

    fun renameFolder(folderId: Long, title: String) = mutate { LayoutOps.renameFolder(it, folderId, title) }
    fun removeFromHome(id: Long) = mutate { LayoutOps.removeFromHome(it, id) }
    fun addToHome(id: Long) = mutate { LayoutOps.addToHome(it, id) }
    fun moveOutOfFolder(childId: Long) = mutate { LayoutOps.moveOutOfFolder(it, childId) }
    fun reorderInFolder(folderId: Long, childId: Long, index: Int) =
        mutate { LayoutOps.reorderInFolder(it, folderId, childId, index) }

    fun addWidget(appWidgetId: Int, provider: String) {
        viewModelScope.launch { layoutRepo.addWidget(appWidgetId, provider) }
    }

    fun removeWidget(widget: WidgetEntity) {
        viewModelScope.launch {
            try {
                Graph.widgetHost.deleteAppWidgetId(widget.appWidgetId)
            } catch (_: Exception) {
            }
            layoutRepo.removeWidget(widget.id)
        }
    }

    fun exportJson(): String = LayoutBackup.toJson(layout, settings.value.gridCols, settings.value.gridRows)

    fun importJson(text: String): Boolean {
        val data = LayoutBackup.fromJson(text) ?: return false
        layout = data
        persist()
        apps.value?.let { list -> mutate { LayoutOps.sync(it, list) } }
        return true
    }

    fun resetLayout() {
        layout = LayoutData()
        persist()
        apps.value?.let { list -> mutate { LayoutOps.sync(it, list, layoutRepo.defaultDock(list)) } }
    }

    fun setWallpaper(uri: Uri) {
        viewModelScope.launch { Graph.wallpaper.setCustom(uri) }
    }

    fun resetWallpaper() {
        viewModelScope.launch { Graph.wallpaper.clearCustom() }
    }
}
