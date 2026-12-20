package com.senzaproject.xios.feature.backup

import com.senzaproject.xios.core.data.LayoutData
import com.senzaproject.xios.core.model.HomeItem
import org.json.JSONArray
import org.json.JSONObject

/** Export/import layout sebagai JSON (lewat Storage Access Framework, tanpa izin penyimpanan). */
object LayoutBackup {

    fun toJson(d: LayoutData, cols: Int, rows: Int): String {
        fun item(it: HomeItem) = JSONObject().apply {
            put("id", it.id)
            put("type", it.type)
            put("package", it.packageName ?: JSONObject.NULL)
            put("activity", it.activity ?: JSONObject.NULL)
            put("ref", it.refId ?: JSONObject.NULL)
        }
        fun arr(list: List<HomeItem>) = JSONArray().apply { list.forEach { put(item(it)) } }
        return JSONObject().apply {
            put("format", "xios-layout")
            put("version", 1)
            put("cols", cols)
            put("rows", rows)
            put("nextId", d.nextId)
            put("nextFolderId", d.nextFolderId)
            put("home", arr(d.home))
            put("dock", arr(d.dock))
            put("library", arr(d.libraryOnly))
            put("children", JSONObject().apply { d.children.forEach { (k, v) -> put(k.toString(), arr(v)) } })
            put("folders", JSONObject().apply { d.folders.forEach { (k, v) -> put(k.toString(), v) } })
        }.toString(2)
    }

    fun fromJson(text: String): LayoutData? = try {
        val root = JSONObject(text)
        require(root.optString("format") == "xios-layout")
        fun parse(a: JSONArray?, folderId: Long?): List<HomeItem> {
            if (a == null) return emptyList()
            return (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                HomeItem(
                    id = o.getLong("id"),
                    type = o.getString("type"),
                    page = 0, row = 0, col = i,
                    parentFolderId = folderId,
                    packageName = if (o.isNull("package")) null else o.getString("package"),
                    activity = if (o.isNull("activity")) null else o.getString("activity"),
                    refId = if (o.isNull("ref")) null else o.getLong("ref")
                )
            }
        }
        val childrenObj = root.optJSONObject("children")
        val children = HashMap<Long, List<HomeItem>>()
        childrenObj?.keys()?.forEach { k -> children[k.toLong()] = parse(childrenObj.getJSONArray(k), k.toLong()) }
        val foldersObj = root.optJSONObject("folders")
        val folders = HashMap<Long, String>()
        foldersObj?.keys()?.forEach { k -> folders[k.toLong()] = foldersObj.getString(k) }
        LayoutData(
            home = parse(root.optJSONArray("home"), null),
            dock = parse(root.optJSONArray("dock"), null),
            libraryOnly = parse(root.optJSONArray("library"), null),
            children = children,
            folders = folders,
            nextId = root.optLong("nextId", 1L),
            nextFolderId = root.optLong("nextFolderId", 1L)
        )
    } catch (_: Exception) {
        null
    }
}
