package dev.loosewire.lightfare.data

/**
 * Copies are new rows, never references: a clone keeps the food, serving, unit and nutrient
 * snapshot but gets a fresh id, the target date and a new creation timestamp.
 */
object CopyForward {
    fun copies(
        entries: List<EntryEntity>,
        targetDate: String,
        createdAt: Long,
    ): List<EntryEntity> = entries.map {
        it.copy(id = 0, date = targetDate, createdAt = createdAt)
    }
}
