/*
 * Copyright (C) 2023 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.samples.socialite.data.hyperflow

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Captures PCM audio from the microphone and invokes [onChunk] for each buffer.
 * Uses 16kHz mono 16-bit PCM (common for speech/STT).
 */
class VoiceCapture(
    private val onChunk: (ByteArray) -> Unit,
) {
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val chunkSizeMs = 100
    private val bufferSizeInBytes = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
        .coerceAtLeast((sampleRate * 2 * chunkSizeMs / 1000)) // 2 bytes per sample

    fun start(scope: kotlinx.coroutines.CoroutineScope) {
        if (captureJob?.isActive == true) return
        captureJob = scope.launch(Dispatchers.IO) {
            withContext(Dispatchers.IO) {
                runCapture()
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }

    private fun runCapture() {
        if (bufferSizeInBytes <= 0) {
            Log.e(TAG, "Invalid buffer size")
            return
        }
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSizeInBytes,
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "AudioRecord permission denied", e)
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            record.release()
            return
        }
        audioRecord = record
        val buffer = ByteArray(bufferSizeInBytes)
        record.startRecording()
        Log.d(TAG, "Voice capture started")
        try {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val chunk = buffer.copyOf(read)
                    onChunk(chunk)
                } else if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
                    break
                }
            }
        } finally {
            record.stop()
            record.release()
            audioRecord = null
            Log.d(TAG, "Voice capture stopped")
        }
    }

    companion object {
        private const val TAG = "VoiceCapture"
    }
}
