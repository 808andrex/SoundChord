package com.music.bitchord.playback.crossmix

enum class CrossmixLength(val scale: Float) {
    SHORT(0.6f),
    MEDIUM(1f),
    LONG(1.5f),
}

enum class CrossmixTempoMatch(val maxSpeedUp: Float) {
    OFF(0.006f),
    GENTLE(0.04f),
    FULL(0.10f),
}

/**
 * Listener preferences for CrossMix in Melodic Dark:
 * style ("auto" when null), length, tempo matching, always-mix, and stunts.
 */
data class CrossmixSettings(
    val length: CrossmixLength = CrossmixLength.MEDIUM,
    val tempoMatch: CrossmixTempoMatch = CrossmixTempoMatch.FULL,
    /** Fixed transition style, or null to let CrossMix choose per track pair. */
    val style: CrossmixStyle? = null,
    /** Allow backspins, tape stops, risers, and similar stunts on energy jumps. */
    val stunts: Boolean = true,
    /** Always overlap tracks cleanly even when no clear beat lock is found. */
    val alwaysMix: Boolean = true,
    /** False on devices where tempo stretching is disabled. */
    val stretches: Boolean = true,
) {
    companion object {
        val Default = CrossmixSettings()
    }
}
