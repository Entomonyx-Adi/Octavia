package com.adishura.octavia.data

/** GitHub's web address, for "Open on GitHub" links. */
const val WEB = "https://github.com"

/** Opening post and comments as one Markdown text, newest comment last. Pure. */
fun conversationMarkdown(issue: Issue, comments: List<IssueComment>): String = buildString {
    append("**@").append(issue.who).append("** opened this on ").append(issue.createdAt.take(10)).append("\n\n")
    append(issue.body?.takeIf { it.isNotBlank() } ?: "*No description.*")
    for (c in comments) {
        append("\n\n---\n\n**@").append(c.who).append("** commented on ").append(c.createdAt.take(10)).append("\n\n")
        append(c.body.ifBlank { "*Empty comment.*" })
    }
}

/**
 * The same conversation from the HTML GitHub already made, or null if it didn't send any. Only this HTML
 * has working addresses for pictures pasted into private repositories. Pure.
 */
fun conversationHtml(issue: Issue, comments: List<IssueComment>): String? {
    if (issue.bodyHtml == null && !issue.body.isNullOrBlank()) return null
    if (comments.any { it.bodyHtml == null && it.body.isNotBlank() }) return null
    fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return buildString {
        append("<p><strong>@").append(esc(issue.who)).append("</strong> opened this on ").append(esc(issue.createdAt.take(10))).append("</p>")
        append(issue.bodyHtml?.takeIf { it.isNotBlank() } ?: "<p><em>No description.</em></p>")
        for (c in comments) {
            append("<hr><p><strong>@").append(esc(c.who)).append("</strong> commented on ").append(esc(c.createdAt.take(10))).append("</p>")
            append(c.bodyHtml?.takeIf { it.isNotBlank() } ?: "<p><em>Empty comment.</em></p>")
        }
    }
}

/**
 * Background and text colours for a label from its hex colour ("e11d21" or "#e11d21"),
 * with black or white text, whichever reads better. Pure.
 */
fun labelColour(hex: String): Pair<Long, Long> {
    val h = hex.removePrefix("#")
    val rgb = h.toLongOrNull(16)?.takeIf { h.length == 6 } ?: 0x9E9E9E
    val r = (rgb shr 16) and 0xFF; val g = (rgb shr 8) and 0xFF; val b = rgb and 0xFF
    val light = (r * 299 + g * 587 + b * 114) / 1000 > 150
    return (0xFF000000 or rgb) to (if (light) 0xFF1B1B1B else 0xFFFFFFFF)
}
