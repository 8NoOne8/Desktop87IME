package com.example.desktop87ime

import android.content.Context

object KeyboardPrefs {
    const val DEFAULT_HEIGHT_PERCENT = 45
    const val DEFAULT_HIT_BOX_PERCENT = 135

    private const val PREFS_NAME = "desktop87_keyboard_prefs"
    private const val KEY_HEIGHT_PERCENT = "height_percent"
    private const val KEY_HIT_BOX_PERCENT = "hit_box_percent"
    private const val KEY_KEY_BORDERS = "key_borders"
    private const val KEY_HAPTICS = "haptics"

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun heightPercent(context: Context) =
        preferences(context).getInt(KEY_HEIGHT_PERCENT, DEFAULT_HEIGHT_PERCENT).coerceIn(35, 65)

    fun setHeightPercent(context: Context, value: Int) {
        preferences(context).edit().putInt(KEY_HEIGHT_PERCENT, value.coerceIn(35, 65)).apply()
    }

    fun hitBoxPercent(context: Context) =
        preferences(context).getInt(KEY_HIT_BOX_PERCENT, DEFAULT_HIT_BOX_PERCENT).coerceIn(100, 180)

    fun setHitBoxPercent(context: Context, value: Int) {
        preferences(context).edit().putInt(KEY_HIT_BOX_PERCENT, value.coerceIn(100, 180)).apply()
    }

    fun keyBordersEnabled(context: Context) =
        preferences(context).getBoolean(KEY_KEY_BORDERS, true)

    fun setKeyBordersEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_KEY_BORDERS, enabled).apply()
    }

    fun hapticsEnabled(context: Context) =
        preferences(context).getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }
}
