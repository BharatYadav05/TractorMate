package com.example.services.backup

import android.content.Context
import com.example.data.AppDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RestoreService {

    private fun copyFile(source: File, dest: File) {
        if (!source.exists()) return
        if (dest.exists()) {
            dest.delete()
        }
        dest.createNewFile()
        FileInputStream(source).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        }
    }

    suspend fun performRestore(context: Context, fileId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val driveService = GoogleDriveService(context)
        
        if (!driveService.isUserSignedInAndAuthorized()) {
            return@withContext Result.failure(Exception("User not signed in or Google Drive permission not granted"))
        }

        val dbFile = context.getDatabasePath("tractor_manager_database")
        val walFile = context.getDatabasePath("tractor_manager_database-wal")
        val shmFile = context.getDatabasePath("tractor_manager_database-shm")

        val tempDbBackup = File(context.cacheDir, "tractor_manager_database.bak")
        val tempWalBackup = File(context.cacheDir, "tractor_manager_database-wal.bak")
        val tempShmBackup = File(context.cacheDir, "tractor_manager_database-shm.bak")

        // Clean up previous local temp backups if any
        if (tempDbBackup.exists()) tempDbBackup.delete()
        if (tempWalBackup.exists()) tempWalBackup.delete()
        if (tempShmBackup.exists()) tempShmBackup.delete()

        var hasBackup = false

        try {
            // 1. Flush any active SQLite state and shut down database connections
            val database = AppDatabase.getDatabase(context)
            try {
                database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { cursor ->
                    cursor.moveToFirst()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            AppDatabase.resetDatabase()

            // 2. Create local temporary backups
            if (dbFile.exists()) {
                copyFile(dbFile, tempDbBackup)
                hasBackup = true
            }
            if (walFile.exists()) copyFile(walFile, tempWalBackup)
            if (shmFile.exists()) copyFile(shmFile, tempShmBackup)

            // 3. Download the encrypted database from Google Drive
            val tempEncryptedFile = File.createTempFile("restore_download", ".db.enc", context.cacheDir)
            val downloadSuccess = driveService.downloadBackupFile(fileId, tempEncryptedFile)
            if (!downloadSuccess) {
                restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
                return@withContext Result.failure(Exception("Failed to download backup file from Google Drive"))
            }

            // 4. Decrypt the downloaded database into the active DB file location
            // First delete existing active db files (and their WAL/SHM to avoid conflict)
            if (dbFile.exists()) dbFile.delete()
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()

            val decryptSuccess = EncryptionService.decryptFile(tempEncryptedFile, dbFile)
            
            // Clean up downloaded temp file
            try {
                tempEncryptedFile.delete()
            } catch (ex: Exception) {
                // Ignore
            }

            if (!decryptSuccess) {
                restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
                return@withContext Result.failure(Exception("Decryption of downloaded backup failed"))
            }

            // 5. Verify the restored database opens correctly
            try {
                val newDb = AppDatabase.getDatabase(context)
                newDb.openHelper.writableDatabase // trigger database open & validity check
                BackupService.restorePreferencesFromDatabase(context, newDb)
            } catch (ex: Exception) {
                ex.printStackTrace()
                // Recovery: restore local temporary backups
                AppDatabase.resetDatabase()
                restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
                return@withContext Result.failure(Exception("Restored database verification failed: Corrupted file"))
            }

            // 6. Clean up temporary backups on success
            if (tempDbBackup.exists()) tempDbBackup.delete()
            if (tempWalBackup.exists()) tempWalBackup.delete()
            if (tempShmBackup.exists()) tempShmBackup.delete()

            Result.success(true)
        } catch (e: Exception) {
            e.printStackTrace()
            // Safe fallback
            AppDatabase.resetDatabase()
            restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
            Result.failure(e)
        }
    }

    suspend fun performLocalRestore(context: Context, backupFile: File): Result<Boolean> = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("tractor_manager_database")
        val walFile = context.getDatabasePath("tractor_manager_database-wal")
        val shmFile = context.getDatabasePath("tractor_manager_database-shm")

        val tempDbBackup = File(context.cacheDir, "tractor_manager_database.bak")
        val tempWalBackup = File(context.cacheDir, "tractor_manager_database-wal.bak")
        val tempShmBackup = File(context.cacheDir, "tractor_manager_database-shm.bak")

        // Clean up previous local temp backups if any
        if (tempDbBackup.exists()) tempDbBackup.delete()
        if (tempWalBackup.exists()) tempWalBackup.delete()
        if (tempShmBackup.exists()) tempShmBackup.delete()

        var hasBackup = false

        try {
            // 1. Flush any active SQLite state and shut down database connections
            val database = AppDatabase.getDatabase(context)
            try {
                database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)")).use { cursor ->
                    cursor.moveToFirst()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            AppDatabase.resetDatabase()

            // 2. Create local temporary backups
            if (dbFile.exists()) {
                copyFile(dbFile, tempDbBackup)
                hasBackup = true
            }
            if (walFile.exists()) copyFile(walFile, tempWalBackup)
            if (shmFile.exists()) copyFile(shmFile, tempShmBackup)

            // 3. Decrypt the local backupFile into the active DB file location
            // First delete existing active db files (and their WAL/SHM to avoid conflict)
            if (dbFile.exists()) dbFile.delete()
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()

            val decryptSuccess = EncryptionService.decryptFile(backupFile, dbFile)

            if (!decryptSuccess) {
                restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
                return@withContext Result.failure(Exception("Decryption of local backup file failed. The file may be corrupted or not a valid backup."))
            }

            // 4. Verify the restored database opens correctly
            try {
                val newDb = AppDatabase.getDatabase(context)
                newDb.openHelper.writableDatabase // trigger database open & validity check
                BackupService.restorePreferencesFromDatabase(context, newDb)
            } catch (ex: Exception) {
                ex.printStackTrace()
                // Recovery: restore local temporary backups
                AppDatabase.resetDatabase()
                restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
                return@withContext Result.failure(Exception("Restored database verification failed: Corrupted file"))
            }

            // 5. Clean up temporary backups on success
            if (tempDbBackup.exists()) tempDbBackup.delete()
            if (tempWalBackup.exists()) tempWalBackup.delete()
            if (tempShmBackup.exists()) tempShmBackup.delete()

            Result.success(true)
        } catch (e: Exception) {
            e.printStackTrace()
            // Safe fallback
            AppDatabase.resetDatabase()
            restoreLocalBackup(dbFile, walFile, shmFile, tempDbBackup, tempWalBackup, tempShmBackup, hasBackup)
            Result.failure(e)
        }
    }

    private fun restoreLocalBackup(
        dbFile: File,
        walFile: File,
        shmFile: File,
        tempDbBackup: File,
        tempWalBackup: File,
        tempShmBackup: File,
        hasBackup: Boolean
    ) {
        try {
            if (dbFile.exists()) dbFile.delete()
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()

            if (hasBackup && tempDbBackup.exists()) {
                copyFile(tempDbBackup, dbFile)
            }
            if (tempWalBackup.exists()) copyFile(tempWalBackup, walFile)
            if (tempShmBackup.exists()) copyFile(tempShmBackup, shmFile)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
