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

    /**
     * Expand placeholders and split comma-separated bliss.updater.uri templates.
     * Default string resource is used only when the system property is empty.
     */
    private val serverUrls: List<String>
        get() {
            val raw = DeviceInfoUtils.updaterUri.trim().ifEmpty {
                context.getString(R.string.updater_server_url).trim()
            }
            require(raw.isNotEmpty()) {
                "No OTA server configured; set bliss.updater.uri"
            }
            return raw.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { expandTemplate(it) }
                .onEach { url ->
                    require(url.startsWith("https://")) {
                        "Update server URL must use HTTPS: $url"
                    }
                }
        }

    private fun expandTemplate(template: String): String {
        return template
            .replace("{device}", DeviceInfoUtils.device)
            .replace("{variant}", DeviceInfoUtils.releaseVariant.ifEmpty { "vanilla" })
            .replace("{type}", DeviceInfoUtils.releaseType.lowercase())
            .replace("{incr}", DeviceInfoUtils.buildVersionIncremental)
            .replace("{channel}", DeviceInfoUtils.otaChannel)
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
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Try each configured check URL. Log and skip failures; return the merged
     * catalog (newest datetime wins on duplicate filenames). If every URL fails,
     * return an empty list so the UI fails gracefully instead of crashing.
     */
    fun fetchUpdates(): List<NetworkUpdate> {
        val urls = serverUrls
        val merged = LinkedHashMap<String, NetworkUpdate>()
        var successes = 0

        for (url in urls) {
            DeviceInfoUtils.logUpdater("OTA check GET $url")
            try {
                val body = getBody(url)
                val updates = parseUpdates(body)
                DeviceInfoUtils.logUpdater("OTA check OK $url → ${updates.size} update(s)")
                successes++
                for (update in updates) {
                    val key = update.files.firstOrNull()?.filename
                        ?: "${update.version}:${update.datetime}"
                    val existing = merged[key]
                    if (existing == null || update.datetime > existing.datetime) {
                        merged[key] = update
                    }
                }
            } catch (e: Exception) {
                DeviceInfoUtils.logUpdaterWarn("OTA check failed for $url: ${e.message}", e)
            }
        }

        if (successes == 0) {
            DeviceInfoUtils.logUpdaterWarn(
                "No OTA catalog reachable (${urls.size} URL(s) tried); continuing with no updates",
            )
            return emptyList()
        }

        return merged.values.sortedByDescending { it.datetime }
    }

    private fun getBody(url: String): String {
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Unexpected HTTP status: ${response.code}")
            }
            response.body?.string() ?: throw IOException("Empty response body")
        }
    }

    private fun parseUpdates(responseBody: String): List<NetworkUpdate> {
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
