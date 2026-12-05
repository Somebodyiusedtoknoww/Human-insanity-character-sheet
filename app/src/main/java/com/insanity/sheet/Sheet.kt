package com.insanity.sheet

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONArray
import org.json.JSONObject

class SheetTheme(val background: Color, val border: Color, val text: Color, val accent: Color, val font: FontFamily)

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

class SheetRow(val cells: List<SheetCell>, val divider: Boolean)

// ch == null: `at` is time in the whole book; otherwise time within chapter `ch` (Audible queue index)
class Entry(val ch: Long?, val at: Long, val set: JSONObject)

class Sheet(
    val title: String,
    val theme: SheetTheme,
    val rows: List<SheetRow>,
    val timeline: List<Entry>,
) {
    // Entries apply in file order, so keep them in listening order
    fun valuesAt(ch: Long, chMs: Long, bookMs: Long): Map<String, Any> = buildMap {
        timeline.filter { if (it.ch == null) it.at <= bookMs else it.ch < ch || it.ch == ch && it.at <= chMs }
            .forEach { e -> e.set.keys().forEach { put(it, e.set.get(it)) } }
    }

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
                )
            }
            val timeline = o.optJSONArray("timeline")?.objects().orEmpty()
                .map { Entry(if (it.has("ch")) it.getLong("ch") else null, parseTime(it.getString("at")), it.getJSONObject("set")) }
            return Sheet(o.optString("title", "STATUS"), theme, rows, timeline)
        }
    }
}

private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

fun parseTime(s: String) = s.split(":").fold(0L) { acc, p -> acc * 60 + p.trim().toLong() } * 1000

fun formatTime(ms: Long) = (ms / 1000).let { "%d:%02d:%02d".format(it / 3600, it / 60 % 60, it % 60) }

fun fmt(x: Any?) = when (x) {
    null -> "?"
    is Number -> if (x.toDouble() % 1 == 0.0) x.toLong().toString() else x.toString()
    else -> x.toString()
}

fun fill(template: String, v: Map<String, Any>) =
    Regex("""\{(\w+)\}""").replace(template) { fmt(v[it.groupValues[1]]) }
