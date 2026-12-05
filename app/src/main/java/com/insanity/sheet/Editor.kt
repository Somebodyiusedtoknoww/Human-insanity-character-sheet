package com.insanity.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// index == null: new entry at entry.at
@Composable
fun EditScreen(sheet: Sheet, timeline: Timeline, index: Int?, entry: Entry, close: () -> Unit) {
    val base = remember { timeline.valuesBefore(index, entry.at) }
    val vals = remember { mutableStateMapOf<String, String>().apply { putAll(base + entry.set) } }

    Column(Modifier.fillMaxSize().background(BG).systemBarsPadding().padding(16.dp)) {
        Text("${entry.chapter} · ${formatTime(entry.chapterAt)}", style = MaterialTheme.typography.titleLarge)
        Text("book ${formatTime(entry.at)}", color = Color.Gray)
        Column(
            Modifier.weight(1f).padding(vertical = 12.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sheet.vars.forEach { k ->
                OutlinedTextField(vals[k].orEmpty(), { vals[k] = it }, Modifier.fillMaxWidth(), label = { Text(k) })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
            if (index != null) TextButton({ timeline.remove(index); close() }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            TextButton(close) { Text("Cancel") }
            Button({
                // Only store what changed compared to the values before this point
                val set = sheet.vars.associateWith { vals[it].orEmpty() }.filter { (k, v) -> v != base[k].orEmpty() }
                if (index != null || set.isNotEmpty()) timeline.put(index, entry.copy(set = set))
                close()
            }) { Text("Save") }
        }
    }
}

@Composable
fun HistoryScreen(timeline: Timeline, open: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().background(BG).systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("History", style = MaterialTheme.typography.titleLarge)
        if (timeline.entries.isEmpty()) Text("No entries yet. Use ＋ Update stats here while listening.", color = Color.Gray)
        timeline.entries.withIndex().reversed().forEach { (i, e) ->
            Column(Modifier.fillMaxWidth().clickable { open(i) }.padding(vertical = 10.dp)) {
                Text("${e.chapter} · ${formatTime(e.chapterAt)}   (book ${formatTime(e.at)})")
                Text(e.set.keys.joinToString(), color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
        }
    }
}
