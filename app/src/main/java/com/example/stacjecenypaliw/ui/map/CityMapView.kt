package com.example.stacjecenypaliw.ui.map

import android.content.Context
import android.graphics.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

internal class CityMapView(context: Context) : MapView(context, StreetTiles(context.applicationContext)) {
    var plan: Bitmap? = null
    var poland: PolandMap? = PolandMap.cached
    var dark = false
    var incomplete by mutableStateOf(false)
        private set
    private val northWest = GeoPoint(50.16, 21.82)
    private val southEast = GeoPoint(49.93, 22.17)
    private val top = Point()
    private val bottom = Point()
    private val target = Rect()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val density = resources.displayMetrics.density
    // Odcienie grafitu oparte na jasności. Ten sam filtr dla planu i kafli.
    private val night = ColorMatrixColorFilter(floatArrayOf(
        -.21f,-.63f,-.09f,0f,253f,
        -.215f,-.615f,-.10f,0f,264f,
        -.19f,-.665f,-.075f,0f,268f,
        0f,0f,0f,1f,0f
    ))

    fun setPalette(isDark: Boolean, daylight: ColorFilter) {
        dark = isDark
        paint.colorFilter = if (isDark) night else null
        overlayManager.tilesOverlay.setColorFilter(if (isDark) night else daylight)
    }

    override fun dispatchDraw(canvas: Canvas) {
        canvas.drawColor(if (dark) Color.rgb(32,44,50) else Color.rgb(225,234,228))
        val view = projection
        val tiles = overlayManager.tilesOverlay.tileStates
        val image = plan
        if (incomplete || tiles.total == 0) {
            view.toPixels(northWest, top)
            view.toPixels(southEast, bottom)
            target.set(top.x, top.y, bottom.x, bottom.y)
            val city = image != null && zoomLevelDouble >= 9 && target.intersects(0, 0, width, height)
            if (!city || !target.contains(0, 0, width, height)) poland?.draw(canvas, view, dark, density)
            if (city) canvas.drawBitmap(image, null, target, paint)
        }
        super.dispatchDraw(canvas)
        val missing = tiles.notFound > 0 || tiles.scaled > 0
        if (missing && !incomplete) postInvalidateOnAnimation()
        incomplete = missing
    }
}
