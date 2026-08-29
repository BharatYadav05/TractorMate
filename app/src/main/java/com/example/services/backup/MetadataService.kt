package com.example.services.backup

import android.content.Context
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@JsonClass(generateAdapter = true)
data class BackupMetadata(
    val appVersion: String = "1.0.0",
    val backupVersion: Int = 1,
    val createdAt: String,
    val databaseSize: String,
    val encrypted: Boolean = true,
    val recordCounts: Map<String, Int>
)

object MetadataService {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(BackupMetadata::class.java)

    fun generateMetadata(dbFile: File, recordCounts: Map<String, Int>): BackupMetadata {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }
        val sizeInBytes = dbFile.length()
        val sizeStr = formatFileSize(sizeInBytes)

        return BackupMetadata(
            appVersion = "1.0.0",
            backupVersion = 1,
            createdAt = sdf.format(Date()),
            databaseSize = sizeStr,
            encrypted = true,
            recordCounts = recordCounts
        )
    }

    fun toJson(metadata: BackupMetadata): String {
        return adapter.toJson(metadata)
    }

    fun fromJson(json: String): BackupMetadata? {
        return try {
            adapter.fromJson(json)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, index.toDouble()), units[index])
    }
}
