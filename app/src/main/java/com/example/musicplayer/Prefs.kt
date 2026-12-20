package com.example.musicplayer

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    var night: Boolean
        get() = sp.getBoolean("night", true)
        set(v) = sp.edit().putBoolean("night", v).apply()

    var speed: Float
        get() = sp.getFloat("speed", 1.0f)
        set(v) = sp.edit().putFloat("speed", v).apply()

    var langInit: Boolean
        get() = sp.getBoolean("lang_init", false)
        set(v) = sp.edit().putBoolean("lang_init", v).apply()
}
