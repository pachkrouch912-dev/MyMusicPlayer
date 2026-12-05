
package com.example.mymusicplayer

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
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
    private val prefs by lazy {
        getSharedPreferences("music_player", Context.MODE_PRIVATE)
    }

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

    private val bg = Color.rgb(12, 14, 21)
    private val cardColor = Color.rgb(25, 29, 40)
    private val cardLight = Color.rgb(34, 39, 53)
    private val accent = Color.rgb(113, 94, 245)
    private val accent2 = Color.rgb(68, 156, 255)
    private val muted = Color.rgb(158, 164, 181)
    private val white = Color.WHITE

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

    private val handler = android.os.Handler(
        android.os.Looper.getMainLooper()
    )

    private val progressTask = object : Runnable {
        override fun run() {
            val p = player

            if (p != null &&
                p.isCommandAvailable(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
            ) {
                val duration = p.duration.coerceAtLeast(0)
                val position = p.currentPosition.coerceAtLeast(0)

                seek.max = duration
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()

                if (!seek.isPressed) {
                    seek.progress = position
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                }

                timeText.text =
                    "${formatTime(position)}  /  ${formatTime(duration)}"

                playButton.text = if (p.isPlaying) "Ⅱ" else "▶"
            }

            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        buildUi()
        connectPlayer()
        requestPermissionsIfNeeded()
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        radius: Int = 18,
        strokeColor: Int = Color.TRANSPARENT
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()

            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun gradientBackground(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(accent, accent2)
        ).apply {
            cornerRadius = dp(20).toFloat()
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int = white
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
        }
    }

    private fun sectionTitle(value: String): TextView {
        return text(value, 16f, white).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(12), 0, dp(8))
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(cardColor, 22)
        }
    }

    private fun button(
        label: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setTextColor(white)
            background = rounded(cardLight, 14)
            minHeight = dp(44)
            minimumHeight = dp(44)
            setPadding(dp(5), 0, dp(5), 0)
            setOnClickListener { action() }
        }
    }

    private fun weightParams(height: Int = 46): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, dp(height), 1f).apply {
            setMargins(dp(3), dp(3), dp(3), dp(3))
        }
    }

    
                        ) {
                            player?.seekTo(s?.progress?.toLong() ?: 0L)
                        }
                    }
                }
            )
        }

        nowCard.addView(seek)

        timeText = text("0:00  /  0:00", 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(8))
        }

        nowCard.addView(timeText)
        root.addView(nowCard)

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }

        controls.addView(
            button("⏮") {
                player?.seekToPreviousMediaItem()
            },
            weightParams(52)
        )

        playButton = Button(this).apply {
            text = "▶"
            textSize = 24f
            isAllCaps = false
            setTextColor(white)
            background = gradientBackground()
            minHeight = dp(58)
            minimumHeight = dp(58)
            setOnClickListener {
                if (player?.isPlaying == true) {
                    player?.pause()
                } else {
                    player?.play()
                }
            }
        }

        controls.addView(
            playButton,
            LinearLayout.LayoutParams(0, dp(58), 1.2f).apply {
                setMargins(dp(5), dp(2), dp(5), dp(2))
            }
        )

        controls.addView(
            button("⏭") {
                player?.seekToNextMediaItem()
            },
            weightParams(52)
        )

        root.addView(controls)

        val modes = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        shuffleButton = button("⇄ Shuffle OFF") {
            shuffle = !shuffle
            player?.shuffleModeEnabled = shuffle
            shuffleButton.text =
                if (shuffle) "⇄ Shuffle ON" else "⇄ Shuffle OFF"
        }

        repeatButton = button("↻ Repeat OFF") {
            repeatMode = when (repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }

            player?.repeatMode = repeatMode

            repeatButton.text = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> "↻ Repeat ALL"
                Player.REPEAT_MODE_ONE -> "↻ Repeat ONE"
                else -> "↻ Repeat OFF"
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
            setPadding(0, dp(4), 0, dp(4))
        }

        tools.addView(
            button("♥ Favorites") {
                isFavoriteFilter = !isFavoriteFilter
                renderList()
            },
            weightParams()
        )

        tools.addView(
            button("♫ Playlist") {
                showPlaylistDialog()
            },

            
private fun buildUi() {

    root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(5))
        setBackgroundColor(bg)
    }

    // HEADER
    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(3), dp(2), dp(3), dp(7))
    }

    header.addView(
        text("MY MUSIC PLAYER", 18f, white).apply {
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.04f
        },
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    header.addView(
        text("OFFLINE • NO ADS", 9f, muted)
    )

    root.addView(header)

    // COMPACT NOW PLAYING
    val nowCard = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(10), dp(9), dp(10), dp(8))
        background = rounded(cardColor, 18)
    }

    val topRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    cover = ImageView(this).apply {
        background = rounded(cardLight, 14)
        setImageResource(android.R.drawable.ic_media_play)
        setColorFilter(Color.rgb(170, 175, 195))
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
    }

    topRow.addView(
        cover,
        LinearLayout.LayoutParams(dp(76), dp(76))
    )

    val info = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(11), 0, 0, 0)
    }

    info.addView(
        text("NOW PLAYING", 9f, accent2).apply {
            typeface = Typeface.DEFAULT_BOLD
        }
    )

    songTitle = text("Choose a song", 15f, white).apply {
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        setPadding(0, dp(3), 0, 0)
    }

    artistText = text("Your music library", 11f, muted).apply {
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
        setPadding(0, dp(2), 0, 0)
    }

    info.addView(songTitle)
    info.addView(artistText)

    topRow.addView(
        info,
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    nowCard.addView(topRow)

    seek = SeekBar(this).apply {
        progressTintList =
            android.content.res.ColorStateList.valueOf(accent)
        thumbTintList =
            android.content.res.ColorStateList.valueOf(white)
        progressBackgroundTintList =
            android.content.res.ColorStateList.valueOf(cardLight)

        setPadding(0, 0, 0, 0)

        setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    s: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {}

                override fun onStartTrackingTouch(s: SeekBar?) {}

                override fun onStopTrackingTouch(s: SeekBar?) {
                    if (player?.isCommandAvailable(
                            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
                        ) == true
                    ) {
                        player?.seekTo(s?.progress?.toLong() ?: 0L)
                    }
                }
            }
        )
    }

    nowCard.addView(
        seek,
        LinearLayout.LayoutParams(-1, dp(25))
    )

    timeText = text("0:00 / 0:00", 9f, muted).apply {
        gravity = Gravity.END
    }

    nowCard.addView(timeText)

    root.addView(nowCard)

    // PLAYBACK CONTROLS
    val controls = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(3), 0, dp(2))
    }

    controls.addView(
        button("⏮") {
            player?.seekToPreviousMediaItem()
        },
        weightParams(42)
    )

    playButton = Button(this).apply {
        text = "▶"
        textSize = 23f
        isAllCaps = false
        setTextColor(white)
        background = gradientBackground()
        minHeight = dp(45)
        minimumHeight = dp(45)
        setPadding(0, 0, 0, 0)

        setOnClickListener {
            if (player?.isPlaying == true) {
                player?.pause()
            } else {
                player?.play()
            }
        }
    }

    controls.addView(
        playButton,
        LinearLayout.LayoutParams(dp(72), dp(45)).apply {
            setMargins(dp(8), 0, dp(8), 0)
        }
    )

    controls.addView(
        button("⏭") {
            player?.seekToNextMediaItem()
        },
        weightParams(42)
    )

    root.addView(controls)

    // SMALL ICON BUTTONS
    val modes = LinearLayout(this).apply {
        gravity = Gravity.CENTER
    }

    shuffleButton = button("⇄") {
        shuffle = !shuffle
        player?.shuffleModeEnabled = shuffle
        shuffleButton.text = if (shuffle) "🔀" else "⇄"
        shuffleButton.alpha = if (shuffle) 1f else 0.65f
    }

    repeatButton = button("↻") {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }

        player?.repeatMode = repeatMode

        repeatButton.text = when (repeatMode) {
            Player.REPEAT_MODE_ALL -> "🔁"
            Player.REPEAT_MODE_ONE -> "1"
            else -> "↻"
        }

        repeatButton.alpha =
            if (repeatMode == Player.REPEAT_MODE_OFF) 0.65f else 1f
    }

    favoriteButton = button("♡") {
        toggleFavorite()
    }

    modes.addView(shuffleButton, weightParams(38))
    modes.addView(repeatButton, weightParams(38))
    modes.addView(favoriteButton, weightParams(38))

    modes.addView(
        button("♥") {
            isFavoriteFilter = !isFavoriteFilter
            renderList()
        },
        weightParams(38)
    )

    modes.addView(
        button("♫") {
            showPlaylistDialog()
        },
        weightParams(38)
    )

    modes.addView(
        button("≋") {
            showEqualizer()
        },
        weightParams(38)
    )

    root.addView(modes)

    // SEARCH
    searchBox = EditText(this).apply {
        hint = "⌕  Search your songs..."
        setHintTextColor(muted)
        setTextColor(white)
        textSize = 13f
        setSingleLine(true)
        background = rounded(cardColor, 13)
        setPadding(dp(12), 0, dp(12), 0)

        addTextChangedListener(
            SimpleTextWatcher {
                renderList()
            }
        )
    }

    root.addView(
        searchBox,
        LinearLayout.LayoutParams(-1, dp(42)).apply {
            topMargin = dp(5)
            bottomMargin = dp(3)
        }
    )

    // SORT
    val sortRow = LinearLayout(this).apply {
        gravity = Gravity.CENTER
    }

    sortRow.addView(
        button("A–Z") {
            allSongs.sortBy {
                it.title.lowercase(Locale.getDefault())
            }
            renderList()
        },
        weightParams(34)
    )

    sortRow.addView(
        button("Artist") {
            allSongs.sortBy {
                it.artist.lowercase(Locale.getDefault())
            }
            renderList()
        },
        weightParams(34)
    )

    sortRow.addView(
        button("Recent") {
            allSongs.sortByDescending { it.id }
            renderList()
        },
        weightParams(34)
    )

    root.addView(sortRow)

    // SONG LIST TITLE
    root.addView(
        text("YOUR MUSIC", 14f, white).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(3), dp(7), 0, dp(5))
        }
    )

    // INDEPENDENT SONG LIST SCROLL
    val scroll = ScrollView(this).apply {
        isFillViewport = false
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        isVerticalScrollBarEnabled = true
    }

    listBox = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, dp(12))
    }

    scroll.addView(listBox)

    root.addView(
        scroll,
        LinearLayout.LayoutParams(-1, 0, 1f)
    )

    // NO AUTO HIDE - PLAYER STAYS FIXED
    setContentView(root)
}


    private fun requestPermissionsIfNeeded() {
        val permissions = mutableListOf<String>()

        val audio = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(
                this,
                audio
            ) != PackageManager.PERMISSION_GRANTED
        ) {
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
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            results
        )

        if (requestCode == 20) {
            val audio = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            if (ContextCompat.checkSelfPermission(
                    this,
                    audio
                ) == PackageManager.PERMISSION_GRANTED
            ) {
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
        val token = SessionToken(
            this,
            ComponentName(this, MusicService::class.java)
        )

        controllerFuture =
            MediaController.Builder(this, token).buildAsync()

        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()

                player?.shuffleModeEnabled = shuffle
                player?.repeatMode = repeatMode

                player?.addListener(
                    object : Player.Listener {

                        override fun onMediaItemTransition(
                            mediaItem: MediaItem?,
                            reason: Int
                        ) {
                            val index =
                                player?.currentMediaItemIndex ?: -1

                            if (index in currentSongs.indices) {
                                currentIndex = index
                                updateNowPlaying(currentSongs[index])
                            }
                        }

                        override fun onIsPlayingChanged(
                            isPlaying: Boolean
                        ) {
                            playButton.text =
                                if (isPlaying) "Ⅱ" else "▶"
                        }
                    }
                )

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
                MediaStore.Audio.Media.getContentUri(
                    MediaStore.VOLUME_EXTERNAL
                )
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

                val id = c.getColumnIndexOrThrow(
                    MediaStore.Audio.Media._ID
                )

                val title = c.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.TITLE
                )

                val artist = c.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ARTIST
                )

                val duration = c.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DURATION
                )

                val album = c.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ALBUM_ID
                )

                while (c.moveToNext()) {
                    val songId = c.getLong(id)

                    result.add(
                        Song(
                            songId,
                            c.getString(title) ?: "Unknown",
                            c.getString(artist) ?: "Unknown artist",
                            Uri.withAppendedPath(
                                collection,
                                songId.toString()
                            ),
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

                if (player != null) {
                    restoreLastSession()
                }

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
            searchBox.text.toString()
                .trim()
                .lowercase(Locale.getDefault())
        } else {
            ""
        }

        val favorites = getFavorites()

        shownSongs.clear()

        shownSongs.addAll(
            allSongs.filter { song ->

                (!isFavoriteFilter ||
                    favorites.contains(song.id)) &&

                (
                    query.isEmpty() ||
                    song.title.lowercase(
                        Locale.getDefault()
                    ).contains(query) ||
                    song.artist.lowercase(
                        Locale.getDefault()
                    ).contains(query)
                )
            }
        )

        if (shownSongs.isEmpty()) {
            listBox.addView(
                text(
                    "No songs found",
                    13f,
                    muted
                ).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(25), 0, dp(25))
                }
            )
            return
        }

        shownSongs.forEachIndexed { index, song ->

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(
                    dp(12),
                    dp(10),
                    dp(10),
                    dp(10)
                )
                background = rounded(cardColor, 16)

                isClickable = true
                isFocusable = true

                setOnClickListener {
                    playSong(song)
                }
            }

            val number = text(
                String.format("%02d", index + 1),
                12f,
                accent2
            ).apply {
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }

            row.addView(
                number,
                LinearLayout.LayoutParams(dp(32), -2)
            )

            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), 0, dp(5), 0)
            }

            val title = text(
                song.title,
                13f,
                white
            ).apply {
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }

            val artist = text(
                song.artist,
                10f,
                muted
            ).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            }

            info.addView(title)
            info.addView(artist)

            row.addView(
                info,
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            val duration = text(
                formatTime(song.duration),
                10f,
                muted
            )

            row.addView(duration)

            listBox.addView(
                row,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(7)
                }
            )
        }
    }

    private fun playSong(song: Song) {
        val queue = if (shownSongs.isNotEmpty()) {
            shownSongs.toList()
        } else {
            allSongs.toList()
        }

        currentSongs = queue

        currentIndex = queue.indexOfFirst {
            it.id == song.id
        }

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

        player?.setMediaItems(
            items,
            currentIndex,
            0L
        )

        player?.prepare()
        player?.play()

        updateNowPlaying(song)
        saveLastSession(song, 0L)
    }

    private fun updateNowPlaying(song: Song) {
        songTitle.text = song.title
        artistText.text = song.artist

        favoriteButton.text =
            if (getFavorites().contains(song.id)) {
                "♥ Favorite"
            } else {
                "♡ Favorite"
            }

        executor.execute {
            val albumArtUri = Uri.parse(
                "content://media/external/audio/albumart/${song.albumId}"
            )

            val bitmap = try {
                contentResolver.openInputStream(
                    albumArtUri
                )?.use {
                    BitmapFactory.decodeStream(it)
                }
            } catch (_: Exception) {
                null
            }

            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    if (bitmap != null) {
                        cover.setColorFilter(null)
                        cover.setImageBitmap(bitmap)
                    } else {
                        cover.setImageResource(
                            android.R.drawable.ic_media_play
                        )
                        cover.setColorFilter(
                            Color.rgb(170, 175, 195)
                        )
                    }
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
            .putStringSet(
                "favorites",
                favorites.map { it.toString() }.toSet()
            )
            .apply()

        favoriteButton.text =
            if (favorites.contains(song.id)) {
                "♥ Favorite"
            } else {
                "♡ Favorite"
            }

        renderList()
    }

    private fun getFavorites(): Set<Long> {
        return prefs.getStringSet(
            "favorites",
            emptySet()
        )
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            ?: emptySet()
    }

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
                                    input.text.toString()
                                        .ifBlank { "My Playlist" }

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
                            .putString(
                                "playlist_$playlistName",
                                ids
                            )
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
                                        .mapNotNull {
                                            it.toLongOrNull()
                                        }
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
        val sessionId = prefs.getInt(
            "audio_session_id",
            0
        )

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
                setPadding(
                    dp(14),
                    dp(12),
                    dp(14),
                    dp(12)
                )
            }

            for (band in 0 until bands) {

                val freq = eq.getCenterFreq(
                    band.toShort()
                ) / 1000

                layout.addView(
                    text(
                        "${freq} kHz",
                        12f,
                        white
                    )
                )

                val bar = SeekBar(this).apply {

                    progressTintList =
                        android.content.res.ColorStateList.valueOf(
                            accent
                        )

                    thumbTintList =
                        android.content.res.ColorStateList.valueOf(
                            accent2
                        )

                    this.max = maxLevel - minLevel

                    progress = (
                        eq.getBandLevel(
                            band.toShort()
                        ).toInt() - minLevel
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

                            override fun onStartTrackingTouch(
                                s: SeekBar?
                            ) {}

                            override fun onStopTrackingTouch(
                                s: SeekBar?
                            ) {}
                        }
                    )
                }

                layout.addView(bar)
            }

            layout.addView(
                text(
                    "Bass Boost",
                    13f,
                    white
                ).apply {
                    setPadding(0, dp(10), 0, 0)
                }
            )

            val bass = SeekBar(this).apply {

                progressTintList =
                    android.content.res.ColorStateList.valueOf(
                        accent
                    )

                thumbTintList =
                    android.content.res.ColorStateList.valueOf(
                        accent2
                    )

                this.max = 1000

                progress =
                    bassBoost?.roundedStrength?.toInt() ?: 0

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

                        override fun onStartTrackingTouch(
                            s: SeekBar?
                        ) {}

                        override fun onStopTrackingTouch(
                            s: SeekBar?
                        ) {}
                    }
                )
            }

            layout.addView(bass)

            android.app.AlertDialog.Builder(this)
                .setTitle("Sound Equalizer")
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
        val id = prefs.getLong(
            "last_song_id",
            -1L
        )

        if (id < 0 || allSongs.isEmpty()) return

        val song = allSongs.firstOrNull {
            it.id == id
        } ?: return

        val pos = prefs.getLong(
            "last_position",
            0L
        )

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

        player?.setMediaItems(
            items,
            currentIndex,
            pos
        )

        player?.prepare()
        updateNowPlaying(song)
    }

    private fun saveLastSession(
        song: Song,
        position: Long
    ) {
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
            saveLastSession(
                song,
                player?.currentPosition ?: 0L
            )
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
