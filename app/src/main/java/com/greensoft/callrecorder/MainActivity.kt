package com.greensoft.callrecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private var mediaPlayer: MediaPlayer? = null
    private var playingPath: String? = null
    private lateinit var listContainer: LinearLayout

    private val sourceOptions = listOf(
        "Voice Communication (Recommended)" to MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        "Microphone" to MediaRecorder.AudioSource.MIC,
        "Voice Recognition" to MediaRecorder.AudioSource.VOICE_RECOGNITION,
        "Voice Call (System)" to MediaRecorder.AudioSource.VOICE_CALL
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAppPermissions()

        val prefs = getSharedPreferences("call_rec_prefs", MODE_PRIVATE)

        val root = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
        }
        root.addView(layout)

        val title = TextView(this).apply {
            text = "Automatic Call Recorder"
            textSize = 22f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        layout.addView(title)

        val subtitle = TextView(this).apply {
            text = "Records incoming & outgoing calls locally to your phone"
            textSize = 13f
            setPadding(0, 6, 0, 24)
        }
        layout.addView(subtitle)

        val autoSwitch = Switch(this).apply {
            text = "Auto-Record Calls"
            textSize = 16f
            isChecked = prefs.getBoolean("auto_record_enabled", true)
            setPadding(0, 12, 0, 12)
            setOnCheckedChangeListener { _, isChecked ->
                prefs.edit().putBoolean("auto_record_enabled", isChecked).apply()
            }
        }
        layout.addView(autoSwitch)

        val srcLabel = TextView(this).apply {
            text = "Audio Source:"
            textSize = 13f
            setPadding(0, 16, 0, 6)
        }
        layout.addView(srcLabel)

        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                sourceOptions.map { it.first }
            )
            val savedSrc = prefs.getInt("audio_source", MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            val idx = sourceOptions.indexOfFirst { it.second == savedSrc }.coerceAtLeast(0)
            setSelection(idx)
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.edit().putInt("audio_source", sourceOptions[position].second).apply()
                }
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            }
        }
        layout.addView(spinner)

        val accessBtn = Button(this).apply {
            text = "Open Accessibility Settings (For Clearer Both-Side Audio)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        layout.addView(accessBtn)

        val refreshBtn = Button(this).apply {
            text = "Refresh Recordings"
            setOnClickListener { renderRecordings() }
        }
        layout.addView(refreshBtn)

        val listTitle = TextView(this).apply {
            text = "Saved Recordings"
            textSize = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 28, 0, 12)
        }
        layout.addView(listTitle)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        layout.addView(listContainer)

        setContentView(root)
        renderRecordings()
    }

    override fun onResume() {
        super.onResume()
        renderRecordings()
    }

    private fun requestAppPermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
        }
    }

    private fun renderRecordings() {
        listContainer.removeAllViews()
        val dir = File(filesDir, "recordings")
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".m4a") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

        if (files.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No call recordings yet. Make or receive a call after granting permissions."
                textSize = 13f
                setPadding(0, 12, 0, 12)
            }
            listContainer.addView(empty)
            return
        }

        val fmt = SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault())
        for (file in files) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 12, 0, 12)
            }

            val info = TextView(this).apply {
                val kb = (file.length() / 1024).coerceAtLeast(1)
                text = "${file.name}\n${fmt.format(Date(file.lastModified()))} • ${kb} KB"
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }
            row.addView(info)

            val playBtn = Button(this).apply {
                text = if (playingPath == file.absolutePath) "Stop" else "Play"
                setOnClickListener { togglePlay(file) }
            }
            row.addView(playBtn)

            val delBtn = Button(this).apply {
                text = "Del"
                setOnClickListener {
                    if (playingPath == file.absolutePath) stopPlayback()
                    file.delete()
                    renderRecordings()
                }
            }
            row.addView(delBtn)

            listContainer.addView(row)
        }
    }

    private fun togglePlay(file: File) {
        if (playingPath == file.absolutePath) {
            stopPlayback()
            renderRecordings()
            return
        }
        stopPlayback()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    renderRecordings()
                }
                start()
            }
            playingPath = file.absolutePath
            renderRecordings()
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot play: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        playingPath = null
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }
}
