package com.mahdiboybird.pasbantestrecorder.data

import android.content.Context
import android.location.Location
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import com.mahdiboybird.pasbantestrecorder.model.CheckpointRecord
import com.mahdiboybird.pasbantestrecorder.model.LocationData
import java.io.File
import java.io.FileNotFoundException
import java.lang.reflect.Type
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * مدیریت ذخیره‌سازی و خواندن فایل‌های JSON
 */
class StorageManager(private val context: Context) {
    
    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .registerTypeAdapter(LocationData::class.java, LocationDataSerializer())
        .registerTypeAdapter(CheckpointRecord::class.java, CheckpointRecordSerializer())
        .create()
    
    private val recordingsDir: File
        get() {
            val dir = File(context.filesDir, "recordings")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }
    
    /**
     * تولید نام فایل منحصربه‌فرد بر اساس timestamp
     */
    fun generateFilename(): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault())
            .format(Date())
        return "recording_$timestamp.json"
    }
    
    /**
     * دریافت مسیر کامل فایل
     */
    fun getFilePath(filename: String): String {
        return File(recordingsDir, filename).absolutePath
    }
    
    /**
     * لیست تمام فایل‌های ضبط‌شده
     */
    fun listRecordings(): List<FileRecordInfo> {
        val files = recordingsDir.listFiles { f -> f.extension == "json" } ?: emptyArray()
        return files.map { file ->
            FileRecordInfo(
                name = file.name,
                path = file.absolutePath,
                size = file.length(),
                lastModified = file.lastModified()
            )
        }.sortedByDescending { it.lastModified }
    }
    
    /**
     * ذخیرهٔ یک رکورد جدید به فایل (حالت append)
     */
    suspend fun appendRecord(filename: String, record: CheckpointRecord): Result<Unit> = 
        suspendCoroutine { continuation ->
            try {
                val file = File(recordingsDir, filename)
                
                // اگر فایل وجود ندارد، آرایه خالی ایجاد کن
                val existingRecords = if (file.exists()) {
                    readRecords(file.absolutePath).getOrNull() ?: emptyList()
                } else {
                    emptyList()
                }
                
                // اضافه کردن رکورد جدید
                val updatedRecords = existingRecords + record
                
                // نوشتن به فایل
                file.writeText(gson.toJson(updatedRecords))
                
                continuation.resume(Result.success(Unit))
            } catch (e: Exception) {
                continuation.resume(Result.failure(e))
            }
        }
    
    /**
     * خواندن تمام رکوردها از فایل
     */
    suspend fun readRecords(filePath: String): Result<List<CheckpointRecord>> = 
        suspendCoroutine { continuation ->
            try {
                val file = File(filePath)
                if (!file.exists()) {
                    continuation.resume(Result.failure(FileNotFoundException("File not found: $filePath")))
                    return@suspendCoroutine
                }
                
                val json = file.readText()
                if (json.isBlank()) {
                    continuation.resume(Result.success(emptyList()))
                    return@suspendCoroutine
                }
                
                val records = gson.fromJson(json, Array<CheckpointRecord>::class.java).toList()
                continuation.resume(Result.success(records))
            } catch (e: Exception) {
                continuation.resume(Result.failure(e))
            }
        }
    
    /**
     * حذف یک فایل ضبط
     */
    fun deleteRecording(filename: String): Boolean {
        val file = File(recordingsDir, filename)
        return file.delete()
    }
    
    /**
     * کپی کردن محتوای QR از کلیپ‌بورد یا ورودی دستی
     */
    fun extractQrContent(input: String): String {
        // پاک‌سازی URLها و استخراج محتوای اصلی
        return input.trim()
    }
}

/**
 * اطلاعات فایل برای نمایش در UI
 */
data class FileRecordInfo(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: Long
) {
    fun formattedSize(): String {
        return when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> "${size / 1024} KB"
            else -> "${size / (1024 * 1024)} MB"
        }
    }
    
    fun formattedDate(): String {
        return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
            .format(Date(lastModified))
    }
}

// Serializerهای سفارشی برای Gson
class LocationDataSerializer : JsonSerializer<LocationData>, JsonDeserializer<LocationData> {
    override fun serialize(src: LocationData, typeOfSrc: Type, context: JsonSerializationContext): JsonElement {
        val obj = com.google.gson.JsonObject()
        obj.addProperty("lat", src.lat)
        obj.addProperty("lon", src.lon)
        obj.addProperty("accuracy", src.accuracy)
        src.altitude?.let { obj.addProperty("altitude", it) }
        src.bearing?.let { obj.addProperty("bearing", it) }
        src.speed?.let { obj.addProperty("speed", it) }
        return obj
    }
    
    override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): LocationData {
        val obj = json.asJsonObject
        return LocationData(
            lat = obj.get("lat")?.asDouble ?: 0.0,
            lon = obj.get("lon")?.asDouble ?: 0.0,
            accuracy = obj.get("accuracy")?.asFloat ?: 0f,
            altitude = obj.get("altitude")?.asDouble,
            bearing = obj.get("bearing")?.asFloat,
            speed = obj.get("speed")?.asFloat
        )
    }
}

class CheckpointRecordSerializer : JsonSerializer<CheckpointRecord>, JsonDeserializer<CheckpointRecord> {
    override fun serialize(src: CheckpointRecord, typeOfSrc: Type, context: JsonSerializationContext): JsonElement {
        val obj = com.google.gson.JsonObject()
        obj.addProperty("order", src.order)
        obj.addProperty("timestamp", src.timestamp)
        obj.add("location", context.serialize(src.location))
        obj.addProperty("qrContent", src.qrContent)
        src.apiEndpoint?.let { obj.addProperty("apiEndpoint", it) }
        src.recordedAt.let { obj.addProperty("recordedAt", it) }
        return obj
    }
    
    override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): CheckpointRecord {
        val obj = json.asJsonObject
        return CheckpointRecord(
            order = obj.get("order")?.asInt ?: 0,
            timestamp = obj.get("timestamp")?.asString ?: "",
            location = context.deserialize(obj.get("location"), LocationData::class.java),
            qrContent = obj.get("qrContent")?.asString ?: "",
            apiEndpoint = obj.get("apiEndpoint")?.asString,
            recordedAt = obj.get("recordedAt")?.asLong ?: System.currentTimeMillis()
        )
    }
}
