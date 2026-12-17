package com.ashwath.ffl.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.ashwath.ffl.data.db.BackupDao
import com.ashwath.ffl.data.repository.SettingsRepository
import com.ashwath.ffl.notifications.ReminderScheduler
import com.ashwath.ffl.surfaces.AmbientSurfaces
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Taking a copy of everything, and putting one back.
 *
 * Two separate things share this class because they share a format:
 *
 * - the copy **you** make, to a file you chose, that you can move anywhere;
 * - the copy the **system** makes, which is just the same file kept somewhere
 *   Android's own backup can reach, refreshed as things change.
 *
 * The second one is why [SNAPSHOT_NAME] exists at all. Android Auto Backup
 * will happily carry the SQLite database itself, but a database copied out
 * from under a running app comes with a write-ahead log that may or may not
 * have been folded in yet, and a corrupt restore is worse than no restore. A
 * JSON file the app wrote in one go has no such question hanging over it.
 */
@Singleton
class BackupRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val scheduler: ReminderScheduler,
    private val surfaces: AmbientSurfaces
) {

    private val snapshotMutex = Mutex()

    // --- making a copy -------------------------------------------------------

    suspend fun capture(): Backup = Backup(
        rows = backupDao.readAll(),
        digest = settingsRepository.currentDigest()
    )

    /** The name offered in the save dialog. The date is the point of it. */
    fun suggestedFileName(today: LocalDate = LocalDate.now()): String =
        "ffl-backup-" + today.format(FileDate) + ".json"

    /** Writes a copy to somewhere the person picked. */
    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val text = BackupFormat.write(capture())
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(text.toByteArray())
        } ?: error("Could not write to that location.")
    }

    /**
     * Writes a copy into the cache and hands back a URI to pass to other apps.
     *
     * The share sheet is the reliable way onto Google Drive: the Drive app
     * does not offer its folders to Android's folder picker, but it is a
     * perfectly ordinary share target. It also covers mailing a copy to
     * yourself, which is the oldest backup there is and still a good one.
     */
    suspend fun exportForSharing(): Uri = withContext(Dispatchers.IO) {
        val text = BackupFormat.write(capture())
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        // One file, overwritten: old copies in the cache are copies of your
        // data sitting around for no reason.
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, suggestedFileName())
        file.writeText(text)
        FileProvider.getUriForFile(context, context.packageName + FILE_PROVIDER_SUFFIX, file)
    }

    // --- putting one back ----------------------------------------------------

    suspend fun readFrom(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.reader().readText()
        } ?: throw BackupFormatException("That file could not be opened.")
        BackupFormat.read(text)
    }

    /**
     * Replaces everything with [backup], then puts the world back around it.
     *
     * The order matters. Alarms are laid down from task rows, so they have to
     * be laid down after the rows arrive, and the ones belonging to the data
     * that just went away have to stop. The widget and any pinned digest are
     * describing a day that no longer exists until they are told otherwise.
     */
    suspend fun restore(backup: Backup) {
        backupDao.replaceAll(backup.rows)
        settingsRepository.setDigestEnabled(backup.digest.enabled)
        settingsRepository.setDigestTime(backup.digest.hour, backup.digest.minute)
        scheduler.rescheduleAll()
        scheduler.rescheduleDigest()
        surfaces.refresh()
        refreshSnapshot()
    }

    // --- the copy the system carries -----------------------------------------

    private val snapshotFile: File
        get() = File(File(context.filesDir, SNAPSHOT_DIR).apply { mkdirs() }, SNAPSHOT_NAME)

    /**
     * When the system's copy was last brought up to date, if it ever was.
     *
     * A nonsense date is treated as no date. Android restores the file out of
     * a tar, which carries a timestamp of its own, and a line saying your
     * backup is from 1970 is worse than no line at all. The keeper rewrites
     * the file seconds after launch, so the real answer arrives shortly.
     */
    fun snapshotWrittenAtMs(): Long? =
        snapshotFile.takeIf { it.exists() }?.lastModified()?.takeIf { it > PLAUSIBLE_FROM_MS }

    /**
     * Rewrites the file Auto Backup carries.
     *
     * Written beside the real one and renamed over it, so a process that dies
     * halfway leaves the previous copy intact rather than a truncated one. A
     * backup that exists but cannot be read is the worst of the three states.
     */
    suspend fun refreshSnapshot() = snapshotMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val text = BackupFormat.write(capture())
                val target = snapshotFile
                val staging = File(target.parentFile, SNAPSHOT_NAME + ".writing")
                staging.writeText(text)
                if (!staging.renameTo(target)) {
                    target.writeText(text)
                    staging.delete()
                }
            }
        }
        Unit
    }

    /**
     * Reads the system's copy back, but only onto an install that has nothing
     * of its own.
     *
     * This is what makes Auto Backup actually restore anything. The database
     * is deliberately left out of the backup, so a phone that has just had
     * FFL reinstalled comes up with this file present and no data behind it —
     * which is precisely the state worth acting on, and one a person using
     * the app cannot otherwise be in.
     *
     * It is safe to run on every launch. A first-ever install has no file. An
     * install with data in it fails [BackupDao.looksUntouched]. Someone who
     * cleared the app themselves has an empty snapshot to match, because the
     * snapshot follows the data.
     */
    suspend fun restoreFromSnapshotIfBlank() {
        val file = snapshotFile
        if (!file.exists() || file.length() == 0L) return
        if (!backupDao.looksUntouched()) return

        val backup = withContext(Dispatchers.IO) {
            runCatching { BackupFormat.read(file.readText()) }.getOrNull()
        } ?: return
        if (backup.rows.isEmpty) return

        restore(backup)
    }

    companion object {
        /** Later than any build of this app; anything before it is a tar artefact. */
        private const val PLAUSIBLE_FROM_MS = 1_735_689_600_000L // 1 Jan 2025
        private const val SNAPSHOT_DIR = "backup"
        private const val SNAPSHOT_NAME = "latest.json"
        private const val SHARE_DIR = "share"
        private const val FILE_PROVIDER_SUFFIX = ".files"
        private val FileDate: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    }
}
