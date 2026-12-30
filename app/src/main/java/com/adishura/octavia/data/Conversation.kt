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
