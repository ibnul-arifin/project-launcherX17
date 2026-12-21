package com.senzaproject.xios.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.senzaproject.xios.R
import com.senzaproject.xios.core.data.AnimPreset
import com.senzaproject.xios.core.data.ThemeMode
import com.senzaproject.xios.core.data.WallpaperData
import com.senzaproject.xios.core.data.XiosSettings
import kotlin.math.roundToInt

private val SwiftOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Font: Inter (lisensi OFL, disertakan di docs/). */
val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

/** Semua animasi memakai spring() agar menyatu dengan gestur; preset dan kecepatan bisa diatur. */
@Immutable
class Motion(val preset: AnimPreset, val speed: Float, val reduce: Boolean) {
    private val k: Float get() = speed * speed

    fun <T> spec(): FiniteAnimationSpec<T> =
        if (reduce) tween(100) else spring(dampingRatio = preset.damping, stiffness = preset.stiffness * k)

    fun <T> fast(): FiniteAnimationSpec<T> =
        if (reduce) tween(80) else spring(dampingRatio = 0.75f, stiffness = 900f * k)

    fun <T> bouncy(): FiniteAnimationSpec<T> =
        if (reduce) tween(100) else spring(dampingRatio = 0.5f, stiffness = 500f * k)

    fun <T> open(): FiniteAnimationSpec<T> =
        if (reduce) tween(120) else spring(dampingRatio = (preset.damping + 0.08f).coerceIn(0.5f, 1f), stiffness = 380f * k)

    fun <T> dismiss(): FiniteAnimationSpec<T> =
        if (reduce) tween(100) else spring(dampingRatio = 1f, stiffness = 520f * k)

    fun <T> glide(): FiniteAnimationSpec<T> =
        if (reduce) tween(100) else spring(dampingRatio = 0.92f, stiffness = 480f * k)

    fun <T> swift(opening: Boolean): FiniteAnimationSpec<T> =
        if (reduce) tween(120) else tween(
            durationMillis = ((if (opening) 400f else 340f) / speed).roundToInt().coerceAtLeast(150),
            easing = SwiftOut
        )

    fun <T> zoom(): FiniteAnimationSpec<T> =
        if (reduce) tween(120) else spring(dampingRatio = 1f, stiffness = 260f * k)
}

/** Lapisan blur bersama untuk semua permukaan kaca (satu bitmap kecil yang di-blur sekali). */
@Immutable
class Backdrop(
    val image: ImageBitmap,
    val virtualW: Float,
    val virtualH: Float,
    val offsetY: Float,
    val dx: () -> Float
)

@Immutable
class XiosLook(
    val dark: Boolean,
    val accent: Color,
    val blurOn: Boolean,
    val wallpaperBright: Boolean
) {
    val panelText: Color get() = if (dark) Color.White else Color(0xFF14171C)
    val panelSubtext: Color get() = if (dark) Color(0xB3FFFFFF) else Color(0x99000000)
    val panelBg: Color get() = if (dark) Color(0xE61C1F26) else Color(0xE6F5F6F8)
}

val LocalSettings = staticCompositionLocalOf { XiosSettings() }
val LocalMotion = staticCompositionLocalOf { Motion(AnimPreset.STANDARD, 1f, false) }
val LocalLook = staticCompositionLocalOf { XiosLook(true, Color(0xFF30D158), true, false) }
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

@Composable
private fun rememberPowerSave(): State<Boolean> {
    val ctx = LocalContext.current
    val pm = remember { ctx.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val state = remember { mutableStateOf(pm.isPowerSaveMode) }
    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                state.value = pm.isPowerSaveMode
            }
        }
        ContextCompat.registerReceiver(
            ctx, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { ctx.unregisterReceiver(receiver) }
    }
    return state
}

@Composable
fun XiosTheme(
    settings: XiosSettings,
    motion: Motion,
    wallpaper: WallpaperData?,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val lowRam = remember {
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).isLowRamDevice
    }
    val powerSave by rememberPowerSave()
    val blurOn = settings.blur && !lowRam && !powerSave
    val accent = if (settings.autoAccent && wallpaper != null) Color(wallpaper.accent) else Color(0xFF30D158)
    val look = remember(dark, accent, blurOn, wallpaper) { XiosLook(dark, accent, blurOn, wallpaper?.bright == true) }

    CompositionLocalProvider(
        LocalSettings provides settings,
        LocalMotion provides motion,
        LocalLook provides look
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme(primary = accent) else lightColorScheme(primary = accent)
        ) {
            ProvideTextStyle(TextStyle(fontFamily = InterFamily, color = Color.White)) {
                content()
            }
        }
    }
}
