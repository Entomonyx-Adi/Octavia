package com.adishura.octavia.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class OctaviaTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    @Test fun mergePageDropsDuplicates() {
        val merged = mergePage(listOf(1, 2, 3), listOf(3, 4, 4, 5)) { it }
        assertEquals(listOf(1, 2, 3, 4, 5), merged)
    }

    @Test fun lastPageDetection() {
        assertTrue(isLastPage(10, 1, 40))
        assertFalse(isLastPage(PER_PAGE, 1, 40))
        assertTrue(isLastPage(PER_PAGE, 20, 20))
    }

    @Test fun rateLimitMessage() {
        val msg = httpErrorMessage(403, "API rate limit exceeded", "0", "1700000000", null)
        assertTrue(msg.startsWith("GitHub's hourly limit is used up."))
        assertTrue(msg.contains("resets at"))
    }

    @Test fun secondaryLimitAndAuth() {
        assertTrue(httpErrorMessage(403, null, "40", null, "30").contains("30s"))
        assertTrue(httpErrorMessage(401, "Bad credentials", null, null, null).contains("sign in again"))
        assertEquals("Not found. It may be private or deleted.", httpErrorMessage(404, null, null, null, null))
    }

    @Test fun friendlyOffline() {
        assertEquals("Couldn't reach GitHub. Check your internet connection.", friendly(UnknownHostException("api.github.com")))
        assertEquals("Couldn't reach GitHub. Check your internet connection.", friendly(java.net.ConnectException("refused")))
    }

    @Test fun parsesRepoWithMissingAndNullFields() {
        val r = json.decodeFromString<Repo>(
            """{"id":1,"name":"Octavia","full_name":"Adishura-05/Octavia",
               "owner":{"login":"Adishura-05"},"description":null,"language":null,
               "license":null,"extra_field":true}""",
        )
        assertEquals("Adishura-05/Octavia", r.fullName)
        assertNull(r.description)
        assertEquals(0, r.stars)
        assertEquals("main", r.defaultBranch)
    }

    @Test fun parsesNotification() {
        val n = json.decodeFromString<Notification>(
            """{"id":"7","unread":true,"reason":"review_requested","updated_at":"2026-12-07T10:00:00Z",
               "subject":{"title":"Fix","type":"PullRequest","url":null},
               "repository":{"id":2,"name":"x","full_name":"a/x","owner":{"login":"a"}}}""",
        )
        assertTrue(n.unread)
        assertEquals("a/x", n.repository.fullName)
    }

    @Test fun parsesContributions() {
        val cal = parseContributions(
            json,
            """{"data":{"user":{"contributionsCollection":{"contributionCalendar":{
               "totalContributions":5,"weeks":[{"contributionDays":[
               {"contributionCount":2,"date":"2026-12-06","weekday":0},
               {"contributionCount":3,"date":"2026-12-07","weekday":1}]}]}}}}}""",
        )
        assertEquals(5, cal.total)
        assertEquals(2, cal.weeks[0].size)
    }

    @Test(expected = GitHubException::class)
    fun contributionsErrorThrows() {
        parseContributions(json, """{"errors":[{"message":"Could not resolve to a User"}]}""")
    }

    @Test fun safeFileNames() {
        assertEquals("photo.png", safeFileName("photo.png"))
        assertEquals("a_b.txt", safeFileName("a:b.txt"))
        assertEquals("x.txt", safeFileName("../../x.txt"))
        assertEquals(".gitignore", safeFileName(".gitignore"))
        assertEquals("file", safeFileName(".."))
        assertEquals("file", safeFileName("   "))
    }

    @Test fun repoPaths() {
        assertEquals("a.png", repoPath("", "a.png"))
        assertEquals("assets/banner/a.png", repoPath("assets/banner", "a.png"))
        assertEquals("assets/a.png", repoPath("/assets/", "a.png"))
    }

    @Test fun conflictMessage() {
        assertTrue(httpErrorMessage(409, null, null, null, null).contains("changed on GitHub"))
    }

    @Test fun tagRules() {
        assertNull(tagProblem("RC-VII"))
        assertNull(tagProblem("v1.2.3"))
        assertTrue(tagProblem("")!!.startsWith("Enter"))
        assertTrue(tagProblem("RC VII")!!.contains("spaces"))
        assertTrue(tagProblem("a..b") != null)
        assertTrue(tagProblem("bad:tag") != null)
        assertTrue(tagProblem("-x") != null)
    }

    @Test fun assetUrl() {
        assertEquals(
            "https://uploads.github.com/repos/a/b/releases/1/assets?name=Octavia%20RC.apk",
            assetUploadUrl("https://uploads.github.com/repos/a/b/releases/1/assets{?name,label}", "Octavia RC.apk"),
        )
    }

    @Test fun parsesReleaseWithAssets() {
        val r = json.decodeFromString<Release>(
            """{"id":9,"tag_name":"RC-VII","name":"","draft":true,"upload_url":"u{?name}",
               "assets":[{"id":3,"name":"Octavia.apk","size":8000000,"download_count":2,
               "browser_download_url":"https://x","digest":"sha256:ab"}]}""",
        )
        assertEquals("RC-VII", r.title)
        assertTrue(r.draft)
        assertEquals("sha256:ab", r.assets[0].digest)
    }

    @Test fun repoNames() {
        assertNull(repoNameProblem("Octavia"))
        assertEquals("Phyto-Helios", normalizeRepoName("Phyto Helios"))
        assertEquals("a-b.c_d", normalizeRepoName(" a/b.c_d "))
        assertTrue(repoNameProblem("")!!.startsWith("Enter"))
        assertTrue(repoNameProblem("x.git") != null)
        assertTrue(repoNameProblem("..") != null)
        assertTrue(repoNameProblem("a".repeat(101)) != null)
    }

    @Test fun topics() {
        assertEquals(listOf("android", "kotlin", "material-you"), normalizeTopics("Android, kotlin  Material_You, android"))
        assertEquals(20, normalizeTopics((1..30).joinToString(",") { "t$it" }).size)
        assertTrue(normalizeTopics(" , ,").isEmpty())
    }

    @Test fun zoomSnaps() {
        assertEquals(1.0f, snapZoom(0.4f))
        assertEquals(1.5f, snapZoom(1.45f))
        assertEquals(1.75f, snapZoom(9f))
    }

    @Test fun pinRules() {
        assertNull(pinProblem("1234"))
        assertNull(pinProblem("12345678"))
        assertTrue(pinProblem("123") != null)
        assertTrue(pinProblem("123456789") != null)
        assertTrue(pinProblem("12a4") != null)
    }

    @Test fun pinHashIsSaltedAndStable() {
        assertEquals(hashPin("1234", "s1"), hashPin("1234", "s1"))
        assertFalse(hashPin("1234", "s1") == hashPin("1234", "s2"))
        assertFalse(hashPin("1234", "s1") == hashPin("1235", "s1"))
        assertEquals(64, hashPin("1234", "s1").length)
    }

    // RFC 6238 test vectors (SHA-1), last 6 digits.
    @Test fun totpMatchesRfc6238() {
        val secret = "12345678901234567890".toByteArray()
        assertEquals("287082", Totp.code(secret, 59))
        assertEquals("081804", Totp.code(secret, 1111111109))
        assertEquals("005924", Totp.code(secret, 1234567890))
        assertEquals("279037", Totp.code(secret, 2000000000))
    }

    @Test fun totpAllowsSmallClockDrift() {
        val secret = "12345678901234567890".toByteArray()
        val now = 1234567890L
        assertNotNull(Totp.matchStep(secret, Totp.code(secret, now - 30), now))
        assertNotNull(Totp.matchStep(secret, Totp.code(secret, now + 30), now))
        assertNull(Totp.matchStep(secret, Totp.code(secret, now + 120), now))
        assertNull(Totp.matchStep(secret, "12345", now))
    }

    @Test fun base32() {
        assertEquals("MZXW6YTBOI", Totp.base32Encode("foobar".toByteArray()))
        assertEquals("", Totp.base32Encode(ByteArray(0)))
        assertEquals(32, Totp.base32Encode(ByteArray(20) { it.toByte() }).length) // 160-bit secret
    }

    @Test fun otpauthUri() {
        val u = Totp.uri("ABC", "GitHub on Android")
        assertTrue(u.startsWith("otpauth://totp/Octavia:GitHub%20on%20Android?secret=ABC"))
        assertTrue(u.contains("issuer=Octavia"))
    }

    @Test fun relockStops() {
        assertEquals(listOf(0, 5, 10, 15, 30, 60), RELOCK_MINUTES)
    }

    // ---- RC X: deleted files ----
    @Test fun lookbackUsesParentOfOldest() {
        val commits = listOf(CommitRef("c3", listOf(ShaRef("c2"))), CommitRef("c2", listOf(ShaRef("c1"))))
        assertEquals("c1", lookbackBase(commits))
    }

    @Test fun lookbackAtRootCommit() {
        assertEquals("c1", lookbackBase(listOf(CommitRef("c2", listOf(ShaRef("c1"))), CommitRef("c1"))))
        assertEquals(null, lookbackBase(listOf(CommitRef("c1"))))
        assertEquals(null, lookbackBase(emptyList()))
    }

    @Test fun onlyRemovedFilesCount() {
        val c = Compare(listOf(
            CompareFile("src/b.kt", "removed"), CompareFile("A.md", "removed"),
            CompareFile("x.kt", "modified"), CompareFile("y.kt", "renamed"), CompareFile("z.kt", "added"),
        ))
        val d = deletedFiles(c, "base")
        assertEquals(listOf("A.md", "src/b.kt"), d.map { it.path })
        assertEquals("src", d[1].folder); assertEquals("b.kt", d[1].name); assertEquals("", d[0].folder)
        assertEquals("base", d[0].base)
    }

    @Test fun restoreModes() {
        assertEquals("100644", restoreMode("file"))
        assertEquals("120000", restoreMode("symlink"))
        assertEquals(null, restoreMode("submodule"))
        assertEquals(null, restoreMode("dir"))
    }

    @Test fun coverCropsToBanner() {
        assertEquals(listOf(0, 1050, 4000, 1500), centreCover(4000, 3600).toList())
        assertEquals(listOf(200, 0, 1600, 600), centreCover(2000, 600).toList())
        assertEquals(4, sampleSizeFor(4000, 3000, 600))
        assertEquals(1, sampleSizeFor(800, 600, 600))
    }

    @Test fun textLimitsStayInGitHubsRange() {
        assertEquals(100, MAX_REPO_NAME)
        assertTrue(MAX_NOTES <= 125_000)
    }

    // ---- Commits, issues and pull requests (shapes from GitHub's REST reference) ----
    @Test fun parsesGitHubCommit() {
        val c = json.decodeFromString<Commit>(
            """{"sha":"6dcb09b5b57875f334f61aebed695e2e4193db5e","html_url":"https://github.com/o/r/commit/6dcb09b",
                "commit":{"message":"Fix all the bugs\n\nDetails","author":{"name":"Monalisa","email":"m@x","date":"2011-04-14T16:00:49Z"}},
                "author":{"login":"octocat","avatar_url":"https://github.com/images/error/octocat_happy.gif"},
                "stats":{"additions":104,"deletions":4,"total":108},
                "files":[{"filename":"file1.txt","status":"added","additions":103,"deletions":21,"changes":124},
                         {"filename":"old.txt","status":"renamed","additions":1,"deletions":0,"previous_filename":"older.txt"}]}""",
        )
        assertEquals("6dcb09b", c.short); assertEquals("Fix all the bugs", c.title); assertEquals("octocat", c.who)
        assertEquals(103, c.files[0].additions); assertEquals("renamed", c.files[1].status); assertEquals(104, c.stats!!.additions)
    }

    @Test fun parsesSearchIssuesAndPulls() {
        val found = json.decodeFromString<IssueSearch>(
            """{"total_count":1,"incomplete_results":false,"items":[{"number":1347,"title":"Found a bug","state":"open","comments":3,
                "user":{"login":"octocat","avatar_url":"u"},"labels":[{"name":"bug","color":"f29513"}],
                "created_at":"2011-04-22T13:33:48Z","updated_at":"2011-04-22T13:33:48Z","body":"I'm having a problem"}]}""",
        )
        val i = found.items.single()
        assertFalse(i.isPull); assertEquals(3, i.comments); assertEquals("bug", i.labels.single().name)
        // The pull request list puts merged_at at the top level and has no comment count.
        val pull = json.decodeFromString<List<Issue>>(
            """[{"number":42,"title":"Amazing new feature","state":"closed","user":{"login":"octocat","avatar_url":"u"},
                "labels":[],"created_at":"2011-01-26T19:01:12Z","updated_at":"2011-01-26T19:01:12Z","merged_at":"2011-01-26T19:01:12Z","draft":false}]""",
        ).single().let { it.copy(pullRequest = PullInfo(mergedAt = it.mergedAt)) }
        assertTrue(pull.isPull); assertTrue(pull.merged)
    }

    @Test fun conversationIsOneDocument() {
        val i = Issue(number = 3, title = "T", user = Owner("kalli"), body = "Steps", createdAt = "2026-12-01T09:00:00Z")
        val md = conversationMarkdown(i, listOf(IssueComment(Owner("mira"), "Fixed", "2026-12-02T09:00:00Z")))
        assertTrue(md.startsWith("**@kalli** opened this on 2026-12-01"))
        assertTrue(md.contains("---\n\n**@mira** commented on 2026-12-02\n\nFixed"))
        assertEquals(0xFFF29513 to 0xFF1B1B1B, labelColour("f29513"))
    }

    @Test fun readsDatesWithZoneOrOffset() {
        assertEquals(parseTime("2026-12-28T09:00:00Z"), parseTime("2026-12-28T10:00:00+01:00"))
        assertNotNull(parseTime("2024-12-03T05:10:22+01:00"))
        assertNull(parseTime("")); assertNull(parseTime("yesterday"))
    }

    @Test fun certificateProblemsAreExplained() {
        assertTrue(friendly(javax.net.ssl.SSLHandshakeException("bad cert")).contains("secure connection to GitHub"))
    }

    @Test fun biometricIsALockMode() {
        assertTrue(LockMode.entries.contains(LockMode.BIOMETRIC))
    }

    @Test fun deviceCodeParses() {
        val c = Json { ignoreUnknownKeys = true }.decodeFromString<DeviceCode>(
            """{"device_code":"3584d83530557fdd1f46af8289938c8ef79f9dc5","user_code":"WDJB-MJHT","verification_uri":"https://github.com/login/device","expires_in":900,"interval":5}""")
        assertEquals("WDJB-MJHT", c.userCode); assertEquals(900, c.expiresIn); assertEquals(5, c.interval)
    }

    @Test fun deviceFlowSteps() {
        assertEquals(DeviceLogin.Step.Done("gho_abc"), DeviceLogin.nextStep(DeviceToken(accessToken = "gho_abc"), 5))
        assertEquals(DeviceLogin.Step.Wait(5), DeviceLogin.nextStep(DeviceToken(error = "authorization_pending"), 5))
        assertEquals(DeviceLogin.Step.Wait(10), DeviceLogin.nextStep(DeviceToken(error = "slow_down"), 5))
        assertEquals(DeviceLogin.Step.Wait(15), DeviceLogin.nextStep(DeviceToken(error = "slow_down", interval = 15), 5))
        assertTrue((DeviceLogin.nextStep(DeviceToken(error = "access_denied"), 5) as DeviceLogin.Step.Fail).message.contains("cancelled"))
        assertTrue((DeviceLogin.nextStep(DeviceToken(error = "expired_token"), 5) as DeviceLogin.Step.Fail).message.contains("expired"))
        assertTrue((DeviceLogin.nextStep(DeviceToken(error = "device_flow_disabled"), 5) as DeviceLogin.Step.Fail).message.contains("personal access token"))
    }

    @Test fun deviceFlowOnlyOpensGitHub() {
        assertEquals("https://github.com/login/device", DeviceLogin.safePage("https://github.com/login/device"))
        assertEquals(DeviceLogin.DEVICE_PAGE, DeviceLogin.safePage("https://evil.example/login/device"))
        assertEquals(DeviceLogin.DEVICE_PAGE, DeviceLogin.safePage("http://github.com/login/device"))
        assertEquals(DeviceLogin.DEVICE_PAGE, DeviceLogin.safePage("javascript:alert(1)"))
    }

    // ---- Confirm major actions
    @Test fun backupCodesShape() {
        val codes = Guard.newBackupCodes()
        assertEquals(Guard.BACKUP_COUNT, codes.size)
        assertEquals(codes.size, codes.toSet().size)
        codes.forEach { assertTrue(Regex("[a-z2-9]{4}-[a-z2-9]{4}").matches(it)); assertTrue(Guard.looksLikeBackup(it)) }
        assertFalse(Guard.looksLikeBackup("123456"))
    }

    @Test fun backupCodesMatchLooselyButOnlyTheirOwn() {
        val codes = listOf("k7wq-3mzd", "abcd-efgh")
        val hashes = codes.map { Guard.hashBackup(it, "salt") }
        assertEquals(0, Guard.matchBackup("K7WQ 3MZD", "salt", hashes))
        assertEquals(1, Guard.matchBackup("abcdefgh", "salt", hashes))
        assertEquals(-1, Guard.matchBackup("k7wq-3mze", "salt", hashes))
        assertEquals(-1, Guard.matchBackup("k7wq-3mzd", "other", hashes))
        assertFalse(hashes.any { it.contains("k7wq") })
    }

    @Test fun guardMethodsSayWhatTheyNeed() {
        assertFalse(GuardMethod.OFF.usesCode || GuardMethod.OFF.usesBiometric)
        assertTrue(GuardMethod.CODE.usesCode && !GuardMethod.CODE.usesBiometric)
        assertTrue(!GuardMethod.FINGERPRINT.usesCode && GuardMethod.FINGERPRINT.usesBiometric)
        assertTrue(GuardMethod.BOTH.usesCode && GuardMethod.BOTH.usesBiometric)
    }

    @Test fun aCodeWorksOnlyOnce() {
        val secret = "12345678901234567890".toByteArray()
        val now = 1234567890L
        val step = Totp.matchStep(secret, Totp.code(secret, now), now)!!
        assertEquals(now / 30, step)
        assertTrue(Totp.isFresh(step, -1))
        assertFalse(Totp.isFresh(step, step))          // same code again
        assertFalse(Totp.isFresh(step - 1, step))      // the previous code, still inside the drift window
        assertTrue(Totp.isFresh(step + 1, step))       // the next code
        assertNull(Totp.matchStep(secret, "000000", now))
    }

    @Test fun guardMethodKeysAreStable() {
        // Saved on the phone: changing these would turn protection off after an update.
        assertEquals(listOf("off", "code", "fingerprint", "both"), GuardMethod.entries.map { it.key })
        GuardMethod.entries.forEach { assertEquals(it, GuardMethod.fromKey(it.key)) }
        assertEquals(GuardMethod.OFF, GuardMethod.fromKey(null))
        assertEquals(GuardMethod.OFF, GuardMethod.fromKey("nonsense"))
    }

    // ---- This device
    @Test fun scopesInPlainWords() {
        assertEquals(listOf("Repositories, including private", "Delete repositories", "gist"), describeScopes("repo, delete_repo, gist"))
        assertEquals(emptyList<String>(), describeScopes(""))
        assertNull(describeScopes(null)) // fine-grained tokens
    }

    @Test fun tokenKinds() {
        assertEquals("Sign in with GitHub", tokenKind("gho_x"))
        assertEquals("Fine-grained token", tokenKind("github_pat_x"))
        assertEquals("Personal access token", tokenKind("ghp_x"))
    }

    @Test fun tokenExpiry() {
        val day = java.time.LocalDate.of(2026, 12, 31); val india = java.time.ZoneId.of("Asia/Kolkata")
        assertEquals("Expires 1 Mar 2027, in 60 days" to false, expiryText("2027-03-01 09:30:00 UTC", day, india))
        assertEquals("Expires 1 Jan 2027, tomorrow" to true, expiryText("2026-12-31 20:00:00 UTC", day, india)) // past midnight in India
        assertEquals("Expires 7 Jan 2027, in 7 days" to true, expiryText("2027-01-07 09:30:00 +0530", day, india))
        assertEquals("No expiry date" to false, expiryText(null, day, india))
        assertEquals("Expires someday" to false, expiryText("someday", day, india))
    }

    // ---- RC XVII
    @Test fun specialCharactersInAddresses() {
        assertEquals("https://github.com/me/app/blob/fix/a%23b/docs/C%23%20notes%2B1%25.md", filePage("me", "app", "fix/a#b", "docs/C# notes+1%.md"))
        assertEquals("https://raw.githubusercontent.com/me/app/main/my%20docs/", rawBase("me/app", "main", "my docs"))
    }

    @Test fun relativeLinksOpenThePage() {
        assertEquals("https://github.com/me/app/blob/main/docs/b.md#top", pageLink("https://raw.githubusercontent.com/me/app/main/docs/b.md#top", "me/app", "main"))
        assertEquals("https://example.com/x", pageLink("https://example.com/x", "me/app", "main"))
        assertEquals("https://raw.githubusercontent.com/you/b/main/i.sh", pageLink("https://raw.githubusercontent.com/you/b/main/i.sh", "me/app", "main"))
    }

    @Test fun imagesInRepositories() {
        assertEquals(RepoImage("me/app", "main", "my art/a.png"), repoImage("https://raw.githubusercontent.com/me/app/main/my%20art/a.png?x=1", "main"))
        assertEquals(RepoImage("me/app", "feat/x", "a.png"), repoImage("https://raw.githubusercontent.com/me/app/feat/x/a.png", "feat/x"))
        assertEquals(RepoImage("me/app", "main", "a+b.png"), repoImage("https://github.com/me/app/blob/main/a+b.png?raw=true", null))
        assertEquals(RepoImage("me/app", "main", "a.png"), repoImage("https://raw.githubusercontent.com/me/app/refs/heads/main/a.png", "main"))
        for (u in listOf("https://img.shields.io/badge/a.png", "https://github.com/me/app/actions/workflows/b.svg", "https://github.com/user-attachments/assets/1", "https://raw.githubusercontent.com.evil.com/me/app/main/a.png", "https://raw.githubusercontent.com/me/app/main"))
            assertNull(u, repoImage(u, "main"))
        assertEquals("image/svg+xml", imageType("a/B.SVG"))
    }

    @Test fun notificationsOpenTheRightPage() {
        val r = "https://api.github.com/repos/me/app"
        assertEquals(InboxTarget.Conversation(7), inboxTarget("$r/issues/7"))
        assertEquals(InboxTarget.Conversation(8), inboxTarget("$r/pulls/8"))
        assertEquals(InboxTarget.OneCommit("abc"), inboxTarget("$r/commits/abc"))
        assertEquals(InboxTarget.OneRelease(5_000_000_000), inboxTarget("$r/releases/5000000000"))
        for (u in listOf(null, "", "$r/discussions/3", "$r/issues/x")) assertEquals(InboxTarget.Repository, inboxTarget(u))
    }

    @Test fun conversationUsesGitHubsHtml() {
        val i = Issue(number = 1, user = Owner("a<b"), body = "hi", bodyHtml = "<p>hi</p>", createdAt = "2026-12-01T00:00:00Z")
        val html = conversationHtml(i, listOf(IssueComment(Owner("c"), "x", "2026-12-02T00:00:00Z", bodyHtml = "<img src=signed>")))!!
        assertTrue("@a&lt;b" in html && "<p>hi</p>" in html && "<img src=signed>" in html && "2026-12-02" in html)
        assertNull(conversationHtml(i.copy(bodyHtml = null), emptyList()))
        assertTrue("No description" in conversationHtml(i.copy(body = null, bodyHtml = null), emptyList())!!)
    }

    @Test fun photoOrientation() {
        assertEquals(0 to false, exifTurn(1)); assertEquals(90 to false, exifTurn(6)); assertEquals(270 to false, exifTurn(8)); assertEquals(180 to false, exifTurn(3)); assertEquals(0 to true, exifTurn(2))
    }

    @Test fun speedIsSteadyAndDropsWhenStalled() {
        val m = SpeedMeter(3_000)
        assertEquals(0L, m.sample(0, 0))
        assertEquals(1000L, m.sample(1_000, 1_000))
        assertEquals(1500L, m.sample(2_000, 3_000))
        for (t in 3..8) m.sample(t * 1_000L, 3_000)
        assertEquals(0L, m.sample(9_000, 3_000))
        // A retried request starts again from zero and must not show a negative speed.
        assertEquals(0L, m.sample(10_000, 100))
        assertEquals(200L, m.sample(11_000, 300))
    }

    @Test fun timeLeftReads() {
        assertEquals("45 s left", com.adishura.octavia.ui.screens.timeLeft(45))
        assertEquals("2 min left", com.adishura.octavia.ui.screens.timeLeft(61))
        assertEquals("1 h 5 min left", com.adishura.octavia.ui.screens.timeLeft(3_900))
    }

    @Test fun overallProgressNeedsEverySize() {
        fun item(done: Long, total: Long) = Transfers.Item(1, Transfers.Kind.Upload, "a", "b", total, done, state = Transfers.State.Running)
        assertEquals(0.25f, com.adishura.octavia.ui.components.transferProgress(listOf(item(50, 100), item(0, 100)))!!, 0.001f)
        assertNull(com.adishura.octavia.ui.components.transferProgress(listOf(item(50, 100), item(5, -1))))
        assertNull(com.adishura.octavia.ui.components.transferProgress(emptyList()))
    }
}
