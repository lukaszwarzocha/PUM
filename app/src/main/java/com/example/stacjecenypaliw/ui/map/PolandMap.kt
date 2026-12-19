package com.example.stacjecenypaliw.ui.map

import android.content.res.AssetManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import org.osmdroid.views.Projection
import java.io.DataInputStream

// Uproszczone drogi OSM, rzeki oraz miejscowości GeoNames pod kaflami online.
// Web Mercator 2^22, komórki po 4096 jednostek. Rozpakowanie wyłącznie w tle.
internal class PolandMap private constructor(input: DataInputStream) {
    private class Town(val zoom: Int, val x: Int, val y: Int, val name: String)
    private class Cell(val x: Int, val y: Int, val paths: Array<Path?>, val towns: List<Town>)
    private val cells = List(input.readInt()) {
        val x = input.readShort() * 4096
        val y = input.readShort() * 4096
        val paths = Array(5) {
            val n = input.readInt()
            if (n == 0) null else Path().apply {
                repeat(n) {
                    val raw = input.readUnsignedShort()
                    val px = ((raw and 32767) - 8192).toFloat()
                    val py = input.readShort().toFloat()
                    if (raw >= 32768) moveTo(px, py) else lineTo(px, py)
                }
            }
        }
        val towns = List(input.readUnsignedShort()) {
            Town(input.readUnsignedByte(), input.readShort().toInt(), input.readShort().toInt(), input.readUTF())
        }
        Cell(x, y, paths, towns)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val bounds = RectF()
    private val labels = mutableListOf<RectF>()
    private val visible = mutableListOf<Cell>()
    private val lineWidths = floatArrayOf(1f, 1.6f, 2.2f, 2.4f, 3.2f)
    private val minZoom = intArrayOf(11, 9, 7, 7, 5)
    private val night = intArrayOf(0x415259, 0x52636c, 0x24526a, 0x78838a, 0xbe9057)
    private val day = intArrayOf(0xffffff, 0xffffff, 0x93cfe5, 0xfffdf1, 0xf3bd65)

    fun draw(canvas: Canvas, view: Projection, dark: Boolean, dp: Float) {
        val scale = view.worldMapSize / 4194304.0
        val left = view.getMercatorXFromPixel(0)
        val top = view.getMercatorYFromPixel(0)
        val zoom = view.zoomLevel
        val palette = if (dark) night else day
        visible.clear()
        for (c in cells) {
            if ((c.x + 8192) * scale < left || (c.x - 4096) * scale > left + canvas.width ||
                (c.y + 8192) * scale < top || (c.y - 4096) * scale > top + canvas.height) continue
            visible += c
        }
        paint.style = Paint.Style.STROKE
        for (layer in palette.indices) {
            if (zoom < minZoom[layer]) continue
            val width = lineWidths[layer] * dp * ((zoom - 6) / 6).toFloat().coerceIn(.36f, 1.8f)
            paint.color = palette[layer] or 0xff000000.toInt()
            paint.strokeWidth = (width / scale).toFloat()
            for (cell in visible) {
                val path = cell.paths[layer] ?: continue
                canvas.save()
                canvas.translate((cell.x * scale - left).toFloat(), (cell.y * scale - top).toFloat())
                canvas.scale(scale.toFloat(), scale.toFloat())
                canvas.drawPath(path, paint)
                canvas.restore()
            }
        }
        labels.clear()
        for (cell in visible) {
            val ox = cell.x * scale - left
            val oy = cell.y * scale - top
            if (ox > canvas.width + 140 * dp || oy > canvas.height ||
                ox + 4096 * scale < -140 * dp || oy + 4096 * scale < 0) continue
            for (town in cell.towns) {
                if (zoom < town.zoom) break
                val x = (ox + town.x * scale).toFloat()
                val y = (oy + town.y * scale).toFloat()
                if (x < -40 * dp || x > canvas.width + 40 * dp || y < 0 || y > canvas.height) continue
                paint.textSize = (if (town.zoom <= 8) 14 else 11) * dp
                val half = paint.measureText(town.name) / 2 + 5 * dp
                bounds.set(x - half, y - 16 * dp, x + half, y + 6 * dp)
                if (labels.any { RectF.intersects(it, bounds) }) continue
                labels.add(RectF(bounds))
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3 * dp
                paint.color = if (dark) 0xff202d33.toInt() else 0xfffafaf7.toInt()
                canvas.drawText(town.name, x, y, paint)
                paint.style = Paint.Style.FILL
                paint.color = if (dark) 0xffe1e9ed.toInt() else 0xff465456.toInt()
                canvas.drawText(town.name, x, y, paint)
            }
        }
    }

    companion object {
        @Volatile var cached: PolandMap? = null
            private set
        @Synchronized fun load(assets: AssetManager): PolandMap = cached
            ?: DataInputStream(assets.open("polska.bin").buffered()).use { PolandMap(it) }.also { cached = it }
    }
}
