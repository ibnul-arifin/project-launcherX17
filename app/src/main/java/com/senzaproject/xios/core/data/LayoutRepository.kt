package com.senzaproject.xios.core.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.room.withTransaction
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.WidgetEntity
import kotlinx.coroutines.flow.Flow

class LayoutRepository(context: Context, private val db: XiosDatabase) {
    private val appContext = context.applicationContext
    private val dao = db.dao()

    val widgets: Flow<List<WidgetEntity>> = dao.observeWidgets()

    suspend fun load(): LayoutData = LayoutOps.fromRows(dao.items(), dao.folders())

    /** Satu transaksi: hapus lalu tulis ulang, sehingga indeks unik (page,row,col) tidak pernah bentrok. */
    suspend fun save(data: LayoutData, cols: Int, rows: Int) {
        val items = LayoutOps.toRows(data, cols, rows)
        val folders = LayoutOps.toFolderRows(data)
        db.withTransaction {
            dao.clearItems()
            dao.clearFolders()
            dao.insertFolders(folders)
            dao.insertItems(items)
        }
    }

    suspend fun addWidget(appWidgetId: Int, provider: String) {
        dao.insertWidget(WidgetEntity(appWidgetId = appWidgetId, provider = provider))
    }

    suspend fun removeWidget(id: Long) = dao.deleteWidget(id)

    /** Dock awal: Telepon, Pesan, Browser, Kamera (yang tersedia di perangkat). */
    fun defaultDock(installed: List<AppInfo>): List<String> {
        val pm = appContext.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        )
        return intents.mapNotNull { intent ->
            val pkg = try {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            } catch (_: Exception) {
                null
            }
            if (pkg == null || pkg == "android") null else installed.firstOrNull { it.packageName == pkg }?.key
        }.distinct()
    }
}
