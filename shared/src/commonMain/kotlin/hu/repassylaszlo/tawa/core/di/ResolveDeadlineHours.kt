package hu.repassylaszlo.tawa.core.di

import javax.inject.Qualifier

/** How long after its time an unanswered reminder stays open. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ResolveDeadlineHours

const val RESOLVE_DEADLINE_HOURS = 24L
