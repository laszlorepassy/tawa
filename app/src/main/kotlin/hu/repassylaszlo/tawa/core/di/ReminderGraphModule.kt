package hu.repassylaszlo.tawa.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import hu.repassylaszlo.tawa.reminding.ComeBackReminder
import hu.repassylaszlo.tawa.reminding.SittingRecorder
import hu.repassylaszlo.tawa.reminding.SittingSettingsStore
import hu.repassylaszlo.tawa.reminding.SittingStore
import hu.repassylaszlo.tawa.reminding.SittingTimer
import hu.repassylaszlo.tawa.reminding.SlotSittings
import hu.repassylaszlo.tawa.scheduling.OccurrencePlanner
import hu.repassylaszlo.tawa.scheduling.OccurrenceResolver
import hu.repassylaszlo.tawa.scheduling.ReminderFireHandler

/** The parts of the reminders and of a sitting, from the graph of [AppGraphModule]. */
@Module
@InstallIn(SingletonComponent::class)
object ReminderGraphModule {
    @Provides
    fun provideComeBackReminder(graph: AppGraph): ComeBackReminder = graph.comeBack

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
