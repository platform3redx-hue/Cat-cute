package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffectsEngine(private val scope: CoroutineScope) {

    enum class SfxType {
        PURR,
        MEOW,
        GIGGLE,
        JUMP,
        COIN,
        BUBBLE,
        CRUNCH,
        SIP,
        YAWN,
    }

    fun play(type: SfxType) {
        scope.launch(Dispatchers.Default) {
            try {
                val sampleRate = 22050
                val samples = when (type) {
                    SfxType.PURR -> synthPurr(sampleRate)
                    SfxType.MEOW -> synthMeow(sampleRate)
                    SfxType.GIGGLE -> synthGiggle(sampleRate)
                    SfxType.JUMP -> synthJump(sampleRate)
                    SfxType.COIN -> synthCoin(sampleRate)
                    SfxType.BUBBLE -> synthBubble(sampleRate)
                    SfxType.CRUNCH -> synthCrunch(sampleRate)
                    SfxType.SIP -> synthSip(sampleRate)
                    SfxType.YAWN -> synthYawn(sampleRate)
                }
                playBuffer(samples, sampleRate)
            } catch (_: Exception) {
            }
        }
    }

    private fun synthMeow(sr: Int): ShortArray {
        val len = (sr * 0.42f).toInt()
        return ShortArray(len) { i ->
            val t = i / sr.toFloat()
            val env = sin(PI * (i.toFloat() / len)).toFloat()
            val freq = 520f + 280f * sin(PI * (i.toFloat() / len)).toFloat()
            val wave = sin(2.0 * PI * freq * t) + 0.3 * sin(4.0 * PI * freq * t)
            (wave * env * 9000f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthPurr(sr: Int): ShortArray {
        val len = (sr * 0.65f).toInt()
        return ShortArray(len) { i ->
            val t = i / sr.toFloat()
            val env = sin(PI * (i.toFloat() / len)).toFloat()
            val mod = (0.5f + 0.5f * sin(2.0 * PI * 26.0 * t).toFloat())
            val wave = sin(2.0 * PI * 115.0 * t) * mod
            (wave * env * 7000f).toInt().toShort()
        }
    }

    private fun synthGiggle(sr: Int): ShortArray {
        val len = (sr * 0.55f).toInt()
        return ShortArray(len) { i ->
            val t = i / sr.toFloat()
            val pulse = absSin(t * 7.5f)
            val freq = 580f + 220f * pulse
            val env = (1f - i.toFloat() / len) * pulse
            (sin(2.0 * PI * freq * t) * env * 8500f).toInt().toShort()
        }
    }

    private fun synthJump(sr: Int): ShortArray {
        val len = (sr * 0.28f).toInt()
        return ShortArray(len) { i ->
            val p = i.toFloat() / len
            val freq = 260f + 560f * p
            val env = (1f - p)
            (sin(2.0 * PI * freq * (i / sr.toFloat())) * env * 9500f).toInt().toShort()
        }
    }

    private fun synthCoin(sr: Int): ShortArray {
        val len = (sr * 0.30f).toInt()
        return ShortArray(len) { i ->
            val t = i / sr.toFloat()
            val freq = if (i < len / 3) 987.77f else 1318.51f
            val env = exp(-5.0 * t).toFloat()
            (sin(2.0 * PI * freq * t) * env * 10000f).toInt().toShort()
        }
    }

    private fun synthBubble(sr: Int): ShortArray {
        val len = (sr * 0.18f).toInt()
        return ShortArray(len) { i ->
            val p = i.toFloat() / len
            val freq = 420f + 780f * p * p
            val env = sin(PI * p).toFloat()
            (sin(2.0 * PI * freq * (i / sr.toFloat())) * env * 8000f).toInt().toShort()
        }
    }

    private fun synthCrunch(sr: Int): ShortArray {
        val len = (sr * 0.25f).toInt()
        return ShortArray(len) { i ->
            val p = i.toFloat() / len
            val env = exp(-8.0 * ((i % (sr / 10)) / sr.toFloat())).toFloat() * (1f - p)
            val n = (((i * 1103515245 + 12345) ushr 16) and 0x7fff) / 16384f - 1f
            (n * env * 7500f).toInt().toShort()
        }
    }

    private fun synthSip(sr: Int): ShortArray {
        val len = (sr * 0.24f).toInt()
        return ShortArray(len) { i ->
            val p = i.toFloat() / len
            val freq = 340f + 300f * p
            val env = sin(PI * p).toFloat()
            (sin(2.0 * PI * freq * (i / sr.toFloat())) * env * 7500f).toInt().toShort()
        }
    }

    private fun synthYawn(sr: Int): ShortArray {
        val len = (sr * 0.65f).toInt()
        return ShortArray(len) { i ->
            val p = i.toFloat() / len
            val freq = 480f - 240f * p
            val env = sin(PI * p).toFloat()
            (sin(2.0 * PI * freq * (i / sr.toFloat())) * env * 7500f).toInt().toShort()
        }
    }

    private fun absSin(x: Float): Float {
        val s = sin(PI * x).toFloat()
        return if (s < 0f) -s else s
    }

    private fun playBuffer(samples: ShortArray, sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        val durationMs = (samples.size * 1000L) / sampleRate + 40L
        Thread.sleep(durationMs)
        track.stop()
        track.release()
    }
}
