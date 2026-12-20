package com.senzaproject.xios.core.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.senzaproject.xios.core.data.IconMode
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Memuat ikon di Dispatchers.Default dengan LruCache bitmap berukuran tepat. */
class IconLoader(private val apps: AppRepository) {

    private val cache = object : LruCache<String, ImageBitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4 / 1024
    }

    private fun cacheKey(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int) =
        "${app.key}|$sizePx|${shape.ordinal}|${mode.ordinal}|${if (mode == IconMode.TINTED) accent else 0}"

    fun peek(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int): ImageBitmap? =
        cache.get(cacheKey(app, sizePx, shape, mode, accent))

    suspend fun load(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int): ImageBitmap? =
        withContext(Dispatchers.Default) {
            val key = cacheKey(app, sizePx, shape, mode, accent)
            cache.get(key)?.let { return@withContext it }
            val drawable = apps.iconDrawable(app.key) ?: return@withContext null
            val image = render(drawable, sizePx.coerceAtLeast(8), shape, mode, accent).asImageBitmap()
            cache.put(key, image)
            image
        }

    /** Buang cache ikon sebuah paket (mis. setelah pembaruan aplikasi). */
    fun invalidate(packageName: String) {
        cache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { cache.remove(it) }
    }

    private fun render(d: Drawable, size: Int, shape: IconShape, mode: IconMode, accent: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val sizeF = size.toFloat()
        val layer = canvas.saveLayer(0f, 0f, sizeF, sizeF, null)
        val adaptive = d as? AdaptiveIconDrawable

        if (adaptive != null && shape != IconShape.ORIGINAL) {
            val inset = (size * 0.25f).toInt()
            val bounds = Rect(-inset, -inset, size + inset, size + inset)
            val mono: Drawable? =
                if (mode == IconMode.TINTED && Build.VERSION.SDK_INT >= 33) adaptive.monochrome else null
            if (mono != null) {
                canvas.drawColor(Color.argb(255, 28, 30, 36))
                val tinted = mono.mutate()
                tinted.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                tinted.colorFilter = PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN)
                tinted.draw(canvas)
            } else {
                adaptive.background?.let {
                    it.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                    it.draw(canvas)
                }
                adaptive.foreground?.let {
                    it.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                    it.draw(canvas)
                }
            }
        } else if (adaptive != null) {
            adaptive.setBounds(0, 0, size, size)
            adaptive.draw(canvas)
        } else {
            canvas.drawColor(Color.argb(255, 242, 242, 247))
            val pad = (size * 0.14f).toInt()
            d.setBounds(pad, pad, size - pad, size - pad)
            d.draw(canvas)
        }

        if (mode == IconMode.DARK) {
            canvas.drawColor(Color.argb(140, 0, 0, 0), PorterDuff.Mode.SRC_ATOP)
        }
        if (shape != IconShape.ORIGINAL) {
            val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            canvas.drawPath(shapePath(shape, sizeF), mask)
        }
        canvas.restoreToCount(layer)
        return out
    }

    companion object {
        fun shapePath(shape: IconShape, s: Float): Path = when (shape) {
            IconShape.SQUIRCLE -> squircle(s)
            IconShape.CIRCLE -> Path().apply { addOval(0f, 0f, s, s, Path.Direction.CW) }
            IconShape.ROUNDED -> Path().apply { addRoundRect(0f, 0f, s, s, s * 0.22f, s * 0.22f, Path.Direction.CW) }
            IconShape.ORIGINAL -> Path().apply { addRect(0f, 0f, s, s, Path.Direction.CW) }
        }

        /** Superellipse (n = 5) yang meniru lekuk "continuous corner". */
        private fun squircle(s: Float): Path {
            val path = Path()
            val r = s / 2.0
            val steps = 120
            for (i in 0..steps) {
                val t = 2.0 * PI * i / steps
                val c = cos(t)
                val sn = sin(t)
                val x = r + r * sign(c) * abs(c).pow(2.0 / 5.0)
                val y = r + r * sign(sn) * abs(sn).pow(2.0 / 5.0)
                if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
            }
            path.close()
            return path
        }
    }
}
