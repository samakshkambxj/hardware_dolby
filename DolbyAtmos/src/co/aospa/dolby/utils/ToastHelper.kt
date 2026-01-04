/*
 * Copyright (C) 2026 samakshkambxj
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.utils

import android.content.Context
import android.widget.Toast

object ToastHelper {
    private var currentToast: Toast? = null

    @JvmStatic
    fun showToast(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        currentToast?.cancel()
        currentToast = Toast.makeText(context.applicationContext, message, duration)
        currentToast?.show()
    }

    @JvmStatic
    fun showToast(context: Context, messageRes: Int, duration: Int = Toast.LENGTH_SHORT) {
        showToast(context, context.getString(messageRes), duration)
    }
}
