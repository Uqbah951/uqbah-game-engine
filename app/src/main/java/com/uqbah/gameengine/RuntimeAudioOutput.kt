package com.uqbah.gameengine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency Android PCM sink for a runtime audio adapter.
 * Format: signed 16-bit little-endian PCM, stereo, 48 kHz.
 * The Wine/Box64 runtime must still be connected to write decoded PCM here.
 */
internal class RuntimeAudioOutput(
    private val sampleRate: Int = 48_000,
    private val channelMask: Int = AudioFormat.CHANNEL_OUT_STEREO
) : AutoCloseable {
    private var track: AudioTrack? = null
    private val closed = AtomicBoolean(false)

    @Synchronized
    fun start(): Boolean {
        if (closed.get()) return false
        if (track?.state == AudioTrack.STATE_INITIALIZED) {
            if (track?.playState != AudioTrack.PLAYSTATE_PLAYING) track?.play()
            return true
        }
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBytes <= 0) return false
        val bufferBytes = (minBytes * 2).coerceAtLeast(sampleRate / 5 * 4)
        val created = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (_: Exception) {
            return false
        }
        if (created.state != AudioTrack.STATE_INITIALIZED) {
            created.release()
            return false
        }
        track = created
        created.play()
        return true
    }

    /** Write interleaved stereo PCM. Call from a dedicated runtime audio thread. */
    fun write(pcm: ShortArray, offset: Int = 0, length: Int = pcm.size): Int {
        if (closed.get() || offset < 0 || length < 0 || offset + length > pcm.size) return AudioTrack.ERROR_BAD_VALUE
        val output = synchronized(this) { track } ?: return AudioTrack.ERROR_INVALID_OPERATION
        return output.write(pcm, offset, length, AudioTrack.WRITE_BLOCKING)
    }

    @Synchronized
    fun setVolume(volume: Float) {
        track?.setVolume(volume.coerceIn(0f, 1f))
    }

    @Synchronized
    fun flush() {
        track?.pause()
        track?.flush()
        if (!closed.get()) track?.play()
    }

    @Synchronized
    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        track?.let {
            runCatching { it.pause() }
            runCatching { it.flush() }
            it.release()
        }
        track = null
    }
}
