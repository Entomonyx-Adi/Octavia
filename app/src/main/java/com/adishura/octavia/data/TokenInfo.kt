package com.adishura.octavia.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** What GitHub says about the token on this device. It comes with normal replies, as headers. */
class TokenInfo(
    val login: String,
    val avatarUrl: String,
    val kind: String,
    /** Null when GitHub doesn't send them (fine-grained tokens). */
    val permissions: List<String>?,
    /** The expiry header as sent; null when the token has no expiry date. */
    val expires: String?,
)

/** How this device signed in, from the start of the token. Pure, unit-tested. */
fun tokenKind(token: String): String = when {
    token.startsWith("gho_") -> "Sign in with GitHub"
    token.startsWith("github_pat_") -> "Fine-grained token"
    else -> "Personal access token"
}

private val SCOPE_NAMES = mapOf(
    "repo" to "Repositories, including private",
    "public_repo" to "Public repositories",
    "notifications" to "Notifications",
    "user" to "Profile, read and write",
    "read:user" to "Profile, read only",
    "user:follow" to "Follow people",
    "delete_repo" to "Delete repositories",
    "workflow" to "Workflow files",
)

/** "repo, delete_repo" in plain words; a permission Octavia doesn't know keeps GitHub's name. Pure, unit-tested. */
fun describeScopes(header: String?): List<String>? =
    header?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.map { SCOPE_NAMES[it] ?: it }

/** GitHub sends "2027-03-01 09:30:00 UTC" or "... +0530". Null if unreadable. Pure, unit-tested. */
fun parseExpiry(header: String): Instant? {
    val h = header.trim()
    return runCatching { LocalDateTime.parse(h.removeSuffix(" UTC"), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")).toInstant(ZoneOffset.UTC) }
        .recoverCatching { OffsetDateTime.parse(h, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss Z")).toInstant() }
        .getOrNull()
}

/** "Expires 1 Mar 2027, in 60 days" and whether that is a week or less away. Pure, unit-tested. */
fun expiryText(header: String?, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Pair<String, Boolean> {
    if (header == null) return "No expiry date" to false
    val day = parseExpiry(header)?.atZone(zone)?.toLocalDate() ?: return "Expires $header" to false
    val days = ChronoUnit.DAYS.between(today, day)
    val left = when { days <= 0 -> "today"; days == 1L -> "tomorrow"; else -> "in $days days" }
    return "Expires ${day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}, $left" to (days <= 7)
}
