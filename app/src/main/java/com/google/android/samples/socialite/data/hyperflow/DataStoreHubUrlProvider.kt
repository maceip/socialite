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

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.hyperflowDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hyperflow_settings",
)
private val HUB_URL_KEY = stringPreferencesKey("hub_url")

@Singleton
class DataStoreHubUrlProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : HubUrlProvider {

    override suspend fun getHubUrl(): String {
        return context.hyperflowDataStore.data.map { prefs ->
            prefs[HUB_URL_KEY] ?: HyperflowProtocol.DEFAULT_HUB_URL_EMULATOR
        }.first()
    }

    override val hubUrlFlow: Flow<String> =
        context.hyperflowDataStore.data.map { prefs ->
            prefs[HUB_URL_KEY] ?: HyperflowProtocol.DEFAULT_HUB_URL_EMULATOR
        }

    override suspend fun setHubUrl(url: String) {
        context.hyperflowDataStore.edit { prefs ->
            prefs[HUB_URL_KEY] = url.ifBlank { HyperflowProtocol.DEFAULT_HUB_URL_EMULATOR }
        }
    }
}
