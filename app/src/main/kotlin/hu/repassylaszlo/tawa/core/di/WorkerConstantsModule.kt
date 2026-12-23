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

private const val RECONCILE_PERIOD_HOURS = 1L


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
