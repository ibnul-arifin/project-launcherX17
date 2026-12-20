package com.senzaproject.xios.core.model

import android.content.ComponentName
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AppCategory(val label: String) {
    SOCIAL("Sosial"),
    ENTERTAINMENT("Hiburan"),
    PRODUCTIVITY("Produktivitas"),
    UTILITIES("Utilitas"),
    GAMES("Permainan"),
    CREATIVITY("Kreativitas"),
    TRAVEL("Perjalanan"),
    SHOPPING("Belanja & Keuangan"),
    INFO("Info & Berita"),
    OTHER("Lainnya")
}

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: AppCategory
) {
    val key: String get() = "$packageName/$activityName"
    val component: ComponentName get() = ComponentName(packageName, activityName)
}

object ItemType {
    const val APP = "APP"
    const val FOLDER = "FOLDER"
    const val WIDGET = "WIDGET"
}

/**
 * Satu baris layout. Indeks unik (page, row, col) mencegah dua ikon bertumpuk.
 * Konvensi halaman:
 *  - 0 .. n            : halaman home
 *  - DOCK_PAGE         : dock
 *  - LIBRARY_PAGE      : aplikasi yang hanya tampil di App Library (dihapus dari Home)
 *  - -1 - folderId     : isi folder (satu "halaman" khusus per folder), sehingga tetap unik
 */
@Entity(
    tableName = "home_item",
    indices = [Index(value = ["page_index", "row_index", "col_index"], unique = true)]
)
data class HomeItem(
    @PrimaryKey val id: Long,
    val type: String,
    @ColumnInfo(name = "page_index") val page: Int,
    @ColumnInfo(name = "row_index") val row: Int,
    @ColumnInfo(name = "col_index") val col: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
    @ColumnInfo(name = "parent_folder_id") val parentFolderId: Long? = null,
    @ColumnInfo(name = "package_name") val packageName: String? = null,
    val activity: String? = null,
    @ColumnInfo(name = "ref_id") val refId: Long? = null
) {
    val appKey: String?
        get() = if (type == ItemType.APP && packageName != null && activity != null) "$packageName/$activity" else null
}

@Entity(tableName = "folder")
data class FolderEntity(@PrimaryKey val id: Long, val title: String)

@Entity(tableName = "widget")
data class WidgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appWidgetId: Int,
    val provider: String
)
