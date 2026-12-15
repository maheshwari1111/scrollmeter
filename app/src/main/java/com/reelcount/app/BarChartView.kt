package com.reelcount.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Simple 7-day bar chart. Data is oldest first as (label, count). */
class BarChartView(context: Context) : View(context) {

    var data: List<Pair<String, Int>> = emptyList()
        set(v) { field = v; invalidate() }
    var limit: Int = 0
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9AA0A6"); textSize = 11 * d; textAlign = Paint.Align.CENTER
    }
    private val valueTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 11 * d; textAlign = Paint.Align.CENTER
    }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80FFFFFF"); strokeWidth = 1.5f * d
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(8 * d, 6 * d), 0f)
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (190 * d).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        if (data.isEmpty()) return
        val top = 22 * d
        val bottom = height - 22 * d
        val maxV = maxOf(data.maxOf { it.second }, limit, 10).toFloat()
        val slot = width / data.size.toFloat()
        val barW = slot * 0.55f

        data.forEachIndexed { i, (label, n) ->
            val cx = slot * i + slot / 2
            val h = (bottom - top) * (n / maxV)
            bar.color = Mood.of(n).color
            canvas.drawRoundRect(RectF(cx - barW / 2, bottom - h, cx + barW / 2, bottom), 6 * d, 6 * d, bar)
            canvas.drawText(label, cx, height - 5 * d, txt)
            if (n > 0) canvas.drawText(n.toString(), cx, bottom - h - 5 * d, valueTxt)
        }
        if (limit > 0) {
            val y = bottom - (bottom - top) * (limit / maxV)
            canvas.drawLine(0f, y, width.toFloat(), y, line)
        }
    }
}
