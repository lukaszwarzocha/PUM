package com.example.stacjecenypaliw.ui.map

import android.graphics.*
import android.view.MotionEvent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.stacjecenypaliw.Camera
import com.example.stacjecenypaliw.Filters
import com.example.stacjecenypaliw.data.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private fun Coordinates.geo() = GeoPoint(lat, lon)

@Composable
fun StationMap(
    rows: List<StationResult>,
    filters: Filters,
    selected: String?,
    initial: Camera,
    focus: Camera?,
    onFocused: () -> Unit,
    onCamera: (Camera) -> Unit,
    onSelect: (Station?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (com.example.stacjecenypaliw.BuildConfig.GOOGLE_MAP) {
        GoogleStationMap(rows,filters,selected,initial,focus,onFocused,onCamera,onSelect,modifier)
        return
    }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val select by rememberUpdatedState(onSelect)
    val save by rememberUpdatedState(onCamera)
    val overlay = remember(context) { PriceOverlay(context.resources.displayMetrics.density) { select(it) } }
    val map = remember(context) {
        val baseDir = File(context.cacheDir, "osm")
        Configuration.getInstance().apply {
            userAgentValue = "StacjeCenyPaliw/0.5 (https://github.com/lukaszwarzocha/PUM)"
            osmdroidBasePath = baseDir
            osmdroidTileCache = File(baseDir, "tiles").apply { mkdirs() }
        }
        CityMapView(context).apply {
            setDestroyMode(false)
            setTileSource(TileSourceFactory.MAPNIK)
            setTilesScaledToDpi(true)
            setMultiTouchControls(true)
            setHorizontalMapRepetitionEnabled(false)
            setVerticalMapRepetitionEnabled(false)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 5.0
            maxZoomLevel = 19.0
            controller.setZoom(initial.zoom)
            setExpectedCenter(initial.center.geo())
            overlays.add(overlay)
            contentDescription = "Mapa stacji. Wybierz widok listy, aby przeglądać wszystkie wyniki."
        }
    }

    LaunchedEffect(map) {
        if (map.poland == null) {
            map.poland = withContext(Dispatchers.IO) { PolandMap.load(context.assets) }
            map.invalidate()
        }
    }
    LaunchedEffect(map) {
        map.plan = withContext(Dispatchers.IO) {
            context.assets.open("rzeszow.webp").use { BitmapFactory.decodeStream(it) }
        }
        map.invalidate()
    }
    DisposableEffect(map, owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            val center = map.mapCenter
            save(Camera(Coordinates(center.latitude, center.longitude), map.zoomLevelDouble))
            map.onPause()
            map.onDetach()
        }
    }
    LaunchedEffect(focus, map) {
        if (focus != null) {
            map.controller.setZoom(focus.zoom)
            map.setExpectedCenter(focus.center.geo())
            map.invalidate()
            onFocused()
        }
    }
    val scheme = MaterialTheme.colorScheme
    val pins = remember(rows, filters.fuel, selected) {
        // Pierwszeństwo przy nakładaniu mają zaznaczona stacja i znaczniki z cenami.
        rows.map {
            val station = it.station
            Pin(station, station.point.geo(), station.price(filters.fuel)?.priceLabel(), station.id == selected)
        }.sortedBy { if (it.selected) 0 else if (it.label != null) 1 else 2 }
    }
    val daylight = remember {
        ColorMatrixColorFilter(ColorMatrix().apply {
            setSaturation(0.65f)
            postConcat(ColorMatrix(floatArrayOf(
                .91f,0f,0f,0f,19f,
                0f,.93f,0f,0f,17f,
                0f,0f,.95f,0f,16f,
                0f,0f,0f,1f,0f
            )))
        })
    }
    var offerRetry by remember(map) { mutableStateOf(false) }
    LaunchedEffect(map.incomplete) {
        if (map.incomplete) delay(3000)
        offerRetry = map.incomplete
    }
    Box(modifier) {
        AndroidView(factory = { map }, modifier = Modifier.fillMaxSize(), update = {
            it.setPalette(scheme.surface.luminance() < 0.5f, daylight)
            it.overlayManager.tilesOverlay.apply {
                loadingBackgroundColor = Color.TRANSPARENT
                loadingLineColor = Color.TRANSPARENT
            }
            overlay.pins = pins
            overlay.position = filters.origin?.geo()
            overlay.primary = scheme.primary.toArgb()
            overlay.onPrimary = scheme.onPrimary.toArgb()
            overlay.background = scheme.surface.toArgb()
            overlay.foreground = scheme.onSurface.toArgb()
            it.invalidate()
        })
        if (offerRetry) {
            Surface(onClick = { map.invalidate() },
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 25.dp),
                shape = MaterialTheme.shapes.large, tonalElevation = 3.dp, shadowElevation = 2.dp) {
                Text("Plan uproszczony • Odśwież", style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
            }
        }
    }
}

private data class Pin(val station: Station, val geo: GeoPoint, val label: String?, val selected: Boolean)

// Jedna warstwa zamiast osobnego widoku Androida dla każdej stacji.
private class PriceOverlay(
    private val dp: Float,
    private val select: (Station?) -> Unit
) : Overlay() {
    var pins: List<Pin> = emptyList()
    var position: GeoPoint? = null
    var primary = Color.BLACK
    var onPrimary = Color.WHITE
    var background = Color.WHITE
    var foreground = Color.BLACK

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 13f * dp
    }
    private val pixel = Point()
    private val bounds = RectF()
    private val hits = mutableListOf<Pair<RectF, Station>>()
    private val occupied = mutableSetOf<Long>()

    override fun draw(canvas: Canvas, projection: Projection) {
        hits.clear()
        occupied.clear()
        val box = projection.boundingBox
        val spacing = if (projection.zoomLevel < 11) 30f * dp else 15f * dp
        for (pin in pins) {
            if (pin.geo.latitude < box.latSouth || pin.geo.latitude > box.latNorth ||
                pin.geo.longitude < box.lonWest || pin.geo.longitude > box.lonEast) continue
            projection.toPixels(pin.geo, pixel)
            val x = pixel.x.toFloat()
            val y = pixel.y.toFloat()
            val cell = (x / spacing).toLong() * 100_000 + (y / spacing).toLong()
            if (!occupied.add(cell)) continue
            val label = pin.label ?: if (pin.selected) "—" else null
            val w = if (label == null) 6 * dp else paint.measureText(label) / 2 + 11 * dp
            val h = if (label == null) 6 * dp else 15 * dp
            bounds.set(x - w, y - h, x + w, y + h)
            if (hits.any { RectF.intersects(it.first, bounds) }) continue

            paint.color = Color.argb(55, 0, 0, 0)
            canvas.drawRoundRect(bounds.left, bounds.top + 2 * dp, bounds.right,
                bounds.bottom + 2 * dp, h, h, paint)
            paint.color = if (pin.selected) background else primary
            canvas.drawRoundRect(bounds, h, h, paint)
            bounds.inset(1.5f * dp, 1.5f * dp)
            paint.color = if (pin.selected) primary else background
            canvas.drawRoundRect(bounds, h, h, paint)
            if (label != null) {
                paint.color = if (pin.selected) onPrimary else foreground
                canvas.drawText(label, x, y - (paint.ascent() + paint.descent()) / 2, paint)
            }
            bounds.inset(-4f * dp, -4f * dp)
            hits.add(RectF(bounds) to pin.station)
        }
        position?.let {
            projection.toPixels(it, pixel)
            val x = pixel.x.toFloat()
            val y = pixel.y.toFloat()
            paint.color = Color.WHITE
            canvas.drawCircle(x, y, 9f * dp, paint)
            paint.color = Color.rgb(27, 105, 220)
            canvas.drawCircle(x, y, 6.5f * dp, paint)
        }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val hit = hits.firstOrNull { it.first.contains(e.x, e.y) }
        select(hit?.second)
        return true
    }
}
