package hu.repassylaszlo.tawa.scheduling

import hu.repassylaszlo.tawa.core.data.AppDatabase
import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity

/** Shared practice row for the worker and Today tests. */
suspend fun AppDatabase.insertPractice(name: String = "Meditate"): Long = practiceDao().insert(
    PracticeEntity(name = name, colorArgb = 0, notes = null, archivedAt = null, createdAt = "2026-01-01T00:00:00Z"),
)
