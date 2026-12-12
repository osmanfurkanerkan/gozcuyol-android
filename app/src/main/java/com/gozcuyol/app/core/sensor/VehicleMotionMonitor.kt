package com.gozcuyol.app.core.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.gozcuyol.app.domain.model.MotionSample
import kotlin.math.sqrt

data class MotionReading(
    val sample: MotionSample,
    val latitude: Double?,
    val longitude: Double?
)

/**
 * 50 Hz ivmeölçer + jiroskop + GPS hız/konum sensör füzyonu toplayıcısı.
 * Google Play Services bağımlılığı olmadan tüm Android cihazlarda %100 internetsiz çalışır.
 */
class VehicleMotionMonitor(
    context: Context,
    private val onReading: (MotionReading) -> Unit
) : SensorEventListener, LocationListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private var isRunning = false
    @Volatile
    private var latestAngularSpeedRad: Float = 0f
    @Volatile
    private var latestSpeedKmh: Float? = null
    @Volatile
    private var latestHasValidGps: Boolean = false
    @Volatile
    private var latestLat: Double? = null
    @Volatile
    private var latestLng: Double? = null

    private var lastEmitMs: Long = 0L

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRunning) return
        isRunning = true

        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { accel ->
            sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { gyro ->
            sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
        }

        if (hasLocationPermission()) {
            try {
                locationManager?.let { lm ->
                    val lastGps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    if (lastGps != null) {
                        updateLocation(lastGps)
                    }
                    if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        lm.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            2_000L,
                            2f,
                            this,
                            Looper.getMainLooper()
                        )
                    }
                    if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        lm.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER,
                            4_000L,
                            5f,
                            this,
                            Looper.getMainLooper()
                        )
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Throwable) {
        }
        try {
            locationManager?.removeUpdates(this)
        } catch (_: Throwable) {
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val wx = event.values[0]
                val wy = event.values[1]
                val wz = event.values[2]
                latestAngularSpeedRad = sqrt(wx * wx + wy * wy + wz * wz)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val now = SystemClock.uptimeMillis()
                // En fazla ~50 Hz (20 ms) frekansında yayınla
                if (now - lastEmitMs < 20L) return
                lastEmitMs = now

                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val gForce = sqrt(ax * ax + ay * ay + az * az) / GRAVITY_EARTH

                onReading(
                    MotionReading(
                        sample = MotionSample(
                            timestampMs = now,
                            gForce = gForce,
                            angularSpeedRadPerSec = latestAngularSpeedRad,
                            speedKmh = latestSpeedKmh,
                            hasValidGps = latestHasValidGps
                        ),
                        latitude = latestLat,
                        longitude = latestLng
                    )
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onLocationChanged(location: Location) {
        updateLocation(location)
    }

    private fun updateLocation(location: Location) {
        latestLat = location.latitude
        latestLng = location.longitude
        latestHasValidGps = !location.hasAccuracy() || location.accuracy <= 35f
        latestSpeedKmh = if (location.hasSpeed()) {
            (location.speed * 3.6f).coerceAtLeast(0f)
        } else {
            latestSpeedKmh ?: 0f
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    companion object {
        private const val GRAVITY_EARTH = 9.80665f
    }
}
