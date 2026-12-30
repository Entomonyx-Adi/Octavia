package com.adishura.octavia.data

/**
 * GitHub's rules for repository names and topics, checked before sending so the user
 * sees the problem as they type. Pure functions, unit-tested.
 */

/** What GitHub would actually name the repo: anything outside A-Z a-z 0-9 . _ - becomes "-". */
fun normalizeRepoName(raw: String): String =
    raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "-")

fun repoNameProblem(raw: String): String? {
    val n = raw.trim()
    return when {
        n.isEmpty() -> "Enter a name"
        n.length > 100 -> "Names can be at most 100 characters"
        n == "." || n == ".." -> "That name is reserved"
        n.endsWith(".git", ignoreCase = true) -> "Names can't end in .git"
        else -> null
    }
}

/** Topics: lowercase letters, numbers and hyphens, up to 50 characters, at most 20. */
fun normalizeTopics(raw: String): List<String> =
    raw.split(',', ' ', '\n', '\t')
        .map { it.trim().lowercase().replace(Regex("[^a-z0-9-]"), "-").trim('-').take(50) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(20)

/** Licence choices offered when creating a repository (GitHub template keys). */
val LICENSES = listOf(
    "apache-2.0" to "Apache 2.0",
    "mit" to "MIT",
    "gpl-3.0" to "GPL 3.0",
    "bsd-3-clause" to "BSD 3-Clause",
    "mpl-2.0" to "Mozilla 2.0",
    "unlicense" to "The Unlicense",
    "" to "None",
)
