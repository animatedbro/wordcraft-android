package com.artcraft.wordcraft.util

import android.util.Log

object AppLogger {
    private const val TAG = "WordCraft"

    fun i(area: String, message: String) {
        Log.i(TAG, "[$area] $message")
    }

    fun w(area: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(TAG, "[$area] $message", throwable)
        } else {
            Log.w(TAG, "[$area] $message")
        }
    }

    fun e(area: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(TAG, "[$area] $message", throwable)
        } else {
            Log.e(TAG, "[$area] $message")
        }
    }
}
