/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The BlissRoms Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.blissroms.updater.data.source.network

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import org.blissroms.updater.R
import org.blissroms.updater.deviceinfo.DeviceInfoUtils
import java.io.IOException
import java.util.concurrent.TimeUnit

class UpdatesNetworkDataSource(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val serverUrl: String
        get() {
            val base = DeviceInfoUtils.updaterUri.trim().ifEmpty {
                context.getString(R.string.updater_server_url)
            }
            require(base.startsWith("https://")) {
                "Update server URL must use HTTPS: $base"
            }
            return base
                .replace("{device}", DeviceInfoUtils.device)
                .replace("{variant}", DeviceInfoUtils.releaseVariant)
        }

    private val changelogUrl: String
        get() {
            val base = context.getString(R.string.changelog_server_url)
            require(base.startsWith("https://")) {
                "Changelog server URL must use HTTPS: $base"
            }
            val device = DeviceInfoUtils.device.trim()
            require(device.isNotEmpty()) { "Device codename is not set" }
            return base.replace("{device}", device)
        }

    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun fetchUpdates(): List<NetworkUpdate> {
        val request = Request.Builder()
            .url(serverUrl)
            .build()

        val responseBody = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Unexpected HTTP status: ${response.code}")
            }

            response.body?.string() ?: throw IOException("Empty response body")
        }

        val element = json.parseToJsonElement(responseBody)
        if (element is JsonArray) {
            return json.decodeFromJsonElement<List<NetworkUpdate>>(element)
        }
        return json.decodeFromJsonElement<LegacyUpdatesResponse>(element).response
            .map { it.toNetworkUpdate(DeviceInfoUtils.sdkLevel) }
    }

    fun fetchBlissBuilds(): BlissBuildsResponse {
        val request = Request.Builder()
            .url(changelogUrl)
            .build()

        val responseBody = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Unexpected HTTP status: ${response.code}")
            }

            response.body?.string() ?: throw IOException("Empty response body")
        }

        return json.decodeFromString<BlissBuildsResponse>(responseBody)
    }
}
