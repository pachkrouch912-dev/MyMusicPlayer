
package com.example.mymusicplayer

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val allSongs = mutableListOf<Song>()
    private val shownSongs = mutableListOf<Song>()
    private val executor = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("music_player", Context.MODE_PRIVATE) }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private var currentSongs: List<Song> = emptyList()
    private var currentIndex = -1
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var isFavoriteFilter = false
    private var shuffle = false
    private var repeatMode = Player.REPEAT_MODE_OFF
    private var playlistName = "My Playlist"

    private lateinit var root: LinearLayout
    private lateinit var cover: ImageView
    private lateinit var songTitle: TextView
    private lateinit var artistText: TextView
    private lateinit var seek: SeekBar
    private lateinit var timeText: TextView
    private lateinit var listBox: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var playButton: Button
    private lateinit var shuffleButton: Button
    private lateinit var repeatButton: Button
    private lateinit var favoriteButton: Button

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    private val progressTask = object : Runnable {
        override fun run() {
            val p = player
            if (p != null && p.isCommandAvailable(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)) {
                val duration = p.duration.coerceAtLeast(0)
                val position = p.currentPosition.coerceAtLeast(0)
                seek.max = duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                if (!seek.isPressed) {
                    seek.progress = position.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                }
                timeText.text = "${formatTime(position)} / ${formatTime(duration)}"
                playButton.text = if (p.isPlaying) "Ⅱ" else "▶"
            }
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        connectPlayer()
        requestPermissionsIfNeeded()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
        }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(10))
            setBackgroundColor(Color.rgb(13, 15, 22))
        }

        val header = text("MY MUSIC PLAYER", 22f).apply {
            gravity = Gravity.CENTER
        }

        val sub = text("OFFLINE • NO ADS", 11f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(12))
        }

        cover = ImageView(this).apply {
            setBackgroundColor(Color.rgb(35, 39, 52))
            setImageResource(android.R.drawable.ic_media_play)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        root.addView(header)
        root.addView(sub)
        root.addView(cover, LinearLayout.LayoutParams(dp(190), dp(190)).apply {
            gravity = Gravity.CENTER
            bottomMargin = dp(10)
        })

        songTitle = text("Choose a song", 19f).apply {
            gravity = Gravity.CENTER
            maxLines = 2
        }

        artistText = text("My Music Player", 13f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(8))
        }

        root.addView(songTitle)
        root.addView(artistText)

        seek = SeekBar(this)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {}
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {
                if (player?.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) == true) {
                    player?.seekTo(s?.progress?.toLong() ?: 0L)
                }
            }
        })

        root.addView(seek)

        timeText = text("0:00 / 0:00", 11f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER
        }
        root.addView(timeText)

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        val prev = button("⏮") {
            player?.seekToPreviousMediaItem()
        }

        playButton = button("▶") {
            if (player?.isPlaying == true) player?.pause()
            else player?.play()
        }

        val next = button("⏭") {
            player?.seekToNextMediaItem()
        }

        controls.addView(prev, weightParams())
        controls.addView(playButton, weightParams())
        controls.addView(next, weightParams())
        root.addView(controls)

        val modes = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        shuffleButton = button("Shuffle: OFF") {
            shuffle = !shuffle
            player?.shuffleModeEnabled = shuffle
            shuffleButton.text = if (shuffle) "Shuffle: ON" else "Shuffle: OFF"
        }

        repeatButton = button("Repeat: OFF") {
            repeatMode = when (repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }

            player?.repeatMode = repeatMode

            repeatButton.text = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> "Repeat: ALL"
                Player.REPEAT_MODE_ONE -> "Repeat: ONE"
                else -> "Repeat: OFF"
            }
        }

        favoriteButton = button("♡ Favorite") {
            toggleFavorite()
        }

        modes.addView(shuffleButton, weightParams())
        modes.addView(repeatButton, weightParams())
        modes.addView(favoriteButton, weightParams())
        root.addView(modes)

        val tools = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        tools.addView(button("Favorites") {
            isFavoriteFilter = !isFavoriteFilter
            renderList()
        }, weightParams())

        tools.addView(button("Playlist") {
            showPlaylistDialog()
        }, weightParams())

        tools.addView(button("Equalizer") {
            showEqualizer()
        }, weightParams())

        root.addView(tools)

        searchBox = EditText(this).apply {
            hint = "Search songs..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            setSingleLine(true)
            addTextChangedListener(SimpleTextWatcher {
                renderList()
            })
        }

        root.addView(searchBox)

        val sortRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        sortRow.addView(button("A–Z") {
            allSongs.sortBy { it.title.lowercase(Locale.getDefault()) }
            renderList()
        }, weightParams())

        sortRow.addView(button("Artist") {
            allSongs.sortBy { it.artist.lowercase(Locale.getDefault()) }
            renderList()
        }, weightParams())

        sortRow.addView(button("Recently added") {
            allSongs.sortByDescending { it.id }
            renderList()
        }, weightParams())

        root.addView(sortRow)

        val scroll = ScrollView(this)
        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        scroll.addView(listBox)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
    }

    private fun weightParams() =
        LinearLayout.LayoutParams(0, dp(48), 1f).apply {
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

    private fun button(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setOnClickListener { action() }
        }

    private fun requestPermissionsIfNeeded() {
        val permissions = mutableListOf<String>()

        val audio = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, audio) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(audio)
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissions.isNotEmpty()) {
            requestPermissions(permissions.toTypedArray(), 20)
        } else {
            loadSongs()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        results: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, results)

        if (requestCode == 20) {
            val audio = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            if (ContextCompat.checkSelfPermission(this, audio) == PackageManager.PERMISSION_GRANTED) {
                loadSongs()
            } else {
                Toast.makeText(
                    this,
                    "Allow music access to show your songs",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, MusicService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()

        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()
                player?.shuffleModeEnabled = shuffle
                player?.repeatMode = repeatMode

                player?.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(
                        mediaItem: MediaItem?,
                        reason: Int
                    ) {
                        val index = player?.currentMediaItemIndex ?: -1
                        if (index in currentSongs.indices) {
                            currentIndex = index
                            updateNowPlaying(currentSongs[index])
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        playButton.text = if (isPlaying) "Ⅱ" else "▶"
                    }
                })

                restoreLastSession()
                handler.post(progressTask)

            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Player service could not start",
                    Toast.LENGTH_LONG
                ).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun loadSongs() {
        executor.execute {
            val result = mutableListOf<Song>()

            val collection = if (Build.VERSION.SDK_INT >= 29) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
            )

            contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val duration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val album = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                while (c.moveToNext()) {
                    val songId = c.getLong(id)

                    result.add(
                        Song(
                            songId,
                            c.getString(title) ?: "Unknown",
                            c.getString(artist) ?: "Unknown artist",
                            Uri.withAppendedPath(collection, songId.toString()),
                            c.getLong(duration),
                            c.getLong(album)
                        )
                    )
                }
            }

            runOnUiThread {
                allSongs.clear()
                allSongs.addAll(result)
                renderList()

                if (player != null) restoreLastSession()

                Toast.makeText(
                    this,
                    "${allSongs.size} songs found",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun renderList() {
        if (!::listBox.isInitialized) return

        listBox.removeAllViews()

        val query = if (::searchBox.isInitialized) {
            searchBox.text.toString().trim().lowercase(Locale.getDefault())
        } else {
            ""
        }

        val favorites = getFavorites()
        shownSongs.clear()

        shownSongs.addAll(
            allSongs.filter {
                (!isFavoriteFilter || favorites.contains(it.id)) &&
                (
                    query.isEmpty() ||
                    it.title.lowercase(Locale.getDefault()).contains(query) ||
                    it.artist.lowercase(Locale.getDefault()).contains(query)
                )
            }
        )

        if (shownSongs.isEmpty()) {
            listBox.addView(
                text("No songs found", 14f, Color.LTGRAY).apply {
                    setPadding(dp(12), dp(20), 0, dp(20))
                }
            )
            return
        }

        shownSongs.forEach { song ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(6), dp(8))
                setBackgroundColor(Color.rgb(25, 28, 38))
            }

            val label = text(
                "♫  ${song.title}\n     ${song.artist}",
                14f
            ).apply {
                maxLines = 2
                setOnClickListener {
                    playSong(song)
                }
            }

            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))

            row.addView(
                button("▶") {
                    playSong(song)
                }
            )

            listBox.addView(row)
        }
    }

    private fun playSong(song: Song) {
        val queue = if (shownSongs.isNotEmpty()) {
            shownSongs.toList()
        } else {
            allSongs.toList()
        }

        currentSongs = queue
        currentIndex = queue.indexOfFirst { it.id == song.id }

        if (currentIndex < 0) currentIndex = 0

        val items = queue.map { s ->
            MediaItem.Builder()
                .setMediaId(s.id.toString())
                .setUri(s.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.title)
                        .setArtist(s.artist)
                        .build()
                )
                .build()
        }

        player?.setMediaItems(items, currentIndex, 0L)
        player?.prepare()
        player?.play()

        updateNowPlaying(song)
        saveLastSession(song, 0L)
    }

    private fun updateNowPlaying(song: Song) {
        songTitle.text = song.title
        artistText.text = song.artist

        favoriteButton.text =
            if (getFavorites().contains(song.id)) "♥ Favorite" else "♡ Favorite"

        executor.execute {
            val albumArtUri =
                Uri.parse("content://media/external/audio/albumart/${song.albumId}")

            val bitmap = try {
                contentResolver.openInputStream(albumArtUri)?.use {
                    BitmapFactory.decodeStream(it)
                }
            } catch (_: Exception) {
                null
            }

            runOnUiThread {
                if (bitmap != null) {
                    cover.setImageBitmap(bitmap)
                } else {
                    cover.setImageResource(android.R.drawable.ic_media_play)
                }
            }
        }
    }

    private fun toggleFavorite() {
        val song = currentSongs.getOrNull(currentIndex) ?: return
        val favorites = getFavorites().toMutableSet()

        if (!favorites.add(song.id)) {
            favorites.remove(song.id)
        }

        prefs.edit()
            .putStringSet("favorites", favorites.map { it.toString() }.toSet())
            .apply()

        favoriteButton.text =
            if (favorites.contains(song.id)) "♥ Favorite" else "♡ Favorite"

        renderList()
    }

    private fun getFavorites(): Set<Long> =
        prefs.getStringSet("favorites", emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()

    private fun showPlaylistDialog() {
        val names = arrayOf(
            "Create / name playlist",
            "Save current queue",
            "Load saved playlist"
        )

        android.app.AlertDialog.Builder(this)
            .setTitle("Playlists")
            .setItems(names) { _, which ->
                when (which) {
                    0 -> {
                        val input = EditText(this).apply {
                            hint = "Playlist name"
                        }

                        android.app.AlertDialog.Builder(this)
                            .setTitle("New playlist")
                            .setView(input)
                            .setPositiveButton("Save") { _, _ ->
                                playlistName =
                                    input.text.toString().ifBlank { "My Playlist" }

                                Toast.makeText(
                                    this,
                                    "Playlist name set: $playlistName",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }

                    1 -> {
                        val ids = currentSongs
                            .map { it.id.toString() }
                            .joinToString(",")

                        prefs.edit()
                            .putString("playlist_$playlistName", ids)
                            .apply()

                        Toast.makeText(
                            this,
                            "Saved $playlistName",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    2 -> {
                        val saved = prefs.all.keys.filter {
                            it.startsWith("playlist_")
                        }

                        if (saved.isEmpty()) {
                            Toast.makeText(
                                this,
                                "No saved playlists",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            android.app.AlertDialog.Builder(this)
                                .setTitle("Choose playlist")
                                .setItems(
                                    saved.map {
                                        it.removePrefix("playlist_")
                                    }.toTypedArray()
                                ) { _, index ->
                                    val ids = prefs.getString(
                                        saved[index],
                                        ""
                                    ).orEmpty()
                                        .split(",")
                                        .mapNotNull { it.toLongOrNull() }
                                        .toSet()

                                    val queue = allSongs.filter {
                                        ids.contains(it.id)
                                    }

                                    if (queue.isNotEmpty()) {
                                        currentSongs = queue
                                        playSong(queue.first())
                                    }
                                }
                                .show()
                        }
                    }
                }
            }
            .show()
    }

    private fun showEqualizer() {
        val sessionId = prefs.getInt("audio_session_id", 0)

        if (sessionId == 0) {
            Toast.makeText(
                this,
                "Start a song first, then open Equalizer",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            equalizer?.release()
            bassBoost?.release()

            equalizer = Equalizer(0, sessionId).apply {
                enabled = true
            }

            bassBoost = BassBoost(0, sessionId).apply {
                enabled = true
            }

            val eq = equalizer ?: return
            val bands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0].toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()

            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }

            for (band in 0 until bands) {
                val freq = eq.getCenterFreq(band.toShort()) / 1000

                layout.addView(text("${freq} kHz", 12f))

                val bar = SeekBar(this).apply {
                    this.max = maxLevel - minLevel

                    progress = (
                        eq.getBandLevel(band.toShort()).toInt() - minLevel
                    ).coerceIn(0, maxLevel - minLevel)

                    setOnSeekBarChangeListener(
                        object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(
                                s: SeekBar?,
                                p: Int,
                                user: Boolean
                            ) {
                                if (user) {
                                    eq.setBandLevel(
                                        band.toShort(),
                                        (p + minLevel).toShort()
                                    )
                                }
                            }

                            override fun onStartTrackingTouch(s: SeekBar?) {}
                            override fun onStopTrackingTouch(s: SeekBar?) {}
                        }
                    )
                }

                layout.addView(bar)
            }

            layout.addView(text("Bass Boost", 12f))

            val bass = SeekBar(this).apply {
                this.max = 1000
                progress = bassBoost?.roundedStrength?.toInt() ?: 0

                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            s: SeekBar?,
                            p: Int,
                            user: Boolean
                        ) {
                            if (user) {
                                bassBoost?.setStrength(p.toShort())
                            }
                        }

                        override fun onStartTrackingTouch(s: SeekBar?) {}
                        override fun onStopTrackingTouch(s: SeekBar?) {}
                    }
                )
            }

            layout.addView(bass)

            android.app.AlertDialog.Builder(this)
                .setTitle("Equalizer")
                .setView(
                    ScrollView(this).apply {
                        addView(layout)
                    }
                )
                .setPositiveButton("Done", null)
                .show()

        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Equalizer is not supported on this device",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun restoreLastSession() {
        val id = prefs.getLong("last_song_id", -1L)
        if (id < 0 || allSongs.isEmpty()) return

        val song = allSongs.firstOrNull { it.id == id } ?: return
        val pos = prefs.getLong("last_position", 0L)

        currentSongs = allSongs.toList()
        currentIndex = currentSongs.indexOf(song)

        val items = currentSongs.map { s ->
            MediaItem.Builder()
                .setMediaId(s.id.toString())
                .setUri(s.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.title)
                        .setArtist(s.artist)
                        .build()
                )
                .build()
        }

        player?.setMediaItems(items, currentIndex, pos)
        player?.prepare()
        updateNowPlaying(song)
    }

    private fun saveLastSession(song: Song, position: Long) {
        prefs.edit()
            .putLong("last_song_id", song.id)
            .putLong("last_position", position)
            .apply()
    }

    private fun formatTime(ms: Long): String {
        if (ms < 0) return "0:00"

        val total = ms / 1000

        return String.format(
            Locale.getDefault(),
            "%d:%02d",
            total / 60,
            total % 60
        )
    }

    override fun onPause() {
        super.onPause()

        val song = currentSongs.getOrNull(currentIndex)

        if (song != null) {
            saveLastSession(song, player?.currentPosition ?: 0L)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(progressTask)
        equalizer?.release()
        bassBoost?.release()

        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }

        executor.shutdown()
        super.onDestroy()
    }
}
