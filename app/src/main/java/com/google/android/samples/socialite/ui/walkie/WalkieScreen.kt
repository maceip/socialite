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

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.android.samples.socialite.R
import com.google.android.samples.socialite.data.hyperflow.HyperflowEvent
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.google.android.samples.socialite.data.hyperflow.HyperflowHubService
import com.google.android.samples.socialite.ui.home.HomeAppBar
import com.google.android.samples.socialite.ui.home.HomeBackground

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun WalkieScreen(
    modifier: Modifier = Modifier,
    viewModel: WalkieViewModel = hiltViewModel(),
) {
    val permissionsState = rememberMultiplePermissionsState(
        listOf(Manifest.permission.RECORD_AUDIO),
    )
    val connectionState by viewModel.connectionState.collectAsState()
    val lastTranscription by viewModel.lastTranscription.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val recentEvents by viewModel.recentEvents.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val pendingNotify by viewModel.pendingNotify.collectAsState()

    LaunchedEffect(pendingNotify) {
        pendingNotify?.let { notify ->
            snackbarHostState.showSnackbar(
                message = notify.title.ifBlank { notify.message }.ifBlank { "Notification" },
                withDismissAction = true,
            )
            viewModel.clearPendingNotify()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
    Column(modifier = Modifier.fillMaxSize()) {
        HomeAppBar(title = stringResource(R.string.walkie))
        HomeBackground(modifier = Modifier.fillMaxSize())

        if (!permissionsState.allPermissionsGranted) {
            WalkiePermissionRationale(
                permissionsState = permissionsState,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ConnectionStatusCard(connectionState = connectionState, onConnect = { viewModel.connect() }, onDisconnect = { viewModel.disconnect() })

            Spacer(modifier = Modifier.height(32.dp))

            TranscriptionCard(
                text = lastTranscription,
                onClear = { viewModel.clearTranscription() },
            )

            Spacer(modifier = Modifier.height(32.dp))

            MicButton(
                isRecording = isRecording,
                isConnected = connectionState is HyperflowHubService.ConnectionState.Connected,
                onPress = { viewModel.startRecording() },
                onRelease = { viewModel.stopRecording() },
            )

            if (recentEvents.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                RecentEventsCard(events = recentEvents)
            }
        }
        }
    }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun WalkiePermissionRationale(
    permissionsState: com.google.accompanist.permissions.MultiplePermissionsState,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.MicOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.camera_permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { permissionsState.launchMultiplePermissionRequest() }) {
                Text(stringResource(R.string.grant_permission))
            }
        }
    }
}

@Composable
private fun RecentEventsCard(events: List<HyperflowEvent>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.walkie_events),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            events.take(10).forEach { event ->
                Text(
                    text = when (event) {
                        is HyperflowEvent.SttDelta -> "STT: ${event.text}"
                        is HyperflowEvent.SttFinal -> "Final: ${event.text}"
                        is HyperflowEvent.AgentOutput -> "Agent: ${event.text.take(80)}${if (event.text.length > 80) "…" else ""}"
                        is HyperflowEvent.FileChange -> "File: ${event.path}"
                        is HyperflowEvent.StatusUpdate -> "${event.component}: ${event.status}"
                        is HyperflowEvent.ControllerCommand.Notify -> "Notify: ${event.title} - ${event.message}"
                        is HyperflowEvent.ControllerCommand.OpenFile -> "Open: ${event.path}"
                        is HyperflowEvent.ControllerCommand.InsertText -> "Insert: ${event.text.take(40)}${if (event.text.length > 40) "…" else ""}"
                        is HyperflowEvent.ControllerCommand.RunAction -> "Action: ${event.action}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: HyperflowHubService.ConnectionState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (connectionState) {
                is HyperflowHubService.ConnectionState.Disconnected -> {
                    Text(
                        text = stringResource(R.string.walkie_status_disconnected),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onConnect) {
                        Text(stringResource(R.string.walkie_connect))
                    }
                }
                is HyperflowHubService.ConnectionState.Connecting -> {
                    Text(
                        text = stringResource(R.string.walkie_status_connecting),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                is HyperflowHubService.ConnectionState.Connected -> {
                    Text(
                        text = stringResource(R.string.walkie_status_connected),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onDisconnect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) {
                        Text(stringResource(R.string.walkie_disconnect))
                    }
                }
                is HyperflowHubService.ConnectionState.Error -> {
                    Text(
                        text = stringResource(R.string.walkie_status_error, connectionState.message),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onConnect) {
                        Text(stringResource(R.string.walkie_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptionCard(
    text: String,
    onClear: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.walkie_transcription),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (text.isBlank()) {
                Text(
                    text = stringResource(R.string.walkie_transcription_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace,
                )
            } else {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onClear,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.walkie_clear))
                }
            }
        }
    }
}

@Composable
private fun MicButton(
    isRecording: Boolean,
    isConnected: Boolean,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    val backgroundColor = when {
        isRecording -> MaterialTheme.colorScheme.errorContainer
        isConnected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(backgroundColor)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isRecording) Icons.Filled.Mic else Icons.Filled.MicOff,
            contentDescription = if (isRecording) "Stop recording" else "Start recording",
            modifier = Modifier.size(64.dp),
            tint = if (isRecording) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
