package com.senzaproject.xios

import com.senzaproject.xios.core.data.DOCK_PAGE
import com.senzaproject.xios.core.data.DOCK_SIZE
import com.senzaproject.xios.core.data.LayoutData
import com.senzaproject.xios.core.data.LayoutOps
import com.senzaproject.xios.core.model.AppCategory
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.ItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutOpsTest {
    private fun apps(n: Int) = (1..n).map { AppInfo("pkg$it", "pkg$it.Main", "App $it", AppCategory.OTHER) }

    @Test
    fun syncAddsInstalledAppsAndFillsDock() {
        val list = apps(10)
        val d = LayoutOps.sync(LayoutData(), list, listOf(list[0].key, list[1].key))
        assertEquals(2, d.dock.size)
        assertEquals(8, d.home.size)
    }

    @Test
    fun syncRemovesUninstalledApps() {
        val list = apps(5)
        val d = LayoutOps.sync(LayoutData(), list)
        val after = LayoutOps.sync(d, list.drop(2))
        assertEquals(3, after.home.size)
    }

    @Test
    fun rowsHaveUniquePositions() {
        val list = apps(30)
        var d = LayoutOps.sync(LayoutData(), list, list.take(4).map { it.key })
        d = LayoutOps.createFolder(d, d.home[0].id, d.home[1].id)
        val rows = LayoutOps.toRows(d, 4, 6)
        val positions = rows.map { Triple(it.page, it.row, it.col) }
        assertEquals(positions.size, positions.toSet().size)
        assertTrue(rows.any { it.page == DOCK_PAGE })
    }

    @Test
    fun folderLifecycle() {
        val list = apps(6)
        var d = LayoutOps.sync(LayoutData(), list)
        val a = d.home[0].id
        val b = d.home[1].id
        d = LayoutOps.createFolder(d, a, b)
        val folder = d.home.first { it.type == ItemType.FOLDER }
        assertEquals(2, d.children[folder.refId]!!.size)
        val child = d.children[folder.refId]!![0].id
        d = LayoutOps.moveOutOfFolder(d, child)
        d = LayoutOps.moveOutOfFolder(d, d.children[folder.refId]!![0].id)
        assertFalse(d.home.any { it.type == ItemType.FOLDER })
        assertEquals(6, d.home.size)
    }

    @Test
    fun dockOverflowBumpsToHome() {
        val list = apps(8)
        var d = LayoutOps.sync(LayoutData(), list, list.take(DOCK_SIZE).map { it.key })
        val extra = d.home[0].id
        d = LayoutOps.moveToDock(d, extra, 0, 0)
        assertEquals(DOCK_SIZE, d.dock.size)
        assertEquals(4, d.home.size)
    }

    @Test
    fun removeFromHomeKeepsAppInLibrary() {
        val list = apps(4)
        var d = LayoutOps.sync(LayoutData(), list)
        val id = d.home[0].id
        d = LayoutOps.removeFromHome(d, id)
        assertEquals(3, d.home.size)
        assertEquals(1, d.libraryOnly.size)
        // sinkronisasi ulang tidak boleh memunculkannya lagi di Home
        d = LayoutOps.sync(d, list)
        assertEquals(3, d.home.size)
    }
}
