/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.domain.models

import co.aospa.dolby.data.AppInfo

sealed class AppProfileUiState {
    data object Loading : AppProfileUiState()

    data class Success(
        val apps: List<AppInfo>,
        val appsWithProfiles: Map<String, Int>,
    ) : AppProfileUiState()

    data class Error(val message: String) : AppProfileUiState()
}
