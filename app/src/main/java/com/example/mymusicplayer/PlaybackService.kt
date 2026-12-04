
package com.example.mymusicplayer

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder

class PlaybackService : Service() {

    private var player: MediaPlayer? = null
    private var currentTitle = "My Music Player"
    private val channelId = "music_playback"

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_PLAY -> {
                val uri = intent.getStringExtra(EXTRA_URI)?.let {
                    Uri.parse(it)
                }

                currentTitle =
                    intent.getStringExtra(EXTRA_TITLE) ?: "Unknown song"

                if (uri != null) {
                    playSong(uri)
                }
            }

            ACTION_PAUSE -> {
                if (player?.isPlaying == true) {
                    player?.pause()
                }
                updateNotification()
            }

            ACTION_RESUME -> {
                try {
                    player?.start()
                } catch (_: Exception) {
                }
                updateNotification()
            }

            ACTION_STOP -> {
                releasePlayer()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun playSong(uri: Uri) {

        // បង្ហាញ Notification មុនពេលបង្កើត Player ថ្មី
        startForeground(
            NOTIFICATION_ID,
            buildNotification()
        )

        // បញ្ឈប់ និងបញ្ចេញ Player ចាស់
        releasePlayer()

        val newPlayer = MediaPlayer()
        player = newPlayer

        try {
            newPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )

            newPlayer.setOnPreparedListener { mp ->
                if (player === mp) {
                    try {
                        mp.start()
                        updateNotification()
                    } catch (_: Exception) {
                        releasePlayer()
                    }
                }
            }

            newPlayer.setOnCompletionListener { mp ->
                if (player === mp) {
                    releasePlayer()
                    updateNotification()
                }
            }

            newPlayer.setOnErrorListener { mp, _, _ ->
                if (player === mp) {
                    releasePlayer()
                    updateNotification()
                }
                true
            }

            newPlayer.setDataSource(this, uri)
            newPlayer.prepareAsync()

        } catch (_: Exception) {
            if (player === newPlayer) {
                releasePlayer()
            }
            updateNotification()
        }
    }

    private fun releasePlayer() {
        val oldPlayer = player
        player = null

        try {
            oldPlayer?.setOnPreparedListener(null)
            oldPlayer?.setOnCompletionListener(null)
            oldPlayer?.setOnErrorListener(null)
            oldPlayer?.reset()
            oldPlayer?.release()
        } catch (_: Exception) {
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Music playback",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val playing = player?.isPlaying == true

        val actionIntent = Intent(
            this,
            PlaybackService::class.java
        ).apply {
            action = if (playing) ACTION_PAUSE else ACTION_RESUME
        }

        val actionPending = PendingIntent.getService(
            this,
            1,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= 26) {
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
            .setOngoing(playing)
            .addAction(
                if (playing)
                    android.R.drawable.ic_media_pause
                else
                    android.R.drawable.ic_media_play,
                if (playing) "Pause" else "Play",
                actionPending
            )
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        releasePlayer()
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
