package com.adishura.octavia.data

const val PER_PAGE = 50

/** Appends a page, dropping items already shown (lists can shift while paging). */
fun <T, K> mergePage(existing: List<T>, page: List<T>, key: (T) -> K): List<T> {
    val seen = existing.mapTo(HashSet()) { key(it) }
    return existing + page.filter { seen.add(key(it)) }
}

/** True when there is nothing after this page. */
fun isLastPage(pageSize: Int, page: Int, maxPages: Int): Boolean =
    pageSize < PER_PAGE || page >= maxPages

/**
 * Reads an ISO date with "Z" or an offset. Codeberg sends offsets (+01:00), and Android's
 * Instant.parse rejects them, which left "Updated" times blank. Pure.
 */
fun parseTime(iso: String): java.time.Instant? =
    runCatching { java.time.OffsetDateTime.parse(iso).toInstant() }.getOrNull()
