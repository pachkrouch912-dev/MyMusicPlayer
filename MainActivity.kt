package com.example.mymusicplayer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val songs = mutableListOf<Song>()
    private var currentIndex = -1
    private lateinit var songList: LinearLayout
    private lateinit var nowPlaying: TextView
    private lateinit var playPause: Button
    private var isPaused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        if (hasAudioPermission()) loadSongs() else requestAudioPermission()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 18)
            setBackgroundColor(0xFF101116.toInt())
        }
        val heading = TextView(this).apply {
            text = "MY MUSIC"
            textSize = 25f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        val subtitle = TextView(this).apply {
            text = "Offline music • No Ads"
            textSize = 14f
            setTextColor(0xFFB8B8C2.toInt())
            setPadding(0, 4, 0, 18)
        }
        nowPlaying = TextView(this).apply {
            text = "ជ្រើសរើសបទចម្រៀងដើម្បីចាក់"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(12, 16, 12, 16)
            setBackgroundColor(0xFF20212A.toInt())
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }
        val previous = controlButton("⏮") { playAt((currentIndex - 1).coerceAtLeast(0)) }
        playPause = controlButton("▶") { togglePlayback() }
        val next = controlButton("⏭") {
            if (songs.isNotEmpty()) playAt((currentIndex + 1) % songs.size)
        }
        controls.addView(previous, weightParams())
        controls.addView(playPause, weightParams())
        controls.addView(next, weightParams())

        val listTitle = TextView(this).apply {
            text = "ចម្រៀងក្នុងទូរស័ព្ទ"
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 10, 0, 8)
        }
        songList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply { addView(songList) }

        root.addView(heading)
        root.addView(subtitle)
        root.addView(nowPlaying)
        root.addView(controls)
        root.addView(listTitle)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, 54, 1f).apply {
        setMargins(5, 0, 5, 0)
    }

    private fun controlButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 20f
            setOnClickListener { action() }
        }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        requestPermissions(arrayOf(permission), 10)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) loadSongs()
        else Toast.makeText(this, "ត្រូវអនុញ្ញាតឱ្យកម្មវិធីអានចម្រៀង", Toast.LENGTH_LONG).show()
    }

    private fun loadSongs() {
        songs.clear()
        val collection = if (Build.VERSION.SDK_INT >= 29)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val cursor: Cursor? = contentResolver.query(collection, projection, selection, null, sort)
        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                val uri = Uri.withAppendedPath(collection, id.toString())
                songs.add(Song(
                    it.getString(titleCol) ?: "Unknown",
                    it.getString(artistCol) ?: "Unknown artist",
                    uri,
                    it.getLong(durationCol)
                ))
            }
        }
        renderSongs()
    }

    private fun renderSongs() {
        songList.removeAllViews()
        if (songs.isEmpty()) {
            val empty = TextView(this).apply {
                text = "មិនទាន់រកឃើញបទចម្រៀងក្នុងទូរស័ព្ទទេ"
                setTextColor(0xFFCCCCCC.toInt())
                setPadding(8, 18, 8, 18)
            }
            songList.addView(empty)
            return
        }
        songs.forEachIndexed { index, song ->
            val item = TextView(this).apply {
                text = "${song.title}\n${song.artist}  •  ${formatDuration(song.duration)}"
                textSize = 15f
                setTextColor(0xFFF2F2F5.toInt())
                setPadding(12, 14, 12, 14)
                setBackgroundColor(if (index % 2 == 0) 0xFF191A21.toInt() else 0xFF14151B.toInt())
                setOnClickListener { playAt(index) }
            }
            songList.addView(item)
        }
    }

    private fun playAt(index: Int) {
        if (index !in songs.indices) return
        currentIndex = index
        val song = songs[index]
        nowPlaying.text = "កំពុងចាក់៖ ${song.title}\n${song.artist}"
        val intent = Intent(this, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_PLAY
            putExtra(PlaybackService.EXTRA_URI, song.uri.toString())
            putExtra(PlaybackService.EXTRA_TITLE, song.title)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        isPaused = false
        playPause.text = "Ⅱ"
    }

    private fun togglePlayback() {
        if (currentIndex < 0) {
            if (songs.isNotEmpty()) playAt(0)
            return
        }
        val action = if (isPaused) PlaybackService.ACTION_RESUME else PlaybackService.ACTION_PAUSE
        startService(Intent(this, PlaybackService::class.java).setAction(action))
        isPaused = !isPaused
        playPause.text = if (isPaused) "▶" else "Ⅱ"
    }

    private fun formatDuration(ms: Long): String {
        val total = ms / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }
}
