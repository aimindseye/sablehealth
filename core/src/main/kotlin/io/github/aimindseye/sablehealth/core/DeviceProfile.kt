package io.github.aimindseye.sablehealth.core

/** Identity selects hardware defaults; window size, not model, selects the screen layout. */
enum class DeviceProfile(
    val label: String,
    val letterNavigation: Boolean,
) {
    Q25("Zinwa Q25", false),
    TITAN2("Unihertz Titan 2", true),
    P26("Zinwa P26", true),
    S25_ULTRA("Galaxy S25 Ultra", false),
    KEYBOARD("Other keyboard phone", true),
    TOUCH("Touch phone", false),
    ;

    companion object {
        // Retired enum values are retained only for historical generic layout/input fixtures.
        val selectable = listOf(TITAN2, S25_ULTRA, KEYBOARD, TOUCH)

        fun normalizeOverride(value: String?): String = selectable.firstOrNull { it.name == value }?.name ?: "auto"

        fun detect(
            manufacturer: String,
            model: String,
            device: String,
            hasQwerty: Boolean,
            hasDpad: Boolean,
        ): DeviceProfile {
            val names =
                listOf("$manufacturer$model", device)
                    .map { it.lowercase().filter(Char::isLetterOrDigit) }
            return when {
                names.any { "titan2" in it } -> TITAN2
                names.any { "sms938" in it || "galaxys25ultra" in it } -> S25_ULTRA
                hasQwerty && !hasDpad -> KEYBOARD
                else -> TOUCH
            }
        }
    }
}
