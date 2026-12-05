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
import kotlin.math.abs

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

// skills: "active", "passive" or "class" renders that skill list grouped by category
// optional: hidden (outside edit mode) when all its variables are empty
class SheetRow(val cells: List<SheetCell>, val divider: Boolean, val skills: String?, val title: String?, val optional: Boolean)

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
                    title = r.opt("title")?.toString(),
                    optional = r.optBoolean("optional"),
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

    // pos: the current position as an Entry. With Audible's chapter list, "reached" is decided by chapter + time in chapter
    // (exact); otherwise by book time (imported entries only have an estimate until their chapter has been played)
    fun valuesAt(pos: Entry, chapters: List<String>) = merge(entries.filter { reached(it, pos, chapters) })

    fun valuesBefore(index: Int) = merge(entries.take(index))

    private fun reached(e: Entry, pos: Entry, chapters: List<String>): Boolean {
        val i = chapterIndex(e.chapter, chapters)
        val c = chapterIndex(pos.chapter, chapters)
        return if (i >= 0 && c >= 0) i < c || i == c && e.chapterAt <= pos.chapterAt else e.at <= pos.at
    }

    // Once a chapter's real start in the book is known, correct the estimated times of its entries
    fun fixChapterStart(chapter: String, startMs: Long) {
        if (entries.none { norm(it.chapter) == norm(chapter) && abs(it.at - startMs - it.chapterAt) > 2000 }) return
        save(entries.map { if (norm(it.chapter) == norm(chapter)) it.copy(at = startMs + it.chapterAt) else it })
    }

    // Adds entries from a JSON array; replaces existing entries at the same chapter position
    fun import(json: String) {
        var list = entries
        JSONArray(json).objects().forEach { o ->
            val s = o.getJSONObject("set")
            val e = Entry(o.getLong("at"), o.getString("chapter"), o.optLong("chapterAt"), s.keys().asSequence().associateWith { s.getString(it) })
            list = list.filterNot { norm(it.chapter) == norm(e.chapter) && abs(it.chapterAt - e.chapterAt) < 5000 } + e
        }
        save(list)
    }

    fun put(index: Int?, e: Entry) = save(if (index == null) entries + e else entries.toMutableList().also { it[index] = e })

    fun remove(index: Int) = save(entries.filterIndexed { i, _ -> i != index })


    private fun merge(list: List<Entry>) = list.fold(emptyMap<String, String>()) { m, e -> m + e.set }

    private fun save(list: List<Entry>) {
        entries = list.sortedBy { it.at }
        file.writeText(JSONArray(entries.map {
            JSONObject().put("at", it.at).put("chapter", it.chapter).put("chapterAt", it.chapterAt).put("set", JSONObject(it.set))
        }).toString(1))
    }
}

private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

// Exact title match, else by chapter number ("Chapter 38 (Epilogue)" matches "Chapter 38: Epilogue")
fun chapterIndex(title: String, chapters: List<String>): Int {
    val n = norm(title)
    val i = chapters.indexOfFirst { norm(it) == n }
    if (i >= 0) return i
    val num = Regex("^chapter\\d+").find(n)?.value ?: return -1
    return chapters.indexOfFirst { Regex("^chapter\\d+").find(norm(it))?.value == num }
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
    val type: String = "passive", // active, passive or class
    val tags: String = "",
    val prereq: String = "",
    val desc: String = "",
    val duration: String = "",
    val cooldown: String = "",
) {
    val label get() = name + (if (level.isNotBlank()) " (LV $level)" else "") +
        tags.split(",").filter { it.isNotBlank() }.joinToString("") { " (${it.trim()})" }

    fun json() = JSONObject().put("level", level).put("category", category).put("type", type)
        .put("tags", tags).put("prereq", prereq).put("desc", desc).put("duration", duration).put("cooldown", cooldown).toString()

    companion object {
        fun parse(name: String, s: String) = JSONObject(s).run {
            Skill(name, optString("level"), optString("category"), optString("type", "passive"), optString("tags"),
                optString("prereq"), optString("desc"), optString("duration"), optString("cooldown"))
        }
    }
}

fun skillsIn(v: Map<String, String>) =
    v.filter { it.key.startsWith(SKILL) && it.value.isNotEmpty() }.map { Skill.parse(it.key.removePrefix(SKILL), it.value) }
