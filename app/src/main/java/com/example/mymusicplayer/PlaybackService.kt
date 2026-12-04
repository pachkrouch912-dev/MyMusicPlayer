package com.example.mymusicplayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.net.Uri

class PlaybackService : Service() {
    private var player: MediaPlayer? = null
    private var currentTitle = "My Music Player"
    private val channelId = "music_playback"

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val uri = intent.getStringExtra(EXTRA_URI)?.let(Uri::parse)
                currentTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Unknown song"
                if (uri != null) play(uri)
            }
            ACTION_PAUSE -> {
                if (player?.isPlaying == true) player?.pause()
                updateNotification()
            }
            ACTION_RESUME -> {
                player?.start()
                updateNotification()
            }
            ACTION_STOP -> {
                stopPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun play(uri: Uri) {
        player?.release()
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            setOnPreparedListener {
                it.start()
                updateNotification()
            }
            setOnCompletionListener { updateNotification() }
            setOnErrorListener { _, _, _ ->
                stopPlayback()
                true
            }
            try {
                setDataSource(this@PlaybackService, uri)
                startForeground(NOTIFICATION_ID, buildNotification())
                prepareAsync()
            } catch (_: Exception) {
                stopPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
        }
    }

    private fun stopPlayback() {
        try { player?.stop() } catch (_: Exception) {}
        player?.release()
        player = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Music playback", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val isPlaying = player?.isPlaying == true
        val toggleIntent = Intent(this, PlaybackService::class.java).apply {
            action = if (isPlaying) ACTION_PAUSE else ACTION_RESUME
        }
        val toggle = PendingIntent.getService(
            this, 1, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(currentTitle)
            .setContentText("My Music Player")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openApp)
            .setOngoing(isPlaying)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                toggle
            )
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY = "com.example.mymusicplayer.PLAY"
        const val ACTION_PAUSE = "com.example.mymusicplayer.PAUSE"
        const val ACTION_RESUME = "com.example.mymusicplayer.RESUME"
        const val ACTION_STOP = "com.example.mymusicplayer.STOP"
        const val EXTRA_URI = "uri"
        const val EXTRA_TITLE = "title"
        const val NOTIFICATION_ID = 101
    }
}
