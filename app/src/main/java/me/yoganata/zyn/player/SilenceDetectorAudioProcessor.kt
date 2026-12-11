package me.yoganata.zyn.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Audio processor that watches the PCM stream the player will actually play
 * and reports when the output has been silent for about two seconds.
 *
 * Detection runs on the renderer's audio thread and only reads samples; it
 * never modifies them. When silence is confirmed the callback fires once per
 * quiet passage so the service can seek past it. Runs only for 16-bit PCM,
 * which is what the software renderer feeds this processor; anything else
 * passes through untouched.
 *
 * @property onSilenceConfirmed Called with the detector generation when a
 * passage is confirmed silent. The service uses it to confirm again after a
 * short delay before seeking.
 */
@UnstableApi
internal class SilenceDetectorAudioProcessor(
    @Volatile var onSilenceConfirmed: ((generation: Long) -> Unit)? = null
) : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false
        set(value) {
            val previous = field
            field = value
            if (previous != value) {
                synchronized(this) { resetTracking() }
            }
        }

    private var detector: InstantSilenceDetector? = null
    private var generation = 0L
    private var pendingInput = AudioProcessor.EMPTY_BUFFER
    private var pendingOutput = AudioProcessor.EMPTY_BUFFER

    /** True when the detector is on and still inside the reported silent run. */
    @Synchronized
    fun isStillSilent(expectedGeneration: Long): Boolean =
        enabled && generation == expectedGeneration && detector?.isSilent == true

    @Synchronized
    fun resetTracking() {
        generation++
        detector?.reset()
    }

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (pendingOutput.hasRemaining()) return
        pendingInput.position(pendingInput.limit())
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        if (!inputBuffer.hasRemaining()) return
        if (enabled) {
            synchronized(this) {
                if (enabled) {
                    val active = detector
                    if (active != null) {
                        scan(inputBuffer, active)
                    }
                }
            }
        }
        // Keep the caller's buffer alive until the downstream chain drains it.
        pendingInput = inputBuffer
        pendingOutput = inputBuffer.duplicate().order(inputBuffer.order())
    }

    private fun scan(buffer: ByteBuffer, detector: InstantSilenceDetector) {
        val format = inputAudioFormat
        val bytesPerFrame = format.bytesPerFrame
        if (bytesPerFrame <= 0) return
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        var offset = buffer.position()
        val limit = buffer.limit()
        while (offset + bytesPerFrame <= limit) {
            var peak = 0
            repeat(format.channelCount) { channel ->
                val sample = abs(buffer.getShort(offset + channel * 2).toInt())
                if (sample > peak) peak = sample
            }
            val wasSilent = detector.isSilent
            detector.frame(peak)
            if (!wasSilent && detector.isSilent) {
                generation++
                onSilenceConfirmed?.invoke(generation)
            }
            offset += bytesPerFrame
        }
    }

    override fun getOutput(): ByteBuffer {
        super.getOutput()
        return pendingOutput
    }

    override fun isEnded(): Boolean =
        super.isEnded() && !pendingOutput.hasRemaining()

    @Synchronized
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        detector = if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.sampleRate > 0
        ) {
            InstantSilenceDetector(inputAudioFormat.sampleRate)
        } else {
            null
        }
        resetTracking()
    }

    @Synchronized
    override fun onReset() {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        detector = null
        resetTracking()
    }
}
