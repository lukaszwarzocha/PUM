package com.example.stacjecenypaliw.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class LocationProvider(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun locate(): Coordinates? {
        val service = manager ?: return null
        val precise = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        if (!precise && !granted(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        val providers = listOfNotNull(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER.takeIf { precise }
        ).filter { runCatching { service.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) return null
        return withTimeoutOrNull(15_000L) {
            suspendCancellableCoroutine { continuation ->
                val signals = providers.map { CancellationSignal() }
                fun stop() = signals.forEach { it.cancel() }
                continuation.invokeOnCancellation { stop() }
                var waiting = providers.size
                fun finish(point: Coordinates?) {
                    waiting--
                    if (continuation.isActive && (waiting == 0 || point != null)) {
                        stop()
                        continuation.resumeWith(Result.success(point))
                    }
                }
                providers.forEachIndexed { index, provider ->
                    if (continuation.isActive) {
                        try {
                            LocationManagerCompat.getCurrentLocation(
                                service, provider, signals[index], ContextCompat.getMainExecutor(context)
                            ) { location ->
                                finish(location?.let { Coordinates(it.latitude, it.longitude) })
                            }
                        } catch (_: SecurityException) {
                            finish(null)
                        } catch (_: IllegalArgumentException) {
                            finish(null)
                        }
                    }
                }
            }
        }
    }
}
