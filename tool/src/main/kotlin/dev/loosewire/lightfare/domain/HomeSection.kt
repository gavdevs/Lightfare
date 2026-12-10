package dev.loosewire.lightfare.domain

/** The home panel's top-to-bottom order. The UI renders this list in sequence. */
enum class HomeSection {
    REMAINING,
    MACROS,
    WATER,
    FASTING,
    MICRONUTRIENTS,
    WEEK,
    ;

    companion object {
        val ORDER: List<HomeSection> = listOf(
            REMAINING,
            MACROS,
            WATER,
            FASTING,
            MICRONUTRIENTS,
            WEEK,
        )

        /** Fasting off means absent: no placeholder row, no dead tap target. */
        fun order(fastingEnabled: Boolean): List<HomeSection> =
            if (fastingEnabled) ORDER else ORDER.filterNot { it == FASTING }
    }
}
