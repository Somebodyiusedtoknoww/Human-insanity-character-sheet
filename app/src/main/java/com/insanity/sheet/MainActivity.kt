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
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(color = BG, contentColor = Color.White) {
                    var draft by remember { mutableStateOf<Draft?>(null) }
                    var history by remember { mutableStateOf(false) }
                    if (history) {
                        BackHandler { history = false }
                        HistoryScreen(timeline) {
                            draft = Draft(it, timeline.entries[it], timeline.valuesBefore(it))
                            history = false
                        }
                    } else {
                        BackHandler(draft != null) { draft = null }
                        StatScreen(
                            sheet, timeline, granted, draft,
                            onGrant = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                            onUpdate = { entryHere().let { draft = Draft(null, it, timeline.valuesAt(it, AudibleListener.playback.value?.chapters.orEmpty())) } },
                            onHistory = { history = true },
                            onDone = { draft = null },
                        )
                    }
                }
            }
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
