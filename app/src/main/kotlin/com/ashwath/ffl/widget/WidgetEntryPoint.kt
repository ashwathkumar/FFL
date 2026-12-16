package com.ashwath.ffl.widget

import com.ashwath.ffl.data.repository.CapacityRepository
import com.ashwath.ffl.data.repository.PlanRepository
import com.ashwath.ffl.data.repository.SeriesMaterialiser
import com.ashwath.ffl.data.repository.TaskRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * A widget is driven by a BroadcastReceiver, so it pulls its dependencies the
 * same way the alarm receivers do: @AndroidEntryPoint rewrites the superclass
 * after compilation, and the super.onReceive it then requires will not compile
 * from Kotlin source.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun taskRepository(): TaskRepository
    fun planRepository(): PlanRepository
    fun capacityRepository(): CapacityRepository
    fun seriesMaterialiser(): SeriesMaterialiser
}
