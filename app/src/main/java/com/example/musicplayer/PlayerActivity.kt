package com.example.musicplayer

import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class PlayerActivity : AppCompatActivity() {

    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var seek: SeekBar
    private lateinit var timeCur: TextView
    private lateinit var timeTotal: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var btnShuffle: ImageButton
    private lateinit var btnRepeat: ImageButton

    private val handler = Handler(Looper.getMainLooper())
    private var seeking = false

    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 500)
        }
    }

    private val listener: () -> Unit = { runOnUiThread { refresh() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.PlayerTheme)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        title = findViewById(R.id.title)
        artist = findViewById(R.id.artist)
        seek = findViewById(R.id.seek)
        timeCur = findViewById(R.id.timeCur)
        timeTotal = findViewById(R.id.timeTotal)
        btnPlay = findViewById(R.id.btnPlay)
        btnShuffle = findViewById(R.id.btnShuffle)
        btnRepeat = findViewById(R.id.btnRepeat)
        title.isSelected = true

        findViewById<ImageButton>(R.id.btnDown).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnQueue).setOnClickListener { finish() }
        btnPlay.setOnClickListener { PlayerManager.toggle(this) }
        findViewById<ImageButton>(R.id.btnNext).setOnClickListener { PlayerManager.next(this) }
        findViewById<ImageButton>(R.id.btnPrev).setOnClickListener { PlayerManager.prev(this) }
        btnShuffle.setOnClickListener {
            PlayerManager.shuffle = !PlayerManager.shuffle
            refresh()
        }
        btnRepeat.setOnClickListener {
            PlayerManager.repeat = !PlayerManager.repeat
            refresh()
        }

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) timeCur.text = fmt(progress)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {
                seeking = true
            }

            override fun onStopTrackingTouch(s: SeekBar?) {
                PlayerManager.seekTo(seek.progress)
                seeking = false
            }
        })
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.stay, R.anim.slide_down)
    }

    override fun onStart() {
        super.onStart()
        PlayerManager.listeners.add(listener)
        handler.post(ticker)
        refresh()
    }

    override fun onStop() {
        PlayerManager.listeners.remove(listener)
        handler.removeCallbacks(ticker)
        super.onStop()
    }

    private fun refresh() {
        val cur = PlayerManager.current
        title.text = cur?.title ?: getString(R.string.nothing_playing)
        artist.text = cur?.artist ?: ""
        btnPlay.setImageResource(if (PlayerManager.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        val on = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent))
        val off = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_secondary))
        btnShuffle.imageTintList = if (PlayerManager.shuffle) on else off
        btnRepeat.imageTintList = if (PlayerManager.repeat) on else off
        updateProgress()
    }

    private fun updateProgress() {
        if (seeking) return
        val dur = PlayerManager.duration
        seek.max = if (dur > 0) dur else 1
        seek.progress = PlayerManager.position
        timeCur.text = fmt(PlayerManager.position)
        timeTotal.text = fmt(dur)
    }

    private fun fmt(ms: Int): String {
        val s = ms / 1000
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }
}
