package com.insanity.sheet

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// An entry being edited on the sheet. index == null: new entry at entry.at
class Draft(val index: Int?, val entry: Entry, val base: Map<String, String>) {
    var vals by mutableStateOf(base + entry.set) // plain map keeps insertion order (skill order)
        private set

    operator fun set(k: String, v: String) {
        vals = vals + (k to v)
    }

    fun save(timeline: Timeline) {
        val set = vals.filter { (k, v) -> v != base[k].orEmpty() }
        if (index != null || set.isNotEmpty()) timeline.put(index, entry.copy(set = set))
    }
}

// Shows a skill; with draft != null it's editable. skill == null: new skill
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillDialog(skill: Skill?, type: String, draft: Draft?, t: SheetTheme, close: () -> Unit) {
    var s by remember { mutableStateOf(skill ?: Skill("", type = type)) }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .background(t.background, RoundedCornerShape(6.dp))
                .border(1.dp, t.border, RoundedCornerShape(6.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (draft == null) {
                Text(s.label, color = t.accent, fontFamily = t.font, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${s.category} · ${s.type.replaceFirstChar { it.uppercase() }}", color = t.label, fontFamily = t.font)
                listOf("Prerequisites" to s.prereq, "Description" to s.desc, "Duration" to s.duration, "Cooldown" to s.cooldown)
                    .filter { it.second.isNotBlank() }
                    .forEach { (k, v) ->
                        Text(k, color = t.label, fontFamily = t.font, fontSize = 14.sp)
                        Text(v, color = t.text, fontFamily = t.font)
                    }
            } else {
                SkillField("Name", s.name) { s = s.copy(name = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("active", "passive", "class").forEach { ty ->
                        FilterChip(s.type == ty, { s = s.copy(type = ty) }, { Text(ty.replaceFirstChar { it.uppercase() }) })
                    }
                }
                SkillField("Category", s.category) { s = s.copy(category = it) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CATEGORIES.forEach { c -> FilterChip(s.category == c, { s = s.copy(category = c) }, { Text(c) }) }
                }
                SkillField("Level", s.level) { s = s.copy(level = it) }
                SkillField("Tags (comma separated, e.g. RARE, Deactivated)", s.tags) { s = s.copy(tags = it) }
                SkillField("Prerequisites", s.prereq) { s = s.copy(prereq = it) }
                SkillField("Description", s.desc) { s = s.copy(desc = it) }
                SkillField("Duration", s.duration) { s = s.copy(duration = it) }
                SkillField("Cooldown", s.cooldown) { s = s.copy(cooldown = it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (skill != null) TextButton({ draft[SKILL + skill.name] = ""; close() }) { Text("Delete", color = Color(0xFFFF6B6B)) }
                    TextButton(close) { Text("Cancel") }
                    Button({
                        val n = s.name.trim()
                        if (n.isNotEmpty()) {
                            if (skill != null && skill.name != n) draft[SKILL + skill.name] = ""
                            draft[SKILL + n] = s.copy(name = n).json()
                        }
                        close()
                    }) { Text("OK") }
                }
            }
        }
    }
}

@Composable
private fun SkillField(label: String, value: String, set: (String) -> Unit) =
    OutlinedTextField(value, set, Modifier.fillMaxWidth(), label = { Text(label) })

@Composable
fun HistoryScreen(timeline: Timeline, open: (Int) -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { u -> resolver.openInputStream(u)?.use { timeline.import(it.bufferedReader().readText()) } }
    }
    Column(Modifier.fillMaxSize().background(BG).systemBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton({ pick.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Import") }
        }
        if (timeline.entries.isEmpty()) Text("No entries yet. Use ＋ Update stats here while listening.", color = Color.Gray)
        timeline.entries.withIndex().reversed().forEach { (i, e) ->
            Column(Modifier.fillMaxWidth().clickable { open(i) }.padding(vertical = 10.dp)) {
                Text("${e.chapter} · ${formatTime(e.chapterAt)}   (book ${formatTime(e.at)})")
                Text(
                    if (e.set.size > 8) "Full sheet (${e.set.size} values)" else e.set.keys.joinToString { it.removePrefix(SKILL) },
                    color = Color.Gray, style = MaterialTheme.typography.bodySmall,
                )
            }
            HorizontalDivider()
        }
    }
}
