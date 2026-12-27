package com.planner.tracker.ui.screens.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import org.osmdroid.views.MapView

/**
 * Low-saturation night/warm-stone ColorMatrix filter applied to OSM tiles in dark mode
 * to eliminate glare without requiring an external dark tile server or API key.
 */
internal fun applyMapDarkModeFilter(mapView: MapView, isDark: Boolean) {
    val tilesOverlay = mapView.overlayManager.tilesOverlay
    if (isDark) {
        val invertAndDesat = ColorMatrix(
            floatArrayOf(
                -0.82f, 0f, 0f, 0f, 224f,
                0f, -0.80f, 0f, 0f, 228f,
                0f, 0f, -0.82f, 0f, 220f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val desaturate = ColorMatrix().apply { setSaturation(0.32f) }
        invertAndDesat.postConcat(desaturate)
        tilesOverlay.setColorFilter(ColorMatrixColorFilter(invertAndDesat))
    } else {
        tilesOverlay.setColorFilter(null)
    }
    mapView.invalidate()
}

internal fun createPinDrawable(
    context: Context,
    colorArgb: Int,
    haloArgb: Int,
    isSelected: Boolean
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val w = ((if (isSelected) 40 else 30) * d).toInt()
    val h = ((if (isSelected) 48 else 36) * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = w / 2f
    val r = if (isSelected) w * 0.34f else w * 0.38f
    val cy = if (isSelected) r + 5f * d else r + 2f * d

    if (isSelected) {
        c.drawCircle(
            cx,
            cy,
            r + 4.5f * d,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = haloArgb
                alpha = 90
            }
        )
    }

    val tail = android.graphics.Path().apply {
        moveTo(cx - r * 0.62f, cy + r * 0.45f)
        lineTo(cx + r * 0.62f, cy + r * 0.45f)
        lineTo(cx, h - 2f * d)
        close()
    }
    c.drawPath(tail, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawCircle(
        cx,
        cy,
        r,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = (if (isSelected) 2.8f else 2f) * d
        }
    )
    c.drawCircle(
        cx,
        cy,
        r * 0.34f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    )
    return BitmapDrawable(context.resources, bmp)
}

internal fun createClusterDrawable(
    context: Context,
    titleLine: String,
    subtitleLine: String?,
    colorArgb: Int,
    textArgb: Int
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textArgb
        textAlign = Paint.Align.CENTER
        textSize = 11.5f * d
        isFakeBoldText = true
    }
    val subTp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textArgb
        alpha = 225
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * d
    }
    val w1 = tp.measureText(titleLine)
    val w2 = if (!subtitleLine.isNullOrBlank()) subTp.measureText(subtitleLine) else 0f
    val w = maxOf(68f * d, maxOf(w1, w2) + 26f * d).toInt()
    val h = (if (subtitleLine.isNullOrBlank()) 32f else 44f).let { (it * d).toInt() }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rect = android.graphics.RectF(2f * d, 2f * d, w - 2f * d, h - 2f * d)
    c.drawRoundRect(rect, h / 2f, h / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawRoundRect(
        rect,
        h / 2f,
        h / 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            alpha = 200
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * d
        }
    )
    if (subtitleLine.isNullOrBlank()) {
        c.drawText(titleLine, w / 2f, h / 2f + 4f * d, tp)
    } else {
        c.drawText(titleLine, w / 2f, h / 2f - 2f * d, tp)
        c.drawText(subtitleLine, w / 2f, h / 2f + 11f * d, subTp)
    }
    return BitmapDrawable(context.resources, bmp)
}

internal fun createCurrentLocationDrawable(context: Context, accentArgb: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val size = (24 * d).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = size / 2f
    c.drawCircle(cx, cx, cx * 0.95f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb; alpha = 64 })
    c.drawCircle(cx, cx, cx * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    c.drawCircle(cx, cx, cx * 0.40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb })
    return BitmapDrawable(context.resources, bmp)
}
