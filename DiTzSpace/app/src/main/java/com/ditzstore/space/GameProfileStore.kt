package com.ditzstore.space

import android.content.Context

object GameProfileStore {
    private const val PREFS = "game_profiles"
    private const val ACTIVE_PACKAGE = "active_package"

    fun profileFor(context: Context, packageName: String): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(packageName, "BALANCED") ?: "BALANCED"

    fun saveProfile(context: Context, packageName: String, profile: String) {
        require(profile in setOf("BALANCED", "PERFORMANCE", "BATTERY"))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(packageName, profile).apply()
    }

    fun setActivePackage(context: Context, packageName: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ACTIVE_PACKAGE, packageName).apply()
    }

    fun activePackage(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ACTIVE_PACKAGE, null)
}
