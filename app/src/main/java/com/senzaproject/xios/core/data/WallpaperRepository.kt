package com.senzaproject.xios.core.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Wallpaper hasil olahan: versi tajam, versi kecil untuk blur bersama, aksen, dan tingkat terang. */
class WallpaperData(
    val sharp: ImageBitmap,
    private val small: Bitmap,
    val accent: Int,
    val bright: Boolean
) {
    private var cachedStrength = -1f
    private var cached: ImageBitmap? = null

    /** Satu lapisan blur bersama untuk semua permukaan kaca. */
    fun blurred(strength: Float): ImageBitmap {
        val s = (strength * 20f).toInt() / 20f
        cached?.let { if (s == cachedStrength) return it }
        val w = small.width
        val h = small.height
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val radius = (1 + s * 5f).toInt()
        BoxBlur.apply(px, w, h, radius)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, w, 0, 0, w, h)
        val image = out.asImageBitmap()
        cachedStrength = s
        cached = image
        return image
    }
}

internal object BoxBlur {
    fun apply(px: IntArray, w: Int, h: Int, r: Int) {
        if (r < 1) return
        val tmp = IntArray(px.size)
        repeat(3) {
            horizontal(px, tmp, w, h, r)
            vertical(tmp, px, w, h, r)
        }
    }

    private fun horizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, w - 1)]
                sr += (p shr 16) and 255
                sg += (p shr 8) and 255
                sb += p and 255
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[row + (x + r + 1).coerceAtMost(w - 1)]
                val sub = src[row + (x - r).coerceAtLeast(0)]
                sr += ((add shr 16) and 255) - ((sub shr 16) and 255)
                sg += ((add shr 8) and 255) - ((sub shr 8) and 255)
                sb += (add and 255) - (sub and 255)
            }
        }
    }

    private fun vertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val p = src[i.coerceIn(0, h - 1) * w + x]
                sr += (p shr 16) and 255
                sg += (p shr 8) and 255
                sb += p and 255
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[(y + r + 1).coerceAtMost(h - 1) * w + x]
                val sub = src[(y - r).coerceAtLeast(0) * w + x]
                sr += ((add shr 16) and 255) - ((sub shr 16) and 255)
                sg += ((add shr 8) and 255) - ((sub shr 8) and 255)
                sb += (add and 255) - (sub and 255)
            }
        }
    }
}

/**
 * Wallpaper dalam aplikasi. Urutan sumber: gambar pilihan pengguna -> wallpaper sistem (bila bisa dibaca)
 * -> wallpaper bawaan buatan sendiri. Tidak butuh izin penyimpanan.
 */
class WallpaperRepository(context: Context) {
    private val appContext = context.applicationContext
    private val file get() = File(appContext.filesDir, "wallpaper.jpg")

    private val _data = MutableStateFlow<WallpaperData?>(null)
    val data: StateFlow<WallpaperData?> = _data

    private val _hasCustom = MutableStateFlow(false)
    val hasCustom: StateFlow<Boolean> = _hasCustom

    suspend fun reload() = withContext(Dispatchers.Default) {
        _hasCustom.value = file.exists()
        _data.value = build()
    }

    suspend fun setCustom(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext false
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            bmp.recycle()
            reload()
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun clearCustom() {
        withContext(Dispatchers.IO) { file.delete() }
        reload()
    }

    private fun build(): WallpaperData {
        val dm = appContext.resources.displayMetrics
        val w = min(dm.widthPixels, dm.heightPixels)
        val h = max(dm.widthPixels, dm.heightPixels)
        val tw = (w * 1.12f).toInt()
        val raw = loadCustom() ?: loadSystem(tw, h)
        val sharp = if (raw != null) coverCrop(raw, tw, h) else generate(tw, h)
        val small = Bitmap.createScaledBitmap(sharp, max(8, tw / 14), max(8, h / 14), true)
        val (accent, bright) = analyse(small)
        return WallpaperData(sharp.asImageBitmap(), small, accent, bright)
    }

    private fun loadCustom(): Bitmap? = try {
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    } catch (_: Throwable) {
        null
    }

    private fun loadSystem(w: Int, h: Int): Bitmap? = try {
        val drawable = WallpaperManager.getInstance(appContext).drawable ?: return null
        val bmp = Bitmap.createBitmap(max(1, drawable.intrinsicWidth.takeIf { it > 0 } ?: w),
            max(1, drawable.intrinsicHeight.takeIf { it > 0 } ?: h), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawable.setBounds(0, 0, bmp.width, bmp.height)
        drawable.draw(c)
        bmp
    } catch (_: Throwable) {
        null
    }

    private fun coverCrop(src: Bitmap, tw: Int, th: Int): Bitmap {
        val scale = max(tw / src.width.toFloat(), th / src.height.toFloat())
        val m = Matrix().apply {
            postScale(scale, scale)
            postTranslate((tw - src.width * scale) / 2f, (th - src.height * scale) / 2f)
        }
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Wallpaper bawaan: gradien gelap dengan sorotan warna lembut (dibuat sendiri). */
    private fun generate(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, w * 0.6f, h.toFloat(),
            intArrayOf(0xFF081226.toInt(), 0xFF14307A.toInt(), 0xFF4A2BB0.toInt()), null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        fun blob(cx: Float, cy: Float, r: Float, color: Int) {
            val q = Paint(Paint.ANTI_ALIAS_FLAG)
            q.shader = RadialGradient(cx, cy, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, q)
        }
        blob(w * 0.22f, h * 0.22f, h * 0.38f, 0xAA19C3B5.toInt())
        blob(w * 0.82f, h * 0.48f, h * 0.34f, 0x99E8559F.toInt())
        blob(w * 0.38f, h * 0.88f, h * 0.36f, 0x9930D977.toInt())
        return bmp
    }

    private fun analyse(small: Bitmap): Pair<Int, Boolean> {
        val w = small.width
        val h = small.height
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        var weight = 0f
        var sumH = 0f
        var sumX = 0f
        var sumY = 0f
        var lum = 0f
        val hsv = FloatArray(3)
        for (p in px) {
            Color.colorToHSV(p, hsv)
            lum += (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f
            val wt = hsv[1] * hsv[2]
            val rad = Math.toRadians(hsv[0].toDouble())
            sumX += (Math.cos(rad) * wt).toFloat()
            sumY += (Math.sin(rad) * wt).toFloat()
            weight += wt
            sumH += wt
        }
        val bright = lum / px.size > 0.6f
        if (weight < 1f || sumH <= 0f) return Color.rgb(48, 209, 88) to bright
        var hue = Math.toDegrees(Math.atan2(sumY.toDouble(), sumX.toDouble())).toFloat()
        if (hue < 0f) hue += 360f
        return Color.HSVToColor(floatArrayOf(hue, 0.62f, 1f)) to bright
    }
}
