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

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HyperflowHubService @Inject constructor(
    private val hubUrlProvider: HubUrlProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<HyperflowEvent>(replay = 0, extraBufferCapacity = 64)
    val events: SharedFlow<HyperflowEvent> = _events.asSharedFlow()

    private val _lastTranscription = MutableStateFlow("")
    val lastTranscription: StateFlow<String> = _lastTranscription.asStateFlow()

    fun connect(clientInfo: ClientInfo) {
        scope.launch {
            val url = hubUrlProvider.getHubUrl()
            if (url.isBlank()) {
                _connectionState.value = ConnectionState.Error("Hub URL not configured")
                return@launch
            }
            connectInternal(url, clientInfo)
        }
    }

    private fun connectInternal(url: String, clientInfo: ClientInfo) {
        if (webSocket != null) {
            disconnect()
        }
        _connectionState.value = ConnectionState.Connecting(url)

        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    _connectionState.value = ConnectionState.Connected
                    val connectMsg = HyperflowProtocol.buildConnectMessage(clientInfo)
                    webSocket.send(connectMsg)
                    Log.d(TAG, "Connected and sent handshake")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handleIncomingMessage(text)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    _connectionState.value = ConnectionState.Disconnected
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    _connectionState.value = ConnectionState.Error(t.message ?: "Unknown error")
                    Log.e(TAG, "WebSocket failed", t)
                }
            }
        })
    }

    private suspend fun handleIncomingMessage(text: String) {
        val msg = HyperflowProtocol.parseIncomingMessage(text) ?: return
        when (msg.method) {
            "stt_delta" -> {
                val textParam = msg.params?.get("text")?.jsonPrimitive?.content ?: ""
                _lastTranscription.value = textParam
                _events.emit(HyperflowEvent.SttDelta(textParam))
            }
            "stt_final" -> {
                val textParam = msg.params?.get("text")?.jsonPrimitive?.content ?: ""
                _lastTranscription.value = textParam
                _events.emit(HyperflowEvent.SttFinal(textParam))
            }
            "agentOutput", "agentMessage/delta" -> {
                val textParam = msg.params?.get("delta")?.jsonPrimitive?.content
                    ?: msg.params?.get("text")?.jsonPrimitive?.content ?: ""
                _events.emit(HyperflowEvent.AgentOutput(textParam))
            }
            "fileChange" -> {
                val path = msg.params?.get("path")?.jsonPrimitive?.content ?: ""
                val changeType = msg.params?.get("changeType")?.jsonPrimitive?.content ?: "modified"
                _events.emit(HyperflowEvent.FileChange(path, changeType))
            }
            "statusUpdate" -> {
                val component = msg.params?.get("component")?.jsonPrimitive?.content ?: ""
                val status = msg.params?.get("status")?.jsonPrimitive?.content ?: ""
                _events.emit(HyperflowEvent.StatusUpdate(component, status))
            }
            "execute" -> {
                val type = msg.params?.get("type")?.jsonPrimitive?.content
                when (type) {
                    "openFile" -> {
                        val path = msg.params?.get("path")?.jsonPrimitive?.content ?: ""
                        val line = msg.params?.get("line")?.jsonPrimitive?.content?.toIntOrNull()
                        val col = msg.params?.get("col")?.jsonPrimitive?.content?.toIntOrNull()
                        _events.emit(HyperflowEvent.ControllerCommand.OpenFile(path, line, col))
                    }
                    "insertText" -> {
                        val text = msg.params?.get("text")?.jsonPrimitive?.content ?: ""
                        _events.emit(HyperflowEvent.ControllerCommand.InsertText(text))
                    }
                    "notify" -> {
                        val title = msg.params?.get("title")?.jsonPrimitive?.content ?: ""
                        val message = msg.params?.get("message")?.jsonPrimitive?.content ?: ""
                        _events.emit(HyperflowEvent.ControllerCommand.Notify(title, message))
                    }
                    "runAction" -> {
                        val action = msg.params?.get("action")?.jsonPrimitive?.content ?: ""
                        _events.emit(HyperflowEvent.ControllerCommand.RunAction(action))
                    }
                }
            }
        }
    }

    fun disconnect() {
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    fun pushVoiceChunk(data: ByteArray) {
        val base64 = Base64.encodeToString(data, Base64.NO_WRAP)
        val msg = HyperflowProtocol.buildVoiceChunkMessage(base64)
        webSocket?.send(msg)
    }

    fun stopVoice(): Boolean {
        val msg = HyperflowProtocol.buildVoiceStopMessage()
        return webSocket?.send(msg) ?: false
    }

    fun sendStartStt() {
        webSocket?.send(HyperflowProtocol.buildStartSttMessage())
    }

    fun sendStopStt() {
        webSocket?.send(HyperflowProtocol.buildStopSttMessage())
    }

    fun clearTranscription() {
        _lastTranscription.value = ""
    }

    fun isConnected(): Boolean = _connectionState.value == ConnectionState.Connected

    sealed class ConnectionState {
        object Disconnected : ConnectionState()
        data class Connecting(val url: String) : ConnectionState()
        object Connected : ConnectionState()
        data class Error(val message: String) : ConnectionState()
    }

    companion object {
        private const val TAG = "HyperflowHubService"
    }
}
