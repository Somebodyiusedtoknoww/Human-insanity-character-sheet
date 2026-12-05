package com.insanity.sheet

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.delay

val BG = Color(0xFF05070D)

@Composable
fun StatScreen(
    sheet: Sheet, timeline: Timeline, granted: Boolean, draft: Draft?,
    onGrant: () -> Unit, onUpdate: () -> Unit, onHistory: () -> Unit, onDone: () -> Unit,
) {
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
    var skill by remember { mutableStateOf<Pair<Skill?, String>?>(null) } // skill dialog: (skill, type)
    val chapters = pb?.chapters.orEmpty()
    LaunchedEffect(pb?.chapter, pb?.bookOffsetMs) {
        val p = pb ?: return@LaunchedEffect
        if (p.chapter != null && p.bookOffsetMs != null) timeline.fixChapterStart(p.chapter, p.bookOffsetMs)
    }
    val here = Entry(book, pb?.chapter ?: "-", now, emptyMap())
    val v = (draft?.vals ?: timeline.valuesAt(here, chapters)) + mapOf(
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
                when {
                    row.divider -> HorizontalDivider(color = t.border.copy(alpha = .4f))
                    row.skills != null -> SkillList(row.skills, row.title, v, t, draft != null) { skill = it to row.skills }
                    row.optional && draft == null && row.cells.all { c -> VAR.findAll(c.text.orEmpty()).all { v[it.groupValues[1]].isNullOrBlank() } } -> {}
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        row.cells.forEach { CellView(it, v, t, draft, Modifier.weight(it.weight)) }
                    }
                }
            }
        }
        pb?.let { Controls(it, now, t) }
        if (draft != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Editing: ${draft.entry.chapter} · ${formatTime(draft.entry.chapterAt)}", Modifier.weight(1f), color = t.text, fontSize = 12.sp)
            if (draft.index != null) TextButton({ timeline.remove(draft.index); onDone() }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            TextButton(onDone) { Text("Cancel", color = t.accent) }
            TextButton({ draft.save(timeline); onDone() }) { Text("Save", color = t.accent, fontWeight = FontWeight.Bold) }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onHistory) { Text("History", color = t.accent) }
            TextButton(onUpdate) { Text("＋ Update stats here", color = t.accent) }
        }
        Text(
            if (!granted) "⚠ Tap here to grant notification access"
            else pb?.let { "${it.chapter} · book ${formatTime(book)} / ${formatTime(it.bookDurationMs)}" }
                ?: "No media session. Start playing in Audible.",
            Modifier.fillMaxWidth().clickable(enabled = !granted, onClick = onGrant),
            color = t.text.copy(alpha = .5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace,
        )
    }
    skill?.let { (s, type) -> SkillDialog(s, type, draft, t) { skill = null } }
}

// Book style: "Vitality – Do Not Go Gently (LV 1) (RARE), Lifesurge (LV 1)"; tap a skill for details
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillList(type: String, title: String?, v: Map<String, String>, t: SheetTheme, editing: Boolean, open: (Skill?) -> Unit) {
    val groups = skillsIn(v).filter { it.type == type }.groupBy { it.category.ifBlank { "Other" } }.toList()
        .sortedBy { CATEGORIES.indexOf(it.first) }
    if (title != null && (groups.isNotEmpty() || editing)) Text(title, color = t.label, fontFamily = t.font, fontSize = 15.sp)
    groups.forEach { (cat, list) ->
        Row {
            Text(cat, Modifier.width(96.dp), color = t.label, fontFamily = t.font, fontSize = 14.sp)
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                list.forEachIndexed { i, s ->
                    Text(
                        s.label + if (i < list.lastIndex) "," else "", Modifier.clickable { open(s) },
                        color = t.text, fontFamily = t.font, fontSize = 14.sp,
                        textDecoration = if (editing) TextDecoration.Underline else null,
                    )
                }
            }
        }
    }
    if (editing) TextButton({ open(null) }) { Text("＋ Add $type skill", color = t.accent) }
}

@Composable
private fun Controls(p: Playback, now: Long, t: SheetTheme) {
    val c = AudibleListener.controls
    var drag by remember { mutableStateOf<Float?>(null) }
    val pos = drag?.toLong() ?: now
    Column(Modifier.padding(top = 12.dp)) {
        Slider(
            value = pos.toFloat(),
            onValueChange = { drag = it },
            onValueChangeFinished = { drag?.let { c?.seekTo(it.toLong()) }; drag = null },
            valueRange = 0f..p.durationMs.coerceAtLeast(1).toFloat(),
            colors = SliderDefaults.colors(thumbColor = t.accent, activeTrackColor = t.accent, inactiveTrackColor = t.accent.copy(alpha = .2f)),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(pos), color = t.text.copy(alpha = .6f), fontSize = 12.sp)
            Text("-" + formatTime(p.durationMs - pos), color = t.text.copy(alpha = .6f), fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            // Chapter skip via Audible's queue; next/previous on Audible may jump time instead of chapters
            fun chapter(d: Long) = if (p.chapterIndex >= 0) c?.skipToQueueItem(p.chapterIndex + d) else if (d > 0) c?.skipToNext() else c?.skipToPrevious()
            PlayerIcon('b', t.accent) { chapter(-1) }
            TextButton({ c?.seekTo((now - 30_000).coerceAtLeast(0)) }) { Text("−30", color = t.accent, fontSize = 16.sp) }
            PlayerIcon(if (p.playing) 'z' else 'p', t.accent, 56.dp) { if (p.playing) c?.pause() else c?.play() }
            TextButton({ c?.seekTo((now + 30_000).coerceAtMost(p.durationMs)) }) { Text("+30", color = t.accent, fontSize = 16.sp) }
            PlayerIcon('n', t.accent) { chapter(1) }
        }
    }
}

// p = play, z = pause, n = next, b = previous
@Composable
private fun PlayerIcon(kind: Char, color: Color, size: Dp = 44.dp, onClick: () -> Unit) {
    Canvas(Modifier.size(size).clip(CircleShape).clickable(onClick = onClick).padding(size / 4)) {
        val w = this.size.width
        val h = this.size.height
        fun tri(from: Float, to: Float) = drawPath(Path().apply { moveTo(from, 0f); lineTo(to, h / 2); lineTo(from, h); close() }, color)
        fun bar(x: Float, bw: Float) = drawRect(color, Offset(x, 0f), Size(bw, h))
        when (kind) {
            'p' -> tri(w * .15f, w * .95f)
            'z' -> { bar(w * .15f, w * .25f); bar(w * .6f, w * .25f) }
            'n' -> { tri(0f, w * .75f); bar(w * .8f, w * .15f) }
            'b' -> { bar(w * .05f, w * .15f); tri(w, w * .25f) }
        }
    }
}

@Composable
private fun CellView(c: SheetCell, v: Map<String, String>, t: SheetTheme, draft: Draft?, mod: Modifier) {
    val color = c.color ?: t.text
    val style = TextStyle(color = color, fontSize = c.size.sp, fontFamily = t.font, textAlign = c.align, fontWeight = if (c.bold) FontWeight.Bold else null)
    if (draft != null && c.text != null && VAR.containsMatchIn(c.text)) return EditableText(c.text, v, draft, style, t.accent, mod)
    if (c.bar != null) {
        val max = c.max?.let { it.toFloatOrNull() ?: v[it]?.toFloatOrNull() } ?: 100f
        val frac = ((v[c.bar]?.toFloatOrNull() ?: 0f) / max).takeIf { it.isFinite() } ?: 0f
        Box(mod.height(10.dp).background(color.copy(alpha = .2f), RoundedCornerShape(2.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).background(color, RoundedCornerShape(2.dp)))
        }
    } else Text(fill(c.text.orEmpty(), v), mod, style = style)
}

// Template with each {variable} replaced by an inline text field
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableText(template: String, v: Map<String, String>, draft: Draft, style: TextStyle, accent: Color, mod: Modifier) {
    val arrangement = when (style.textAlign) {
        TextAlign.End -> Arrangement.End
        TextAlign.Center -> Arrangement.Center
        else -> Arrangement.Start
    }
    FlowRow(mod, horizontalArrangement = arrangement) {
        var last = 0
        VAR.findAll(template).forEach { m ->
            if (m.range.first > last) Text(template.substring(last, m.range.first), style = style)
            val k = m.groupValues[1]
            if (k in BUILTINS) Text(v[k].orEmpty(), style = style)
            else BasicTextField(
                draft.vals[k].orEmpty(), { draft[k] = it },
                Modifier
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 28.dp)
                    .drawBehind { drawLine(accent.copy(alpha = .6f), Offset(0f, size.height), Offset(size.width, size.height), 2f) },
                textStyle = style,
                cursorBrush = SolidColor(accent),
            )
            last = m.range.last + 1
        }
        if (last < template.length) Text(template.substring(last), style = style)
    }
}
