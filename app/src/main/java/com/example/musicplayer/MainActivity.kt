package com.example.musicplayer

import android.Manifest
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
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
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private lateinit var emptyView: TextView
    private lateinit var countView: TextView
    private lateinit var miniBar: View
    private lateinit var miniTitle: TextView
    private lateinit var miniArtist: TextView
    private lateinit var miniPlay: ImageButton
    private lateinit var miniProgress: ProgressBar

    private val adapter = TrackAdapter()
    private val handler = Handler(Looper.getMainLooper())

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
        miniBar = findViewById(R.id.miniBar)
        miniTitle = findViewById(R.id.miniTitle)
        miniArtist = findViewById(R.id.miniArtist)
        miniPlay = findViewById(R.id.miniPlay)
        miniProgress = findViewById(R.id.miniProgress)

        listView.adapter = adapter
        listView.emptyView = emptyView
        listView.setOnItemClickListener { _, _, position, _ ->
            PlayerManager.play(this, position)
        }

        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnPlayAll).setOnClickListener {
            if (PlayerManager.tracks.isNotEmpty()) {
                PlayerManager.shuffle = false
                PlayerManager.play(this, 0)
            }
        }
        findViewById<ImageButton>(R.id.btnShuffleAll).setOnClickListener {
            val n = PlayerManager.tracks.size
            if (n > 0) {
                PlayerManager.shuffle = true
                PlayerManager.play(this, Random.nextInt(n))
            }
        }

        miniBar.setOnClickListener {
            startActivity(Intent(this, PlayerActivity::class.java))
            overridePendingTransition(R.anim.slide_up, R.anim.stay)
        }
        miniPlay.setOnClickListener { PlayerManager.toggle(this) }
        findViewById<ImageButton>(R.id.miniNext).setOnClickListener { PlayerManager.next(this) }
        findViewById<ImageButton>(R.id.miniPrev).setOnClickListener { PlayerManager.prev(this) }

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
        miniBar.visibility = if (cur == null) View.GONE else View.VISIBLE
        miniTitle.text = cur?.title ?: ""
        miniArtist.text = cur?.artist ?: ""
        miniPlay.setImageResource(if (PlayerManager.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        updateProgress()
    }

    private fun updateProgress() {
        val dur = PlayerManager.duration
        miniProgress.max = if (dur > 0) dur else 1
        miniProgress.progress = PlayerManager.position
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
            title.setTextColor(
                ContextCompat.getColor(
                    this@MainActivity,
                    if (active) R.color.accent else R.color.text_primary
                )
            )
            v.findViewById<ImageButton>(R.id.itemMore).setOnClickListener { anchor ->
                val popup = PopupMenu(this@MainActivity, anchor)
                popup.menu.add(getString(R.string.play))
                popup.setOnMenuItemClickListener {
                    PlayerManager.play(this@MainActivity, position)
                    true
                }
                popup.show()
            }
            return v
        }
    }
}
