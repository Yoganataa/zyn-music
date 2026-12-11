package me.yoganata.zyn.player

/**
 * Pure frame-by-frame silence detector used by the instant silence skip.
 *
 * A frame counts as silent when its peak sample stays below [SILENCE_PEAK]
 * (about −42 dBFS in 16-bit PCM). After [SILENCE_SECONDS] seconds of
 * consecutive silent frames the detector reports silence, which is long
 * enough to skip a quiet intro but short enough to leave quiet passages of
 * music alone. Written from scratch for Zyn; no Android APIs, so it is
 * unit-testable on the JVM.
 */
class InstantSilenceDetector(
    private val sampleRate: Int
) {
    private var silentFrames = 0L

    val isSilent: Boolean
        get() = sampleRate > 0 && silentFrames >= sampleRate * SILENCE_SECONDS

    fun frame(peak: Int) {
        silentFrames = if (peak < SILENCE_PEAK) silentFrames + 1 else 0L
    }

    fun reset() {
        silentFrames = 0L
    }

    private companion object {
        /** Peaks below this 16-bit sample magnitude count as silence. */
        const val SILENCE_PEAK = 256
        const val SILENCE_SECONDS = 2L
    }
}

/**
 * Where an instant silence skip lands: far enough ahead to clear the quiet
 * passage, never past the last half second of the track, and never on very
 * short tracks where a skip would eat the song.
 */
fun instantSilenceSeekTarget(positionMs: Long, durationMs: Long): Long? {
    if (durationMs <= MIN_DURATION_MS) return null
    val target = minOf(positionMs + SKIP_AHEAD_MS, durationMs - END_GUARD_MS)
    return target.takeIf { it > positionMs }
}

private const val MIN_DURATION_MS = 15_000L
private const val SKIP_AHEAD_MS = 15_000L
private const val END_GUARD_MS = 500L
