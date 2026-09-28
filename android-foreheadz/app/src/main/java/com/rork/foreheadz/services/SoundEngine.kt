package com.rork.foreheadz.services

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Tiny synth for arcade feedback: ticks that intensify, win/lose stingers. Same notes as iOS. */
object SoundEngine {
    private const val RATE = 44_100
    private const val VOLUME = 0.55f
    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<String, Int>()
    private val loaded: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    private data class Note(
        val freq: Double,
        val start: Double,
        val length: Double,
        val gain: Double = 0.5,
        val square: Boolean = false,
        val slideTo: Double? = null,
    )

    fun init(context: Context) {
        if (pool != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val soundPool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attributes).build()
        soundPool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) loaded.add(sampleId) }
        pool = soundPool
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                sounds().forEach { (key, notes) ->
                    val file = File(dir, "$key.wav")
                    writeWav(file, render(notes))
                    ids[key] = soundPool.load(file.absolutePath, 1)
                }
            }.onFailure { Log.w("SoundEngine", "Sound setup failed") }
        }
    }

    fun tick(urgency: Double) = play(if (urgency > 0.75) "tickHigh" else if (urgency > 0.45) "tickMid" else "tickLow")
    fun correct() = play("correct")
    fun wrong() = play("wrong")
    fun milestone() = play("milestone")
    fun highScore() = play("highScore")
    fun whoosh() = play("whoosh")

    private fun play(key: String) {
        val soundPool = pool ?: return
        val id = ids[key] ?: return
        if (id !in loaded) return
        soundPool.play(id, VOLUME, VOLUME, 1, 0, 1f)
    }

    private fun sounds(): Map<String, List<Note>> = mapOf(
        "tickLow" to listOf(Note(880.0, 0.0, 0.05, 0.25)),
        "tickMid" to listOf(Note(1046.0, 0.0, 0.06, 0.32), Note(523.0, 0.0, 0.08, 0.2, square = true)),
        "tickHigh" to listOf(Note(1318.0, 0.0, 0.07, 0.38, square = true), Note(659.0, 0.0, 0.1, 0.3)),
        "correct" to listOf(
            Note(659.0, 0.0, 0.1, 0.4, true),
            Note(784.0, 0.08, 0.1, 0.4, true),
            Note(1046.0, 0.16, 0.28, 0.45, true),
        ),
        "wrong" to listOf(
            Note(220.0, 0.0, 0.38, 0.45, true, 110.0),
            Note(233.0, 0.0, 0.38, 0.3, true, 116.0),
        ),
        "milestone" to listOf(
            Note(523.0, 0.0, 0.1, 0.35, true),
            Note(659.0, 0.08, 0.1, 0.35, true),
            Note(784.0, 0.16, 0.1, 0.35, true),
            Note(1046.0, 0.24, 0.1, 0.35, true),
            Note(1318.0, 0.32, 0.36, 0.4, true),
        ),
        "highScore" to listOf(
            Note(784.0, 0.0, 0.14, 0.35),
            Note(988.0, 0.12, 0.14, 0.35),
            Note(1175.0, 0.24, 0.14, 0.35),
            Note(1568.0, 0.36, 0.5, 0.4),
        ),
        "whoosh" to listOf(Note(300.0, 0.0, 0.22, 0.25, slideTo = 1200.0)),
    )

    private fun render(notes: List<Note>): ShortArray {
        val total = (notes.maxOfOrNull { it.start + it.length } ?: 0.1) + 0.02
        val frames = (total * RATE).toInt()
        val buffer = FloatArray(frames)
        for (note in notes) {
            val startFrame = (note.start * RATE).toInt()
            val count = (note.length * RATE).toInt()
            var phase = 0.0
            for (i in 0 until count) {
                val index = startFrame + i
                if (index >= frames) break
                val progress = i.toDouble() / count
                val freq = note.slideTo?.let { note.freq + (it - note.freq) * progress } ?: note.freq
                phase += 2 * PI * freq / RATE
                val raw = if (note.square) (if (sin(phase) >= 0) 0.6 else -0.6) else sin(phase)
                val attack = min(1.0, i / (0.005 * RATE))
                val envelope = attack * (1 - progress).pow(1.6)
                buffer[index] += (raw * envelope * note.gain * 0.5).toFloat()
            }
        }
        return ShortArray(frames) { (buffer[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val bytes = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVE".toByteArray())
        bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(dataSize)
        samples.forEach { bytes.putShort(it) }
        file.writeBytes(bytes.array())
    }
}
