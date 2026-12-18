package com.enoogo.tapstamp.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class EntryLocation(val latitude: Double, val longitude: Double, val accuracyMeters: Double?)

fun Context.locationGranted() = listOf(
    Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION,
).any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

class EntryLocator(private val context: Context) {
    /** One foreground request only. Race available providers and cancel the rest on completion. */
    @SuppressLint("MissingPermission")
    suspend fun current(): EntryLocation? {
        if (!context.locationGranted()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val enabled = manager.getProviders(true).filter {
            it == "fused" || it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER
        }
        if (enabled.isEmpty()) return null
        val signals = mutableListOf<CancellationSignal>()
        return try {
            withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { continuation ->
                    var remaining = enabled.size
                    val main = ContextCompat.getMainExecutor(context)
                    for (provider in enabled) {
                        if (!continuation.isActive) break
                        val signal = CancellationSignal()
                        signals.add(signal)
                        try {
                            LocationManagerCompat.getCurrentLocation(manager, provider, signal, main) { fix ->
                                if (!continuation.isActive) return@getCurrentLocation
                                remaining--
                                val age = fix?.let { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos }
                                if (fix != null && age != null && age in 0..15_000_000_000L) {
                                    continuation.resume(
                                        EntryLocation(fix.latitude, fix.longitude, fix.accuracy.toDouble().takeIf { fix.hasAccuracy() }),
                                    )
                                } else if (remaining == 0) continuation.resume(null)
                            }
                        } catch (_: RuntimeException) {
                            // A provider may disappear or access may be revoked between checks.
                            if (--remaining == 0 && continuation.isActive) continuation.resume(null)
                        }
                    }
                }
            }
        } finally {
            signals.forEach { it.cancel() }
        }
    }
}
