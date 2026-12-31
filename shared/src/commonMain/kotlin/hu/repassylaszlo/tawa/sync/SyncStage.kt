package hu.repassylaszlo.tawa.sync

import kotlinx.coroutines.CancellationException

/** A failure of one step of a sync, named by the step, so the log can say where it happened. */
internal class SyncStageFailure(stage: String, cause: Throwable) : Exception(stage, cause)

/**
 * Runs [block] as the step [name]. A failure of it comes out as a [SyncStageFailure] that keeps the cause, except
 * cancellation and a failure that already names its step, which pass on as they are.
 */
@Suppress("TooGenericExceptionCaught") // Any failure is wanted here: the step names it, and the cause is kept.
internal suspend fun <T> stage(name: String, block: suspend () -> T): T = try {
    block()
} catch (failure: Exception) {
    if (failure is CancellationException || failure is SyncStageFailure) throw failure
    throw SyncStageFailure(name, failure)
}
