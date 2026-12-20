package com.senzaproject.xios.core.data

import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.FolderEntity
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.ItemType

const val DOCK_PAGE = 1_000_000
const val LIBRARY_PAGE = -2_000_000
const val DOCK_SIZE = 4

/**
 * Sumber kebenaran layout (disimpan di ViewModel). Urutan list = urutan tampil;
 * posisi (page,row,col) baru dihitung saat disimpan ke Room lewat [LayoutOps.toRows].
 */
data class LayoutData(
    val home: List<HomeItem> = emptyList(),
    val dock: List<HomeItem> = emptyList(),
    val libraryOnly: List<HomeItem> = emptyList(),
    val children: Map<Long, List<HomeItem>> = emptyMap(),
    val folders: Map<Long, String> = emptyMap(),
    val nextId: Long = 1L,
    val nextFolderId: Long = 1L
) {
    val isEmpty: Boolean get() = home.isEmpty() && dock.isEmpty() && libraryOnly.isEmpty() && children.isEmpty()
}

/** Operasi layout murni (tanpa Android) agar mudah diuji. */
object LayoutOps {

    fun fromRows(rows: List<HomeItem>, folders: List<FolderEntity>): LayoutData {
        val dock = rows.filter { it.page == DOCK_PAGE }.sortedBy { it.col }
        val lib = rows.filter { it.page == LIBRARY_PAGE }.sortedBy { it.col }
        val children = rows.filter { it.parentFolderId != null }
            .groupBy { it.parentFolderId!! }
            .mapValues { entry -> entry.value.sortedBy { it.col } }
        val home = rows.filter { it.page != DOCK_PAGE && it.page != LIBRARY_PAGE && it.parentFolderId == null }
            .sortedWith(compareBy({ it.page }, { it.row }, { it.col }))
        return LayoutData(
            home = home,
            dock = dock,
            libraryOnly = lib,
            children = children,
            folders = folders.associate { it.id to it.title },
            nextId = (rows.maxOfOrNull { it.id } ?: 0L) + 1L,
            nextFolderId = (folders.maxOfOrNull { it.id } ?: 0L) + 1L
        )
    }

    fun toRows(d: LayoutData, cols: Int, rows: Int): List<HomeItem> {
        val cap = (cols * rows).coerceAtLeast(1)
        val out = ArrayList<HomeItem>()
        d.home.forEachIndexed { i, it ->
            out += it.copy(page = i / cap, row = (i % cap) / cols, col = i % cols, parentFolderId = null)
        }
        d.dock.forEachIndexed { i, it ->
            out += it.copy(page = DOCK_PAGE, row = 0, col = i, parentFolderId = null)
        }
        d.libraryOnly.forEachIndexed { i, it ->
            out += it.copy(page = LIBRARY_PAGE, row = 0, col = i, parentFolderId = null)
        }
        d.children.forEach { (folderId, list) ->
            list.forEachIndexed { i, it ->
                out += it.copy(page = -1 - folderId.toInt(), row = 0, col = i, parentFolderId = folderId)
            }
        }
        return out
    }

    fun toFolderRows(d: LayoutData): List<FolderEntity> =
        d.folders.map { FolderEntity(it.key, it.value) }

    fun find(d: LayoutData, id: Long): HomeItem? =
        d.home.firstOrNull { it.id == id }
            ?: d.dock.firstOrNull { it.id == id }
            ?: d.libraryOnly.firstOrNull { it.id == id }
            ?: d.children.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }

    /** Cabut item dari mana pun ia berada, lalu rapikan folder kosong. */
    fun detach(d: LayoutData, id: Long): LayoutData = prune(
        d.copy(
            home = d.home.filter { it.id != id },
            dock = d.dock.filter { it.id != id },
            libraryOnly = d.libraryOnly.filter { it.id != id },
            children = d.children.mapValues { (_, list) -> list.filter { it.id != id } }
        )
    )

    /** Hapus folder tanpa isi dan isi folder yatim. */
    fun prune(d: LayoutData): LayoutData {
        val home = d.home.filterNot { it.type == ItemType.FOLDER && d.children[it.refId]?.isNotEmpty() != true }
        val live = home.filter { it.type == ItemType.FOLDER }.mapNotNull { it.refId }.toSet()
        val children = d.children.filter { (id, list) -> id in live && list.isNotEmpty() }
        val folders = d.folders.filterKeys { it in children.keys }
        return d.copy(home = home, children = children, folders = folders)
    }

    fun moveToHome(d: LayoutData, id: Long, index: Int): LayoutData {
        val item = find(d, id) ?: return d
        val base = detach(d, id)
        val list = base.home.toMutableList()
        list.add(index.coerceIn(0, list.size), item.copy(parentFolderId = null))
        return base.copy(home = list)
    }

    /** Taruh di dock; bila penuh, item yang terdorong keluar dipindah ke Home di [bumpTo]. */
    fun moveToDock(d: LayoutData, id: Long, index: Int, bumpTo: Int): LayoutData {
        val item = find(d, id) ?: return d
        if (item.type != ItemType.APP) return d
        val base = detach(d, id)
        val dock = base.dock.toMutableList()
        val at = index.coerceIn(0, dock.size)
        dock.add(at, item.copy(parentFolderId = null))
        if (dock.size <= DOCK_SIZE) return base.copy(dock = dock)
        val bumped = dock.last { it.id != id }
        val home = base.home.toMutableList()
        home.add(bumpTo.coerceIn(0, home.size), bumped)
        return base.copy(dock = dock.filter { it.id != bumped.id }, home = home)
    }

    fun createFolder(d: LayoutData, draggedId: Long, targetId: Long, title: String = "Folder"): LayoutData {
        val dragged = find(d, draggedId) ?: return d
        val target = d.home.firstOrNull { it.id == targetId } ?: return d
        if (dragged.type != ItemType.APP || draggedId == targetId) return d
        if (target.type == ItemType.FOLDER) return addToFolder(d, draggedId, targetId)
        val base = detach(d, draggedId)
        val at = base.home.indexOfFirst { it.id == targetId }
        if (at < 0) return d
        val folderId = base.nextFolderId
        val folderItem = HomeItem(
            id = base.nextId, type = ItemType.FOLDER, page = 0, row = 0, col = 0, refId = folderId
        )
        val home = base.home.toMutableList()
        home[at] = folderItem
        return base.copy(
            home = home,
            children = base.children + (folderId to listOf(
                target.copy(parentFolderId = folderId),
                dragged.copy(parentFolderId = folderId)
            )),
            folders = base.folders + (folderId to title),
            nextId = base.nextId + 1,
            nextFolderId = folderId + 1
        )
    }

    fun addToFolder(d: LayoutData, draggedId: Long, folderItemId: Long): LayoutData {
        val dragged = find(d, draggedId) ?: return d
        val folderItem = d.home.firstOrNull { it.id == folderItemId && it.type == ItemType.FOLDER } ?: return d
        val folderId = folderItem.refId ?: return d
        if (dragged.type != ItemType.APP) return d
        val base = detach(d, draggedId)
        val list = (base.children[folderId] ?: emptyList()) + dragged.copy(parentFolderId = folderId)
        return base.copy(children = base.children + (folderId to list))
    }

    /** Keluarkan anak folder ke Home, tepat setelah folder asalnya. */
    fun moveOutOfFolder(d: LayoutData, childId: Long): LayoutData {
        val child = find(d, childId) ?: return d
        val folderId = child.parentFolderId ?: return d
        val folderAt = d.home.indexOfFirst { it.type == ItemType.FOLDER && it.refId == folderId }
        val base = detach(d, childId)
        val after = base.home.indexOfFirst { it.type == ItemType.FOLDER && it.refId == folderId }
        val at = (if (after >= 0) after + 1 else folderAt).coerceIn(0, base.home.size)
        val home = base.home.toMutableList()
        home.add(at, child.copy(parentFolderId = null))
        return base.copy(home = home)
    }

    fun reorderInFolder(d: LayoutData, folderId: Long, childId: Long, toIndex: Int): LayoutData {
        val list = d.children[folderId]?.toMutableList() ?: return d
        val from = list.indexOfFirst { it.id == childId }
        if (from < 0) return d
        val item = list.removeAt(from)
        list.add(toIndex.coerceIn(0, list.size), item)
        return d.copy(children = d.children + (folderId to list))
    }

    fun renameFolder(d: LayoutData, folderId: Long, title: String): LayoutData =
        if (folderId in d.folders) d.copy(folders = d.folders + (folderId to title.ifBlank { "Folder" })) else d

    /** Hapus dari Home: aplikasi tetap ada di App Library. */
    fun removeFromHome(d: LayoutData, id: Long): LayoutData {
        val item = find(d, id) ?: return d
        val moved = if (item.type == ItemType.FOLDER) d.children[item.refId].orEmpty() else listOf(item)
        val base = detach(d, id)
        return base.copy(libraryOnly = base.libraryOnly + moved.map { it.copy(parentFolderId = null) })
    }

    /** Kembalikan aplikasi dari App Library ke Home (ditaruh di akhir). */
    fun addToHome(d: LayoutData, id: Long): LayoutData {
        val item = d.libraryOnly.firstOrNull { it.id == id } ?: return d
        return detach(d, id).let { it.copy(home = it.home + item) }
    }

    /**
     * Selaraskan layout dengan daftar aplikasi terpasang:
     * buang item yatim, tambahkan aplikasi baru ke akhir Home.
     */
    fun sync(d: LayoutData, installed: List<AppInfo>, defaultDock: List<String> = emptyList()): LayoutData {
        val keys = installed.map { it.key }.toSet()
        fun alive(it: HomeItem) = it.type != ItemType.APP || it.appKey in keys
        var r = d.copy(
            home = d.home.filter(::alive),
            dock = d.dock.filter(::alive),
            libraryOnly = d.libraryOnly.filter(::alive),
            children = d.children.mapValues { (_, list) -> list.filter(::alive) }
        )
        r = prune(r)
        val present = (r.home + r.dock + r.libraryOnly + r.children.values.flatten())
            .mapNotNull { it.appKey }.toSet()
        val fresh = installed.filter { it.key !in present }
        if (fresh.isEmpty()) return r

        var nextId = r.nextId
        fun newItem(a: AppInfo) = HomeItem(
            id = nextId++, type = ItemType.APP, page = 0, row = 0, col = 0,
            packageName = a.packageName, activity = a.activity()
        )
        val firstRun = d.isEmpty
        val dock = r.dock.toMutableList()
        val home = r.home.toMutableList()
        if (firstRun) {
            defaultDock.take(DOCK_SIZE).forEach { key ->
                fresh.firstOrNull { it.key == key }?.let { dock += newItem(it) }
            }
        }
        val used = dock.mapNotNull { it.appKey }.toSet()
        fresh.filter { it.key !in used }.forEach { home += newItem(it) }
        return r.copy(home = home, dock = dock, nextId = nextId)
    }

    private fun AppInfo.activity(): String = activityName
}
