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

package com.google.android.samples.socialite.ui.walkie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.samples.socialite.BuildConfig
import com.google.android.samples.socialite.data.hyperflow.ClientInfo
import com.google.android.samples.socialite.data.hyperflow.HyperflowEvent
import com.google.android.samples.socialite.data.hyperflow.HyperflowHubService
import com.google.android.samples.socialite.data.hyperflow.VoiceCapture
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class WalkieViewModel @Inject constructor(
    private val hubService: HyperflowHubService,
) : ViewModel() {

    private val voiceCapture by lazy { VoiceCapture { hubService.pushVoiceChunk(it) } }

    val connectionState = hubService.connectionState
    val lastTranscription = hubService.lastTranscription

    private val _recentEvents = MutableStateFlow<List<HyperflowEvent>>(emptyList())
    val recentEvents: StateFlow<List<HyperflowEvent>> = _recentEvents.asStateFlow()

    private val _pendingNotify = MutableStateFlow<HyperflowEvent.ControllerCommand.Notify?>(null)
    val pendingNotify: StateFlow<HyperflowEvent.ControllerCommand.Notify?> = _pendingNotify.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    init {
        viewModelScope.launch {
            hubService.events.collect { event ->
                _recentEvents.value = (listOf(event) + _recentEvents.value).take(MAX_RECENT_EVENTS)
                if (event is HyperflowEvent.ControllerCommand.Notify) {
                    _pendingNotify.value = event
                }
            }
        }
    }

    fun connect() {
        val clientInfo = ClientInfo(
            id = "socialite-android",
            type = "mobile",
            version = BuildConfig.VERSION_NAME ?: "1.0",
        )
        hubService.connect(clientInfo)
    }

    fun disconnect() {
        hubService.disconnect()
    }

    fun startRecording() {
        if (hubService.isConnected()) {
            _isRecording.value = true
            voiceCapture.start(viewModelScope)
        }
    }

    fun stopRecording() {
        _isRecording.value = false
        voiceCapture.stop()
        if (hubService.isConnected()) {
            hubService.stopVoice()
        }
    }

    fun clearTranscription() {
        hubService.clearTranscription()
    }

    fun clearPendingNotify() {
        _pendingNotify.value = null
    }

    override fun onCleared() {
        super.onCleared()
        if (_isRecording.value) {
            voiceCapture.stop()
            _isRecording.value = false
        }
    }

    companion object {
        private const val MAX_RECENT_EVENTS = 50
    }
}
