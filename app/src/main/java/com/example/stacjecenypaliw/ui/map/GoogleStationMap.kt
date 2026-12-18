package com.example.stacjecenypaliw.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.stacjecenypaliw.*
import com.example.stacjecenypaliw.data.*
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*

private fun Coordinates.latLng() = LatLng(lat, lon)

private fun priceIcon(label: String, active: Boolean, scale: Float): BitmapDescriptor {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textSize = 13f * scale
        textAlign = Paint.Align.CENTER
    }
    val w = (paint.measureText(label) + 22 * scale).toInt()
    val h = (32 * scale).toInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val teal = Color.rgb(0, 100, 91)
    paint.color = if (active) Color.WHITE else teal
    canvas.drawRoundRect(0f,0f,w.toFloat(),h.toFloat(),h/2f,h/2f,paint)
    paint.color = if (active) teal else Color.WHITE
    canvas.drawRoundRect(2*scale,2*scale,w-2*scale,h-2*scale,h/2f,h/2f,paint)
    paint.color = if (active) Color.WHITE else teal
    canvas.drawText(label,w/2f,(h-paint.ascent()-paint.descent())/2,paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

@Composable
fun GoogleStationMap(
    rows: List<StationResult>, filters: Filters, selected: String?,
    initial: Camera, focus: Camera?, onFocused: () -> Unit,
    onCamera: (Camera) -> Unit, onSelect: (Station?) -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val density = context.resources.displayMetrics.density
    val view = remember(context) {
        MapView(context, GoogleMapOptions().camera(
            CameraPosition.fromLatLngZoom(initial.center.latLng(), initial.zoom.toFloat())
        )).apply { onCreate(null) }
    }
    var map by remember(view) { mutableStateOf<GoogleMap?>(null) }
    val choose by rememberUpdatedState(onSelect)
    val save by rememberUpdatedState(onCamera)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(view, owner) {
        var alive = true
        view.getMapAsync { if (alive) map = it }
        val observer = LifecycleEventObserver { _, event ->
            when(event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            alive = false
            map?.setOnCameraIdleListener(null)
            map?.setOnMarkerClickListener(null)
            owner.lifecycle.removeObserver(observer)
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    val g = map ?: return
    LaunchedEffect(g, dark) {
        g.uiSettings.isMapToolbarEnabled = false
        g.setPadding(0,(128*density).toInt(),0,0)
        val night = """[{"elementType":"geometry","stylers":[{"color":"#202c32"}]},
            {"featureType":"water","stylers":[{"color":"#11202b"}]},
            {"featureType":"road","elementType":"geometry","stylers":[{"color":"#43535c"}]},
            {"elementType":"labels.text.fill","stylers":[{"color":"#e7f2ef"}]},
            {"elementType":"labels.text.stroke","stylers":[{"color":"#202c32"}]}]"""
        g.setMapStyle(if (dark) MapStyleOptions(night) else null)
    }
    LaunchedEffect(g, focus) {
        if (focus != null) {
            g.moveCamera(CameraUpdateFactory.newLatLngZoom(focus.center.latLng(), focus.zoom.toFloat()))
            onFocused()
        }
    }
    DisposableEffect(g, rows, selected, filters) {
        val icons = mutableMapOf<Pair<String,Boolean>,BitmapDescriptor>()
        fun redraw() {
            g.clear()
            val bounds = g.projection.visibleRegion.latLngBounds
            val camera = g.cameraPosition
            save(Camera(Coordinates(camera.target.latitude,camera.target.longitude),camera.zoom.toDouble()))
            val taken = mutableSetOf<Pair<Int,Int>>()
            val projection = g.projection
            val visible = rows.filter { bounds.contains(it.station.point.latLng()) }
                .sortedBy { if (it.station.id == selected) 0 else if (it.station.price(filters.fuel) != null) 1 else 2 }
            for ((station, _) in visible) {
                if (taken.size >= 160) break
                val point = station.point.latLng()
                val pixel = projection.toScreenLocation(point)
                if (!taken.add((pixel.x/(60*density)).toInt() to (pixel.y/(38*density)).toInt())) continue
                val active = station.id == selected
                val label = station.price(filters.fuel)?.priceLabel() ?: "•"
                val icon = icons.getOrPut(label to active) { priceIcon(label,active,density) }
                g.addMarker(MarkerOptions().position(point).anchor(.5f,.5f).icon(icon)
                    .zIndex(if (active) 2f else 1f).title(station.name))?.tag = station
            }
            filters.origin?.let {
                g.addCircle(CircleOptions().center(it.latLng()).radius(40.0)
                    .fillColor(0x883175ED.toInt()).strokeColor(Color.BLUE).strokeWidth(3f))
            }
        }
        g.setOnMarkerClickListener { choose(it.tag as? Station); true }
        g.setOnMapClickListener { choose(null) }
        g.setOnCameraIdleListener { redraw() }
        redraw()
        onDispose {
            g.setOnCameraIdleListener(null)
            g.setOnMarkerClickListener(null)
            g.setOnMapClickListener(null)
        }
    }
}
