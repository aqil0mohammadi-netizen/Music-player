package com.example.musicplayer

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var countView: TextView
    private lateinit var nowTitle: TextView
    private lateinit var nowArtist: TextView
    private lateinit var seek: SeekBar
    private lateinit var timeCur: TextView
    private lateinit var timeTotal: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var btnShuffle: ImageButton
    private lateinit var btnRepeat: ImageButton

    private val adapter = TrackAdapter()
    private val handler = Handler(Looper.getMainLooper())
    private var seeking = false

    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 500)
        }
    }

    private val listener: () -> Unit = { runOnUiThread { refresh() } }

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasAudioPermission()) loadTracks() else refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        listView = findViewById(R.id.list)
        emptyView = findViewById(R.id.empty)
        countView = findViewById(R.id.count)
        nowTitle = findViewById(R.id.nowTitle)
        nowArtist = findViewById(R.id.nowArtist)
        seek = findViewById(R.id.seek)
        timeCur = findViewById(R.id.timeCur)
        timeTotal = findViewById(R.id.timeTotal)
        btnPlay = findViewById(R.id.btnPlay)
        btnShuffle = findViewById(R.id.btnShuffle)
        btnRepeat = findViewById(R.id.btnRepeat)

        listView.adapter = adapter
        listView.emptyView = emptyView
        listView.setOnItemClickListener { _, _, position, _ ->
            PlayerManager.play(this, position)
        }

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

        if (hasAudioPermission()) {
            loadTracks()
        } else {
            val perms = if (Build.VERSION.SDK_INT >= 33)
                arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            else
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            permLauncher.launch(perms)
        }
        refresh()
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

    private fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun loadTracks() {
        Thread {
            val result = mutableListOf<Track>()
            val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val proj = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION
            )
            val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 30000"
            try {
                contentResolver.query(
                    uri, proj, sel, null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
                )?.use { c ->
                    val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    while (c.moveToNext()) {
                        val id = c.getLong(iId)
                        var artist = c.getString(iArtist) ?: ""
                        if (artist == "<unknown>") artist = getString(R.string.unknown_artist)
                        result.add(
                            Track(
                                id,
                                c.getString(iTitle) ?: "?",
                                artist,
                                ContentUris.withAppendedId(uri, id),
                                c.getLong(iDur)
                            )
                        )
                    }
                }
            } catch (e: Exception) {
            }
            runOnUiThread {
                if (PlayerManager.tracks.isEmpty()) PlayerManager.tracks = result
                refresh()
            }
        }.start()
    }

    private fun refresh() {
        adapter.notifyDataSetChanged()
        countView.text = getString(R.string.songs_count, PlayerManager.tracks.size)
        emptyView.text = getString(
            if (hasAudioPermission()) R.string.no_songs else R.string.need_permission
        )
        val cur = PlayerManager.current
        nowTitle.text = cur?.title ?: getString(R.string.nothing_playing)
        nowArtist.text = cur?.artist ?: ""
        btnPlay.setImageResource(if (PlayerManager.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        val on = ColorStateList.valueOf(Color.parseColor("#A78BFA"))
        val off = ColorStateList.valueOf(Color.parseColor("#9CA3AF"))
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

    inner class TrackAdapter : BaseAdapter() {
        override fun getCount() = PlayerManager.tracks.size
        override fun getItem(position: Int) = PlayerManager.tracks[position]
        override fun getItemId(position: Int) = PlayerManager.tracks[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView
                ?: LayoutInflater.from(parent.context).inflate(R.layout.item_track, parent, false)
            val t = PlayerManager.tracks[position]
            val title = v.findViewById<TextView>(R.id.itemTitle)
            title.text = t.title
            v.findViewById<TextView>(R.id.itemArtist).text = t.artist
            val active = position == PlayerManager.index
            title.setTextColor(Color.parseColor(if (active) "#A78BFA" else "#FFFFFF"))
            return v
        }
    }
}
