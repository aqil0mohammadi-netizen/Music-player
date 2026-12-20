package com.example.musicplayer

import android.os.Bundle
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.core.os.LocaleListCompat
import java.util.Locale
import kotlin.math.roundToInt

class SettingsActivity : AppCompatActivity() {

    private val langTags = arrayOf("ar", "fa", "en")
    private val langNames = arrayOf("العربية", "فارسی", "English")
    private val sleepOptions = intArrayOf(0, 15, 30, 45, 60, 90)

    private lateinit var langValue: TextView
    private lateinit var speedValue: TextView
    private lateinit var sleepValue: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        langValue = findViewById(R.id.langValue)
        speedValue = findViewById(R.id.speedValue)
        sleepValue = findViewById(R.id.sleepValue)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // اللغة
        langValue.text = langNames[currentLangIndex()]
        findViewById<android.view.View>(R.id.rowLang).setOnClickListener { showLanguageDialog() }

        // الوضع الليلي
        val night = findViewById<SwitchCompat>(R.id.switchNight)
        night.isChecked = Prefs.night
        night.setOnCheckedChangeListener { _, checked ->
            Prefs.night = checked
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        // السرعة
        val seekSpeed = findViewById<SeekBar>(R.id.seekSpeed)
        seekSpeed.progress = ((Prefs.speed - 0.5f) * 10f).roundToInt().coerceIn(0, 15)
        speedValue.text = speedText(Prefs.speed)
        seekSpeed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                speedValue.text = speedText(0.5f + progress / 10f)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}

            override fun onStopTrackingTouch(s: SeekBar?) {
                PlayerManager.setSpeed(0.5f + (s?.progress ?: 5) / 10f)
            }
        })

        // وقت النوم
        updateSleepText()
        findViewById<android.view.View>(R.id.rowSleep).setOnClickListener { showSleepDialog() }
    }

    private fun speedText(v: Float) = String.format(Locale.US, "%.1fx", v)

    private fun currentLangIndex(): Int {
        val locales = AppCompatDelegate.getApplicationLocales()
        val lang = if (locales.isEmpty) "ar" else locales[0]?.language ?: "ar"
        val i = langTags.indexOf(lang)
        return if (i >= 0) i else 0
    }

    private fun showLanguageDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.language)
            .setSingleChoiceItems(langNames, currentLangIndex()) { dialog, which ->
                dialog.dismiss()
                AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(langTags[which])
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateSleepText() {
        val left = PlayerManager.sleepRemainingMin
        sleepValue.text = if (left > 0)
            getString(R.string.sleep_remaining, left)
        else
            getString(R.string.sleep_off)
    }

    private fun showSleepDialog() {
        val labels = sleepOptions.map {
            if (it == 0) getString(R.string.sleep_off) else getString(R.string.sleep_minutes, it)
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.sleep_timer)
            .setItems(labels) { _, which ->
                PlayerManager.setSleep(this, sleepOptions[which])
                updateSleepText()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
