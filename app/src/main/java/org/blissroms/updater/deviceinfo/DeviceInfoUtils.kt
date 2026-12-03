/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The BlissRoms Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.blissroms.updater.deviceinfo

import android.os.Build
import android.os.SystemProperties
import android.util.Log
import com.android.settingslib.DeviceInfoUtils as SettingsLibDeviceInfoUtils

object DeviceInfoUtils : SettingsLibDeviceInfoUtils() {

    private const val PROP_AB_DEVICE = "ro.build.ab_update"
    private const val PROP_ALLOW_MAJOR_UPGRADES = "lineage.updater.allow_major_upgrades"
    private const val PROP_BLISS_BUILD = "ro.bliss.build"
    private const val PROP_BUILD_DATE = "ro.build.date.utc"
    private const val PROP_BUILD_VERSION = "ro.bliss.version"
    private const val PROP_BUILD_VERSION_INCREMENTAL = "ro.build.version.incremental"
    private const val PROP_DEVICE = "ro.bliss.device"
    private const val PROP_NEXT_DEVICE = "ro.updater.next_device"
    private const val PROP_RELEASE_TYPE = "ro.bliss.build.status"
    private const val PROP_RELEASE_VARIANT = "ro.bliss.build.variant"
    private const val PROP_UPDATER_ALLOW_DOWNGRADING = "lineage.updater.allow_downgrading"
    private const val PROP_UPDATER_URI = "bliss.updater.uri"
    /** Optional second check URL (Android props max 91 bytes; dual SF hosts use uri + uri2). */
    private const val PROP_UPDATER_URI_2 = "bliss.updater.uri2"
    private const val PROP_OTA_CHANNEL = "ro.bliss.ota.channel"
    private const val PROP_UPDATE_RECOVERY = "persist.vendor.recovery_update"

    private const val TAG = "BlissUpdater"

    // Read-only
    val androidVersion: String = Build.VERSION.RELEASE

    val buildSecurityPatch: String = Build.VERSION.SECURITY_PATCH

    val sdkLevel: Int = Build.VERSION.SDK_INT

    @JvmStatic
    val buildDateTimestamp: Long = SystemProperties.getLong(PROP_BUILD_DATE, 0)

    @JvmStatic
    val blissBuild: String = SystemProperties.get(PROP_BLISS_BUILD, "")

    @JvmStatic
    val buildVersion: String = SystemProperties.get(PROP_BUILD_VERSION, "")

    @JvmStatic
    val buildVersionIncremental: String = SystemProperties.get(PROP_BUILD_VERSION_INCREMENTAL, "")

    @JvmStatic
    val device: String = SystemProperties.get(PROP_NEXT_DEVICE, SystemProperties.get(PROP_DEVICE))

    @JvmStatic
    val isABDevice: Boolean = SystemProperties.getBoolean(PROP_AB_DEVICE, false)

    @JvmStatic
    val releaseType: String = SystemProperties.get(PROP_RELEASE_TYPE, "")

    @JvmStatic
    val releaseVariant: String = SystemProperties.get(PROP_RELEASE_VARIANT, "")

    // Mutable at runtime
    @JvmStatic
    val isDowngradingAllowed: Boolean
        get() = SystemProperties.getBoolean(PROP_UPDATER_ALLOW_DOWNGRADING, false)

    @JvmStatic
    val isMajorUpdateAllowed: Boolean
        get() = SystemProperties.getBoolean(PROP_ALLOW_MAJOR_UPGRADES, false)

    @JvmStatic
    var isRecoveryUpdateEnabled: Boolean
        get() = SystemProperties.getBoolean(PROP_UPDATE_RECOVERY, false)
        set(value) = SystemProperties.set(PROP_UPDATE_RECOVERY, value.toString())

    @JvmStatic
    val updaterUri: String
        get() {
            val primary = SystemProperties.get(PROP_UPDATER_URI, "").trim()
            val secondary = SystemProperties.get(PROP_UPDATER_URI_2, "").trim()
            return when {
                primary.isEmpty() -> secondary
                secondary.isEmpty() -> primary
                else -> "$primary,$secondary"
            }
        }

    /** OTA path token from blissify --codename / --ota-channel. Path-safe. */
    @JvmStatic
    val otaChannel: String
        get() {
            val raw = SystemProperties.get(PROP_OTA_CHANNEL, "")
            val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it in "._-" }
            return cleaned.ifEmpty { "stable" }
        }

    @JvmStatic
    fun logUpdater(message: String) {
        Log.i(TAG, message)
    }

    @JvmStatic
    fun logUpdaterWarn(message: String, tr: Throwable? = null) {
        if (tr != null) {
            Log.w(TAG, message, tr)
        } else {
            Log.w(TAG, message)
        }
    }
}
