package com.adishura.octavia.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val login: String,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("html_url") val htmlUrl: String = "",
    val type: String = "User",
)

@Serializable
data class Owner(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val type: String = "User",
)

@Serializable
data class Repo(
    val id: Long,
    val name: String,
    @SerialName("full_name") val fullName: String,
    val owner: Owner,
    val description: String? = null,
    @SerialName("stargazers_count") val stars: Int = 0,
    @SerialName("forks_count") val forks: Int = 0,
    @SerialName("watchers_count") val watchers: Int = 0,
    val language: String? = null,
    val private: Boolean = false,
    val fork: Boolean = false,
    @SerialName("default_branch") val defaultBranch: String = "main",
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val license: License? = null,
    val topics: List<String> = emptyList(),
    val permissions: RepoPermissions? = null,
    val archived: Boolean = false,
    val homepage: String? = null,
)

@Serializable
data class RepoPermissions(val push: Boolean = false, val admin: Boolean = false)

@Serializable
data class License(val name: String? = null, @SerialName("spdx_id") val spdx: String? = null)

@Serializable
data class ContentItem(
    val name: String,
    val path: String,
    val type: String,
    val size: Long = 0,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
)

@Serializable
data class Notification(
    val id: String,
    val unread: Boolean = false,
    val reason: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val subject: Subject,
    val repository: Repo,
)

@Serializable
data class Subject(val title: String, val type: String, val url: String? = null)

@Serializable
data class SearchResult<T>(
    val items: List<T> = emptyList(),
)

@Serializable
data class Release(
    val id: Long,
    @SerialName("tag_name") val tag: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("upload_url") val uploadUrl: String = "",
    @SerialName("target_commitish") val target: String = "",
    val author: Owner? = null,
    val assets: List<Asset> = emptyList(),
) {
    val title: String get() = name?.takeIf { it.isNotBlank() } ?: tag
}

@Serializable
data class Asset(
    val id: Long,
    val name: String,
    val size: Long = 0,
    @SerialName("download_count") val downloads: Int = 0,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("content_type") val contentType: String? = null,
    /** "sha256:…" when GitHub provides it. */
    val digest: String? = null,
    val state: String? = null,
)

data class ContributionDay(val date: String, val count: Int, val weekday: Int)

data class ContributionCalendar(
    val total: Int,
    val weeks: List<List<ContributionDay>>,
)

// ---- Deleted files (RC X) ----
@Serializable
data class ShaRef(val sha: String)

@Serializable
data class CommitRef(val sha: String, val parents: List<ShaRef> = emptyList())

@Serializable
data class CompareFile(val filename: String, val status: String)

@Serializable
data class Compare(val files: List<CompareFile> = emptyList())

// ---- Branches, commits, issues and pull requests ----
@Serializable
data class Branch(val name: String)

@Serializable
data class CommitAuthor(val name: String = "", val date: String = "")

@Serializable
data class CommitMessage(val message: String = "", val author: CommitAuthor = CommitAuthor())

@Serializable
data class ChangedFile(
    val filename: String,
    val status: String = "modified",
    val additions: Int = 0,
    val deletions: Int = 0,
)

@Serializable
data class CommitStats(val additions: Int = 0, val deletions: Int = 0)

/** One commit. [author] is the GitHub account, when the commit's email is linked to one. */
@Serializable
data class Commit(
    val sha: String,
    val commit: CommitMessage = CommitMessage(),
    val author: Owner? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val files: List<ChangedFile> = emptyList(),
    val stats: CommitStats? = null,
) {
    val short get() = sha.take(7)
    /** First line of the message: the summary. */
    val title get() = commit.message.substringBefore('\n').trim()
    val who get() = author?.login ?: commit.author.name
}

@Serializable
data class Label(val name: String, val color: String = "")

/** Present only on pull requests. */
@Serializable
data class PullInfo(val merged: Boolean = false, @SerialName("merged_at") val mergedAt: String? = null)

@Serializable
data class Issue(
    val number: Int,
    val title: String = "",
    val user: Owner? = null,
    val state: String = "open",
    val labels: List<Label> = emptyList(),
    val comments: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("pull_request") val pullRequest: PullInfo? = null,
    /** Only on items from the pull request list. */
    @SerialName("merged_at") val mergedAt: String? = null,
    @SerialName("original_author") val originalAuthor: String = "",
) {
    val isPull get() = pullRequest != null
    val who get() = originalAuthor.ifBlank { user?.login ?: "someone" }
    val merged get() = pullRequest?.merged == true || pullRequest?.mergedAt != null || mergedAt != null
}

@Serializable
data class IssueComment(
    val user: Owner? = null,
    val body: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("original_author") val originalAuthor: String = "",
) {
    val who get() = originalAuthor.ifBlank { user?.login ?: "someone" }
}

@Serializable
data class IssueSearch(val items: List<Issue> = emptyList())
