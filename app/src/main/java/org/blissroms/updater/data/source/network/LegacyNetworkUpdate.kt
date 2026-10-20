/*
 * SPDX-FileCopyrightText: 2026 The BlissRoms Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalSerializationApi::class)

package org.blissroms.updater.data.source.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class LegacyUpdatesResponse(
    @SerialName("response") val response: List<LegacyNetworkUpdate> = emptyList(),
)

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class LegacyNetworkUpdate(
    @SerialName("datetime") val datetime: Long,
    @SerialName("filename") val filename: String,
    @SerialName("id") val id: String,
    @SerialName("size") val size: Long,
    @SerialName("url") val url: String,
    @SerialName("version") val version: String,
)

fun LegacyNetworkUpdate.toNetworkUpdate(sdkLevel: Int) = NetworkUpdate(
    datetime = datetime,
    version = version,
    files = listOf(
        NetworkUpdateFile(
            filename = filename,
            osSdkLevel = sdkLevel,
            sha256 = id,
            size = size,
            url = url,
        )
    ),
)
