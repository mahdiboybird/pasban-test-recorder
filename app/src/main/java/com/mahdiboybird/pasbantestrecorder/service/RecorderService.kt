package com.mahdiboybird.pasbantestrecorder.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mahdiboybird.pasbantestrecorder.MainActivity
import com.mahdiboybird.pasbantestrecorder.R
import com.mahdiboybird.pasbantestrecorder.data.LocationManager
import com.mahdiboybird.pasbantestrecorder.data.StorageManager
import com.mahdiboybird.pasbantestrecorder.model.AppMode
import com.mahdiboybird.pasbantestrecorder.model.CheckpointRecord
import com.mahdiboybird.pasbantestrecorder.model.PlaybackConfig
import com.mahdiboybird.pasbantestrecorder.model.ServiceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * سرویس اصلی برای مدیریت ضبط و پخش
 */
class RecorderService : Service() {
    
    companion object {
        const val CHANNEL_ID = "recorder_service_channel"
        const val NOTIFICATION_ID = 1001
        
        const val ACTION_START_RECORDING = "com.mahdiboybird.pasbantestrecorder.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.mahdiboybird.pasbantestrecorder.STOP_RECORDING"
        const val ACTION_START_PLAYBACK = "com.mahdiboybird.pasbantestrecorder.START_PLAYBACK"
        const val ACTION_STOP_PLAYBACK = "com.mahdiboybird.pasbantestrecorder.STOP_PLAYBACK"
        
        private var instance: RecorderService? = null
        
        fun isRunning(): Boolean = instance != null
        
        fun startRecording(context: Context, filename: String? = null) {
            Intent(context, RecorderService::class.java).apply {
                action = ACTION_START_RECORDING
                putExtra("filename", filename)
                context.startForegroundService(this)
            }
        }
        
        fun stopRecording(context: Context) {
            Intent(context, RecorderService::class.java).apply {
                action = ACTION_STOP_RECORDING
                context.startForegroundService(this)
            }
        }
        
        fun startPlayback(context: Context, filePath: String, intervalMinutes: Int = 50) {
            Intent(context, RecorderService::class.java).apply {
                action = ACTION_START_PLAYBACK
                putExtra("filePath", filePath)
                putExtra("intervalMinutes", intervalMinutes)
                context.startForegroundService(this)
            }
        }
        
        fun stopPlayback(context: Context) {
            Intent(context, RecorderService::class.java).apply {
                action = ACTION_STOP_PLAYBACK
                context.startForegroundService(this)
            }
        }
    }
    
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    // نکته حیاتی: این‌ها باید lazy باشند!
    // اگر در constructor مقداردهی شوند، Context سرویس هنوز attach نشده
    // و getFusedLocationProviderClient باعث NPE می‌شود
    private val locationManager by lazy { LocationManager(applicationContext) }
    private val storageManager by lazy { StorageManager(applicationContext) }
    
    // State برای وضعیت سرویس
    private val _status = MutableStateFlow(
        ServiceStatus(
            isRunning = false,
            mode = AppMode.IDLE
        )
    )
    val status: StateFlow<ServiceStatus> = _status.asStateFlow()
    
    // متغیرهای حالت ضبط
    private var currentFilename: String? = null
    private var locationUpdateJob: kotlinx.coroutines.Job? = null
    
    // متغیرهای حالت پخش
    private var playbackJob: kotlinx.coroutines.Job? = null
    private var playbackConfig: PlaybackConfig? = null
    private var checkpointRecords: List<CheckpointRecord> = emptyList()
    private var currentPlaybackIndex: Int = 0
    
    // Binder برای ارتباط با Activity
    private val binder = LocalBinder()
    
    inner class LocalBinder : Binder() {
        fun getService(): RecorderService = this@RecorderService
    }
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
    }
    
    override fun onBind(intent: Intent?): IBinder = binder
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RECORDING -> startRecording(intent.getStringExtra("filename"))
            ACTION_STOP_RECORDING -> stopRecording()
            ACTION_START_PLAYBACK -> startPlayback(intent.getStringExtra("filePath"), intent.getIntExtra("intervalMinutes", 50))
            ACTION_STOP_PLAYBACK -> stopPlayback()
        }
        return START_STICKY
    }
    
    override fun onDestroy() {
        super.onDestroy()
        instance = null
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }
    
    // ==================== RECORDING MODE ====================
    
    @SuppressLint("NewApi")
    private fun startRecording(filename: String?) {
        if (_status.value.mode == AppMode.RECORDING) return
        
        currentFilename = filename ?: storageManager.generateFilename()
        
        serviceScope.launch {
            try {
                // آپدیت وضعیت
                _status.value = ServiceStatus(
                    isRunning = true,
                    mode = AppMode.RECORDING
                )
                
                // شروع نوتیفیکیشن foreground
                startForeground(NOTIFICATION_ID, createNotification("در حال ضبط...", "ضبط موقعیت‌ها فعال است"))
                
                // دریافت لوکیشن به صورت مداوم
                locationUpdateJob = launch {
                    locationManager.getLocationUpdates(3000).collect { location ->
                        // اینجا می‌توانیم لاگ بگیریم یا UI رو آپدیت کنیم
                        // QR کد توسط کاربر اسکن می‌شود و جداگانه ثبت می‌شود
                    }
                }
                
            } catch (e: Exception) {
                _status.value = _status.value.copy(lastError = e.message)
                stopRecording()
            }
        }
    }
    
    /**
     * ثبت یک رکورد جدید (وقتی کاربر QR اسکن کرد)
     */
    fun recordCheckpoint(qrContent: String, apiEndpoint: String? = null, apiRequest: Map<String, Any>? = null) {
        if (_status.value.mode != AppMode.RECORDING || currentFilename == null) return
        
        serviceScope.launch {
            val locationResult = locationManager.getCurrentLocation()
            if (locationResult.isSuccess) {
                val record = CheckpointRecord(
                    order = (_status.value.currentCheckpointIndex ?: -1) + 1,
                    timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.getDefault())
                        .format(Date()),
                    location = locationResult.getOrNull()!!,
                    qrContent = qrContent,
                    apiEndpoint = apiEndpoint,
                    apiRequest = apiRequest
                )
                
                storageManager.appendRecord(currentFilename!!, record)
                
                _status.value = _status.value.copy(
                    currentCheckpointIndex = record.order
                )
            } else {
                _status.value = _status.value.copy(lastError = "خطا در دریافت موقعیت: ${locationResult.exceptionOrNull()?.message}")
            }
        }
    }
    
    private fun stopRecording() {
        locationUpdateJob?.cancel()
        locationUpdateJob = null
        
        _status.value = ServiceStatus(
            isRunning = false,
            mode = AppMode.IDLE,
            currentCheckpointIndex = _status.value.currentCheckpointIndex
        )
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    // ==================== PLAYBACK MODE ====================
    
    private fun startPlayback(filePath: String?, intervalMinutes: Int) {
        if (_status.value.mode == AppMode.PLAYBACK || filePath == null) return
        
        serviceScope.launch {
            try {
                // خواندن فایل JSON
                val recordsResult = storageManager.readRecords(filePath)
                if (recordsResult.isFailure) {
                    _status.value = _status.value.copy(lastError = "خطا در خواندن فایل: ${recordsResult.exceptionOrNull()?.message}")
                    return@launch
                }
                
                checkpointRecords = recordsResult.getOrNull()!!
                if (checkpointRecords.isEmpty()) {
                    _status.value = _status.value.copy(lastError = "فایل خالی است")
                    return@launch
                }
                
                playbackConfig = PlaybackConfig(
                    filePath = filePath,
                    intervalMinutes = intervalMinutes,
                    loopEnabled = true,
                    startIndex = 0
                )
                
                currentPlaybackIndex = 0
                
                // آپدیت وضعیت
                _status.value = ServiceStatus(
                    isRunning = true,
                    mode = AppMode.PLAYBACK,
                    totalCheckpoints = checkpointRecords.size,
                    currentCheckpointIndex = 0,
                    nextExecutionTime = System.currentTimeMillis()
                )
                
                // شروع نوتیفیکیشن foreground
                startForeground(NOTIFICATION_ID, createNotification("در حال پخش...", "پخش خودکار فعال است"))
                
                // شروع حلقه پخش
                startPlaybackLoop(intervalMinutes * 60 * 1000L)
                
            } catch (e: Exception) {
                _status.value = _status.value.copy(lastError = e.message)
                stopPlayback()
            }
        }
    }
    
    @SuppressLint("MissingPermission")
    private fun startPlaybackLoop(intervalMs: Long) {
        playbackJob = serviceScope.launch {
            while (playbackJob?.isActive == true && playbackConfig != null) {
                if (currentPlaybackIndex < checkpointRecords.size) {
                    val record = checkpointRecords[currentPlaybackIndex]
                    
                    try {
                        // ست کردن لوکیشن فیک
                        val mockResult = locationManager.setMockLocation(record.location)
                        if (mockResult.isFailure) {
                            _status.value = _status.value.copy(
                                lastError = "خطا در ست کردن mock location: ${mockResult.exceptionOrNull()?.message}"
                            )
                        }
                        
                        // اینجا می‌توانیم API request رو هم تکرار کنیم (اگر ضبط شده باشد)
                        // TODO: ارسال درخواست API به سرور پاسبان
                        
                        // آپدیت وضعیت
                        _status.value = _status.value.copy(
                            currentCheckpointIndex = currentPlaybackIndex + 1
                        )
                        
                        // آماده‌سازی برای نقطه بعدی
                        currentPlaybackIndex++
                        
                        // محاسبه زمان اجرای بعدی
                        _status.value = _status.value.copy(
                            nextExecutionTime = System.currentTimeMillis() + intervalMs
                        )
                        
                    } catch (e: Exception) {
                        _status.value = _status.value.copy(lastError = e.message)
                    }
                } else {
                    // پایان چرخه
                    if (playbackConfig?.loopEnabled == true) {
                        currentPlaybackIndex = 0
                        // ادامه حلقه
                    } else {
                        stopPlayback()
                        break
                    }
                }
                
                // انتظار تا زمان بعدی
                delay(intervalMs)
            }
        }
    }
    
    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        playbackConfig = null
        checkpointRecords = emptyList()
        currentPlaybackIndex = 0
        
        serviceScope.launch {
            locationManager.disableMockMode()
        }
        
        _status.value = ServiceStatus(
            isRunning = false,
            mode = AppMode.IDLE
        )
        
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    
    // ==================== NOTIFICATION ====================
    
    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "سرویس ضبط و پخش",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "نمایش وضعیت سرویس پس‌زمینه"
        }
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
    
    private fun createNotification(title: String, message: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}
