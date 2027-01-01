<p align="center">
  <img src="assets/banner/banner.png" alt="Octavia — Your GitHub, in Material You" width="100%">
</p>

<p align="center">
  <a href="https://github.com/Entomonyx-Adi/Octavia/releases/latest"><img src="https://img.shields.io/badge/release-RC%20XVII-7C8CFF?style=flat-square&labelColor=1B1B1F" alt="Release RC XVII"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-AAB6FF?style=flat-square&labelColor=1B1B1F&logo=android&logoColor=white" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Material-You-C59BFF?style=flat-square&labelColor=1B1B1F&logo=materialdesign&logoColor=white" alt="Material You">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-A0A0A8?style=flat-square&labelColor=1B1B1F" alt="Apache 2.0 licence"></a>
</p>

<p align="center">
  <a href="https://github.com/Entomonyx-Adi/Octavia/releases/latest"><b>Download</b></a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#what-it-can-do">Features</a> ·
  <a href="#install">Install</a> ·
  <a href="#sign-in">Sign In</a> ·
  <a href="#credits">Credits</a>
</p>

<p align="center"><sub><em>Project dedicated to My Mother</em></sub></p>

---

## About

Octavia is a GitHub app for Android. You can see your profile and contribution chart, browse your repositories, read code and READMEs, keep up with notifications and search GitHub, all in a clean Material You design that takes its colours from your wallpaper.

It was built from scratch in Kotlin with stability first: it keeps working offline, explains errors in plain words, and saves a report you can share if anything ever goes wrong. Its name and icon come from the octopus: a single tentacle that forks like a git branch, with its suckers as the commits.

---

## How It Works

<p align="center">
  <img src="assets/how-it-works.png" alt="01 Sign in with a token, 02 see your profile and tap the chart to replay it, 03 explore READMEs, files and stars" width="100%">
</p>

<sub>Sign in once · tap your chart · explore. No password stored, no tracking.</sub>

---

## What It Can Do

<p align="center">
  <img src="assets/features.png" alt="Live contribution chart; Material You; upload files; pull to refresh; releases; repos and files; stars; inbox; search; offline mode; light on your limit; crash reports; encrypted token; themed icon" width="100%">
</p>

<sub>The contribution chart plays only when you tap it. With "Remove animations" on, it appears instantly.</sub>

<details>
<summary><b>Screens</b></summary>

| Screen | What you can do |
|:--|:--|
| Home | Profile, follower counts, live contribution chart, recently updated repos |
| Repos | All your repositories, filtered by Public, Private or Forks; create a new one |
| Stars | Everything you have starred |
| Inbox | Notifications, Unread or All, mark all as read; tap one to open its issue, pull request, commit or release |
| Search | Repositories and people |
| Repository | README, file browser, releases, save files to your device, upload files, pull to refresh, star or unstar, open on GitHub |
| Release | Notes, attached files with SHA-256, attach files, edit, publish or delete |
| Repository settings | Description, website, topics, rename, visibility, archive, delete |
| File viewer | Code with line numbers, Markdown, images and SVG, copy |
| Profile | Any user's profile, chart and repositories |
| Settings | Appearance, Home, Security (app lock, confirm major actions, signed-in apps), Account, About |

</details>

---

## Install

1. Download `Octavia.apk` from [Releases](https://github.com/Entomonyx-Adi/Octavia/releases/latest).
2. Open it on your phone and tap **Install**. If asked, allow installing apps from this source.
3. Sign in, as shown in [Sign In](#sign-in) below.

**Works on:** Android 8 or newer. On Android 12 and newer the app takes its colours from your wallpaper. Themed icons need Android 13 and a launcher that supports them.

**Updating:** each new release installs over the last one and keeps you signed in. Coming from a build before RC VI? Uninstall it once first: RC VI is signed with a new key.

<details>
<summary><b>Uploading files</b></summary>

| Way | How |
|:--|:--|
| Upload button | Open a repository, go to **Files**, open a folder, tap **Upload** and choose **Photos and videos** (your gallery) or **Files** |
| Share | In any file manager or gallery, tap **Share → Octavia**, pick a repository and folder, tap **Upload here** |
| Drag and drop | Put Octavia and your file manager in split screen and drag files onto the repository page |

Before anything is sent you see the folder, branch and commit message, and a warning if a file will be replaced. Each file becomes its own commit. Files up to 25 MB.

</details>

<details>
<summary><b>Publishing a release</b></summary>

1. Open a repository → **Releases** → **Draft release**.
2. Enter the tag (for example `RC-VI`), title and notes, or tap **Import notes from .md file**.
3. Tap **Attach files** and add your photos, documents or APK (up to 1 GB each). They upload after you save or publish; you can also add them later under **Files** on the release page.
4. Tap **Publish**. The files upload first, then GitHub creates the tag and the release goes live. Or tap **Save draft** and publish later with **⋮ → Publish** on its page.

Each attached file shows its size, download count and SHA-256 checksum.

</details>

<details>
<summary><b>Tablets and classroom panels</b></summary>

| Feature | What it does |
|:--|:--|
| Side rail | On wide screens the tabs move to a rail on the left |
| Readable columns | Content stays in a centred column instead of stretching across the screen |
| Zoom | **Settings → Appearance → Zoom** slider: 100% to 175%. Text, buttons and READMEs grow together. 150% suits most panels. |
| Colours | **Settings → Appearance → Colours**: wallpaper colours, or Octavia's indigo on panels without them |
| App lock | **Settings → Security → App lock**: PIN, authenticator app (Stratum, Aegis…), or fingerprint or face (Android 11+). Locks again every time, or after 5, 10, 15, 30 or 60 minutes closed. |

Tested target: Android 13 interactive panels (for example Z-7500). Works anywhere Octavia installs.

</details>

<details>
<summary><b>Managing repositories</b></summary>

| Task | In Octavia |
|:--|:--|
| Create | **Repos → New**: name, description, public or private, README, licence (Apache 2.0 by default) and .gitignore |
| Edit details | Repository **⋮ → Settings → Details**: description, website, topics |
| Rename, visibility, archive | Repository **⋮ → Settings**, each with a confirm step |
| Delete | **Settings → Danger zone**: type the full name to confirm. Needs a token with `delete_repo`; archive is offered first. |
| Progress | The arrows beside **Settings** on Home lead to **Uploads** and **Downloads**: progress, speed and time left of each file since Octavia was opened. |
| Delete a file | Open the file and tap **Delete**. It becomes a new commit and can be restored. |
| Restore a deleted file | Repository **⋮ → Deleted files**: files deleted in the last 50 commits. Tap one to put it back as a new commit. |
| Forks | Repository **⋮ → Forks** lists everyone who forked it, newest first. |
| Commits | Repository **Commits** tab: newest first. Tap one for its message and changed files. |
| Branches | Tap the branch name above **Files** or **Commits** to switch. README, files, commits and uploads follow it. |
| Issues and pull requests | Repository **Issues** tab: switch between Issues and Pull requests, Open and Closed. Tap one to read it; reply on the website. |
| Followers and following | Tap the **followers** or **following** count on any profile. On other people's profiles, **Follow** or **Following** toggles it. |
| Cover photo | Tap the banner on **Home** and pick a photo. Any size: cropped to 8 : 3 at 1600 × 600. Kept on this phone only. |
| Restore a deleted repository | **Settings → Account → Deleted repositories** opens GitHub's restore page. GitHub keeps them for 90 days. |

</details>

<details>
<summary><b>Confirming major actions</b></summary>

Turn it on in **Settings → Security → Confirm major actions**. It is off by default.

| Topic | Details |
|:--|:--|
| Asks before | Renaming, archiving, changing visibility of or deleting a repository, and deleting a file, a release or one of its files |
| Methods | Authenticator code (Aegis, Stratum, 2FAS or any 2FA app), fingerprint or face (Android 11+), or both |
| Linking | Tap **Open in authenticator app**, or scan the QR code from another device. An Octavia entry you already have is reused. |
| Backup codes | 8 one-time codes, shown once. Keep them somewhere other than your phone. |
| 30-second window | One confirmation covers the next 30 seconds and ends when you leave Octavia |
| Turning it off | Needs a confirmation first. Signing out clears it. |

This protects Octavia on this phone. Also turn on two-factor sign-in on GitHub to protect your account itself.

</details>

<details>
<summary><b>What the token can do</b></summary>

| Permission | Why |
|:--|:--|
| `repo` | Read your repositories, including private ones, upload files, manage releases, and star or unstar |
| `notifications` | Show your inbox and mark it as read |
| `read:user` | Show your profile and contribution chart |
| `delete_repo` (optional) | Only if you want to delete repositories from Octavia. Leave it off otherwise. |

The token is encrypted on your phone with the Android Keystore and is only ever sent to `api.github.com`. Signing out removes it. You can revoke it any time in GitHub settings.

</details>

<details>
<summary><b>Why the app asks for permissions</b></summary>

| Permission | Why |
|:--|:--|
| Network | To talk to GitHub |
| Biometric | Only if you choose fingerprint or face. Android shows the prompt; Octavia never sees your fingerprint or face. |

Nothing else: no camera, contacts or location. Octavia never reads your storage on its own: it only sees files you pick, share or drop on it.

</details>

<details>
<summary><b>If something goes wrong</b></summary>

If Octavia ever crashes, it saves a report and shows it the next time you open the app. Tap **Share** to send it to the developer.

</details>

<details>
<summary><b>Check your download</b></summary>

Each release has `SHA256SUMS.txt` and `SHA1SUMS.txt`. Compare them with:

```bash
sha256sum Octavia.apk
sha1sum Octavia.apk
```

</details>

---

## Sign In

Your GitHub password is never typed into Octavia. There are two ways in:

**Sign in with GitHub** (shown when this copy of Octavia is set up for it)

1. Tap **Sign in with GitHub**. Octavia shows a short code, such as `WDJB-MJHT`, and copies it for you.
2. Tap **Open GitHub**. Sign in to GitHub in your browser if it asks.
3. Paste the code, tap **Continue**, then **Authorize Octavia**.
4. Go back to Octavia. It signs you in by itself within a few seconds.

**With a personal access token** (always available; if the GitHub button is shown, tap **Use a personal access token instead**)

1. Tap **Create a token on GitHub**. GitHub opens with the right permissions already ticked: `repo`, `notifications` and `read:user`.
2. Choose an **Expiration** (for example 90 days), scroll down and tap **Generate token**.
3. Copy the token (it starts with `ghp_`), paste it into Octavia and tap **Sign in with token**.

<details>
<summary><b>Extra permissions, safety and signing out</b></summary>

| Topic | Details |
|:--|:--|
| Extra permissions | For a token, also tick `user:follow` to follow people, `delete_repo` to delete repositories, and `workflow` to upload files into `.github/workflows`. Sign in with GitHub asks for these by itself. |
| Where the token lives | Encrypted on your phone with a key in the Android Keystore, and sent only to GitHub |
| Signing out | **Settings → Account → Sign out** removes the token from the phone |
| This device's token | **Settings → Security → Signed-in apps** shows its permissions and expiry date |
| Revoking access | **Settings → Security → Signed-in apps** opens the right page. On GitHub: **Settings → Applications** (Sign in with GitHub) or **Settings → Developer settings → Personal access tokens** (token) |
| "Your session expired" | The token expired or was revoked. Sign in again |

</details>

---

## For Developers

<details>
<summary><b>Building the app yourself</b></summary>

You need Java 17 and the Android SDK (API 35). Then run:

```bash
./gradlew testDebugUnitTest lintRelease assembleRelease
```

- Kotlin · Jetpack Compose · Material 3 · Navigation Compose · OkHttp · kotlinx.serialization · Coil
- GitHub REST API for everything else; GraphQL for the contribution chart.
- Every push is tested, linted and built by GitHub Actions. Pushing an `RC-*` tag publishes a release with the APK, `SHA256SUMS.txt` and `SHA1SUMS.txt`.
- The README graphics are drawn by `tools/readme_art.py`, the icon by `tools/make_icon.py`.

| Folder | Contents |
|:--|:--|
| `data/` | GitHub client with cache and offline fallback, encrypted token, error messages, paging |
| `ui/components/` | Data store, contribution chart, README viewer, shared cards |
| `ui/screens/` | Sign-in, tabs, repository, file and profile screens |
| `app/src/test/` | Unit tests |

</details>

<details>
<summary><b>Forking Octavia</b></summary>

1. In `app/build.gradle.kts`, change `applicationId` (for example `com.yourname.octavia`). Otherwise your build clashes with the official app on the same phone.
2. In `app/src/main/res/values/strings.xml`, change `app_name`.
3. Add your own signing secrets (below). Without them, GitHub Actions still builds an APK, signed with a temporary debug key, which is fine for testing.

</details>

<details>
<summary><b>Signing releases</b></summary>

Release builds are signed in GitHub Actions with a key kept in **Settings → Secrets and variables → Actions**. The key never goes in the repository.

| Secret | Value |
|:--|:--|
| `KEYSTORE_BASE64` | The keystore file as base64 (`base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

Create a key with:

```bash
keytool -genkeypair -v -keystore release.jks -alias octavia -keyalg RSA -keysize 4096 -validity 10000
```

Keep a private backup of the keystore and its password: without them, existing installs can't be updated.

</details>

---

## Credits

| Contributor | Role |
|:--|:--|
| Claude Opus 5.5 | Development and Design |
| Aditya Sai Prasad, M.Sc Agri Entomology (ASRB NET) | Concept and Testing |

<details>
<summary><b>Other software and fonts</b></summary>

| Component | Licence |
|:--|:--|
| Jetpack Compose, Material 3 and AndroidX libraries | Apache 2.0 |
| OkHttp, Coil | Apache 2.0 |
| kotlinx.serialization, kotlinx.coroutines | Apache 2.0 |
| Material icons | Apache 2.0 |
| Inter font (README graphics) | SIL OFL 1.1 |

</details>

---

## Releases

| Release | Title | Date |
|:--|:--|:--|
| RC XVII | Mesonix | 1 Jan 2027 |
| RC XV | Sepia | 1 Jan 2027 |
| RC XIV | Ink | 30 Dec 2026 |
| RC XIII | Tide | 30 Dec 2026 |
| RC XII | Current | 29 Dec 2026 |
| RC XI | Reef | 29 Dec 2026 |
| RC X | Salvage | 12 Dec 2026 |
| RC IX | Pearl | 8 Dec 2026 |
| RC VIII | Lighthouse | 8 Dec 2026 |
| RC VII | Leviathan | 8 Dec 2026 |
| RC VI | Kraken | 8 Dec 2026 |
| RC V | Tidal | 7 Dec 2026 |
| RC IV | Tetrix | 7 Dec 2026 |
| RC III | Pulse | 7 Dec 2026 |
| RC II | Bastion | 7 Dec 2026 |
| RC I | Genesis | 7 Dec 2026 |

See the [Changelog](CHANGELOG.md) for what changed in each release.

---

## License

Octavia is free and open source under the **Apache License 2.0** (see [LICENSE](LICENSE)). It is not affiliated with or endorsed by GitHub.

<p align="center">
  <sub>Built with Kotlin and Jetpack Compose · Powered by the GitHub API</sub><br>
  <sub>GitHub</sub>
</p>
