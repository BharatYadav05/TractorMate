package com.example.services.backup

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import java.io.FileOutputStream
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DriveBackupItem(
    val fileId: String,
    val name: String,
    val size: Long,
    val modifiedTime: Long,
    val metadata: BackupMetadata?
)

class GoogleDriveService(private val context: Context) {

    private fun getDriveClient(): Drive? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        val hasScope = GoogleSignIn.hasPermissions(account, Scope(DriveScopes.DRIVE_FILE))
        if (!hasScope) return null

        val credential = GoogleAccountCredential.usingOAuth2(
            context, Collections.singleton(DriveScopes.DRIVE_FILE)
        ).setSelectedAccount(account.account)

        return Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("TractorMate").build()
    }

    suspend fun isUserSignedInAndAuthorized(): Boolean = withContext(Dispatchers.IO) {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return@withContext false
        GoogleSignIn.hasPermissions(account, Scope(DriveScopes.DRIVE_FILE))
    }

    suspend fun getOrCreateFolder(folderName: String): String? = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext null
        try {
            val result = drive.files().list()
                .setQ("name = '$folderName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false")
                .setSpaces("drive")
                .setFields("files(id)")
                .execute()

            val files = result.files
            if (!files.isNullOrEmpty()) {
                return@withContext files[0].id
            }

            val folderMetadata = com.google.api.services.drive.model.File().apply {
                name = folderName
                mimeType = "application/vnd.google-apps.folder"
            }

            val folder = drive.files().create(folderMetadata)
                .setFields("id")
                .execute()

            folder.id
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun uploadBackupFile(
        localFile: java.io.File,
        driveFileName: String,
        folderId: String,
        metadataJson: String
    ): String? = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext null
        try {
            // If we are uploading 'latest.db.enc', let's delete any existing 'latest.db.enc' inside this folder first
            if (driveFileName == "latest.db.enc") {
                val existing = drive.files().list()
                    .setQ("name = 'latest.db.enc' and '$folderId' in parents and trashed = false")
                    .setSpaces("drive")
                    .setFields("files(id)")
                    .execute()
                
                existing.files?.forEach { file ->
                    try {
                        drive.files().delete(file.id).execute()
                    } catch (ex: Exception) {
                        ex.printStackTrace()
                    }
                }
            }

            val fileMetadata = com.google.api.services.drive.model.File().apply {
                name = driveFileName
                parents = Collections.singletonList(folderId)
                description = metadataJson // Store metadata inside description field
            }

            val mediaContent = FileContent("application/octet-stream", localFile)
            val uploadedFile = drive.files().create(fileMetadata, mediaContent)
                .setFields("id")
                .execute()

            uploadedFile.id
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun uploadMetadataJson(
        metadataJson: String,
        folderId: String
    ): Boolean = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext false
        try {
            // Delete existing 'metadata.json' first
            val existing = drive.files().list()
                .setQ("name = 'metadata.json' and '$folderId' in parents and trashed = false")
                .setSpaces("drive")
                .setFields("files(id)")
                .execute()
            
            existing.files?.forEach { file ->
                try {
                    drive.files().delete(file.id).execute()
                } catch (ex: Exception) {
                    ex.printStackTrace()
                }
            }

            val fileMetadata = com.google.api.services.drive.model.File().apply {
                name = "metadata.json"
                parents = Collections.singletonList(folderId)
                mimeType = "application/json"
            }

            val tempFile = java.io.File.createTempFile("metadata", ".json", context.cacheDir)
            tempFile.writeText(metadataJson)

            val mediaContent = FileContent("application/json", tempFile)
            drive.files().create(fileMetadata, mediaContent).execute()
            
            try {
                tempFile.delete()
            } catch (ex: Exception) {
                // Ignore
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun downloadBackupFile(fileId: String, destFile: java.io.File): Boolean = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext false
        try {
            if (destFile.exists()) {
                destFile.delete()
            }
            destFile.createNewFile()
            
            FileOutputStream(destFile).use { outputStream ->
                drive.files().get(fileId)
                    .executeMediaAndDownloadTo(outputStream)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun listBackups(folderId: String): List<DriveBackupItem> = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext emptyList()
        try {
            val result = drive.files().list()
                .setQ("'$folderId' in parents and trashed = false")
                .setSpaces("drive")
                .setFields("files(id, name, size, description, createdTime)")
                .execute()

            val files = result.files ?: return@withContext emptyList()
            val backupItems = mutableListOf<DriveBackupItem>()

            for (file in files) {
                // Ignore metadata.json itself when listing database backups for restoration
                if (file.name == "metadata.json") continue

                val metadata = file.description?.let { MetadataService.fromJson(it) }
                val modified = file.createdTime?.value ?: 0L
                backupItems.add(
                    DriveBackupItem(
                        fileId = file.id,
                        name = file.name,
                        size = file.getSize() ?: 0L,
                        modifiedTime = modified,
                        metadata = metadata
                    )
                )
            }

            // Sort by modified time descending (newest first)
            backupItems.sortedByDescending { it.modifiedTime }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun cleanUpOldBackups(folderId: String) = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext
        try {
            // Find all timestamped backups (e.g. starting with "backup_")
            val result = drive.files().list()
                .setQ("name contains 'backup_' and '$folderId' in parents and trashed = false")
                .setSpaces("drive")
                .setFields("files(id, name, createdTime)")
                .execute()

            val files = result.files ?: return@withContext
            if (files.size > 3) {
                // Sort by creation time ascending (oldest first)
                val sortedFiles = files.sortedBy { it.createdTime?.value ?: 0L }
                val toDeleteCount = sortedFiles.size - 3
                for (i in 0 until toDeleteCount) {
                    val fileToDelete = sortedFiles[i]
                    try {
                        drive.files().delete(fileToDelete.id).execute()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun deleteAllCloudBackups(folderId: String): Boolean = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext false
        try {
            val result = drive.files().list()
                .setQ("'$folderId' in parents and trashed = false")
                .setSpaces("drive")
                .setFields("files(id)")
                .execute()

            val files = result.files ?: return@withContext true
            for (file in files) {
                try {
                    drive.files().delete(file.id).execute()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun deleteBackupFolder(): Boolean = withContext(Dispatchers.IO) {
        val drive = getDriveClient() ?: return@withContext false
        try {
            val result = drive.files().list()
                .setQ("name = 'TractorMate_Backup' and mimeType = 'application/vnd.google-apps.folder' and trashed = false")
                .setSpaces("drive")
                .setFields("files(id)")
                .execute()

            val files = result.files
            if (!files.isNullOrEmpty()) {
                val folderId = files[0].id
                deleteAllCloudBackups(folderId)
                drive.files().delete(folderId).execute()
                return@withContext true
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
