package com.example.gymtrack.utils

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("GymTrackSession", Context.MODE_PRIVATE)

    fun createLoginSession(email: String) {
        prefs.edit().putBoolean("IS_LOGGED_IN", true).putString("EMAIL", email).apply()
    }

    fun isLoggedIn(): Boolean {
        return prefs.getBoolean("IS_LOGGED_IN", false)
    }

    fun logout() {
        prefs.edit().clear().apply()
    }
}