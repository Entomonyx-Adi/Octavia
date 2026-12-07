<p align="center">
  <img src="assets/banner.png" alt="Octavia" width="100%">
</p>

<h1 align="center">Octavia</h1>

<p align="center"><i>A Material You client for GitHub, built for Android</i></p>

<p align="center"><b><a href="../../releases/latest">Download the latest APK</a></b></p>

<p align="center">
  <a href="#about">About</a> ·
  <a href="#features">Features</a> ·
  <a href="#getting-started">Getting Started</a> ·
  <a href="#technology">Technology</a> ·
  <a href="#credits">Credits</a> ·
  <a href="#releases">Releases</a> ·
  <a href="#license">License</a>
</p>

## About

Octavia is a lightweight GitHub client built from scratch in Kotlin and Jetpack Compose, following Material Design 3. Its colours come from your wallpaper on Android 12 and above, and its launcher icon (an octopus whose tentacles form a git branch) supports themed icons on Android 13 and above.

It covers the everyday parts of GitHub: your profile and contribution chart, your repositories and stars, browsing files and READMEs, notifications, and search.

## Features

| Screen | What You See | What You Can Do |
|---|---|---|
| Home | Profile, follower counts, contribution chart, recent repos | Sign out, open any repo |
| Repos | All your repositories | Filter by Public, Private or Forks |
| Stars | Repositories you have starred | Open any repo |
| Inbox | GitHub notifications | Switch Unread / All, mark all as read |
| Search | Repository and people search | Open repos and user profiles |
| Repository | Header, topics, licence, README | Star or unstar, browse files, open on GitHub |
| File viewer | Code with line numbers, rendered Markdown, images and SVG | Select text, open on GitHub |
| Profile | Any user's profile, chart and repositories | Open their repos |

**Design:** Material 3 · Dynamic colour · Large collapsing app bars · Pull to refresh · Edge to edge · Themed icon · Android 12 splash screen

## Getting Started

1. Install `Octavia.apk` from the latest release (Android 8.0 or newer).
2. Tap **Create a token on GitHub**. Scopes `repo`, `notifications` and `read:user` are pre-selected.
3. Paste the token into Octavia and tap **Sign in**.

The token is stored only on the device and is sent only to `api.github.com`.

## Technology

Kotlin · Jetpack Compose · Material 3 · Navigation Compose · OkHttp · kotlinx.serialization · Coil · GitHub REST and GraphQL APIs · GitHub Actions

<details>
<summary><b>Project files</b></summary>

| File | Contents |
|---|---|
| `MainActivity.kt` | Splash, sign-in gate, navigation graph |
| `data/GitHub.kt` | REST and GraphQL client, token storage |
| `data/Models.kt` | Users, repositories, contents, notifications |
| `ui/theme/Theme.kt` | Dynamic colour with indigo fallback |
| `ui/components/ContributionChart.kt` | Contribution grid drawn on Canvas |
| `ui/components/HtmlView.kt` | README and Markdown renderer themed in MD3 |
| `ui/screens/` | Login, tabs, repository, file and profile screens |
| `res/drawable/ic_launcher_*.xml` | Adaptive icon: foreground, background, monochrome |
| `.github/workflows/build.yml` | Builds the APK; publishes it on `RC-*` tags |

</details>

## Credits

| Contributor | Role |
|---|---|
| Aditya Sai Prasad, M.Sc Agri Entomology (ASRB NET) | Concept and Science |
| Claude Opus 5.5 | Development |

<details>
<summary><b>Libraries</b></summary>

| Component | Licence |
|---|---|
| Jetpack Compose, Material 3, AndroidX | Apache 2.0 |
| OkHttp | Apache 2.0 |
| kotlinx.serialization, kotlinx.coroutines | Apache 2.0 |
| Coil | Apache 2.0 |

</details>

## Releases

| Release | Title | Date |
|---|---|---|
| RC I | First build | 7 Dec 2026 |

## License

Released under the MIT License.

<p align="center"><sub><a href="https://github.com/Adishura-05/Octavia">GitHub</a></sub></p>
