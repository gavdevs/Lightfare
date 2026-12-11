package dev.loosewire.lightfare.data

/**
 * The last-read fasting feature switch. [DiaryRepository.settings] and
 * [DiaryRepository.saveSettings] keep it in step with the stored row, the same caching idiom
 * [Databases] uses for its two open databases. Screens that already read settings own their own
 * display; the footer reads this one value so its slots and its route guard cannot disagree.
 */
object FastingFeature {
    @Volatile private var enabled = true

    fun on(): Boolean = enabled

    fun set(value: Boolean) {
        enabled = value
    }
}
