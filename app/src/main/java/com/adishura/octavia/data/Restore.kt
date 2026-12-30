package com.adishura.octavia.data

/** How many recent commits "Deleted files" looks back through. */
const val DELETED_LOOKBACK = PER_PAGE

/** GitHub's restore page for deleted repositories (kept for 90 days). */
const val DELETED_REPOS_URL = "https://github.com/settings/deleted_repositories"

/** A file that existed at [base] and is gone from the branch now. */
data class DeletedFile(val path: String, val base: String) {
    val name get() = path.substringAfterLast('/')
    val folder get() = path.substringBeforeLast('/', "")
}

/**
 * The commit to compare from: the parent of the oldest commit in [commits] (newest first),
 * so deletions in every listed commit count. Null when nothing could have been deleted.
 */
fun lookbackBase(commits: List<CommitRef>): String? {
    val oldest = commits.lastOrNull() ?: return null
    return oldest.parents.firstOrNull()?.sha ?: if (commits.size > 1) oldest.sha else null
}

/** Files removed between base and head, sorted by path. Renamed files are not "deleted". */
fun deletedFiles(compare: Compare, base: String): List<DeletedFile> =
    compare.files.filter { it.status == "removed" }
        .map { DeletedFile(it.filename, base) }
        .distinctBy { it.path }
        .sortedBy { it.path.lowercase() }

/** Git file mode for a restored entry, or null if it can't be restored this way. */
fun restoreMode(type: String): String? = when (type) {
    "file" -> "100644"
    "symlink" -> "120000"
    else -> null
}
