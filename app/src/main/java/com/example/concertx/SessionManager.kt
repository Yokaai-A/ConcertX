package com.example.concertx

import android.content.Context

object SessionManager {
    private const val PREF = "concertx_session"

    fun start(context: Context, userId: Int, username: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("logged_in", true)
            .putInt("user_id", userId)
            .putString("username", username)
            .apply()
    }

    fun isLoggedIn(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("logged_in", false)

    fun userId(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("user_id", -1)

    fun username(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("username", "") ?: ""

    fun logout(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
