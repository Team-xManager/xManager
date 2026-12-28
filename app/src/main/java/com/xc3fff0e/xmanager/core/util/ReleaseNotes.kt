package com.xc3fff0e.xmanager.core.util

fun formatReleaseNotes(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val source = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val out = ArrayList<String>()

    fun isRuleRow(line: String): Boolean {
        val trimmed = line.trim()
        if (!trimmed.startsWith("|")) return false
        val cells = trimmed.trim('|').split('|')
        return cells.isNotEmpty() && cells.all { cell ->
            val value = cell.trim()
            value.isEmpty() || RULE_CELL.matches(value)
        }
    }

    source.forEachIndexed { index, line ->
        var text = line.trim()
        if (text.isEmpty()) return@forEachIndexed

        if (text.startsWith("|")) {
            if (isRuleRow(text) || isRuleRow(source.getOrElse(index + 1) { "" })) return@forEachIndexed
            val cells = text.trim('|').split('|').map { it.trim() }
            text = if (cells.size > 1) cells.first() + ": " + cells.drop(1).joinToString(" ") else cells.first()
        }

        val heading = HEADING.find(text)
        if (heading != null) {
            val title = cleanInline(heading.groupValues[1])
            if (title.isNotEmpty()) out.add(title)
            return@forEachIndexed
        }

        text = text.replaceFirst(BULLET, "").replaceFirst(CHECKBOX, "")
        if (text.startsWith("<")) return@forEachIndexed
        if (RULE_LINE.matches(text)) return@forEachIndexed
        text = cleanInline(text)
        if (text.isEmpty()) return@forEachIndexed
        if (text.startsWith("Download:")) return@forEachIndexed
        out.add("\u2022 $text")
    }
    return out.joinToString("\n")
}

private fun cleanInline(text: String): String = text
    .replace(LINK) { match -> match.groupValues[1] }
    .replace("**", "")
    .replace("`", "")
    .replace("&nbsp;", " ")
    .replace(SPACES, " ")
    .trim()

private val RULE_CELL = Regex("^:?-{2,}:?$")
private val RULE_LINE = Regex("^[-=]{3,}$")
private val HEADING = Regex("^#{1,6}\\s+(.*)$")
private val BULLET = Regex("^\\s*[-*+]\\s+")
private val CHECKBOX = Regex("^\\s*\\[[ xX]]\\s+")
private val LINK = Regex("\\[([^\\]]*)]\\([^)]*\\)")
private val SPACES = Regex("\\s+")
