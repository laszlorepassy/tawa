package hu.repassylaszlo.tawa.core.di

import androidx.lifecycle.ViewModelProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.core.data.Daos
import hu.repassylaszlo.tawa.core.time.CurrentDateSource
import hu.repassylaszlo.tawa.core.time.TimeProvider
import hu.repassylaszlo.tawa.portability.AutoBackup
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SlotSittings
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler
import hu.repassylaszlo.tawa.sync.Sync
import hu.repassylaszlo.tawa.tracking.EntryWriter
import hu.repassylaszlo.tawa.update.SelfUpdate
import hu.repassylaszlo.tawa.update.Updates
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Makes the one [AppGraph] of the phone, the same one the desktop and the web use. The shared classes come from it,
 * so Hilt does not build them any more: the phone's own classes (activities, workers, receivers) still get them here.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppGraphModule {
    @Provides
    @Singleton
    fun provideAppGraph(parts: AndroidAppParts, timeProvider: TimeProvider): AppGraph =
        AppGraph(parts, CoroutineScope(SupervisorJob() + Dispatchers.Default), timeProvider)

    /** The screens' ViewModels come from the graph, which is a factory for them. */
    @Provides
    fun provideViewModelFactory(graph: AppGraph): ViewModelProvider.Factory = graph

    @Provides
    fun provideDaos(graph: AppGraph): Daos = graph.daos

    @Provides
    fun provideCurrentDateSource(graph: AppGraph): CurrentDateSource = graph.dates

    @Provides
    fun provideEntryWriter(graph: AppGraph): EntryWriter = graph.entryWriter

    @Provides
    fun provideSync(graph: AppGraph): Sync = graph.sync

    @Provides
    fun provideAutoBackup(graph: AppGraph): AutoBackup = graph.autoBackup

    @Provides
    fun provideUpdates(graph: AppGraph): Updates = graph.updates

    @Provides
    fun provideSelfUpdate(graph: AppGraph): SelfUpdate = graph.selfUpdate

    @Provides
    fun provideOccurrencePlanner(graph: AppGraph): OccurrencePlanner = graph.planner

    @Provides
    fun provideOccurrenceResolver(graph: AppGraph): OccurrenceResolver = graph.resolver

    @Provides
    fun provideReminderFireHandler(graph: AppGraph): ReminderFireHandler = graph.fireHandler

    @Provides
    fun provideSittingStore(graph: AppGraph): SittingStore = graph.sittingStore

    @Provides
    fun provideSittingTimer(graph: AppGraph): SittingTimer = graph.timer

    @Provides
    fun provideSittingRecorder(graph: AppGraph): SittingRecorder = graph.recorder

    @Provides
    fun provideSlotSittings(graph: AppGraph): SlotSittings = graph.slotSittings

    @Provides
    fun provideSittingSettingsStore(graph: AppGraph): SittingSettingsStore = graph.sittingSettings
}
