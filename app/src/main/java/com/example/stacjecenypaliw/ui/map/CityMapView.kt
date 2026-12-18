package com.example.stacjecenypaliw.ui.map

import android.content.Context
import android.graphics.*
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay

// Plan ma ten sam odwzorowany obszar Web Mercator co warstwa kafli.
internal class CityMapView(context: Context) : MapView(context) {
    var plan: Bitmap? = null
    var dark = false
    private val northWest = GeoPoint(50.16, 21.82)
    private val southEast = GeoPoint(49.93, 22.17)
    private val top = Point()
    private val bottom = Point()
    private val target = Rect()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun dispatchDraw(canvas: Canvas) {
        canvas.drawColor(if (dark) Color.rgb(32,44,50) else Color.rgb(233,237,240))
        val image = plan
        if (image != null && zoomLevelDouble >= 9) {
            projection.toPixels(northWest, top)
            projection.toPixels(southEast, bottom)
            target.set(top.x, top.y, bottom.x, bottom.y)
            if (target.intersects(0, 0, width, height)) {
                paint.colorFilter = if (dark) TilesOverlay.INVERT_COLORS else null
                canvas.drawBitmap(image, null, target, paint)
            }
        }
        super.dispatchDraw(canvas)
    }
}
