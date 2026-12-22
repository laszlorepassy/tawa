package hu.repassylaszlo.tawa.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier

/** How often `ReconcileWorker` runs. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ReconcilePeriodHours

/** How long after its time an unanswered reminder stays open. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ResolveDeadlineHours

private const val RECONCILE_PERIOD_HOURS = 1L

private const val RESOLVE_DEADLINE_HOURS = 24L

@Module
@InstallIn(SingletonComponent::class)
object WorkerConstantsModule {
    @Provides
    @ReconcilePeriodHours
    fun provideReconcilePeriodHours(): Long = RECONCILE_PERIOD_HOURS

    @Provides
    @ResolveDeadlineHours
    fun provideResolveDeadlineHours(): Long = RESOLVE_DEADLINE_HOURS
}
