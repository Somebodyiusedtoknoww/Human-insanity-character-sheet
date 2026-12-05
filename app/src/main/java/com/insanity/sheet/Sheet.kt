package com.insanity.sheet

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SheetTheme(val background: Color, val border: Color, val text: Color, val accent: Color, val label: Color, val font: FontFamily)

class SheetCell(
    val text: String?,
    val bar: String?,
    val max: String?,
    val weight: Float,
    val align: TextAlign,
    val color: Color?,
    val size: Float,
    val bold: Boolean,
)

// skills: "active" or "passive" renders that skill list grouped by category
class SheetRow(val cells: List<SheetCell>, val divider: Boolean, val skills: String?)

val VAR = Regex("""\{(\w+)\}""")
val BUILTINS = setOf("time", "bookTime", "chapter", "book")

class Sheet(val title: String, val theme: SheetTheme, val rows: List<SheetRow>) {
    companion object {
        fun parse(json: String): Sheet {
            val o = JSONObject(json)
            val th = o.optJSONObject("theme") ?: JSONObject()
            fun color(s: String) = Color(android.graphics.Color.parseColor(s))
            val theme = SheetTheme(
                background = color(th.optString("background", "#F20B1A33")),
                border = color(th.optString("border", "#7FD8FF")),
                text = color(th.optString("text", "#E6F7FF")),
                accent = color(th.optString("accent", "#7FD8FF")),
                label = color(th.optString("label", "#8FB8D0")),
                font = when (th.optString("font")) {
                    "mono" -> FontFamily.Monospace
                    "sans" -> FontFamily.SansSerif
                    else -> FontFamily.Serif
                },
            )
            val rows = o.getJSONArray("rows").objects().map { r ->
                SheetRow(
                    cells = r.optJSONArray("cells")?.objects().orEmpty().map { c ->
                        SheetCell(
                            text = c.opt("text")?.toString(),
                            bar = c.opt("bar")?.toString(),
                            max = c.opt("max")?.toString(),
                            weight = c.optDouble("weight", 1.0).toFloat(),
                            align = when (c.optString("align")) {
                                "center" -> TextAlign.Center
                                "end" -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            color = c.opt("color")?.toString()?.let(::color),
                            size = c.optDouble("size", 15.0).toFloat(),
                            bold = c.optBoolean("bold"),
                        )
                    },
                    divider = r.optBoolean("divider"),
                    skills = r.opt("skills")?.toString(),
                )
            }
            return Sheet(o.optString("title", "STATUS"), theme, rows)
        }
    }
}

// at = position in the whole book; chapter/chapterAt are kept for display
data class Entry(val at: Long, val chapter: String, val chapterAt: Long, val set: Map<String, String>)

class Timeline(private val file: File) {
    var entries by mutableStateOf(load())
        private set

    private fun load() = if (!file.exists()) emptyList() else JSONArray(file.readText()).objects().map { o ->
        val s = o.getJSONObject("set")
        Entry(o.getLong("at"), o.optString("chapter"), o.optLong("chapterAt"), s.keys().asSequence().associateWith { s.getString(it) })
    }

    fun valuesAt(ms: Long) = merge(entries.filter { it.at <= ms })

    fun valuesBefore(index: Int?, at: Long) = merge(if (index != null) entries.take(index) else entries.filter { it.at <= at })

    fun put(index: Int?, e: Entry) = save(if (index == null) entries + e else entries.toMutableList().also { it[index] = e })

    fun remove(index: Int) = save(entries.filterIndexed { i, _ -> i != index })

    // One-off data import: replaces the values of the entry for that chapter, or adds one
    fun seed(o: JSONObject) {
        val s = o.getJSONObject("set")
        val set = s.keys().asSequence().associateWith { s.getString(it) }
        val i = entries.indexOfFirst { it.chapter == o.getString("chapter") }
        if (i >= 0) put(i, entries[i].copy(set = set)) else put(null, Entry(o.getLong("at"), o.getString("chapter"), 0, set))
    }

    private fun merge(list: List<Entry>) = list.fold(emptyMap<String, String>()) { m, e -> m + e.set }

    private fun save(list: List<Entry>) {
        entries = list.sortedBy { it.at }
        file.writeText(JSONArray(entries.map {
            JSONObject().put("at", it.at).put("chapter", it.chapter).put("chapterAt", it.chapterAt).put("set", JSONObject(it.set))
        }).toString(1))
    }
}

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

fun formatTime(ms: Long) = (ms / 1000).let { "%d:%02d:%02d".format(it / 3600, it / 60 % 60, it % 60) }

fun fill(template: String, v: Map<String, String>) = VAR.replace(template) { v[it.groupValues[1]] ?: "—" }

// Skills are stored in the value map as "skill/<name>" -> JSON; an empty value means removed
const val SKILL = "skill/"
val CATEGORIES = listOf("Strength", "Vitality", "Endurance", "Dexterity", "Perception", "Mind", "Magic")

data class Skill(
    val name: String,
    val level: String = "",
    val category: String = "",
    val active: Boolean = false,
    val tags: String = "",
    val prereq: String = "",
    val desc: String = "",
    val duration: String = "",
    val cooldown: String = "",
) {
    val label get() = name + (if (level.isNotBlank()) " (LV $level)" else "") +
        tags.split(",").filter { it.isNotBlank() }.joinToString("") { " (${it.trim()})" }

    fun json() = JSONObject().put("level", level).put("category", category).put("type", if (active) "active" else "passive")
        .put("tags", tags).put("prereq", prereq).put("desc", desc).put("duration", duration).put("cooldown", cooldown).toString()

    companion object {
        fun parse(name: String, s: String) = JSONObject(s).run {
            Skill(name, optString("level"), optString("category"), optString("type") == "active", optString("tags"),
                optString("prereq"), optString("desc"), optString("duration"), optString("cooldown"))
        }
    }
}

fun skillsIn(v: Map<String, String>) =
    v.filter { it.key.startsWith(SKILL) && it.value.isNotEmpty() }.map { Skill.parse(it.key.removePrefix(SKILL), it.value) }
