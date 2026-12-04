
package com.example.mymusicplayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val songs = mutableListOf<Song>()
    private var currentIndex = -1
    private lateinit var cover: ImageView
    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var songList: LinearLayout
    private lateinit var playPause: Button
    private var isPaused = false

    private val white = Color.WHITE
    private val gray = Color.LTGRAY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()

        if (hasAudioPermission()) {
            loadSongs()
        } else {
            requestAudioPermission()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun buildScreen() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(12))
            setBackgroundColor(Color.rgb(15, 16, 22))
        }

        val heading = TextView(this).apply {
            text = "MY MUSIC"
            textSize = 25f
            setTextColor(white)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "OFFLINE MUSIC PLAYER"
            textSize = 11f
            setTextColor(gray)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(15))
        }

        cover = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_media_play)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setBackgroundColor(Color.rgb(35, 36, 48))
            adjustViewBounds = false
        }

        val coverParams = LinearLayout.LayoutParams(
            dp(230), dp(230)
        ).apply {
            gravity = Gravity.CENTER
            bottomMargin = dp(18)
        }

        titleView = TextView(this).apply {
            text = "Choose a song"
            textSize = 20f
            setTextColor(white)
            gravity = Gravity.CENTER
            maxLines = 2
        }

        artistView = TextView(this).apply {
            text = "My Music Player"
            textSize = 14f
            setTextColor(gray)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(12))
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val previous = controlButton("⏮") {
            if (songs.isNotEmpty()) {
                playAt(
                    if (currentIndex <= 0)
                        songs.lastIndex
                    else currentIndex - 1
                )
            }
        }

        playPause = controlButton("▶") {
            togglePlayback()
        }

        val next = controlButton("⏭") {
            if (songs.isNotEmpty()) {
                playAt((currentIndex + 1) % songs.size)
            }
        }

        controls.addView(previous, controlParams())
        controls.addView(playPause, controlParams())
        controls.addView(next, controlParams())

        val listTitle = TextView(this).apply {
            text = "YOUR SONGS"
            textSize = 16f
            setTextColor(white)
            setPadding(0, dp(15), 0, dp(8))
        }

        songList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scroll = ScrollView(this).apply {
            addView(songList)
        }

        root.addView(heading)
        root.addView(subtitle)
        root.addView(cover, coverParams)
        root.addView(titleView)
        root.addView(artistView)
        root.addView(controls)
        root.addView(listTitle)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        setContentView(root)
    }

    private fun controlParams() =
        LinearLayout.LayoutParams(
            0, dp(52), 1f
        ).apply {
            setMargins(dp(5), 0, dp(5), 0)
        }

    private fun controlButton(
        label: String,
        action: () -> Unit
    ) = Button(this).apply {
        text = label
        textSize = 21f
        setTextColor(white)
        setOnClickListener { action() }
    }

    private fun hasAudioPermission(): Boolean {
        val permission =
            if (Build.VERSION.SDK_INT >= 33)
                Manifest.permission.READ_MEDIA_AUDIO
            else
                Manifest.permission.READ_EXTERNAL_STORAGE

        return checkSelfPermission(permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission() {
        val permission =
            if (Build.VERSION.SDK_INT >= 33)
                Manifest.permission.READ_MEDIA_AUDIO
            else
                Manifest.permission.READ_EXTERNAL_STORAGE

        requestPermissions(arrayOf(permission), 10)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 10 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            loadSongs()
        }
    }

    private fun loadSongs() {

        songs.clear()

        val collection =
            if (Build.VERSION.SDK_INT >= 29)
                MediaStore.Audio.Media.getContentUri(
                    MediaStore.VOLUME_EXTERNAL
                )
            else
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )

        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        val cursor = contentResolver.query(
            collection,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )

        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media._ID
            )
            val titleCol = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.TITLE
            )
            val artistCol = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.ARTIST
            )
            val durationCol = it.getColumnIndexOrThrow(
                MediaStore.Audio.Media.DURATION
            )

            while (it.moveToNext()) {
                val id = it.getLong(idCol)

                val uri = Uri.withAppendedPath(
                    collection,
                    id.toString()
                )

                songs.add(
                    Song(
                        it.getString(titleCol) ?: "Unknown",
                        it.getString(artistCol) ?: "Unknown artist",
                        uri,
                        it.getLong(durationCol)
                    )
                )
            }
        }

        renderSongs()
    }

    private fun renderSongs() {

        songList.removeAllViews()

        if (songs.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No music found"
                setTextColor(gray)
                setPadding(dp(10), dp(20), dp(10), dp(20))
            }
            songList.addView(empty)
            return
        }

        songs.forEachIndexed { index, song ->

            val item = TextView(this).apply {
                text = "♫  ${song.title}\n     ${song.artist}"
                textSize = 15f
                setTextColor(white)
                setPadding(dp(12), dp(14), dp(12), dp(14))

                setBackgroundColor(
                    if (index % 2 == 0)
                        Color.rgb(27, 28, 36)
                    else
                        Color.rgb(19, 20, 27)
                )

                setOnClickListener {
                    playAt(index)
                }
            }

            songList.addView(item)
        }
    }

    private fun loadAlbumCover(song: Song, index: Int) {

        cover.setImageResource(
            android.R.drawable.ic_media_play
        )

        thread {
            var bitmap: android.graphics.Bitmap? = null
            val retriever = MediaMetadataRetriever()

            try {
                retriever.setDataSource(this, song.uri)

                val picture = retriever.embeddedPicture

                if (picture != null) {
                    bitmap = BitmapFactory.decodeByteArray(
                        picture, 0, picture.size
                    )
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            runOnUiThread {
                if (currentIndex == index) {
                    if (bitmap != null) {
                        cover.setImageBitmap(bitmap)
                    } else {
                        cover.setImageResource(
                            android.R.drawable.ic_media_play
                        )
                    }
                }
            }
        }
    }

    private fun playAt(index: Int) {

        if (index !in songs.indices) return

        currentIndex = index

        val song = songs[index]

        titleView.text = song.title
        artistView.text = song.artist

        loadAlbumCover(song, index)

        val intent = Intent(
            this,
            PlaybackService::class.java
        ).apply {
            action = PlaybackService.ACTION_PLAY

            putExtra(
                PlaybackService.EXTRA_URI,
                song.uri.toString()
            )

            putExtra(
                PlaybackService.EXTRA_TITLE,
                song.title
            )
        }

        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        isPaused = false
        playPause.text = "Ⅱ"
    }

    private fun togglePlayback() {

        if (currentIndex < 0) {
            if (songs.isNotEmpty()) playAt(0)
            return
        }

        val action =
            if (isPaused)
                PlaybackService.ACTION_RESUME
            else
                PlaybackService.ACTION_PAUSE

        startService(
            Intent(this, PlaybackService::class.java)
                .setAction(action)
        )

        isPaused = !isPaused
        playPause.text = if (isPaused) "▶" else "Ⅱ"
    }
}
