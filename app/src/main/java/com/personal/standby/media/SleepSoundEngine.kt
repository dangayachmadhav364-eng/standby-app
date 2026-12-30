package com.personal.standby.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

enum class SleepSoundType(val displayName: String) {
    OFF("Off"),
    BROWN_NOISE("Brown Noise"),
    PINK_NOISE("Pink Noise"),
    SOFT_RAIN("Soft Rain")
}

/**
 * Mutable filter & PRNG state for deterministic ambient audio synthesis.
 * Pure JVM (zero Android imports) so synthesis can be unit-tested directly.
 */
class SleepSoundSynthesisState(seed: Long = DEFAULT_SEED) {
    var rngState: Long = if (seed == 0L) DEFAULT_SEED else seed
    var brownLast: Float = 0f
    var b0: Float = 0f
    var b1: Float = 0f
    var b2: Float = 0f
    var b3: Float = 0f
    var b4: Float = 0f
    var b5: Float = 0f
    var b6: Float = 0f
    var rainHpPrev: Float = 0f
    var rainLpPrev: Float = 0f
    var lfoPhase: Double = 0.0
    var dropEnv: Float = 0f
    var dropLp: Float = 0f
    var dropCooldown: Int = 0

    fun reset(seed: Long = DEFAULT_SEED) {
        rngState = if (seed == 0L) DEFAULT_SEED else seed
        brownLast = 0f
        b0 = 0f
        b1 = 0f
        b2 = 0f
        b3 = 0f
        b4 = 0f
        b5 = 0f
        b6 = 0f
        rainHpPrev = 0f
        rainLpPrev = 0f
        lfoPhase = 0.0
        dropEnv = 0f
        dropLp = 0f
        dropCooldown = 0
    }

    /** Uniform pseudo-random float in [0f, 1f). */
    fun nextUnit(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 7)
        x = x xor (x shl 17)
        rngState = if (x == 0L) DEFAULT_SEED else x
        val positive = (rngState ushr 40).toInt() and 0xFFFFFF
        return positive / 16_777_216f
    }

    /** Uniform pseudo-random float in [-1f, 1f). */
    fun nextWhite(): Float = nextUnit() * 2f - 1f

    companion object {
        const val DEFAULT_SEED: Long = 0x5EED_CAFE_1234L
    }
}

/**
 * Pure JVM deterministic offline ambient sound synthesizer.
 * Zero network use and zero bundled audio asset overhead.
 */
object SleepSoundSynthesis {

    const val SAMPLE_RATE_HZ: Int = 22_050

    fun generateSamples(
        type: SleepSoundType,
        buffer: FloatArray,
        state: SleepSoundSynthesisState,
        sampleRateHz: Int = SAMPLE_RATE_HZ
    ) {
        if (buffer.isEmpty()) return
        val safeRate = sampleRateHz.coerceAtLeast(1)
        when (type) {
            SleepSoundType.OFF -> {
                buffer.fill(0f)
            }

            SleepSoundType.BROWN_NOISE -> {
                for (i in buffer.indices) {
                    val white = state.nextWhite()
                    // Leaky integration produces warm -6 dB/oct rumble without DC drift.
                    val next = (state.brownLast + 0.028f * white) * 0.992f
                    state.brownLast = if (next.isFinite()) next else 0f
                    buffer[i] = sanitize(state.brownLast * 2.8f)
                }
            }

            SleepSoundType.PINK_NOISE -> {
                for (i in buffer.indices) {
                    val white = state.nextWhite()
                    // Paul Kellet refined -3 dB/oct pinking filter.
                    state.b0 = 0.99886f * state.b0 + white * 0.0555179f
                    state.b1 = 0.99332f * state.b1 + white * 0.0750759f
                    state.b2 = 0.96900f * state.b2 + white * 0.1538520f
                    state.b3 = 0.86650f * state.b3 + white * 0.3104856f
                    state.b4 = 0.55000f * state.b4 + white * 0.5329522f
                    state.b5 = -0.7616f * state.b5 - white * 0.0168980f
                    val pink = state.b0 + state.b1 + state.b2 + state.b3 +
                        state.b4 + state.b5 + state.b6 + white * 0.5362f
                    state.b6 = white * 0.115926f
                    buffer[i] = sanitize(pink * 0.11f)
                }
            }

            SleepSoundType.SOFT_RAIN -> {
                val twoPiOverRate = (2.0 * PI) / safeRate
                val lfoStep = twoPiOverRate * 0.09
                val dropCooldownSamples = (safeRate / 35).coerceAtLeast(1)
                for (i in buffer.indices) {
                    val white = state.nextWhite()
                    // Economy pink bed sculpted with a gentle high-pass shelf for airy rainfall.
                    state.b0 = 0.99765f * state.b0 + white * 0.0990460f
                    state.b1 = 0.96300f * state.b1 + white * 0.2965164f
                    state.b2 = 0.57000f * state.b2 + white * 1.0526913f
                    val bed = (state.b0 + state.b1 + state.b2 + white * 0.1848f) * 0.11f
                    val hp = bed - state.rainHpPrev
                    state.rainHpPrev = state.rainHpPrev * 0.78f + bed * 0.22f
                    state.rainLpPrev = state.rainLpPrev * 0.35f + hp * 0.65f

                    state.lfoPhase += lfoStep
                    if (state.lfoPhase >= 2.0 * PI) state.lfoPhase -= 2.0 * PI
                    val breeze = 0.86f + 0.14f * sin(state.lfoPhase).toFloat()

                    if (state.dropCooldown > 0) {
                        state.dropCooldown--
                    } else if (state.nextUnit() < 0.0014f) {
                        state.dropEnv = 0.08f + 0.12f * state.nextUnit()
                        state.dropCooldown = dropCooldownSamples
                    }
                    state.dropEnv *= 0.991f
                    state.dropLp = state.dropLp * 0.68f + (white * state.dropEnv) * 0.32f

                    buffer[i] = sanitize((state.rainLpPrev * breeze + state.dropLp * 0.9f) * 1.5f)
                }
            }
        }
    }

    fun convertToPcm16(samples: FloatArray, out: ShortArray, gain: Float) {
        val safeGain = if (gain.isFinite()) gain.coerceIn(0f, 1f) else 0f
        val count = minOf(samples.size, out.size)
        for (i in 0 until count) {
            val s = samples[i]
            val clamped = if (s.isFinite()) (s * safeGain).coerceIn(-1f, 1f) else 0f
            out[i] = (clamped * 32767f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun sanitize(value: Float): Float {
        if (!value.isFinite()) return 0f
        return tanh(value.toDouble()).toFloat().coerceIn(-1f, 1f)
    }
}

/**
 * Background AudioTrack engine for Lume's offline ambient sleep sounds.
 * Streams 22.05 kHz mono PCM-16 with smooth fade-in, cross-fade, and fade-out.
 */
object SleepSoundEngine {

    private const val CHUNK_SAMPLES = 1024
    private const val FADE_IN_SECONDS = 0.6f
    private const val FADE_OUT_SECONDS = 0.35f

    private val lock = Any()
    private val _activeSound = MutableStateFlow(SleepSoundType.OFF)
    val activeSound: StateFlow<SleepSoundType> = _activeSound.asStateFlow()

    private val _volume = MutableStateFlow(0.55f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    @Volatile
    private var requestedSound: SleepSoundType = SleepSoundType.OFF

    @Volatile
    private var targetVolume: Float = 0.55f

    private var workerThread: Thread? = null

    fun play(type: SleepSoundType) {
        if (type == SleepSoundType.OFF) {
            stop()
            return
        }
        synchronized(lock) {
            requestedSound = type
            _activeSound.value = type
            val existing = workerThread
            if (existing == null || !existing.isAlive) {
                val thread = Thread(::runAudioLoop, "lume-sleep-sound").apply {
                    isDaemon = true
                }
                workerThread = thread
                try {
                    thread.start()
                } catch (_: Exception) {
                    workerThread = null
                    requestedSound = SleepSoundType.OFF
                    _activeSound.value = SleepSoundType.OFF
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            requestedSound = SleepSoundType.OFF
            _activeSound.value = SleepSoundType.OFF
        }
    }

    fun setVolume(vol: Float) {
        val clamped = if (vol.isFinite()) vol.coerceIn(0f, 1f) else 0f
        targetVolume = clamped
        _volume.value = clamped
    }

    private fun runAudioLoop() {
        val track = createAudioTrack() ?: run {
            synchronized(lock) {
                workerThread = null
                requestedSound = SleepSoundType.OFF
                _activeSound.value = SleepSoundType.OFF
            }
            return
        }

        val floatBuffer = FloatArray(CHUNK_SAMPLES)
        val pcmBuffer = ShortArray(CHUNK_SAMPLES)
        val state = SleepSoundSynthesisState()
        val fadeInStep = 1f / (SleepSoundSynthesis.SAMPLE_RATE_HZ * FADE_IN_SECONDS)
        val fadeOutStep = 1f / (SleepSoundSynthesis.SAMPLE_RATE_HZ * FADE_OUT_SECONDS)

        var currentSound = requestedSound
        var currentGain = 0f

        try {
            track.play()
            while (true) {
                val desired = requestedSound
                val desiredGain = if (desired == currentSound && desired != SleepSoundType.OFF) {
                    targetVolume
                } else {
                    0f
                }

                if (currentSound == SleepSoundType.OFF) {
                    if (desired == SleepSoundType.OFF) break
                    currentSound = desired
                    state.reset()
                    continue
                }

                SleepSoundSynthesis.generateSamples(
                    type = currentSound,
                    buffer = floatBuffer,
                    state = state,
                    sampleRateHz = SleepSoundSynthesis.SAMPLE_RATE_HZ
                )

                val volScale = targetVolume.coerceIn(0f, 1f)
                for (i in 0 until CHUNK_SAMPLES) {
                    val goal = if (desired == currentSound && desired != SleepSoundType.OFF) {
                        volScale
                    } else {
                        0f
                    }
                    currentGain = if (currentGain < goal) {
                        (currentGain + fadeInStep).coerceAtMost(goal)
                    } else if (currentGain > goal) {
                        (currentGain - fadeOutStep).coerceAtLeast(goal)
                    } else {
                        currentGain
                    }
                    val s = floatBuffer[i]
                    val scaled = if (s.isFinite()) (s * currentGain).coerceIn(-1f, 1f) else 0f
                    pcmBuffer[i] = (scaled * 32767f).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }

                val written = try {
                    track.write(pcmBuffer, 0, CHUNK_SAMPLES)
                } catch (_: Exception) {
                    break
                }
                if (written < 0) break

                if (desiredGain == 0f && currentGain <= 0.0005f) {
                    if (desired == SleepSoundType.OFF) {
                        val shouldExit = synchronized(lock) {
                            if (requestedSound == SleepSoundType.OFF) {
                                workerThread = null
                                true
                            } else {
                                false
                            }
                        }
                        if (shouldExit) break
                    } else if (desired != currentSound) {
                        currentSound = desired
                        state.reset()
                    }
                }
            }
        } catch (_: Exception) {
            // Gracefully terminate if audio hardware is reclaimed.
        } finally {
            try {
                track.pause()
            } catch (_: Exception) {}
            try {
                track.flush()
            } catch (_: Exception) {}
            try {
                track.release()
            } catch (_: Exception) {}
            synchronized(lock) {
                if (workerThread === Thread.currentThread()) {
                    workerThread = null
                }
            }
        }
    }

    private fun createAudioTrack(): AudioTrack? {
        return try {
            val minBytes = AudioTrack.getMinBufferSize(
                SleepSoundSynthesis.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBytes <= 0) return null
            val bufferBytes = maxOf(minBytes, CHUNK_SAMPLES * 2 * 4)
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SleepSoundSynthesis.SAMPLE_RATE_HZ)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            null
        }
    }
}
