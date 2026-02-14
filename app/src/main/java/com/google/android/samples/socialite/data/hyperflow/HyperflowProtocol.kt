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

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Hyperflow RPC protocol types.
 * Mirrors schema/hyperflow-rpc.ts and hyperflow-gui JSON-RPC.
 */
object HyperflowProtocol {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    const val DEFAULT_HUB_URL_EMULATOR = "ws://10.0.2.2:3000/ws"
    const val DEFAULT_HUB_URL_DEVICE = "ws://192.168.1.1:3000/ws"

    fun buildConnectMessage(clientInfo: ClientInfo): String {
        return buildJsonObject {
            put("method", "connect")
            put("params", buildJsonObject {
                put("clientInfo", buildJsonObject {
                    put("id", clientInfo.id)
                    put("type", clientInfo.type)
                    put("version", clientInfo.version)
                })
            })
        }.toString()
    }

    fun buildVoiceChunkMessage(dataBase64: String): String {
        return buildJsonObject {
            put("method", "voice_chunk")
            put("params", buildJsonObject { put("data", dataBase64) })
        }.toString()
    }

    fun buildVoiceStopMessage(): String {
        return buildJsonObject {
            put("method", "voice_stop")
        }.toString()
    }

    fun buildStartSttMessage(): String {
        return buildJsonObject {
            put("method", "start_stt")
        }.toString()
    }

    fun buildStopSttMessage(): String {
        return buildJsonObject {
            put("method", "stop_stt")
        }.toString()
    }

    fun parseIncomingMessage(jsonStr: String): IncomingMessage? {
        return try {
            val obj = json.parseToJsonElement(jsonStr)
            if (obj !is JsonObject) return null
            val method = obj["method"]?.jsonPrimitive?.content ?: return null
            val params = obj["params"] as? JsonObject
            IncomingMessage(method = method, params = params)
        } catch (_: Exception) {
            null
        }
    }
}

@Serializable
data class ClientInfo(
    val id: String,
    val type: String = "mobile",
    val version: String,
)

@Serializable
data class IncomingMessage(
    val method: String,
    val params: JsonObject? = null,
)

sealed class HyperflowEvent {
    data class SttDelta(val text: String) : HyperflowEvent()
    data class SttFinal(val text: String) : HyperflowEvent()
    data class AgentOutput(val text: String) : HyperflowEvent()
    data class FileChange(val path: String, val changeType: String) : HyperflowEvent()
    data class StatusUpdate(val component: String, val status: String) : HyperflowEvent()

    sealed class ControllerCommand : HyperflowEvent() {
        data class OpenFile(val path: String, val line: Int?, val col: Int?) : ControllerCommand()
        data class InsertText(val text: String) : ControllerCommand()
        data class Notify(val title: String, val message: String) : ControllerCommand()
        data class RunAction(val action: String) : ControllerCommand()
    }
}
