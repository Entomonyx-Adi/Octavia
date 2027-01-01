package com.adishura.octavia.data

import java.net.URLDecoder
import java.net.URLEncoder

private const val RAW = "https://raw.githubusercontent.com"

/** "a b/c#d.md" → "a%20b/c%23d.md": safe inside a web address, slashes kept. Pure. */
fun webPath(path: String): String =
    path.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

/** A file's page on github.com. Pure. */
fun filePage(owner: String, name: String, branch: String, path: String): String =
    "$WEB/$owner/$name/blob/${webPath(branch)}/${webPath(path)}"

/** What relative images and links in a Markdown file of folder [dir] start from. Pure. */
fun rawBase(fullName: String, branch: String, dir: String = ""): String =
    "$RAW/$fullName/${webPath(branch)}/" + if (dir.isEmpty()) "" else webPath(dir) + "/"

/** Relative links resolve to the raw file, like images do. This gives the file's page instead. Pure. */
fun pageLink(url: String, fullName: String, branch: String): String {
    val base = rawBase(fullName, branch)
    return if (url.startsWith(base)) "$WEB/$fullName/blob/${webPath(branch)}/" + url.removePrefix(base) else url
}

/** A file in a repository, as an image address points to it. */
data class RepoImage(val fullName: String, val ref: String, val path: String)

/**
 * The repository file behind an image address, or null if it isn't one. Knows raw.githubusercontent.com
 * and github.com's raw and blob pages. [branch] is the one on screen, as names may hold slashes. Pure.
 */
fun repoImage(url: String, branch: String?): RepoImage? {
    val clean = url.substringBefore('?').substringBefore('#')
    val parts = when {
        clean.startsWith("$RAW/") -> clean.removePrefix("$RAW/").split('/')
        clean.startsWith("$WEB/") -> clean.removePrefix("$WEB/").split('/').let { p ->
            if (p.size < 5 || (p[2] != "raw" && p[2] != "blob")) return null
            p.take(2) + p.drop(3)
        }
        else -> return null
    }.map { runCatching { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrDefault(it) }
    if (parts.size < 4) return null
    val full = parts[0] + "/" + parts[1]
    var rest = parts.drop(2).joinToString("/").removePrefix("refs/heads/")
    val ref = if (branch != null && rest.startsWith("$branch/")) branch else rest.substringBefore('/')
    rest = rest.removePrefix("$ref/")
    return if (rest.isBlank() || rest == ref) null else RepoImage(full, ref, rest)
}

/** Type of an image from its name; the page's engine looks at the bytes itself when it is another. Pure. */
fun imageType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "svg" -> "image/svg+xml"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    else -> "image/png"
}

/** Where tapping a notification leads. */
sealed interface InboxTarget {
    data class Conversation(val number: Int) : InboxTarget
    data class OneCommit(val sha: String) : InboxTarget
    data class OneRelease(val id: Long) : InboxTarget
    /** Discussions, workflow runs and anything else Octavia has no page for. */
    data object Repository : InboxTarget
}

/** Reads it from the notification's API address, e.g. ".../repos/me/app/pulls/7". Pure. */
fun inboxTarget(url: String?): InboxTarget {
    val parts = url?.substringBefore('?')?.trimEnd('/')?.split('/').orEmpty()
    val id = parts.lastOrNull().orEmpty()
    return when (parts.getOrNull(parts.size - 2)) {
        "issues", "pulls" -> id.toIntOrNull()?.let { InboxTarget.Conversation(it) }
        "commits" -> id.takeIf { it.isNotBlank() }?.let { InboxTarget.OneCommit(it) }
        "releases" -> id.toLongOrNull()?.let { InboxTarget.OneRelease(it) }
        else -> null
    } ?: InboxTarget.Repository
}
