package com.insanity.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val BG = Color(0xFF05070D)

@Composable
fun StatScreen(sheet: Sheet, timeline: Timeline, granted: Boolean, onGrant: () -> Unit, onUpdate: () -> Unit, onHistory: () -> Unit) {
    val pb by AudibleListener.playback.collectAsState()
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            now = AudibleListener.playback.value?.positionNow() ?: 0
            delay(250)
        }
    }
    val t = sheet.theme
    val book = now + (pb?.bookOffsetMs ?: 0)
    val v = timeline.valuesAt(book) + mapOf(
        "time" to formatTime(now), "bookTime" to formatTime(book), "chapter" to (pb?.chapter ?: "-"), "book" to (pb?.book ?: "-"),
    )
    val shape = RoundedCornerShape(6.dp)

    Column(Modifier.fillMaxSize().background(BG).systemBarsPadding().padding(16.dp)) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .shadow(16.dp, shape, ambientColor = t.accent, spotColor = t.accent)
                .background(t.background, shape)
                .border(1.dp, t.border, shape)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "【 ${sheet.title} 】", Modifier.fillMaxWidth(),
                color = t.accent, fontFamily = t.font, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp, textAlign = TextAlign.Center,
            )
            sheet.rows.forEach { row ->
                if (row.divider) HorizontalDivider(color = t.border.copy(alpha = .4f))
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    row.cells.forEach { CellView(it, v, t, Modifier.weight(it.weight)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onHistory) { Text("History", color = t.accent) }
            TextButton(onUpdate) { Text("＋ Update stats here", color = t.accent) }
        }
        Text(
            if (!granted) "⚠ Tap here to grant notification access"
            else pb?.let { "${it.chapter} · ${formatTime(now)} / ${formatTime(it.durationMs)} · book ${formatTime(book)} / ${formatTime(it.bookDurationMs)} ${if (it.playing) "▶" else "⏸"}" }
                ?: "No media session. Start playing in Audible.",
            Modifier.fillMaxWidth().clickable(enabled = !granted, onClick = onGrant),
            color = t.text.copy(alpha = .5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun CellView(c: SheetCell, v: Map<String, String>, t: SheetTheme, mod: Modifier) {
    val color = c.color ?: t.text
    if (c.bar != null) {
        val max = c.max?.let { it.toFloatOrNull() ?: v[it]?.toFloatOrNull() } ?: 100f
        val frac = ((v[c.bar]?.toFloatOrNull() ?: 0f) / max).takeIf { it.isFinite() } ?: 0f
        Box(mod.height(10.dp).background(color.copy(alpha = .2f), RoundedCornerShape(2.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).background(color, RoundedCornerShape(2.dp)))
        }
    } else Text(
        fill(c.text.orEmpty(), v), mod,
        color = color, fontSize = c.size.sp, fontFamily = t.font, textAlign = c.align,
        fontWeight = if (c.bold) FontWeight.Bold else null,
    )
}
