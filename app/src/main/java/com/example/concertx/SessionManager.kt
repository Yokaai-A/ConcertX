package com.example.concertx

import android.content.Context

object SessionManager {
    private const val PREF = "concertx_session"

    fun start(
        context: Context,
        userId: Int,
        username: String,
        email: String = "",
        phone: String = ""
    ) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("logged_in", true)
            .putInt("user_id", userId)
            .putString("username", username)
            .putString("email", email)
            .putString("phone", phone)
            .apply()
    }

    fun isLoggedIn(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("logged_in", false)

    fun hasValidSession(context: Context): Boolean {
        if (!isLoggedIn(context) || userId(context) <= 0) return false
        return DatabaseHelper(context).use { it.userExists(userId(context)) }
    }

    fun requireValidSession(activity: android.app.Activity): Boolean {
        if (hasValidSession(activity)) return true
        val expired = isLoggedIn(activity)
        logout(activity)
        if (expired) android.widget.Toast.makeText(activity, "Your session expired. Please log in again.", android.widget.Toast.LENGTH_LONG).show()
        activity.startActivity(android.content.Intent(activity, LoginActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        activity.finish()
        return false
    }

    fun userId(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("user_id", -1)

    fun username(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("username", "") ?: ""

    fun email(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("email", "") ?: ""

    fun phone(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("phone", "") ?: ""

    fun logout(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun getRecentSearches(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString("recent_searches", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("|").filter { it.isNotBlank() }
    }

    fun addRecentSearch(context: Context, query: String) {
        val clean = query.trim().replace("|", "")
        if (clean.length < 2) return
        val current = getRecentSearches(context)
            .filterNot { it.equals(clean, ignoreCase = true) }
            .toMutableList()
        current.add(0, clean)
        val trimmed = current.take(5).joinToString("|")
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("recent_searches", trimmed)
            .apply()
    }

    fun clearRecentSearches(context: Context) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .remove("recent_searches")
            .apply()
    }
}
