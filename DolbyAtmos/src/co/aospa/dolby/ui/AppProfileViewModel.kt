/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import co.aospa.dolby.R
import co.aospa.dolby.data.AppProfileManager
import co.aospa.dolby.domain.models.AppProfileUiState
import co.aospa.dolby.utils.ToastHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val appProfileManager = AppProfileManager(application)
    private val context = application

    private val _uiState = MutableStateFlow<AppProfileUiState>(AppProfileUiState.Loading)
    val uiState: StateFlow<AppProfileUiState> = _uiState.asStateFlow()

    init {
        loadApps()
    }

    fun loadApps() {
        viewModelScope.launch {
            try {
                _uiState.value = AppProfileUiState.Loading
                _uiState.value =
                    AppProfileUiState.Success(
                        apps = appProfileManager.getInstalledApps(),
                        appsWithProfiles = appProfileManager.getAppsWithProfiles(),
                    )
            } catch (e: Exception) {
                _uiState.value =
                    AppProfileUiState.Error(
                        e.message ?: context.getString(R.string.app_profiles_unknown_error)
                    )
            }
        }
    }

    fun setAppProfile(packageName: String, profile: Int) {
        viewModelScope.launch {
            if (profile == -1) {
                appProfileManager.removeAppProfile(packageName)
                ToastHelper.showToast(context, R.string.app_profile_reset_toast)
            } else {
                appProfileManager.setAppProfile(packageName, profile)
                ToastHelper.showToast(
                    context,
                    context.getString(R.string.app_profile_set_toast, getProfileName(profile)),
                )
            }
            loadApps()
        }
    }

    fun clearAllAppProfiles() {
        viewModelScope.launch {
            appProfileManager.clearAllAppProfiles()
            ToastHelper.showToast(context, R.string.app_profiles_cleared_toast)
            loadApps()
        }
    }

    private fun getProfileName(profile: Int): String {
        val profiles = context.resources.getStringArray(R.array.dolby_profile_entries)
        val profileValues = context.resources.getStringArray(R.array.dolby_profile_values)
        val index = profileValues.indexOfFirst { it.toIntOrNull() == profile }
        return if (index >= 0) {
            profiles[index]
        } else {
            context.getString(R.string.dolby_unknown)
        }
    }
}
