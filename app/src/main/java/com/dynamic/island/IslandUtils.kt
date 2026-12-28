package com.dynamic.island

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlin.math.max
import kotlin.math.roundToInt

fun Drawable.toBitmapSampled(maxSize: Int): Bitmap {
    if (this is BitmapDrawable && bitmap != null) return bitmap.downscale(maxSize)
    val w = intrinsicWidth.takeIf { it > 0 } ?: maxSize
    val h = intrinsicHeight.takeIf { it > 0 } ?: maxSize
    val scale = maxSize.toFloat() / max(w, h).toFloat()
    val outW = (w * scale).roundToInt().coerceAtLeast(1)
    val outH = (h * scale).roundToInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bmp
}

fun Bitmap.downscale(maxSize: Int): Bitmap {
    val largest = max(width, height)
    if (largest <= maxSize) return this
    val scale = maxSize.toFloat() / largest.toFloat()
    val w = (width * scale).roundToInt().coerceAtLeast(1)
    val h = (height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(this, w, h, true)
}

fun Bitmap?.accentColor(fallback: Color = Color(0xFF5AC8FA)): Color {
    if (this == null) return fallback
    val palette = Palette.from(this).clearFilters().maximumColorCount(8).generate()
    val swatch = palette.vibrantSwatch
        ?: palette.lightVibrantSwatch
        ?: palette.dominantSwatch
        ?: palette.mutedSwatch
    val base = swatch?.rgb ?: fallback.toArgb()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(base, hsl)
    hsl[1] = hsl[1].coerceIn(0.35f, 0.75f)
    hsl[2] = hsl[2].coerceIn(0.45f, 0.72f)
    return Color(ColorUtils.HSLToColor(hsl))
}

fun Context.appLabel(packageName: String): String = runCatching {
    val pm = packageManager
    val app = pm.getApplicationInfo(packageName, 0)
    pm.getApplicationLabel(app).toString()
}.getOrElse { packageName.substringAfterLast('.') }
