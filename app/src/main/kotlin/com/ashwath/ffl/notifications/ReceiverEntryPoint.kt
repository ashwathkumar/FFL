package com.ashwath.ffl.notifications

import com.ashwath.ffl.data.db.TaskDao
import com.ashwath.ffl.data.repository.SeriesMaterialiser
import com.ashwath.ffl.surfaces.AmbientSurfaces
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Receivers pull their dependencies rather than using @AndroidEntryPoint: that
 * annotation rewrites the superclass after compilation, so the super.onReceive
 * call it requires will not compile from Kotlin source.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReceiverEntryPoint {
    fun digestNotifier(): DigestNotifier
    fun reminderScheduler(): ReminderScheduler
    fun taskDao(): TaskDao
    fun seriesMaterialiser(): SeriesMaterialiser
    fun ambientSurfaces(): AmbientSurfaces
}
