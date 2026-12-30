package com.adishura.octavia.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

/**
 * "Sign in with GitHub" using GitHub's device flow, the way GitHub's own CLI does it:
 * Octavia asks GitHub for a short code, you approve it on github.com in your browser,
 * and Octavia picks up the token by itself. Your password never passes through the app,
 * and no client secret is needed (only the public Client ID of Octavia's OAuth App).
 */
object DeviceLogin {
    /** What Octavia asks for: the same things token sign-in needs, plus follow, delete and workflow files. */
    const val SCOPES = "repo read:user user:follow notifications delete_repo workflow"
    const val DEVICE_PAGE = "https://github.com/login/device"

    val available: Boolean get() = com.adishura.octavia.BuildConfig.GITHUB_CLIENT_ID.isNotBlank()

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    /** Step 1: get the code to show. */
    suspend fun start(
        clientId: String = com.adishura.octavia.BuildConfig.GITHUB_CLIENT_ID,
        base: String = com.adishura.octavia.BuildConfig.LOGIN_BASE,
    ): DeviceCode {
        val body = post("$base/login/device/code", FormBody.Builder().add("client_id", clientId).add("scope", SCOPES).build())
        val code = json.decodeFromString<DeviceCode>(body)
        if (code.deviceCode.isBlank() || code.userCode.isBlank()) throw DeviceLoginException(failMessage(json.decodeFromString<DeviceToken>(body).error))
        return code
    }

    /** Step 2: wait until you approve on GitHub. Returns the token, or throws with a plain message. */
    suspend fun waitForToken(
        code: DeviceCode,
        clientId: String = com.adishura.octavia.BuildConfig.GITHUB_CLIENT_ID,
        base: String = com.adishura.octavia.BuildConfig.LOGIN_BASE,
        now: () -> Long = System::currentTimeMillis,
    ): String {
        val deadline = now() + code.expiresIn * 1000L
        var interval = code.interval.coerceAtLeast(1)
        while (now() < deadline) {
            delay(interval * 1000L)
            val form = FormBody.Builder().add("client_id", clientId).add("device_code", code.deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code").build()
            when (val step = nextStep(json.decodeFromString(post("$base/login/oauth/access_token", form)), interval)) {
                is Step.Done -> return step.token
                is Step.Wait -> interval = step.interval
                is Step.Fail -> throw DeviceLoginException(step.message)
            }
        }
        throw DeviceLoginException(failMessage("expired_token"))
    }

    sealed interface Step {
        data class Done(val token: String) : Step
        data class Wait(val interval: Int) : Step
        data class Fail(val message: String) : Step
    }

    /** What to do with one reply from GitHub. Pure, so it is easy to test. */
    fun nextStep(reply: DeviceToken, interval: Int): Step = when {
        !reply.accessToken.isNullOrBlank() -> Step.Done(reply.accessToken)
        reply.error == "authorization_pending" -> Step.Wait(interval)
        // GitHub asks us to poll more slowly: use its new interval, or add 5 seconds.
        reply.error == "slow_down" -> Step.Wait(reply.interval ?: (interval + 5))
        else -> Step.Fail(failMessage(reply.error))
    }

    fun failMessage(error: String?): String = when (error) {
        "expired_token", "token_expired" -> "The code expired. Tap Sign in with GitHub to get a new one."
        "access_denied" -> "Sign-in was cancelled on GitHub."
        "incorrect_client_credentials", "unauthorized_client", "device_flow_disabled" ->
            "This copy of Octavia isn't set up for GitHub sign-in. Use a personal access token instead."
        else -> "GitHub sign-in didn't work${error?.let { " ($it)" } ?: ""}. Try again, or use a personal access token."
    }

    /** Only ever opens GitHub's own device page, whatever the reply says. */
    fun safePage(uri: String): String {
        val u = uri.toHttpUrlOrNull()
        return if (u != null && u.scheme == "https" && u.host == "github.com") uri else DEVICE_PAGE
    }

    private suspend fun post(url: String, body: FormBody): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).post(body).header("Accept", "application/json").build()
        Http.client(null).newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful && text.isBlank()) throw java.io.IOException("HTTP ${res.code}")
            text
        }
    }
}

class DeviceLoginException(message: String) : Exception(message)

@Serializable
data class DeviceCode(
    @SerialName("device_code") val deviceCode: String = "",
    @SerialName("user_code") val userCode: String = "",
    @SerialName("verification_uri") val verificationUri: String = DeviceLogin.DEVICE_PAGE,
    @SerialName("expires_in") val expiresIn: Int = 900,
    val interval: Int = 5,
)

@Serializable
data class DeviceToken(
    @SerialName("access_token") val accessToken: String? = null,
    val error: String? = null,
    val interval: Int? = null,
)
