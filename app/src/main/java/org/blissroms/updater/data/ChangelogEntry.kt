/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-FileCopyrightText: 2026 The BlissRoms Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.blissroms.updater.data

data class ChangelogEntry(
    val id: String,
    val version: String,
    val buildDate: String,
    val variantName: String? = null,
    val variantSlug: String? = null,
    val filename: String? = null,
    val content: String,
)
