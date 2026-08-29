package com.example.services.backup

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.AppRepository
import androidx.sqlite.db.SimpleSQLiteQuery
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BackupService {

    private const val FOLDER_NAME = "TractorMate_Backup"

    suspend fun performBackup(context: Context, repository: AppRepository): Result<String> = withContext(Dispatchers.IO) {
        val driveService = GoogleDriveService(context)
        
        if (!driveService.isUserSignedInAndAuthorized()) {
            return@withContext Result.failure(Exception("User not signed in or Google Drive permission not granted"))
        }

        try {
            // 1. Force a full checkpoint on the database to flush WAL log changes into the main SQLite db file
            try {
                val database = AppDatabase.getDatabase(context)
                savePreferencesToDatabase(context, database)
                database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { cursor ->
                    cursor.moveToFirst()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Proceed anyway, might succeed
            }

            // 3. Fetch the local SQLite database file
            val dbFile = context.getDatabasePath("tractor_manager_database")
            if (!dbFile.exists()) {
                return@withContext Result.failure(Exception("Database file not found"))
            }

            // 4. Encrypt the database file to a temporary file
            val tempEncryptedDb = File.createTempFile("backup_temp", ".db.enc", context.cacheDir)
            val encryptionSuccess = EncryptionService.encryptFile(dbFile, tempEncryptedDb)
            if (!encryptionSuccess) {
                return@withContext Result.failure(Exception("Encryption failed"))
            }

            // 5. Gather record counts from SQLite database using active repository
            val recordCounts = mapOf(
                "farmers" to repository.getAllFarmersRaw().size,
                "fields" to repository.getAllFieldsRaw().size,
                "workEntries" to repository.getAllWorkEntriesRaw().size,
                "payments" to repository.getAllPaymentsRaw().size,
                "expenses" to repository.getAllExpensesRaw().size,
                "tractors" to repository.getAllTractorsRaw().size
            )

            // 6. Generate metadata
            val metadata = MetadataService.generateMetadata(dbFile, recordCounts)
            val metadataJson = MetadataService.toJson(metadata)

            // 7. Get or create target backup folder in Google Drive
            val folderId = driveService.getOrCreateFolder(FOLDER_NAME)
                ?: return@withContext Result.failure(Exception("Failed to locate or create Google Drive folder '$FOLDER_NAME'"))

            // 8. Upload latest snapshot 'latest.db.enc'
            val latestUploadId = driveService.uploadBackupFile(
                tempEncryptedDb,
                "latest.db.enc",
                folderId,
                metadataJson
            )

            // 9. Upload timestamped snapshot 'backup_yyyy-MM-dd_HH-mm.db.enc'
            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.getDefault()).format(Date())
            val timestampedFileName = "backup_$timestamp.db.enc"
            val timestampedUploadId = driveService.uploadBackupFile(
                tempEncryptedDb,
                timestampedFileName,
                folderId,
                metadataJson
            )

            // 10. Upload metadata.json
            driveService.uploadMetadataJson(metadataJson, folderId)

            // 11. Clean up old backups (keep only 3 latest timestamped backups)
            driveService.cleanUpOldBackups(folderId)

            // 12. Clean up local temporary encrypted file
            try {
                tempEncryptedDb.delete()
            } catch (ex: Exception) {
                // Ignore
            }

            if (latestUploadId != null && timestampedUploadId != null) {
                Result.success(timestampedFileName)
            } else {
                Result.failure(Exception("Google Drive upload failed"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    fun savePreferencesToDatabase(context: Context, database: AppDatabase) {
        try {
            val sdb = database.openHelper.writableDatabase
            sdb.execSQL("CREATE TABLE IF NOT EXISTS app_preferences (pref_key TEXT PRIMARY KEY, pref_val TEXT)")
            sdb.execSQL("DELETE FROM app_preferences WHERE pref_key = 'security_pin'")
            sdb.execSQL("DELETE FROM app_preferences WHERE pref_key = 'local_backup_folder_uri'")
            val prefs = context.getSharedPreferences("tractor_prefs", Context.MODE_PRIVATE)
            val preferencesToSave = mapOf(
                "user_name" to (prefs.getString("user_name", "") ?: ""),
                "tractor_name" to (prefs.getString("tractor_name", "") ?: ""),
                "default_rate_cultivator" to prefs.getFloat("default_rate_cultivator", 0f).toString(),
                "default_rate_rotavator" to prefs.getFloat("default_rate_rotavator", 0f).toString(),
                "onboarding_completed" to "true",
                "registration_time" to prefs.getLong("registration_time", 0L).toString(),
                "auto_backup_enabled" to prefs.getBoolean("auto_backup_enabled", true).toString(),
                "local_auto_backup_enabled" to prefs.getBoolean("local_auto_backup_enabled", true).toString(),
                "wifi_only_enabled" to prefs.getBoolean("wifi_only_enabled", false).toString()
            )
            preferencesToSave.forEach { (key, valStr) ->
                sdb.execSQL("INSERT OR REPLACE INTO app_preferences (pref_key, pref_val) VALUES (?, ?)", arrayOf(key, valStr))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun restorePreferencesFromDatabase(context: Context, database: AppDatabase) {
        try {
            val sdb = database.openHelper.writableDatabase
            sdb.query(SimpleSQLiteQuery("SELECT pref_key, pref_val FROM app_preferences")).use { cursor ->
                val keyIndex = cursor.getColumnIndex("pref_key")
                val valIndex = cursor.getColumnIndex("pref_val")
                if (keyIndex != -1 && valIndex != -1) {
                    val prefs = context.getSharedPreferences("tractor_prefs", Context.MODE_PRIVATE)
                    val editor = prefs.edit()
                    while (cursor.moveToNext()) {
                        val key = cursor.getString(keyIndex)
                        val value = cursor.getString(valIndex)
                        if (key != null && value != null) {
                            when (key) {
                                "user_name" -> editor.putString("user_name", value)
                                "tractor_name" -> editor.putString("tractor_name", value)
                                "onboarding_completed" -> editor.putBoolean("onboarding_completed", value.toBoolean())
                                "default_rate_cultivator" -> {
                                    val f = value.toFloatOrNull()
                                    if (f != null) editor.putFloat("default_rate_cultivator", f)
                                }
                                "default_rate_rotavator" -> {
                                    val f = value.toFloatOrNull()
                                    if (f != null) editor.putFloat("default_rate_rotavator", f)
                                }
                                "registration_time" -> {
                                    val l = value.toLongOrNull()
                                    if (l != null) editor.putLong("registration_time", l)
                                }
                                "auto_backup_enabled" -> editor.putBoolean("auto_backup_enabled", value.toBoolean())
                                "local_auto_backup_enabled" -> editor.putBoolean("local_auto_backup_enabled", value.toBoolean())
                                "wifi_only_enabled" -> editor.putBoolean("wifi_only_enabled", value.toBoolean())
                            }
                        }
                    }
                    editor.apply()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Ignore - table might not exist in older backups
        }
    }
}
