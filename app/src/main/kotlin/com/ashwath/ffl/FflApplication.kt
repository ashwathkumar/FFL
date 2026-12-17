package com.ashwath.ffl

import android.app.Application
import com.ashwath.ffl.data.backup.BackupRepository
import com.ashwath.ffl.data.backup.BackupSnapshotKeeper
import com.ashwath.ffl.di.ApplicationScope
import com.ashwath.ffl.notifications.Channels
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FflApplication : Application() {

    @Inject lateinit var snapshotKeeper: BackupSnapshotKeeper
    @Inject lateinit var backupRepository: BackupRepository
    @Inject @field:ApplicationScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)

        scope.launch {
            // After a reinstall or a new phone this is where the data comes
            // back from. It does nothing at all on any other launch — but it
            // has to go first, before the keeper writes over the file it is
            // about to read.
            backupRepository.restoreFromSnapshotIfBlank()
            snapshotKeeper.start()
        }
    }
}
