package me.yoganata.zyn.player

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Equal-power gain curve for a short two-player crossfade.
 *
 * The outgoing and incoming gains are `cos` and `sin` of the same quarter
 * wave, so their squared amplitudes add up to one. That keeps perceived
 * loudness steady while both decoders are active.
 */
object CrossfadeCurve {

    /** Returns the (outgoing, incoming) gains for [progress] in `0f..1f`. */
    fun gains(progress: Float): Pair<Float, Float> {
        val clamped = progress.coerceIn(0f, 1f)
        val angle = clamped * (PI.toFloat() / 2f)
        return cos(angle) to sin(angle)
    }
}
