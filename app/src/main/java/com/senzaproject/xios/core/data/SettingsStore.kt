package com.senzaproject.xios.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class IconShape(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Lingkaran"),
    ROUNDED("Kotak"),
    ORIGINAL("Asli"),
    TEARDROP("Tetesan"),
    LEAF("Daun"),
    ARCH("Gerbang"),
    HEXAGON("Segi enam"),
    OCTAGON("Segi delapan"),
    FLOWER("Bunga"),
    PETAL("Kelopak"),
    PETAL_FLIP("Kelopak 2"),
    SHIELD("Perisai")
}
enum class IconMode(val label: String) {
    NORMAL("Normal"),
    DARK("Gelap"),
    TINTED("Tinted"),
    GLASS("Kaca"),
    MONO("Mono"),
    PASTEL("Pastel")
}
enum class ThemeMode(val label: String) { SYSTEM("Sistem"), LIGHT("Terang"), DARK("Gelap") }
enum class AnimPreset(val label: String, val damping: Float, val stiffness: Float) {
    STANDARD("Standar", 0.8f, 400f),
    SOFT("Lembut", 0.9f, 200f),
    BOUNCY("Kenyal", 0.6f, 500f)
}
enum class BadgeMode(val label: String) { OFF("Mati"), DOT("Titik"), NUMBER("Angka") }

data class XiosSettings(
    val gridCols: Int = 4,
    val gridRows: Int = 6,
    val iconScale: Float = 1f,
    val labelScale: Float = 1f,
    val showLabels: Boolean = true,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val iconMode: IconMode = IconMode.NORMAL,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val blur: Boolean = true,
    val blurStrength: Float = 0.5f,
    val dockTint: Float = 0.5f,
    val haptics: Boolean = true,
    val animPreset: AnimPreset = AnimPreset.STANDARD,
    val animSpeed: Float = 1f,
    val reduceMotion: Boolean = false,
    val parallax: Boolean = true,
    val badgeMode: BadgeMode = BadgeMode.OFF,
    val lockLayout: Boolean = false,
    val autoAccent: Boolean = false
)

private val Context.xiosStore: DataStore<Preferences> by preferencesDataStore(name = "xios_settings")

object Keys {
    val cols = intPreferencesKey("grid_cols")
    val rows = intPreferencesKey("grid_rows")
    val iconScale = floatPreferencesKey("icon_scale")
    val labelScale = floatPreferencesKey("label_scale")
    val showLabels = booleanPreferencesKey("show_labels")
    val iconShape = stringPreferencesKey("icon_shape")
    val iconMode = stringPreferencesKey("icon_mode")
    val theme = stringPreferencesKey("theme")
    val blur = booleanPreferencesKey("blur")
    val blurStrength = floatPreferencesKey("blur_strength")
    val dockTint = floatPreferencesKey("dock_tint")
    val haptics = booleanPreferencesKey("haptics")
    val animPreset = stringPreferencesKey("anim_preset")
    val animSpeed = floatPreferencesKey("anim_speed")
    val reduceMotion = booleanPreferencesKey("reduce_motion")
    val parallax = booleanPreferencesKey("parallax")
    val badgeMode = stringPreferencesKey("badge_mode")
    val lockLayout = booleanPreferencesKey("lock_layout")
    val autoAccent = booleanPreferencesKey("auto_accent")
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    enumValues<E>().firstOrNull { it.name == name } ?: default

class SettingsStore(context: Context) {
    private val store = context.applicationContext.xiosStore

    val flow: Flow<XiosSettings> = store.data.map { p ->
        val d = XiosSettings()
        XiosSettings(
            gridCols = (p[Keys.cols] ?: d.gridCols).coerceIn(3, 6),
            gridRows = (p[Keys.rows] ?: d.gridRows).coerceIn(4, 8),
            iconScale = (p[Keys.iconScale] ?: d.iconScale).coerceIn(0.7f, 1.2f),
            labelScale = (p[Keys.labelScale] ?: d.labelScale).coerceIn(0.8f, 1.4f),
            showLabels = p[Keys.showLabels] ?: d.showLabels,
            iconShape = enumOr(p[Keys.iconShape], d.iconShape),
            iconMode = enumOr(p[Keys.iconMode], d.iconMode),
            theme = enumOr(p[Keys.theme], d.theme),
            blur = p[Keys.blur] ?: d.blur,
            blurStrength = (p[Keys.blurStrength] ?: d.blurStrength).coerceIn(0f, 1f),
            dockTint = (p[Keys.dockTint] ?: d.dockTint).coerceIn(0f, 1f),
            haptics = p[Keys.haptics] ?: d.haptics,
            animPreset = enumOr(p[Keys.animPreset], d.animPreset),
            animSpeed = (p[Keys.animSpeed] ?: d.animSpeed).coerceIn(0.5f, 2f),
            reduceMotion = p[Keys.reduceMotion] ?: d.reduceMotion,
            parallax = p[Keys.parallax] ?: d.parallax,
            badgeMode = enumOr(p[Keys.badgeMode], d.badgeMode),
            lockLayout = p[Keys.lockLayout] ?: d.lockLayout,
            autoAccent = p[Keys.autoAccent] ?: d.autoAccent
        )
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}
