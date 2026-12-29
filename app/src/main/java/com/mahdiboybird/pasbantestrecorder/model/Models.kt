package com.mahdiboybird.pasbantestrecorder.model

import java.io.Serializable

/**
 * مدل داده برای یک نقطهٔ بازرسی ضبط‌شده
 */
data class CheckpointRecord(
    val order: Int,
    val timestamp: String,
    val location: LocationData,
    val qrContent: String,
    val apiEndpoint: String? = null,
    val apiRequest: Map<String, Any>? = null,
    val apiResponse: Map<String, Any>? = null,
    val recordedAt: Long = System.currentTimeMillis()
) : Serializable

/**
 * مدل داده برای اطلاعات موقعیت جغرافیایی
 */
data class LocationData(
    val lat: Double,
    val lon: Double,
    val accuracy: Float,
    val altitude: Double? = null,
    val bearing: Float? = null,
    val speed: Float? = null
) : Serializable

/**
 * وضعیت فعلی برنامه (ضبط یا پخش)
 */
enum class AppMode {
    IDLE,
    RECORDING,
    PLAYBACK
}

/**
 * تنظیمات پخش
 */
data class PlaybackConfig(
    val filePath: String,
    val intervalMinutes: Int = 50,
    val loopEnabled: Boolean = true,
    val startIndex: Int = 0
)

/**
 * وضعیت سرویس پس‌زمینه
 */
data class ServiceStatus(
    val isRunning: Boolean,
    val mode: AppMode,
    val currentCheckpointIndex: Int? = null,
    val totalCheckpoints: Int? = null,
    val nextExecutionTime: Long? = null,
    val lastError: String? = null
)
