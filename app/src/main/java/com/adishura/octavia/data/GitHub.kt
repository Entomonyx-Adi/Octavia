package com.adishura.octavia.data

import kotlinx.coroutines.ensureActive
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * One HTTP client and one disk cache for the whole app. Creating a new client per screen
 * rotation would open the same cache folder twice, which can corrupt it.
 */
object Http {
    @Volatile private var shared: OkHttpClient? = null

    /** No cache: used only to check a token at sign-in. */
    private val plain by lazy {
        OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }

    fun client(cacheDir: File?): OkHttpClient = if (cacheDir == null) plain else shared ?: synchronized(this) {
        shared ?: OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .cache(Cache(File(cacheDir, "http"), 30L * 1024 * 1024))
            .build()
            .also { shared = it }
    }

    /** Removes every saved page, e.g. on sign-out so the next person can't read them offline. */
    fun clearCache() {
        runCatching { shared?.cache?.evictAll() }
    }
}

/**
 * GitHub REST + GraphQL client.
 *
 * - Every GET is revalidated with GitHub using the saved ETag. Unchanged pages come back as
 *   304, which load instantly and don't count against the hourly limit.
 * - With no network, saved pages are shown and [offline] turns true.
 * - A 401 calls [onUnauthorized] so the app can return to sign-in.
 * - Leaving a screen cancels its request; JSON is parsed off the main thread.
 */
class GitHub(
    private val token: String,
    cacheDir: File? = null,
    private val onUnauthorized: () -> Unit = {},
) {
    private val client = Http.client(cacheDir)
    /** Saved pages are used offline only inside the app, never when checking a token at sign-in. */
    private val offlineFallback = cacheDir != null

    // Uploads can take a while for GitHub to process: give them longer (shares the same pool and cache).
    private val slowClient = client.newBuilder()
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val base = com.adishura.octavia.BuildConfig.API_BASE
    private val jsonType = "application/json".toMediaType()
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline

    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private fun request(url: String, method: String, accept: String, body: RequestBody?, cache: CacheControl?) =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", accept)
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Octavia-Android")
            .apply { if (cache != null) cacheControl(cache) }
            .method(method, body ?: if (method in setOf("PUT", "PATCH")) ByteArray(0).toRequestBody() else null)
            .build()

    private suspend fun call(
        path: String,
        method: String = "GET",
        accept: String = "application/vnd.github+json",
        body: RequestBody? = null,
        allow404: Boolean = false,
        slow: Boolean = false,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val url = if (path.startsWith("http")) path else base + path
        val isGet = method == "GET"
        val response: Response = try {
            (if (slow) slowClient else client).newCall(request(url, method, accept, body, if (isGet) NO_CACHE else null))
                .await()
                .also { _offline.value = false }
        } catch (e: IOException) {
            // Only fall back to saved pages when there is a cache (not during sign-in).
            if (!isGet || !coroutineContext.isActive || !offlineFallback) throw e
            // No network: fall back to the saved copy, if there is one.
            val cached = client.newCall(request(url, method, accept, null, CacheControl.FORCE_CACHE)).await()
            if (cached.code == 504) { cached.close(); throw OfflineException() }
            _offline.value = true
            cached
        }
        response.use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful && !(allow404 && res.code == 404)) {
                val apiMsg = runCatching {
                    json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.content
                }.getOrNull()
                if (res.code == 401) onUnauthorized()
                throw GitHubException(
                    res.code,
                    httpErrorMessage(
                        res.code, apiMsg,
                        res.header("x-ratelimit-remaining"),
                        res.header("x-ratelimit-reset"),
                        res.header("retry-after"),
                    ),
                )
            }
            res.code to text
        }
    }

    private suspend inline fun <reified T> get(path: String, accept: String = "application/vnd.github+json"): T {
        val text = call(path, accept = accept).second
        return withContext(Dispatchers.Default) { json.decodeFromString(text) }
    }

    private fun enc(s: String) = Uri.encode(s)
    private fun encPath(p: String) = p.split('/').joinToString("/") { Uri.encode(it) }

    // ---- Users ----
    suspend fun me(): User = get("/user")

    /** This device's token: permissions and expiry, from the reply's headers. Always asks GitHub, never a saved page. */
    suspend fun tokenInfo(): TokenInfo = withContext(Dispatchers.IO) {
        val fresh = CacheControl.Builder().noStore().build()
        client.newCall(request("$base/user", "GET", "application/vnd.github+json", null, fresh)).await().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                if (res.code == 401) onUnauthorized()
                throw GitHubException(
                    res.code,
                    httpErrorMessage(res.code, null, res.header("x-ratelimit-remaining"), res.header("x-ratelimit-reset"), res.header("retry-after")),
                )
            }
            val me: User = json.decodeFromString(text)
            TokenInfo(
                me.login, me.avatarUrl, tokenKind(token),
                describeScopes(res.header("x-oauth-scopes")),
                res.header("github-authentication-token-expiration"),
            )
        }
    }
    suspend fun user(login: String): User = get("/users/${enc(login)}")

    // ---- Repos (paged, 1-based) ----
    /** [visibility] is all, public or private. */
    suspend fun myRepos(page: Int, visibility: String = "all"): List<Repo> =
        get("/user/repos?sort=updated&visibility=$visibility&per_page=$PER_PAGE&page=$page")

    suspend fun userRepos(login: String, page: Int): List<Repo> =
        get("/users/${enc(login)}/repos?sort=updated&per_page=$PER_PAGE&page=$page")

    suspend fun starred(page: Int): List<Repo> = get("/user/starred?per_page=$PER_PAGE&page=$page")

    /** Which repositories are private, by full name; filled as they are opened. */
    private val privateRepos = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    suspend fun repo(owner: String, name: String): Repo = get<Repo>("/repos/${enc(owner)}/${enc(name)}").also {
        privateRepos["$owner/$name".lowercase()] = it.private
    }

    suspend fun contents(owner: String, name: String, path: String, ref: String? = null): List<ContentItem> {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}" + (ref?.let { "?ref=${enc(it)}" } ?: ""),
            allow404 = path.isBlank(),
        )
        // A brand-new repository with no commits answers 404 for its root: show it as empty.
        if (code == 404) return emptyList()
        val items: List<ContentItem> = withContext(Dispatchers.Default) { json.decodeFromString(body) }
        return items.distinctBy { it.path }.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }

    /** README rendered to HTML by GitHub; null when the repo has none. */
    suspend fun readmeHtml(owner: String, name: String, ref: String? = null): String? {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/readme" + (ref?.let { "?ref=${enc(it)}" } ?: ""),
            accept = "application/vnd.github.html+json",
            allow404 = true,
        )
        return if (code == 404) null else body
    }

    suspend fun rawFile(owner: String, name: String, path: String, ref: String? = null): String =
        call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}" + (ref?.let { "?ref=${enc(it)}" } ?: ""),
            accept = "application/vnd.github.raw+json",
        ).second

    suspend fun renderMarkdown(text: String, context: String): String {
        val body = buildJsonObject {
            put("text", text); put("mode", "gfm"); put("context", context)
        }.toString().toRequestBody(jsonType)
        return call("/markdown", method = "POST", accept = "text/html", body = body).second
    }

    // ---- Upload ----
    /** What is at [path] now: null if nothing, else (type, sha). */
    suspend fun pathInfo(owner: String, name: String, branch: String, path: String): Pair<String, String>? {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}?ref=${enc(branch)}",
            allow404 = true,
        )
        if (code == 404) return null
        val el = json.parseToJsonElement(body)
        if (el !is kotlinx.serialization.json.JsonObject) return "dir" to ""
        val type = el["type"]?.jsonPrimitive?.content ?: "file"
        return type to (el["sha"]?.jsonPrimitive?.content ?: "")
    }

    /** Creates or replaces one file as a single commit. Pass [sha] to replace an existing file. */
    suspend fun uploadFile(
        resolver: android.content.ContentResolver,
        file: LocalFile,
        owner: String,
        name: String,
        branch: String,
        path: String,
        message: String,
        sha: String?,
        onProgress: (Long, Long) -> Unit,
    ) {
        val body = StreamingUploadBody(resolver, file.uri, file.size, message, branch, sha, onProgress)
        call("/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}", method = "PUT", body = body, slow = true)
    }

    /** Deletes one file as one commit. It can be brought back from Deleted files. */
    suspend fun deleteFile(owner: String, name: String, path: String, branch: String) {
        val file = path.substringAfterLast('/')
        val (type, sha) = pathInfo(owner, name, branch, path)
            ?: throw GitHubException(404, "$file is already gone from $branch.")
        if (type == "dir" || sha.isEmpty()) throw GitHubException(422, "Only files can be deleted here.")
        val body = buildJsonObject {
            put("message", "Delete $path"); put("branch", branch); put("sha", sha)
        }.toString().toRequestBody(jsonType)
        try {
            call("/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}", method = "DELETE", body = body)
        } catch (e: GitHubException) {
            // Someone pushed in between: nothing was deleted, so trying again is safe.
            if (e.code == 409) throw GitHubException(409, "The branch changed while deleting, so nothing was deleted. Try again.")
            throw e
        }
    }

    // ---- Deleted files ----
    /** Files deleted from [branch] in its last [DELETED_LOOKBACK] commits. Two requests. */
    suspend fun deletedFiles(owner: String, name: String, branch: String): List<DeletedFile> {
        val r = "/repos/${enc(owner)}/${enc(name)}"
        val commits: List<CommitRef> = try {
            get("$r/commits?sha=${enc(branch)}&per_page=$DELETED_LOOKBACK")
        } catch (e: GitHubException) {
            if (e.code == 409) return emptyList() // empty repository
            throw e
        }
        val head = commits.firstOrNull()?.sha ?: return emptyList()
        val base = lookbackBase(commits) ?: return emptyList()
        val compare: Compare = get("$r/compare/$base...$head")
        return deletedFiles(compare, base).distinctBy { it.path }
    }

    /**
     * Puts [file] back on [branch] as one new commit. The old copy is reused from git's
     * history, so nothing is downloaded or uploaded and any size works.
     */
    suspend fun restoreFile(owner: String, name: String, branch: String, file: DeletedFile) {
        val r = "/repos/${enc(owner)}/${enc(name)}"
        if (pathInfo(owner, name, branch, file.path) != null)
            throw GitHubException(409, "Something named ${file.name} exists there now. Rename or delete it first.")
        val old = json.parseToJsonElement(
            call("$r/contents/${encPath(file.path)}?ref=${enc(file.base)}").second
        ).jsonObject
        val blob = old["sha"]?.jsonPrimitive?.content
        val mode = restoreMode(old["type"]?.jsonPrimitive?.content.orEmpty())
        if (blob == null || mode == null) throw GitHubException(422, "${file.name} can't be restored from Octavia.")

        val head = json.parseToJsonElement(call("$r/git/ref/heads/${encPath(branch)}").second)
            .jsonObject["object"]!!.jsonObject["sha"]!!.jsonPrimitive.content
        val tree = json.parseToJsonElement(call("$r/git/commits/$head").second)
            .jsonObject["tree"]!!.jsonObject["sha"]!!.jsonPrimitive.content
        val newTree = postSha("$r/git/trees", buildJsonObject {
            put("base_tree", tree)
            put("tree", kotlinx.serialization.json.buildJsonArray {
                add(buildJsonObject { put("path", file.path); put("mode", mode); put("type", "blob"); put("sha", blob) })
            })
        })
        val commit = postSha("$r/git/commits", buildJsonObject {
            put("message", "Restore ${file.path}")
            put("tree", newTree)
            put("parents", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(head)) })
        })
        try {
            call("$r/git/refs/heads/${encPath(branch)}", method = "PATCH",
                body = buildJsonObject { put("sha", commit); put("force", false) }.toString().toRequestBody(jsonType))
        } catch (e: GitHubException) {
            // Someone pushed in between: nothing was changed, so trying again is safe.
            if (e.code == 422) throw GitHubException(422, "The branch changed while restoring. Try again.")
            throw e
        }
    }

    private suspend fun postSha(path: String, body: kotlinx.serialization.json.JsonObject): String =
        json.parseToJsonElement(
            call(path, method = "POST", body = body.toString().toRequestBody(jsonType)).second
        ).jsonObject["sha"]!!.jsonPrimitive.content

    // ---- Repository lifecycle ----
    suspend fun gitignoreTemplates(): List<String> = get("/gitignore/templates")

    suspend fun createRepo(
        name: String, description: String, private: Boolean,
        readme: Boolean, license: String, gitignore: String,
    ): Repo {
        val body = buildJsonObject {
            put("name", name); put("description", description); put("private", private)
            // Templates need an initial commit to land in.
            put("auto_init", readme || license.isNotEmpty() || gitignore.isNotEmpty())
            if (license.isNotEmpty()) put("license_template", license)
            if (gitignore.isNotEmpty()) put("gitignore_template", gitignore)
        }.toString().toRequestBody(jsonType)
        return json.decodeFromString(call("/user/repos", method = "POST", body = body).second)
    }

    /** Changes only the fields passed (null = leave as is). */
    suspend fun updateRepo(
        owner: String, name: String,
        newName: String? = null, description: String? = null, homepage: String? = null,
        private: Boolean? = null, archived: Boolean? = null,
    ): Repo {
        val body = buildJsonObject {
            newName?.let { put("name", it) }
            description?.let { put("description", it) }
            homepage?.let { put("homepage", it) }
            private?.let { put("private", it) }
            archived?.let { put("archived", it) }
        }.toString().toRequestBody(jsonType)
        return json.decodeFromString(call("/repos/${enc(owner)}/${enc(name)}", method = "PATCH", body = body).second)
    }

    suspend fun setTopics(owner: String, name: String, topics: List<String>) {
        val body = buildJsonObject {
            put("names", kotlinx.serialization.json.JsonArray(topics.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }.toString().toRequestBody(jsonType)
        call("/repos/${enc(owner)}/${enc(name)}/topics", method = "PUT", body = body)
    }

    /** Needs a token with the delete_repo permission. */
    suspend fun deleteRepo(owner: String, name: String) {
        try {
            call("/repos/${enc(owner)}/${enc(name)}", method = "DELETE")
        } catch (e: GitHubException) {
            if (e.code == 403 || e.code == 404) throw GitHubException(
                e.code,
                "Your token isn't allowed to delete repositories. Create a classic token with the delete_repo permission, or delete it on github.com.",
            )
            throw e
        }
    }

    // ---- Releases ----
    suspend fun releases(owner: String, name: String, page: Int): List<Release> =
        get("/repos/${enc(owner)}/${enc(name)}/releases?per_page=$PER_PAGE&page=$page")

    /** Id of the release GitHub marks as Latest, or null. */
    suspend fun latestReleaseId(owner: String, name: String): Long? {
        val (code, body) = call("/repos/${enc(owner)}/${enc(name)}/releases/latest", allow404 = true)
        if (code == 404) return null
        return json.decodeFromString<Release>(body).id
    }

    suspend fun release(owner: String, name: String, id: Long): Release =
        get<Release>("/repos/${enc(owner)}/${enc(name)}/releases/$id", FULL).let { r -> r.copy(assets = r.assets.distinctBy { it.id }) }

    /** Address of a release file's bytes. Unlike the browser's link, it also works for private repositories and drafts. */
    fun assetUrl(owner: String, name: String, id: Long): String =
        "$base/repos/${enc(owner)}/${enc(name)}/releases/assets/$id"

    /** Address of a file's bytes on [ref]. */
    fun fileUrl(owner: String, name: String, path: String, ref: String): String =
        "$base/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}?ref=${enc(ref)}"

    /** Writes [url] to [out] piece by piece, so size doesn't matter. Reports bytes done and the total (-1 if unknown). */
    suspend fun download(url: String, out: java.io.OutputStream, onProgress: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        // Repository files and release files each have their own way of asking for the bytes.
        val accept = if (url.removePrefix("$base/repos/").split('/').getOrNull(2) == "contents") "application/vnd.github.raw+json"
        else "application/octet-stream"
        // For release files GitHub answers with a redirect to its file storage; the token isn't sent along to other servers.
        Http.client(null).newCall(request(url, "GET", accept, null, null)).await().use { res ->
            if (!res.isSuccessful) throw GitHubException(
                res.code,
                httpErrorMessage(res.code, null, res.header("x-ratelimit-remaining"), res.header("x-ratelimit-reset"), res.header("retry-after")),
            )
            val body = res.body ?: throw IOException("Empty reply")
            val total = body.contentLength()
            val input = body.byteStream()
            val buf = ByteArray(64 * 1024)
            var done = 0L
            while (true) {
                coroutineContext.ensureActive()
                val n = input.read(buf)
                if (n < 0) break
                try { out.write(buf, 0, n) } catch (e: IOException) {
                    throw GitHubException(0, "Your storage may be full.")
                }
                done += n
                onProgress(done, total)
            }
        }
    }

    /**
     * An image from a private repository on a README, release or issue page, fetched with the token: its type
     * and bytes. null = public, elsewhere or not found; the page then loads it the usual way. The token only
     * ever goes to GitHub's API. Blocks; call off the main thread.
     */
    fun openImage(url: String, branch: String?): Pair<String, java.io.InputStream>? {
        val image = repoImage(url, branch) ?: return null
        val (owner, name) = image.fullName.split('/')
        val hidden = privateRepos[image.fullName.lowercase()]
            ?: kotlinx.coroutines.runBlocking { runCatching { repo(owner, name).private }.getOrDefault(false) }
        if (!hidden) return null
        val from = fileUrl(owner, name, image.path, image.ref)
        fun ask(cache: CacheControl?) = client.newCall(request(from, "GET", "application/vnd.github.raw+json", null, cache)).execute()
        val res = try { ask(null) } catch (e: IOException) {
            // No network: the copy saved last time, if there is one.
            runCatching { ask(CacheControl.FORCE_CACHE) }.getOrNull() ?: return null
        }
        val body = res.body
        if (!res.isSuccessful || body == null) { res.close(); return null }
        return imageType(image.path) to body.byteStream()
    }

    private fun releaseJson(tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean) =
        buildJsonObject {
            put("tag_name", tag); put("target_commitish", target); put("name", title)
            put("body", notes); put("draft", draft); put("prerelease", prerelease)
        }.toString().toRequestBody(jsonType)

    suspend fun createRelease(owner: String, name: String, tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean): Release =
        json.decodeFromString(
            call("/repos/${enc(owner)}/${enc(name)}/releases", method = "POST",
                body = releaseJson(tag, target, title, notes, draft, prerelease)).second,
        )

    suspend fun updateRelease(owner: String, name: String, id: Long, tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean): Release =
        json.decodeFromString(
            call("/repos/${enc(owner)}/${enc(name)}/releases/$id", method = "PATCH",
                body = releaseJson(tag, target, title, notes, draft, prerelease)).second,
        )

    /** Makes a draft public and touches nothing else, so notes edited meanwhile are kept. */
    suspend fun publishRelease(owner: String, name: String, id: Long) {
        val body = buildJsonObject { put("draft", false) }.toString().toRequestBody(jsonType)
        call("/repos/${enc(owner)}/${enc(name)}/releases/$id", method = "PATCH", body = body)
    }

    suspend fun deleteRelease(owner: String, name: String, id: Long) {
        call("/repos/${enc(owner)}/${enc(name)}/releases/$id", method = "DELETE")
    }

    suspend fun deleteAsset(owner: String, name: String, assetId: Long, ignoreMissing: Boolean = false) {
        call("/repos/${enc(owner)}/${enc(name)}/releases/assets/$assetId", method = "DELETE", allow404 = ignoreMissing)
    }

    suspend fun uploadAsset(uploadUrlTemplate: String, fileName: String, body: RequestBody): Asset =
        json.decodeFromString(
            call(assetUploadUrl(uploadUrlTemplate, fileName), method = "POST", body = body, slow = true).second,
        )

    suspend fun renameAsset(owner: String, name: String, assetId: Long, newName: String) {
        val body = buildJsonObject { put("name", newName) }.toString().toRequestBody(jsonType)
        call("/repos/${enc(owner)}/${enc(name)}/releases/assets/$assetId", method = "PATCH", body = body)
    }

    // ---- Branches and commits ----
    suspend fun branches(owner: String, name: String, page: Int): List<Branch> =
        get("/repos/${enc(owner)}/${enc(name)}/branches?per_page=$PER_PAGE&page=$page")

    /** Newest first. */
    suspend fun commits(owner: String, name: String, ref: String, page: Int): List<Commit> =
        get("/repos/${enc(owner)}/${enc(name)}/commits?sha=${enc(ref)}&per_page=$PER_PAGE&page=$page")

    /** One commit with the files it changed. */
    suspend fun commit(owner: String, name: String, sha: String): Commit =
        get<Commit>("/repos/${enc(owner)}/${enc(name)}/commits/${enc(sha)}").let { c -> c.copy(files = c.files.distinctBy { it.filename }) }

    // ---- Issues and pull requests (read-only) ----
    /**
     * GitHub's issue list mixes in pull requests, which would leave pages half empty, so
     * issues come from search (issues only, newest activity first) and pull requests from
     * their own list.
     */
    suspend fun issues(owner: String, name: String, pulls: Boolean, open: Boolean, page: Int): List<Issue> {
        val state = if (open) "open" else "closed"
        return if (pulls) {
            get<List<Issue>>("/repos/${enc(owner)}/${enc(name)}/pulls?state=$state&sort=updated&direction=desc&per_page=$PER_PAGE&page=$page")
                .map { it.copy(pullRequest = PullInfo(mergedAt = it.mergedAt)) }
        } else {
            val q = enc("repo:$owner/$name is:issue is:$state")
            get<IssueSearch>("/search/issues?q=$q&sort=updated&order=desc&per_page=$PER_PAGE&page=$page").items
        }
    }

    suspend fun issue(owner: String, name: String, number: Int): Issue =
        get("/repos/${enc(owner)}/${enc(name)}/issues/$number", FULL)

    /** Every comment, 100 per request, up to 1,000. */
    private suspend fun issueComments(owner: String, name: String, number: Int): List<IssueComment> {
        val all = ArrayList<IssueComment>()
        for (page in 1..10) {
            val part = get<List<IssueComment>>("/repos/${enc(owner)}/${enc(name)}/issues/$number/comments?per_page=100&page=$page", FULL)
            all += part
            if (part.size < 100) break
        }
        return all
    }

    /** The whole conversation as one page: the opening post, then each comment. */
    suspend fun conversationHtml(owner: String, name: String, issue: Issue): String {
        val comments = if (issue.comments > 0) issueComments(owner, name, issue.number) else emptyList()
        return conversationHtml(issue, comments)
            ?: renderMarkdown(conversationMarkdown(issue, comments), "$owner/$name")
    }

    // ---- People ----
    suspend fun followers(login: String, page: Int): List<Owner> =
        get("/users/${enc(login)}/followers?per_page=$PER_PAGE&page=$page")

    suspend fun following(login: String, page: Int): List<Owner> =
        get("/users/${enc(login)}/following?per_page=$PER_PAGE&page=$page")

    suspend fun isFollowing(login: String): Boolean =
        call("/user/following/${enc(login)}", allow404 = true).first == 204

    suspend fun setFollowing(login: String, follow: Boolean) {
        call("/user/following/${enc(login)}", method = if (follow) "PUT" else "DELETE")
    }

    suspend fun forks(owner: String, name: String, page: Int): List<Repo> =
        get("/repos/${enc(owner)}/${enc(name)}/forks?sort=newest&per_page=$PER_PAGE&page=$page")

    // ---- Stars ----
    suspend fun isStarred(owner: String, name: String): Boolean =
        call("/user/starred/${enc(owner)}/${enc(name)}", allow404 = true).first == 204

    suspend fun setStarred(owner: String, name: String, star: Boolean) {
        call("/user/starred/${enc(owner)}/${enc(name)}", method = if (star) "PUT" else "DELETE")
    }

    // ---- Notifications ----
    suspend fun notifications(all: Boolean, page: Int): List<Notification> =
        get("/notifications?all=$all&per_page=$PER_PAGE&page=$page")

    suspend fun markAllRead() {
        call("/notifications", method = "PUT", body = "{}".toRequestBody(jsonType))
    }

    suspend fun markRead(id: String) {
        call("/notifications/threads/${enc(id)}", method = "PATCH")
    }

    // ---- Search (GitHub returns at most 1,000 results) ----
    suspend fun searchRepos(q: String, page: Int): List<Repo> =
        get<SearchResult<Repo>>("/search/repositories?q=${enc(q)}&per_page=$PER_PAGE&page=$page").items

    suspend fun searchUsers(q: String, page: Int): List<Owner> =
        get<SearchResult<Owner>>("/search/users?q=${enc(q)}&per_page=$PER_PAGE&page=$page").items

    // ---- Contribution chart (GraphQL) ----
    suspend fun contributions(login: String): ContributionCalendar {
        val query = """
            query(${'$'}login: String!) {
              user(login: ${'$'}login) {
                contributionsCollection {
                  contributionCalendar {
                    totalContributions
                    weeks { contributionDays { contributionCount date weekday } }
                  }
                }
              }
            }
        """.trimIndent()
        val body = buildJsonObject {
            put("query", query)
            putJsonObject("variables") { put("login", login) }
        }.toString().toRequestBody(jsonType)
        val text = call("/graphql", method = "POST", body = body).second
        return withContext(Dispatchers.Default) { parseContributions(json, text) }
    }

    private companion object {
        /** Asks for text both as written and as HTML. */
        const val FULL = "application/vnd.github.full+json"
        val NO_CACHE: CacheControl = CacheControl.Builder().noCache().build()
    }
}

/** Parses the GraphQL contribution reply. Kept separate so it can be unit-tested. */
fun parseContributions(json: Json, text: String): ContributionCalendar {
    val root = json.parseToJsonElement(text).jsonObject
    root["errors"]?.let { errs ->
        val msg = errs.jsonArray.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.content
        throw GitHubException(200, msg ?: "GraphQL error")
    }
    val cal = root["data"]?.jsonObject?.get("user")?.jsonObject
        ?.get("contributionsCollection")?.jsonObject
        ?.get("contributionCalendar")?.jsonObject
        ?: throw GitHubException(200, "No contribution data")
    val weeks = cal["weeks"]?.jsonArray.orEmpty().map { w ->
        w.jsonObject["contributionDays"]?.jsonArray.orEmpty().map { d ->
            val o = d.jsonObject
            ContributionDay(
                date = o["date"]!!.jsonPrimitive.content,
                count = o["contributionCount"]!!.jsonPrimitive.int,
                weekday = o["weekday"]!!.jsonPrimitive.int.coerceIn(0, 6),
            )
        }
    }
    return ContributionCalendar(cal["totalContributions"]?.jsonPrimitive?.int ?: 0, weeks)
}

/** Runs the call without blocking a thread, and cancels it if the screen goes away. */
private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) cont.resume(response) else response.close()
        }
        override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resumeWithException(e)
        }
    })
}
