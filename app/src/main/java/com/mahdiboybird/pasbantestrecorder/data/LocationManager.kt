package com.mahdiboybird.pasbantestrecorder.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.mahdiboybird.pasbantestrecorder.model.LocationData
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * مدیریت دریافت و ست کردن موقعیت جغرافیایی
 */
class LocationManager(context: Context) {
    
    // از applicationContext استفاده می‌کنیم تا حتی اگر context سرویس/اکتیویتی
    // در لحظه ساخت کامل attach نشده باشد، مشکلی پیش نیاید
    private val appContext: Context = context.applicationContext ?: context
    
    private val fusedLocationClient: FusedLocationProviderClient = 
        LocationServices.getFusedLocationProviderClient(appContext)
    
    /**
     * دریافت لوکیشن فعلی (یک‌بار)
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Result<LocationData> = suspendCoroutine { continuation ->
        try {
            fusedLocationClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        continuation.resume(
                            Result.success(
                                LocationData(
                                    lat = location.latitude,
                                    lon = location.longitude,
                                    accuracy = location.accuracy,
                                    altitude = location.altitude.takeIf { it != 0.0 },
                                    bearing = location.bearing.takeIf { it != 0f },
                                    speed = location.speed.takeIf { it != 0f }
                                )
                            )
                        )
                    } else {
                        continuation.resume(Result.failure(Exception("Location is null")))
                    }
                }
                .addOnFailureListener { e ->
                    continuation.resume(Result.failure(e))
                }
        } catch (e: SecurityException) {
            continuation.resume(Result.failure(SecurityException("Location permission not granted")))
        }
    }
    
    /**
     * جریان دریافت لوکیشن به صورت مداوم (برای حالت ضبط)
     */
    @SuppressLint("MissingPermission")
    fun getLocationUpdates(intervalMs: Long = 5000): Flow<LocationData> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs).apply {
            setMinUpdateIntervalMillis(intervalMs / 2)
            setWaitForAccurateLocation(false)
        }.build()
        
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    trySend(
                        LocationData(
                            lat = location.latitude,
                            lon = location.longitude,
                            accuracy = location.accuracy,
                            altitude = location.altitude.takeIf { it != 0.0 },
                            bearing = location.bearing.takeIf { it != 0f },
                            speed = location.speed.takeIf { it != 0f }
                        )
                    )
                }
            }
        }
        
        try {
            fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }
        
        awaitClose {
            fusedLocationClient.removeLocationUpdates(callback)
        }
    }
    
    /**
     * ست کردن لوکیشن فیک (برای حالت پخش)
     * نیاز دارد که اپ به عنوان Mock Location app انتخاب شده باشد
     */
    @SuppressLint("MissingPermission")
    suspend fun setMockLocation(location: LocationData): Result<Unit> = suspendCoroutine { continuation ->
        try {
            // ساخت لوکیشن جعلی
            val mockLocation = Location("mock").apply {
                latitude = location.lat
                longitude = location.lon
                accuracy = location.accuracy
                location.altitude?.let { altitude = it }
                location.bearing?.let { bearing = it }
                location.speed?.let { speed = it }
                time = System.currentTimeMillis()
            }
            
            // استفاده از API داخلی برای ست کردن mock location
            // نکته: این فقط کار می‌کند اگر اپ در Developer Options به عنوان Mock Location app انتخاب شده باشد
            fusedLocationClient.setMockMode(true)
                .addOnSuccessListener {
                    fusedLocationClient.setMockLocation(mockLocation)
                        .addOnSuccessListener {
                            continuation.resume(Result.success(Unit))
                        }
                        .addOnFailureListener { e ->
                            continuation.resume(Result.failure(e))
                        }
                }
                .addOnFailureListener { e ->
                    continuation.resume(Result.failure(e))
                }
        } catch (e: Exception) {
            continuation.resume(Result.failure(e))
        }
    }
    
    /**
     * غیرفعال کردن حالت mock
     */
    suspend fun disableMockMode(): Result<Unit> = suspendCoroutine { continuation ->
        try {
            fusedLocationClient.setMockMode(false)
                .addOnSuccessListener {
                    continuation.resume(Result.success(Unit))
                }
                .addOnFailureListener { e ->
                    continuation.resume(Result.failure(e))
                }
        } catch (e: Exception) {
            continuation.resume(Result.failure(e))
        }
    }
    
    /**
     * بررسی دسترسی‌های لازم
     */
    fun hasLocationPermission(): Boolean {
        return android.Manifest.permission.ACCESS_FINE_LOCATION.let { perm ->
            appContext.checkPermission(
                perm,
                android.os.Process.myPid(),
                android.os.Process.myUid()
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }
}
