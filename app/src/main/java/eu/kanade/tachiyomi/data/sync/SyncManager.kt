package eu.kanade.tachiyomi.data.sync

import android.content.Context
import androidx.core.net.toUri
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupDiagnosticLog
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupPayloadEmitter
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.restore.BackupRestorer
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveSyncService
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.BufferedOutputStream
import java.util.Date
import java.util.UUID
import java.util.zip.GZIPOutputStream

/**
 * Manager class for handling synchronization tasks between local database and sync services.
 */
class SyncManager(
    private val context: Context,
    private val syncPreferences: SyncPreferences = Injekt.get(),
) {
    private val notifier: SyncNotifier = SyncNotifier(context)
    private val protoBuf: ProtoBuf = Injekt.get()
    private val backupCreator: BackupCreator = BackupCreator(context, isAutoBackup = false)
    private val backupDecoder: BackupDecoder = BackupDecoder(context)

    enum class SyncService(val value: Int) {
        NONE(0),
        GOOGLE_DRIVE(1),
        ;

        companion object {
            fun fromInt(value: Int) = entries.firstOrNull { it.value == value } ?: NONE
        }
    }

    /**
     * Syncs data with the configured sync service.
     */
    suspend fun syncData(
        showUserNotification: Boolean = true,
        rethrowErrors: Boolean = false,
    ) = syncMutex.withLock {
        logcat { "Starting sync" }

        // Handle sync based on the selected service.
        val syncService = when (SyncService.fromInt(syncPreferences.syncService().get())) {
            SyncService.GOOGLE_DRIVE -> {
                GoogleDriveSyncService(context)
            }
            SyncService.NONE -> {
                logcat { "No sync service configured" }
                if (showUserNotification) {
                    notifier.showSyncError("No sync service configured")
                }
                if (rethrowErrors) {
                    throw IllegalStateException("No sync service configured")
                }
                return@withLock
            }
        }

        try {
            val localBackup = createLocalBackup()
            if (localBackup == null) {
                if (showUserNotification) {
                    notifier.showSyncError("Failed to create local backup for sync")
                }
                if (rethrowErrors) {
                    throw IllegalStateException("Failed to create local backup for sync")
                }
                return@withLock
            }

            val syncData = SyncData(
                deviceId = syncPreferences.uniqueDeviceID(),
                backup = localBackup,
            )

            val syncedBackup = syncService.doSync(syncData)

            if (syncedBackup == null) {
                logcat { "Sync failed - skipping restore" }
                if (showUserNotification) {
                    notifier.showSyncError("Sync failed. Check your connection and try again.")
                }
                if (rethrowErrors) {
                    throw Exception("Sync failed. Check your connection and try again.")
                }
                return@withLock
            }

            if (syncedBackup != localBackup) {
                restoreMergedBackup(syncedBackup)
            }

            logcat { "Sync completed successfully" }

            // Update sync timestamp.
            syncPreferences.lastSyncTimestamp().set(Date().time)
            if (showUserNotification) {
                notifier.showSyncSuccess("Sync completed successfully")
            }
        } catch (e: CancellationException) {
            logcat { "Sync was cancelled" }
            throw e
        } catch (e: Exception) {
            this.logcat(LogPriority.ERROR, e) { "Sync error" }
            if (showUserNotification) {
                notifier.showSyncError("Sync error: ${e.message}")
            }
            if (rethrowErrors) {
                throw e
            }
        } catch (e: Throwable) {
            // An Error - in practice OutOfMemoryError while building the local backup on a
            // small-heap device - must not take the whole process down from a Sync Now tap.
            // Report it like any other sync failure and surface it to callers as a plain
            // exception so their error UI runs instead of the crash handler.
            this.logcat(LogPriority.ERROR, e) { "Sync error" }
            if (showUserNotification) {
                notifier.showSyncError("Sync error: ${e.message}")
            }
            if (rethrowErrors) {
                throw IllegalStateException("Sync failed: ${e.message}", e)
            }
        }
    }

    /**
     * Gets the last sync timestamp.
     */
    fun getLastSyncTimestamp(): Long {
        return syncPreferences.lastSyncTimestamp().get()
    }

    /**
     * Checks if sync is enabled.
     */
    fun isSyncEnabled(): Boolean {
        return syncPreferences.isSyncEnabled()
    }

    /**
     * Gets the current sync service.
     */
    fun getCurrentSyncService(): SyncService {
        return SyncService.fromInt(syncPreferences.syncService().get())
    }

    private suspend fun createLocalBackup(): Backup? {
        val backupFile = context.createFileInCacheDir("cloud_sync_local_${UUID.randomUUID()}.tachibk")
        return try {
            BackupDiagnosticLog.log(context, "sync_backup_start", "source=cloud_sync")
            val options = syncPreferences.getCloudSyncOptions()
            backupCreator.backup(backupFile.toUri(), options)
            backupDecoder.decode(backupFile.toUri()).also {
                BackupDiagnosticLog.log(context, "sync_backup_end", "source=cloud_sync")
            }
        } catch (e: CancellationException) {
            // Never swallow cancellation: sync must stop instead of reporting a backup error.
            BackupDiagnosticLog.log(context, "sync_backup_cancelled", "source=cloud_sync")
            throw e
        } catch (e: OutOfMemoryError) {
            // Heap exhaustion is an Error, not an Exception: without this branch it escapes both
            // this catch and syncData's (Exception-only) one and kills the app — that is how the
            // cloud-sync OOM became a fatal crash. The backup Worker already reports OOM as a
            // backup failure instead of crashing; sync does the same.
            BackupDiagnosticLog.logError(context, "sync_backup_failed", e)
            this.logcat(LogPriority.ERROR, e) { "Failed to create local backup for sync" }
            null
        } catch (e: Exception) {
            this.logcat(LogPriority.ERROR, e) { "Failed to create local backup for sync" }
            null
        } finally {
            backupFile.delete()
        }
    }

    private suspend fun restoreMergedBackup(backup: Backup) {
        val backupFile = context.createFileInCacheDir("cloud_sync_merged_${UUID.randomUUID()}.tachibk")
        try {
            GZIPOutputStream(BufferedOutputStream(backupFile.outputStream())).use { gzipOut ->
                BackupPayloadEmitter.emitNative(backup, protoBuf, gzipOut)
            }
            BackupRestorer(
                context = context,
                notifier = BackupNotifier(context),
                isSync = true,
            ).restore(backupFile.toUri(), RestoreOptions())
        } finally {
            backupFile.delete()
        }
    }

    companion object {
        private const val TAG = "SyncManager"
        private val syncMutex = Mutex()
    }
}
