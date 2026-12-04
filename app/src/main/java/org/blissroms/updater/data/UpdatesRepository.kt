/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.blissroms.updater.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import org.blissroms.updater.data.source.local.UpdatesLocalDataSource
import org.blissroms.updater.data.source.network.UpdatesNetworkDataSource
import org.blissroms.updater.data.source.network.toChangelogEntry
import org.blissroms.updater.data.source.network.toUpdate
import org.blissroms.updater.deviceinfo.DeviceInfoUtils
import org.blissroms.updater.notifications.NotificationHelper
import org.blissroms.updater.util.NetworkMonitor
import java.io.IOException

private const val TAG = "UpdatesRepository"

class UpdatesRepository(
    private val networkMonitor: NetworkMonitor,
    private val notificationHelper: NotificationHelper,
    private val networkDataSource: UpdatesNetworkDataSource,
    private val localDataSource: UpdatesLocalDataSource,
) {
    fun observeLocalUpdates(): Flow<List<Update>> = localDataSource.observeUpdates()

    /**
     * Fetches the changelog for the relevant build:
     * - If [targetUpdate] is present (new build available), fetches the changelog for that build.
     * - If [targetUpdate] is null (device is up to date), matches and fetches the changelog for the installed build.
     */
    suspend fun fetchChangelogForBuild(targetUpdate: Update?): ChangelogEntry? = withContext(Dispatchers.IO) {
        if (!networkMonitor.currentNetworkState.isOnline) {
            throw IOException("No internet connection")
        }

        val response = networkDataSource.fetchBlissBuilds()
        val builds = response.data
        if (builds.isEmpty()) return@withContext null

        val currentVariant = DeviceInfoUtils.releaseVariant.trim()
        val installedBuild = DeviceInfoUtils.blissBuild.trim()

        val matchedBuild = if (targetUpdate != null) {
            // Case 1: A new update is available on OTA
            builds.find {
                it.filename?.removeSuffix(".zip").equals(targetUpdate.name.removeSuffix(".zip"), ignoreCase = true)
            } ?: builds.filter {
                currentVariant.isEmpty() || it.variant?.slug.equals(currentVariant, ignoreCase = true)
            }.find {
                it.version.equals(targetUpdate.version, ignoreCase = true)
            } ?: builds.firstOrNull {
                currentVariant.isEmpty() || it.variant?.slug.equals(currentVariant, ignoreCase = true)
            } ?: builds.firstOrNull()
        } else {
            // Case 2: No new update available (installed build matches OTA)
            val buildDateStr = if (DeviceInfoUtils.buildDateTimestamp > 0) {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                sdf.format(java.util.Date(DeviceInfoUtils.buildDateTimestamp * 1000L))
            } else ""

            builds.find {
                installedBuild.isNotEmpty() &&
                    it.filename?.removeSuffix(".zip").equals(installedBuild.removeSuffix(".zip"), ignoreCase = true)
            } ?: builds.filter {
                currentVariant.isEmpty() || it.variant?.slug.equals(currentVariant, ignoreCase = true)
            }.find {
                buildDateStr.isNotEmpty() && it.buildDate == buildDateStr
            } ?: builds.firstOrNull {
                currentVariant.isEmpty() || it.variant?.slug.equals(currentVariant, ignoreCase = true)
            } ?: builds.firstOrNull()
        }

        matchedBuild?.toChangelogEntry()
    }

    /**
     * Fetches available updates from the server, syncs the local database, and posts a
     * notification if new updates are found. Callers observe [observeLocalUpdates] for results —
     * Room only emits when the stored data actually changes.
     *
     * @return the timestamp of the fetch, or null if skipped due to no network.
     * @throws IOException on network or HTTP errors.
     * @throws SerializationException if the response cannot be parsed.
     */
    suspend fun fetchUpdates(): Long? {
        if (!networkMonitor.currentNetworkState.isOnline) return null

        val networkUpdates = withContext(Dispatchers.IO) {
            networkDataSource.fetchUpdates().map { it.toUpdate() }.filter { filterUpdates(it) }
        }

        if (networkUpdates.isEmpty()) return System.currentTimeMillis()

        val networkIds = networkUpdates.map { it.downloadId }.toSet()

        val localUpdates = withContext(Dispatchers.IO) {
            localDataSource.getUpdates()
        }.associateBy { it.downloadId }

        if (localUpdates.isNotEmpty() && networkUpdates.any { it.downloadId !in localUpdates }) {
            notificationHelper.showNewUpdatesNotification()
        }

        withContext(Dispatchers.IO) {
            // Merge local state into each network update and upsert into the DB.
            // Room's observeUpdates() Flow will emit automatically if anything changed.
            networkUpdates.forEach { networkUpdate ->
                val local = localUpdates[networkUpdate.downloadId]
                val update = if (local != null && local.status.persistentStatus > 0) {
                    networkUpdate.copy(status = local.status, file = local.file)
                } else {
                    networkUpdate
                }
                localDataSource.addUpdate(update)
            }

            // Delete temp files and DB entries for updates no longer advertised by the server.
            localUpdates.values.filter {
                it.downloadId !in networkIds && it.downloadId != Update.LOCAL_ID &&
                        it.downloadUrl != null
            }.forEach {
                it.file?.delete()
                localDataSource.removeUpdate(it.downloadId)
            }
        }

        return System.currentTimeMillis()
    }

    private fun filterUpdates(update: Update): Boolean {
        val isCurrentBuild = update.timestamp == DeviceInfoUtils.buildDateTimestamp
        val isOlderBuild = update.timestamp < DeviceInfoUtils.buildDateTimestamp

        if (!DeviceInfoUtils.isDowngradingAllowed && (isOlderBuild || isCurrentBuild)) {
            Log.d(TAG, "${update.name} is not newer than the current build")
            return false
        }

        // Missing os_sdk_level serializes as 0; treat as unknown rather than older.
        if (update.osSdkLevel > 0 && update.osSdkLevel < DeviceInfoUtils.sdkLevel) {
            Log.d(TAG, "${update.name} is older than current Android version")
            return false
        }

        return true
    }
}
