package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt

class VoiceMimicEngine(private val scope: CoroutineScope) {

    private var recordJob: Job? = null
    private var playbackJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlayingMimic = MutableStateFlow(false)
    val isPlayingMimic: StateFlow<Boolean> = _isPlayingMimic.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _mimicMouthOpen = MutableStateFlow(0f)
    val mimicMouthOpen: StateFlow<Float> = _mimicMouthOpen.asStateFlow()

    // In-memory only: never persisted to disk or uploaded to any server
    private val capturedSamples = ArrayList<Short>()

    @SuppressLint("MissingPermission")
    fun startRecording(
        onStatusError: (String) -> Unit,
        onAutoStopped: (hasAudio: Boolean) -> Unit,
    ) {
        stopAll()
        capturedSamples.clear()

        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            onStatusError("Audio recorder unsupported on this device.")
            return
        }

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord init failed", e)
            onStatusError("Could not access microphone.")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onStatusError("Microphone failed to initialize.")
            return
        }

        _isRecording.value = true
        recordJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(minBuf / 2)
            val maxSamples = sampleRate * 8 // 8 seconds max per mimic clip
            try {
                recorder.startRecording()
                while (isActive && _isRecording.value && capturedSamples.size < maxSamples) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i]
                            capturedSamples.add(s)
                            sumSq += s.toDouble() * s.toDouble()
                        }
                        val rms = sqrt(sumSq / read) / 14000.0
                        _liveLevel.value = rms.toFloat().coerceIn(0f, 1f)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Recording error", e)
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
                _isRecording.value = false
                _liveLevel.value = 0f

                val peak = capturedSamples.maxOfOrNull { abs(it.toInt()) } ?: 0
                val hasAudio = capturedSamples.size > 1600 && peak > 180
                withContext(Dispatchers.Main) {
                    onAutoStopped(hasAudio)
                }
            }
        }
    }

    fun stopRecordingAndPlayMimic(
        onEmptyRecording: () -> Unit,
        onPlaybackComplete: () -> Unit,
    ) {
        if (_isRecording.value) {
            _isRecording.value = false
            scope.launch(Dispatchers.Main) {
                recordJob?.join()
                playCapturedCartoonVoice(onEmptyRecording, onPlaybackComplete)
            }
        } else {
            playCapturedCartoonVoice(onEmptyRecording, onPlaybackComplete)
        }
    }

    private fun playCapturedCartoonVoice(
        onEmptyRecording: () -> Unit,
        onPlaybackComplete: () -> Unit,
    ) {
        val peak = capturedSamples.maxOfOrNull { abs(it.toInt()) } ?: 0
        if (capturedSamples.size < 1600 || peak < 150) {
            onEmptyRecording()
            return
        }

        val pcm = capturedSamples.toShortArray()
        playbackJob?.cancel()
        _isPlayingMimic.value = true

        playbackJob = scope.launch(Dispatchers.IO) {
            // Resample playback rate 1.48x for cute cartoon high-pitched cat voice
            val playbackRate = (16000 * 1.48f).toInt()
            val minTrackBuf = AudioTrack.getMinBufferSize(
                playbackRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(playbackRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(minTrackBuf, 2048))
                .build()

            try {
                track.play()
                val chunkSize = 512
                var offset = 0
                while (isActive && offset < pcm.size) {
                    val count = minOf(chunkSize, pcm.size - offset)
                    var sumSq = 0.0
                    for (i in 0 until count) {
                        val s = pcm[offset + i].toDouble()
                        sumSq += s * s
                    }
                    val amp = (sqrt(sumSq / count) / 9000.0).toFloat().coerceIn(0f, 1f)
                    _mimicMouthOpen.value = amp
                    track.write(pcm, offset, count)
                    offset += count
                }
                track.stop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AudioTrack playback failed", e)
            } finally {
                track.release()
                _isPlayingMimic.value = false
                _mimicMouthOpen.value = 0f
                // Clear in-memory samples after playback for privacy
                capturedSamples.clear()
                withContext(Dispatchers.Main) {
                    onPlaybackComplete()
                }
            }
        }
    }

    fun stopAll() {
        _isRecording.value = false
        _isPlayingMimic.value = false
        _liveLevel.value = 0f
        _mimicMouthOpen.value = 0f
        recordJob?.cancel()
        playbackJob?.cancel()
        capturedSamples.clear()
    }

    companion object {
        private const val TAG = "VoiceMimicEngine"
    }
}
