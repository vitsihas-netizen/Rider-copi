package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural neon synth SFX engine using AudioTrack PCM.
 * Generates crisp zero-dependency arcade tones on a single background worker.
 */
class SoundEngine {
  @Volatile var enabled: Boolean = true
  private val executor = Executors.newSingleThreadExecutor()
  private val sampleRate = 22050
  private var gemStreak = 0
  private var lastGemTimeMs = 0L

  fun playGem() {
    if (!enabled) return
    val now = System.currentTimeMillis()
    gemStreak = if (now - lastGemTimeMs < 900L) (gemStreak + 1).coerceAtMost(8) else 0
    lastGemTimeMs = now
    val baseFreq = 660.0 * Math.pow(1.075, gemStreak.toDouble())
    playTone(baseFreq, baseFreq * 1.42, 0.11, volume = 0.20, wave = WaveType.SINE)
  }

  fun playFlip(flips: Int, perfect: Boolean) {
    if (!enabled) return
    val freqs = when {
      flips >= 3 -> doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
      flips == 2 -> doubleArrayOf(440.0, 554.37, 659.25, 880.0)
      perfect -> doubleArrayOf(440.0, 659.25, 880.0)
      else -> doubleArrayOf(392.0, 523.25, 659.25)
    }
    playArpeggio(freqs, stepSec = 0.048, volume = 0.24)
  }

  fun playPerfect() {
    if (!enabled) return
    playArpeggio(doubleArrayOf(587.33, 880.0), stepSec = 0.045, volume = 0.18)
  }

  fun playLoopComplete() {
    if (!enabled) return
    playArpeggio(doubleArrayOf(392.0, 523.25, 659.25, 783.99, 1046.5), stepSec = 0.042, volume = 0.24)
  }

  fun playCrash() {
    if (!enabled) return
    executor.execute {
      runCatching {
        val duration = 0.42
        val samples = (sampleRate * duration).toInt()
        val pcm = ShortArray(samples)
        val rng = Random(System.nanoTime())
        for (i in 0 until samples) {
          val t = i.toDouble() / sampleRate
          val env = exp(-t * 7.5)
          val sub = sin(2.0 * PI * (120.0 - t * 180.0).coerceAtLeast(32.0) * t) * 0.65
          val shatter = (rng.nextDouble() * 2.0 - 1.0) * 0.55
          val sample = (sub + shatter) * env * 0.34
          pcm[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        streamPcm(pcm)
      }
    }
  }

  fun playCrumble() {
    if (!enabled) return
    executor.execute {
      runCatching {
        val duration = 0.24
        val samples = (sampleRate * duration).toInt()
        val pcm = ShortArray(samples)
        val rng = Random(System.nanoTime())
        for (i in 0 until samples) {
          val t = i.toDouble() / sampleRate
          val env = exp(-t * 10.0) * (1.0 - exp(-t * 60.0))
          val thud = sin(2.0 * PI * (95.0 - t * 110.0).coerceAtLeast(38.0) * t) * 0.6
          val rustle = (rng.nextDouble() * 2.0 - 1.0) * 0.35
          pcm[i] = (((thud + rustle) * env * 0.22).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        streamPcm(pcm)
      }
    }
  }

  fun playClick() {
    if (!enabled) return
    playTone(540.0, 720.0, 0.055, volume = 0.14, wave = WaveType.TRIANGLE)
  }

  fun playLevelComplete() {
    if (!enabled) return
    playArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5), stepSec = 0.068, volume = 0.26)
  }

  fun playUnlock() {
    if (!enabled) return
    playArpeggio(doubleArrayOf(493.88, 659.25, 987.77, 1318.5), stepSec = 0.055, volume = 0.24)
  }

  private enum class WaveType { SINE, TRIANGLE }

  private fun playTone(
    startFreq: Double,
    endFreq: Double,
    durationSec: Double,
    volume: Double,
    wave: WaveType,
  ) {
    executor.execute {
      runCatching {
        val samples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(samples)
        var phase = 0.0
        for (i in 0 until samples) {
          val u = i.toDouble() / samples
          val freq = startFreq + (endFreq - startFreq) * u
          phase += 2.0 * PI * freq / sampleRate
          val env = (1.0 - u) * (1.0 - exp(-u * 45.0))
          val raw = when (wave) {
            WaveType.SINE -> sin(phase)
            WaveType.TRIANGLE -> (2.0 / PI) * kotlin.math.asin(sin(phase))
          }
          pcm[i] = (raw * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        streamPcm(pcm)
      }
    }
  }

  private fun playArpeggio(freqs: DoubleArray, stepSec: Double, volume: Double) {
    executor.execute {
      runCatching {
        val tailSec = 0.16
        val totalSec = freqs.size * stepSec + tailSec
        val totalSamples = (sampleRate * totalSec).toInt()
        val pcm = ShortArray(totalSamples)
        freqs.forEachIndexed { idx, freq ->
          val start = (idx * stepSec * sampleRate).toInt()
          val dur = ((stepSec + tailSec) * sampleRate).toInt()
          for (j in 0 until dur) {
            val pos = start + j
            if (pos >= totalSamples) break
            val t = j.toDouble() / sampleRate
            val env = exp(-t * 11.5) * (1.0 - exp(-t * 90.0))
            val s = sin(2.0 * PI * freq * t) * 0.78 + sin(4.0 * PI * freq * t) * 0.22
            val mixed = pcm[pos] / Short.MAX_VALUE.toDouble() + s * env * volume
            pcm[pos] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
          }
        }
        streamPcm(pcm)
      }
    }
  }

  private fun streamPcm(pcm: ShortArray) {
    val bufferBytes = pcm.size * 2
    val track = AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_GAME)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(sampleRate)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build()
      )
      .setBufferSizeInBytes(bufferBytes.coerceAtLeast(1024))
      .setTransferMode(AudioTrack.MODE_STATIC)
      .build()
    try {
      track.write(pcm, 0, pcm.size)
      track.play()
      Thread.sleep(((pcm.size.toDouble() / sampleRate) * 1000).toLong() + 35L)
    } finally {
      runCatching {
        track.stop()
        track.release()
      }
    }
  }

  fun release() {
    executor.shutdownNow()
  }
}
