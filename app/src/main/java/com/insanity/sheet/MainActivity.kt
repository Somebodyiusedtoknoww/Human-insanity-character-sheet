package com.insanity.sheet

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationManagerCompat
import java.io.File

class MainActivity : ComponentActivity() {
    private var granted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sheet = Sheet.parse(assets.open("sheet.json").bufferedReader().readText())
        val timeline = Timeline(File(filesDir, "timeline.json"))
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { Surface(color = BG, contentColor = Color.White) {
                var editing by remember { mutableStateOf<Pair<Int?, Entry>?>(null) }
                var history by remember { mutableStateOf(false) }
                val e = editing
                when {
                    e != null -> {
                        BackHandler { editing = null }
                        EditScreen(sheet, timeline, e.first, e.second) { editing = null }
                    }
                    history -> {
                        BackHandler { history = false }
                        HistoryScreen(timeline) { editing = it to timeline.entries[it] }
                    }
                    else -> StatScreen(
                        sheet, timeline, granted,
                        onGrant = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        onUpdate = { editing = null to entryHere() },
                        onHistory = { history = true },
                    )
                }
            } }
        }
    }

    override fun onResume() {
        super.onResume()
        granted = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)
    }

    private fun entryHere(): Entry {
        val p = AudibleListener.playback.value
        val ch = p?.positionNow() ?: 0
        return Entry(ch + (p?.bookOffsetMs ?: 0), p?.chapter ?: "-", ch, emptyMap())
    }
}
