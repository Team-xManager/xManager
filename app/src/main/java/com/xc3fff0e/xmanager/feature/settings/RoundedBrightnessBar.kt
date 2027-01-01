package com.xc3fff0e.xmanager.feature.settings

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import com.skydoves.colorpickerview.sliders.BrightnessSlideBar

class RoundedBrightnessBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : BrightnessSlideBar(context, attrs, defStyleAttr) {

    private val bounds = RectF()

    private fun inset(): Float = selector?.width?.div(2f) ?: 0f

    override fun updatePaint(paint: Paint) {
        val width = measuredWidth.toFloat()
        if (width <= 0f) return
        val inset = inset()
        val hsv = FloatArray(3)
        Color.colorToHSV(getColor(), hsv)
        hsv[2] = 0f
        val dark = Color.HSVToColor(hsv)
        hsv[2] = 1f
        val light = Color.HSVToColor(hsv)
        paint.shader = LinearGradient(
            inset,
            0f,
            width - inset,
            0f,
            dark,
            light,
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val width = measuredWidth.toFloat()
        val height = measuredHeight.toFloat()
        if (width <= 0f || height <= 0f) return
        val inset = inset()
        if (width <= inset * 2f) return
        val thumb = selector
        if (thumb != null && thumb.width > 0) {
            val high = width - thumb.width
            if (high > 0f) thumb.x = thumb.x.coerceIn(0f, high)
        }
        val radius = height / 2f
        bounds.set(inset, 0f, width - inset, height)
        canvas.drawRoundRect(bounds, radius, radius, colorPaint)
    }
}
