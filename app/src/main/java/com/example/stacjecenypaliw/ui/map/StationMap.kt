package com.example.stacjecenypaliw.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.layout.fillMaxSize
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
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

// Wektorowe kafle i style: OpenFreeMap (dane OpenStreetMap, schemat OpenMapTiles), bez klucza API.
// Opis źródeł pokazuje przycisk „i” na mapie, MapLibre dodaje go automatycznie.
private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

private const val STATIONS = "stations-src"
private const val POSITION = "position-src"
private const val ROUTE = "route-src"

// Poprzednia mapa miała kafle 256 px, MapLibre 512 px, więc poziom przybliżenia jest o 1 mniejszy.
private const val ZOOM_SHIFT = 1.0

private class Palette(val primary: Int, val onPrimary: Int, val surface: Int, val onSurface: Int)

@Composable
fun StationMap(
    rows: List<StationResult>,
    filters: Filters,
    selected: String?,
    initial: Camera,
    focus: Camera?,
    onFocused: () -> Unit,
    route: Route?,
    fitRoute: Boolean,
    onRouteFitted: () -> Unit,
    onCamera: (Camera) -> Unit,
    onSelect: (Station?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val density = context.resources.displayMetrics.density
    val currentRows by rememberUpdatedState(rows)
    val select by rememberUpdatedState(onSelect)
    val save by rememberUpdatedState(onCamera)

    val view = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context).apply {
            contentDescription = "Mapa stacji. Wybierz widok listy, aby przeglądać wszystkie wyniki."
        }
    }
    var map by remember(view) { mutableStateOf<MapLibreMap?>(null) }
    var style by remember(view) { mutableStateOf<Style?>(null) }

    DisposableEffect(view, owner) {
        var started = false
        var resumed = false
        var created = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> if (!created) { created = true; view.onCreate(null) }
                Lifecycle.Event.ON_START -> if (!started) { started = true; view.onStart() }
                Lifecycle.Event.ON_RESUME -> if (!resumed) { resumed = true; view.onResume() }
                Lifecycle.Event.ON_PAUSE -> if (resumed) { resumed = false; view.onPause() }
                Lifecycle.Event.ON_STOP -> if (started) { started = false; view.onStop() }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            map?.cameraPosition?.let { cam ->
                cam.target?.let { save(Camera(Coordinates(it.latitude, it.longitude), cam.zoom + ZOOM_SHIFT)) }
            }
            if (resumed) view.onPause()
            if (started) view.onStop()
            if (created) view.onDestroy()
        }
    }

    LaunchedEffect(view) {
        view.getMapAsync { m ->
            m.uiSettings.apply {
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                isCompassEnabled = false
            }
            m.setMinZoomPreference(4.0)
            m.setMaxZoomPreference(18.5)
            m.cameraPosition = CameraPosition.Builder()
                .target(LatLng(initial.center.lat, initial.center.lon))
                .zoom(initial.zoom - ZOOM_SHIFT)
                .build()
            // Bez tego aplikacja nie znałaby widoku ustawionego palcami.
            m.addOnCameraIdleListener {
                val cam = m.cameraPosition
                cam.target?.let { save(Camera(Coordinates(it.latitude, it.longitude), cam.zoom + ZOOM_SHIFT)) }
            }
            m.addOnMapClickListener { point ->
                val screen = m.projection.toScreenLocation(point)
                val r = 22f * density
                val hits = m.queryRenderedFeatures(
                    RectF(screen.x - r, screen.y - r, screen.x + r, screen.y + r), "selected", "stations"
                ).mapNotNull { it.getStringProperty("id") }.toSet()
                // Gdy w zasięgu palca jest kilka stacji, wybieramy najbliższą miejsca dotknięcia.
                val touched = Coordinates(point.latitude, point.longitude)
                select(currentRows.filter { it.station.id in hits }
                    .minByOrNull { it.station.point.distanceKm(touched) }?.station)
                true
            }
            map = m
        }
    }

    // Styl wczytuje się od nowa przy zmianie motywu, wtedy warstwy trzeba dodać ponownie.
    LaunchedEffect(map, dark) {
        val m = map ?: return@LaunchedEffect
        style = null
        m.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { loaded ->
            loaded.addSource(GeoJsonSource(STATIONS, FeatureCollection.fromFeatures(emptyList<Feature>())))
            loaded.addSource(GeoJsonSource(POSITION, FeatureCollection.fromFeatures(emptyList<Feature>())))
            loaded.addSource(GeoJsonSource(ROUTE, FeatureCollection.fromFeatures(emptyList<Feature>())))
            // Trasa leży pod znacznikami: biała obwódka i niebieska linia.
            for ((id, color, width) in listOf(
                Triple("route-edge", Color.WHITE, 9f), Triple("route-line", Color.rgb(27, 105, 220), 5.5f)
            )) loaded.addLayer(
                LineLayer(id, ROUTE).withProperties(
                    PropertyFactory.lineColor(color),
                    PropertyFactory.lineWidth(width),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                )
            )
            // Pierwszeństwo przy nakładaniu mają zaznaczona stacja, potem znaczniki z ceną.
            loaded.addLayer(
                SymbolLayer("stations", STATIONS).withProperties(
                    PropertyFactory.iconImage(Expression.get("icon")),
                    PropertyFactory.iconAllowOverlap(false),
                    PropertyFactory.iconIgnorePlacement(false),
                    PropertyFactory.iconPadding(3f),
                    PropertyFactory.symbolSortKey(Expression.get("rank"))
                ).withFilter(Expression.eq(Expression.get("sel"), Expression.literal(0)))
            )
            loaded.addLayer(
                SymbolLayer("selected", STATIONS).withProperties(
                    PropertyFactory.iconImage(Expression.get("icon")),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true)
                ).withFilter(Expression.eq(Expression.get("sel"), Expression.literal(1)))
            )
            loaded.addLayer(
                CircleLayer("position", POSITION).withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor(Color.rgb(27, 105, 220)),
                    PropertyFactory.circleStrokeColor(Color.WHITE),
                    PropertyFactory.circleStrokeWidth(2.5f)
                )
            )
            style = loaded
        }
    }

    LaunchedEffect(focus, map) {
        val m = map
        if (focus != null && m != null) {
            m.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(focus.center.lat, focus.center.lon), focus.zoom - ZOOM_SHIFT
                )
            )
            onFocused()
        }
    }

    LaunchedEffect(style, route) {
        val line = route?.path?.points?.map { Point.fromLngLat(it.lon, it.lat) }
        style?.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(
            FeatureCollection.fromFeatures(line?.let { listOf(Feature.fromGeometry(LineString.fromLngLats(it))) }.orEmpty())
        )
    }

    // Jednorazowo pokazujemy całą trasę, z miejscem na wyszukiwarkę u góry.
    LaunchedEffect(route, fitRoute, map) {
        val m = map
        val points = route?.path?.points
        if (fitRoute && m != null && points != null) {
            while (view.width == 0 || view.height == 0) withFrameNanos { }
            val side = minOf((36 * density).toInt(), view.width / 6)
            val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.lat, it.lon) }).build()
            m.animateCamera(CameraUpdateFactory.newLatLngBounds(
                bounds, side, minOf((130 * density).toInt(), view.height / 3), side, minOf((36 * density).toInt(), view.height / 6)
            ), 700)
            onRouteFitted()
        }
    }

    // Nazwy ikon dodanych do bieżącego stylu. Po zmianie motywu zaczynamy od nowa.
    val icons = remember(style) { HashSet<String>() }
    val palette = Palette(scheme.primary.toArgb(), scheme.onPrimary.toArgb(), scheme.surface.toArgb(), scheme.onSurface.toArgb())
    LaunchedEffect(style, rows, filters.fuel, selected, filters.origin, palette.primary, palette.surface) {
        val loaded = style ?: return@LaunchedEffect
        val features = ArrayList<Feature>(rows.size)
        for (row in rows) {
            val station = row.station
            val label = station.price(filters.fuel)?.priceLabel()
            val isSelected = station.id == selected
            val icon = "pin:" + (label ?: if (isSelected) "-" else "") + ":" + isSelected +
                ":" + palette.primary + ":" + palette.surface
            if (icons.add(icon)) loaded.addImage(icon, pin(density, label, isSelected, palette))
            features += Feature.fromGeometry(Point.fromLngLat(station.point.lon, station.point.lat)).apply {
                addStringProperty("id", station.id)
                addStringProperty("icon", icon)
                addNumberProperty("rank", if (isSelected) 0 else if (label != null) 1 else 2)
                addNumberProperty("sel", if (isSelected) 1 else 0)
            }
        }
        loaded.getSourceAs<GeoJsonSource>(STATIONS)?.setGeoJson(FeatureCollection.fromFeatures(features))
        val here = filters.origin?.let {
            listOf(Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)))
        }.orEmpty()
        loaded.getSourceAs<GeoJsonSource>(POSITION)?.setGeoJson(FeatureCollection.fromFeatures(here))
    }

    AndroidView(factory = { view }, modifier = modifier.fillMaxSize())
}

// Znacznik: pigułka z ceną albo mała kropka, gdy stacja nie ma ceny wybranego paliwa.
private fun pin(density: Float, label: String?, selected: Boolean, c: Palette): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 13f * density
    }
    val text = label ?: if (selected) "—" else null
    val halfW = if (text == null) 6 * density else paint.measureText(text) / 2 + 11 * density
    val halfH = if (text == null) 6 * density else 15 * density
    val margin = 4 * density
    val bitmap = Bitmap.createBitmap(
        ((halfW + margin) * 2).toInt() + 1, ((halfH + margin) * 2).toInt() + 1, Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    val cx = bitmap.width / 2f
    val cy = bitmap.height / 2f
    val box = RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    paint.color = Color.argb(55, 0, 0, 0)
    canvas.drawRoundRect(box.left, box.top + 2 * density, box.right, box.bottom + 2 * density, halfH, halfH, paint)
    paint.color = if (selected) c.surface else c.primary
    canvas.drawRoundRect(box, halfH, halfH, paint)
    box.inset(1.5f * density, 1.5f * density)
    paint.color = if (selected) c.primary else c.surface
    canvas.drawRoundRect(box, halfH, halfH, paint)
    if (text != null) {
        paint.color = if (selected) c.onPrimary else c.onSurface
        canvas.drawText(text, cx, cy - (paint.ascent() + paint.descent()) / 2, paint)
    }
    return bitmap
}
