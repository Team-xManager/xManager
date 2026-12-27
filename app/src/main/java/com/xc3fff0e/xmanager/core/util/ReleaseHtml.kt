package com.xc3fff0e.xmanager.core.util

/**
 * Turns the HTML GitHub puts inside its releases feed into the same markdown
 * shape a release body has over the API, so one formatter handles both.
 */
fun releaseHtmlToMarkdown(html: String): String {
    var out = html.replace("\r\n", "\n").replace('\r', '\n')

    // Tables first. The header row is replaced by itself plus a rule row, so
    // the formatter can tell the header from the data rows and drop it.
    out = THEAD.replace(out) { match ->
        val row = rowToMarkdown(match.groupValues[1])
        if (row.isEmpty()) "" else row + "\n| --- | --- |\n"
    }
    out = ROW.replace(out) { match -> rowToMarkdown(match.value) + "\n" }
    out = TABLE_TAG.replace(out, "\n")

    // Headings, list items and paragraphs each become their own line.
    out = HEADING_TAG.replace(out) { match ->
        val level = match.groupValues[1].length
        "\n\n" + "#".repeat(level) + " " + match.groupValues[2].trim() + "\n"
    }
    out = LIST_ITEM.replace(out) { match -> "\n- " + match.groupValues[1].trim() + "\n" }
    out = PARAGRAPH.replace(out) { match -> "\n" + match.groupValues[1].trim() + "\n" }

    // Inline markup the formatter already understands.
    out = ANCHOR.replace(out) { match ->
        "[" + match.groupValues[2].trim() + "](" + match.groupValues[1] + ")"
    }
    out = BOLD_TAG.replace(out, "**")
    out = ITALIC_TAG.replace(out, "_")
    out = CODE_TAG.replace(out, "`")
    out = LINE_BREAK.replace(out, "\n")

    out = TAG.replace(out, "")
    out = decodeEntities(out)

    return out.lines()
        .joinToString("\n") { it.trimEnd() }
        .replace(BLANK_RUN, "\n\n")
        .trim()
}

/** One `<tr>` row as `| a | b |`, which the formatter turns into "a: b". */
private fun rowToMarkdown(row: String): String {
    val cells = CELL.findAll(row).map { it.groupValues[1].trim() }.toList()
    if (cells.isEmpty()) return ""
    return "| " + cells.joinToString(" | ") + " |"
}

private fun decodeEntities(text: String): String = text
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&middot;", "\u00B7")
    .replace("&amp;", "&")

private const val S = "(?s)"
private val THEAD = Regex("$S<thead>(.*?)</thead>")
private val ROW = Regex("$S<tr[^>]*>(.*?)</tr>")
private val CELL = Regex("$S<t[dh][^>]*>(.*?)</t[dh]>")
private val TABLE_TAG = Regex("$S</?(table|tbody|thead|tr)[^>]*>")
private val HEADING_TAG = Regex("$S<h([1-6])[^>]*>(.*?)</h\\1>")
private val LIST_ITEM = Regex("$S<li[^>]*>(.*?)</li>")
private val PARAGRAPH = Regex("$S<p[^>]*>(.*?)</p>")
private val ANCHOR = Regex("$S<a\\s[^>]*href=\"([^\"]*)\"[^>]*>(.*?)</a>")
private val BOLD_TAG = Regex("$S</?(strong|b)[^>]*>")
private val ITALIC_TAG = Regex("$S</?(em|i)[^>]*>")
private val CODE_TAG = Regex("$S</?code[^>]*>")
private val LINE_BREAK = Regex("$S<br\\s*/?>")
private val TAG = Regex("$S</?[a-zA-Z][^>]*>")
private val BLANK_RUN = Regex("\\n[ \\t]*\\n(\\s*\\n)+")
