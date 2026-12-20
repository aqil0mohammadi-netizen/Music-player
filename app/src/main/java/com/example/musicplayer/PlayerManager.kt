package com.example.musicplayer

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.core.content.ContextCompat
import kotlin.random.Random

object PlayerManager {
    private var mp: MediaPlayer? = null

    var tracks: List<Track> = emptyList()
    var index: Int = -1
        private set
    var shuffle: Boolean = false
    var repeat: Boolean = false

    val listeners = mutableSetOf<() -> Unit>()

    val current: Track? get() = tracks.getOrNull(index)

    val isPlaying: Boolean
        get() = try { mp?.isPlaying == true } catch (e: IllegalStateException) { false }

    val position: Int
        get() = try { mp?.currentPosition ?: 0 } catch (e: IllegalStateException) { 0 }

    val duration: Int
        get() = try { mp?.duration ?: 0 } catch (e: IllegalStateException) { 0 }

    private fun notifyChange() {
        listeners.toList().forEach { it() }
    }

    fun play(context: Context, i: Int) {
        val ctx = context.applicationContext
        val track = tracks.getOrNull(i) ?: return
        index = i
        mp?.release()
        mp = null
        try {
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(ctx, track.uri)
            player.setOnCompletionListener { next(ctx, true) }
            player.setOnErrorListener { _, _, _ -> true }
            player.prepare()
            player.start()
            mp = player
            ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java))
        } catch (e: Exception) {
            mp?.release()
            mp = null
        }
        notifyChange()
    }

    fun toggle(context: Context) {
        val player = mp
        if (player == null) {
            if (tracks.isNotEmpty()) play(context, if (index >= 0) index else 0)
            return
        }
        try {
            if (player.isPlaying) player.pause() else player.start()
        } catch (e: IllegalStateException) {
        }
        notifyChange()
    }

    fun next(context: Context, auto: Boolean = false) {
        if (tracks.isEmpty()) return
        val target = when {
            auto && repeat -> index
            shuffle && tracks.size > 1 -> {
                var r = Random.nextInt(tracks.size)
                while (r == index) r = Random.nextInt(tracks.size)
                r
            }
            else -> (index + 1) % tracks.size
        }
        play(context, target)
    }

    fun prev(context: Context) {
        if (tracks.isEmpty()) return
        if (position > 3000) {
            seekTo(0)
            return
        }
        val target = if (index <= 0) tracks.size - 1 else index - 1
        play(context, target)
    }

    fun seekTo(ms: Int) {
        try {
            mp?.seekTo(ms)
        } catch (e: IllegalStateException) {
        }
    }

    fun stop() {
        mp?.release()
        mp = null
        notifyChange()
    }
}
