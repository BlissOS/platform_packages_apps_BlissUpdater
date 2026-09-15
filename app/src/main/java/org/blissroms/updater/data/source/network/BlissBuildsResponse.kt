/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The BlissRoms Project
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(ExperimentalSerializationApi::class)

package org.blissroms.updater.data.source.network

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import org.blissroms.updater.data.ChangelogEntry

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class BlissBuildsResponse(
    @SerialName("data") val data: List<BlissBuildItem> = emptyList(),
)

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class BlissBuildItem(
    @SerialName("id") val id: String? = null,
    @SerialName("version") val version: String? = null,
    @SerialName("version_major") val versionMajor: Int? = null,
    @SerialName("version_minor") val versionMinor: Int? = null,
    @SerialName("version_patch") val versionPatch: Int? = null,
    @SerialName("build_date") val buildDate: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("filename") val filename: String? = null,
    @SerialName("file_size") val fileSize: Long? = null,
    @SerialName("formatted_file_size") val formattedFileSize: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("variant") val variant: BlissVariant? = null,
    @SerialName("changelog") val changelog: BlissChangelog? = null,
    @SerialName("channel") val channel: BlissChannel? = null,
)

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class BlissVariant(
    @SerialName("name") val name: String? = null,
    @SerialName("slug") val slug: String? = null,
)

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class BlissChannel(
    @SerialName("name") val name: String? = null,
    @SerialName("slug") val slug: String? = null,
    @SerialName("stability_level") val stabilityLevel: Int? = null,
)

@Suppress("PROVIDED_RUNTIME_TOO_LOW")
@Serializable
@JsonIgnoreUnknownKeys
data class BlissChangelog(
    @SerialName("content") val content: String? = null,
    @SerialName("format") val format: String? = null,
)

fun BlissBuildItem.toChangelogEntry(): ChangelogEntry? {
    val changelogContent = changelog?.content?.trim()
    if (changelogContent.isNullOrEmpty()) return null

    return ChangelogEntry(
        id = id ?: filename ?: buildDate ?: changelogContent.hashCode().toString(),
        version = version.orEmpty(),
        buildDate = buildDate.orEmpty(),
        variantName = variant?.name,
        variantSlug = variant?.slug,
        filename = filename,
        content = changelogContent,
    )
}
