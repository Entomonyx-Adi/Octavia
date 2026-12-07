package com.adishura.octavia.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubException(val code: Int, message: String) : IOException(message)

/** Thin GitHub REST + GraphQL client. Every call runs on the IO dispatcher. */
class GitHub(private val token: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val base = "https://api.github.com"
    private val jsonType = "application/json".toMediaType()

    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private suspend fun call(
        path: String,
        method: String = "GET",
        accept: String = "application/vnd.github+json",
        body: RequestBody? = null,
        allow404: Boolean = false,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val url = if (path.startsWith("http")) path else base + path
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", accept)
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Octavia-Android")
            .method(method, body ?: if (method == "PUT") ByteArray(0).toRequestBody() else null)
            .build()
        client.newCall(request).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful && !(allow404 && res.code == 404)) {
                val msg = runCatching {
                    json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.content
                }.getOrNull() ?: "HTTP ${res.code}"
                throw GitHubException(res.code, msg)
            }
            res.code to text
        }
    }

    private suspend inline fun <reified T> get(path: String): T =
        json.decodeFromString(call(path).second)

    private fun enc(s: String) = Uri.encode(s)
    private fun encPath(p: String) = p.split('/').joinToString("/") { Uri.encode(it) }

    // ---- Users ----
    suspend fun me(): User = get("/user")
    suspend fun user(login: String): User = get("/users/${enc(login)}")

    // ---- Repos ----
    suspend fun myRepos(): List<Repo> =
        get("/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator,organization_member")

    suspend fun userRepos(login: String): List<Repo> =
        get("/users/${enc(login)}/repos?sort=updated&per_page=100")

    suspend fun starred(): List<Repo> = get("/user/starred?per_page=100")

    suspend fun repo(owner: String, name: String): Repo = get("/repos/${enc(owner)}/${enc(name)}")

    suspend fun contents(owner: String, name: String, path: String): List<ContentItem> {
        val items: List<ContentItem> =
            get("/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}")
        return items.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }

    /** README rendered to HTML by GitHub; null when the repo has none. */
    suspend fun readmeHtml(owner: String, name: String): String? {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/readme",
            accept = "application/vnd.github.html+json",
            allow404 = true,
        )
        return if (code == 404) null else body
    }

    suspend fun rawFile(owner: String, name: String, path: String): String =
        call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}",
            accept = "application/vnd.github.raw+json",
        ).second

    suspend fun renderMarkdown(text: String, context: String): String {
        val body = buildJsonObject {
            put("text", text); put("mode", "gfm"); put("context", context)
        }.toString().toRequestBody(jsonType)
        return call("/markdown", method = "POST", accept = "text/html", body = body).second
    }

    // ---- Stars ----
    suspend fun isStarred(owner: String, name: String): Boolean =
        call("/user/starred/${enc(owner)}/${enc(name)}", allow404 = true).first == 204

    suspend fun setStarred(owner: String, name: String, star: Boolean) {
        call("/user/starred/${enc(owner)}/${enc(name)}", method = if (star) "PUT" else "DELETE")
    }

    // ---- Notifications ----
    suspend fun notifications(all: Boolean): List<Notification> =
        get("/notifications?all=$all&per_page=50")

    suspend fun markAllRead() {
        call("/notifications", method = "PUT", body = "{}".toRequestBody(jsonType))
    }

    suspend fun markRead(id: String) {
        call("/notifications/threads/${enc(id)}", method = "PATCH", body = ByteArray(0).toRequestBody())
    }

    // ---- Search ----
    suspend fun searchRepos(q: String): SearchResult<Repo> =
        get("/search/repositories?q=${enc(q)}&per_page=50")

    suspend fun searchUsers(q: String): SearchResult<Owner> =
        get("/search/users?q=${enc(q)}&per_page=50")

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
        val root = json.parseToJsonElement(call("/graphql", method = "POST", body = body).second).jsonObject
        root["errors"]?.let { errs ->
            val msg = errs.jsonArray.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.content
            throw GitHubException(200, msg ?: "GraphQL error")
        }
        val cal = root["data"]!!.jsonObject["user"]!!.jsonObject["contributionsCollection"]!!
            .jsonObject["contributionCalendar"]!!.jsonObject
        val weeks = cal["weeks"]!!.jsonArray.map { w ->
            w.jsonObject["contributionDays"]!!.jsonArray.map { d ->
                val o = d.jsonObject
                ContributionDay(
                    date = o["date"]!!.jsonPrimitive.content,
                    count = o["contributionCount"]!!.jsonPrimitive.int,
                    weekday = o["weekday"]!!.jsonPrimitive.int,
                )
            }
        }
        return ContributionCalendar(cal["totalContributions"]!!.jsonPrimitive.int, weeks)
    }
}

/** Stores the personal access token in app-private preferences. */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("octavia", Context.MODE_PRIVATE)
    var token: String?
        get() = prefs.getString("token", null)
        set(value) = prefs.edit().apply {
            if (value == null) remove("token") else putString("token", value)
        }.apply()
}
