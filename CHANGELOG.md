<h1 align="center">Octavia Changelog</h1>

<p align="center">
  <a href="#rc-xvii--mesonix">RC XVII</a> ·
  <a href="#rc-xv--sepia">RC XV</a> ·
  <a href="#rc-xiv--ink">RC XIV</a> ·
  <a href="#rc-xiii--tide">RC XIII</a> ·
  <a href="#rc-xii--current">RC XII</a> ·
  <a href="#rc-xi--reef">RC XI</a> ·
  <a href="#rc-x--salvage">RC X</a> ·
  <a href="#rc-ix--pearl">RC IX</a> ·
  <a href="#rc-viii--lighthouse">RC VIII</a> ·
  <a href="#rc-vii--leviathan">RC VII</a> ·
  <a href="#rc-vi--kraken">RC VI</a> ·
  <a href="#rc-v--tidal">RC V</a> ·
  <a href="#rc-iv--tetrix">RC IV</a> ·
  <a href="#rc-iii--pulse">RC III</a> ·
  <a href="#rc-ii--bastion">RC II</a> ·
  <a href="#rc-i--genesis">RC I</a>
</p>

## Release Summary

| Release | Title | Date | Focus |
|---|---|---|---|
| RC XVII | Mesonix | 1 Jan 2027 | Progress page, private images and files, 13 fixes |
| RC XV | Sepia | 1 Jan 2027 | Confirm major actions, redesigned Settings, About page |
| RC XIV | Ink | 30 Dec 2026 | New tentacle icon |
| RC XIII | Tide | 30 Dec 2026 | Fingerprint or face lock, spacing, clearer connection errors |
| RC XII | Current | 29 Dec 2026 | Commits, branches, issues and pull requests, swipeable tabs |
| RC XI | Reef | 29 Dec 2026 | Followers, following, forks, gallery picker, cover photo |
| RC X | Salvage | 12 Dec 2026 | Restore deleted files and repositories |
| RC IX | Pearl | 8 Dec 2026 | Minimal Settings: sliders, plain lists, section icons |
| RC VIII | Lighthouse | 8 Dec 2026 | Classroom panels, authenticator lock, 76% smaller APK |
| RC VII | Leviathan | 8 Dec 2026 | Create, edit, archive and delete repositories |
| RC VI | Kraken | 8 Dec 2026 | Upload files, releases, terminal octopus icon |
| RC V | Tidal | 7 Dec 2026 | Pull to refresh on repository pages |
| RC IV | Tetrix | 7 Dec 2026 | Compact top bar, wallpaper-coloured icon |
| RC III | Pulse | 7 Dec 2026 | Tap-to-replay contribution animation |
| RC II | Bastion | 7 Dec 2026 | Crash reports, offline mode, paging, encrypted token |
| RC I | Genesis | 7 Dec 2026 | Material You GitHub client |

## RC XVII · Mesonix

*1 January 2027*

RC XVI was never published; its changes are part of this release.

**Added**
- **Progress**: a button with up and down arrows beside Settings on Home leads to **Uploads** and **Downloads**: cards with a progress bar, speed, time left and any error for every file, and the same switch as Search to change sides. A ring shows on the button while something runs.
- **Uploads carry on** when you hide their sheet, so you can keep using Octavia. Keep the app open until they finish.
- **Attach files while writing a release**: photos, documents and APKs can be added on the new release page. When you tap Publish, they upload first and the release goes public once all are attached. If one fails, it stays a draft.
- **Save any file**: a download button on every file page saves the file to this device, including images and files too large to preview.
- **Delete files**: a delete button on the file page, in repositories you can write to. It becomes a new commit, can be undone from **Deleted files**, and asks for Confirm major actions when that is on.

**Changed**
- **Octavia's logo** keeps its own indigo colours on the sign-in, lock and About screens and the side rail, instead of following the wallpaper.
- **Release files** are saved by Octavia to this device, with a small bar that shows progress, can cancel and opens Progress. Android 10 and newer save to Downloads; older versions ask where. No storage permission needed.

**Fixed**
- **Inbox opens the right page**: tapping a notification opens its issue, pull request, commit or release instead of the repository. Its unread dot goes at once. Discussions and workflow runs still open the repository.
- **Files of private releases and drafts** can be saved. They used to open in the browser, which showed "Not found" unless you were signed in there too.
- **Images in private repositories** now show in READMEs, Markdown files, release notes and issues, including pictures pasted into issues and comments.
- **Back during an upload** no longer leaves the screen stuck. It hides the sheet and the upload carries on.
- **Retry on the file page** now works, and images that fail to load get a message and a Retry button.
- **Mark all as read** says so when it doesn't work.
- **Links between files** in READMEs and Markdown files open the file's page on GitHub instead of its raw text.
- **Open on GitHub** works for files and branches with spaces, # or other special characters in their name.
- **Portrait photos** no longer turn sideways as the cover photo.
- **Your own page** no longer briefly offers Follow.
- **Crash on repeated items**: Home, folders, commits and release files now skip an item GitHub sends twice, as long lists already did.
- **Screen readers** now name the New, Upload, Copy, Attach files and Draft release buttons.

**Security**
- **Signing out** also deletes saved pictures, including ones from private repositories, and stops any file still being saved.
- The token for images and files goes only to GitHub's API, never to other sites a README links to.

## RC XV · Sepia

*1 January 2027*

**Added**
- **Confirm major actions** (Settings → Security). Before you rename, archive, change the visibility of or delete a repository, or delete a release or one of its files, Octavia asks you to confirm. Choose an authenticator code, your fingerprint or face, or both (fingerprint first, then a code). Off by default.
- **Backup codes**: 8 one-time codes, shown once when you link an authenticator, for when it isn't to hand. Make new ones any time in Settings; the old ones stop working.
- **30-second window**: one confirmation covers the next 30 seconds, so deleting several files in a row asks once. Leaving Octavia, even briefly, ends the window.
- **Open in authenticator app**: links an authenticator on the same phone with one tap, for major actions and for the app lock. The QR code and the typed key are still there for other devices.
- **One key per link**: opening the link screen again reuses the same key until linking finishes, so an entry you already saved keeps working.
- **Reuses your Octavia entry**: if your authenticator already has one, linking again or switching method only asks for its current code. Tap New entry instead to add another.
- **About page** (Settings → About): the banner from this repository, the release name, source code, changelog, licence and credits. The logo stands in while offline.
- **Signed-in apps** (Settings → Security): a **This device** card shows your account, how this device signed in, its token's permissions in plain words and its expiry date, in red when a week or less is left. Below it are GitHub's own pages for authorised apps, access tokens, and browsers and devices. GitHub doesn't let apps read those lists, so other devices are managed on the website.

**Changed**
- **Settings redesigned**: a short list of categories with tinted icons, each saying how it's set now. Tap one to open its page.
  - **Appearance**: zoom and colours
  - **Home**: cover photo
  - **Security**: signed-in apps, app lock and Confirm major actions
  - **Account**: deleted repositories and sign out
  - **About**: version, links and credits
- **Search switch**: Repositories and People are now one pill with a book icon and a people icon, and a highlight that slides to the side you pick.
- **Titles line up** with the content below on every page. On wide screens and panels, the title and buttons sit above the centred content instead of at the far edge.
- **Signing out** also turns off Confirm major actions and deletes its key.

**Security**
- **Turning it off or changing the method** needs the current confirmation first.
- **Each code works once**: a code that has just unlocked Octavia or confirmed an action is refused if typed again, even when the app lock and major actions share one authenticator entry.
- The authenticator key is encrypted with the Android Keystore. Backup codes are stored only as salted hashes. Five wrong codes mean a 30-second wait, and closing the app no longer resets the count. The app lock follows the same rule.
- The chosen method is saved under a fixed name, so an update can't quietly turn the protection off.
- This protects Octavia on this phone. Your sign-in token can still make these changes elsewhere, so also turn on two-factor sign-in on GitHub.

**Performance**
- **R8 optimises all of Octavia**: networking, settings, security and the GitHub data models are now shrunk and optimised too, and hooks for profiling tools are removed. The APK stays at 1.9 MB with everything above added.
- **Unused code removed**: functions and data fields nothing used any more, and one shared top bar instead of a copy on each page.

**Fixed**
- **The lock screen now covers open dialogs.** A dialog left open, such as the backup codes, could stay visible above it.
- **Rotating the screen** no longer locks Octavia when "Lock again after" is set to every time.
- **Long issues and pull requests** show the whole conversation, up to 1,000 comments. Before, it stopped at 100 without saying so.

## RC XIV · Ink

*30 December 2026*

**Changed**
- **New icon: a branching tentacle.** One tentacle rises and forks like a git branch; its suckers are the commits and a ring marks the fork. It is shaded in flat bands from deep indigo to pale lavender, on a deep indigo tile, in the same family as Glacia's iceberg.
- **Everywhere at once**: home screen (round and rounded-square shapes), splash screen, sign-in screen, the navigation rail on panels and Settings → About.
- **Themed icons**: on Android 13 and newer, a single-colour version that fades from the base to the tips, with the same suckers and fork ring.
- **README graphics** use the new icon and the current name and username.

## RC XIII · Tide

*30 December 2026*

**Added**
- **Fingerprint or face lock**: **Settings → App lock → Fingerprint or face** (Android 11 and newer). Android's own prompt does the check, with your phone's PIN, pattern or password as a backup; Octavia never sees any biometric data. It turns on only after one successful check, so you can't lock yourself out, and "Sign out instead" is always there.

**Fixed**
- **Switch labels** no longer run into their switch, and a small gap separates a switch from the note under it (Settings, New repository, New release).
- **Secure connection problems** now say so plainly, instead of a raw network error.

## RC XII · Current

*29 December 2026*

**Added**
- **Commits**: a new tab lists the latest commits on the branch you're on, with who made them and when. Tap one to see its full message and every file it changed (added, changed, deleted, renamed).
- **Branches**: tap the branch name above Files or Commits to switch branch. README, Files, Commits and uploads all follow the chosen branch.
- **Issues and pull requests (read-only)**: a new tab shows issues or pull requests, open or closed, with labels and comment counts. Tap one to read the whole conversation; replying opens the website.
- **Swipe between tabs**: README, Files, Commits, Issues and Releases now slide smoothly from one to the next, and each tab keeps its place.

**Fixed**
- **A web page could close the app**: if Android stopped the page renderer (for example when memory runs low), the whole app closed. The page is now rebuilt, and if that fails a "Try again" button is shown.
- **The keyboard's Done key** now signs in.
- **The cover photo** no longer fills half the screen on wide panels: it stays at most 180 dp tall.

**Changed**
- **Removed unused code**: model fields that were never shown, an unused decoder and leftover imports.
- **Smaller APK** (2.1 MB → 1.9 MB): the same R8 optimisation as Glacia, debug logging and developer-only checks removed.
- **Smooth tab changes and tab icon pop** at the bottom bar, as in Glacia.
- **Nothing is copied off the phone**: Android 12+ cloud backups and phone-to-phone transfers now skip Octavia's data, so the token can't travel.

## RC XI · Reef

*29 December 2026*

**Added**
- **Followers and following**: tap either count on a profile, yours or anyone's, to see the list. Tap a person to open their profile.
- **Follow button** on other people's profiles: Follow, or Following to unfollow.
- **Forks**: repository ⋮ → Forks lists every fork, newest first.
- **Gallery or files**: Upload and Attach files now ask "Photos and videos" (Android's photo picker, no storage permission needed) or "Files".
- **Cover photo** behind your profile on Home. Any size works: it is cropped to a wide 8 : 3 banner at 1600 × 600. GitHub has no cover photos, so it stays on this phone only and is removed when you sign out.

**Fixed**
- **Replacing a release file could lose it**: if the new upload failed after the old file was deleted, the file was gone. The new file now uploads under a temporary name first, and the old one is removed only once it's safely on GitHub.
- **A new, empty repository showed "Not found"**. It now opens as empty.
- **Publishing a draft from the release page** no longer fills a blank title with the tag name.
- **A revoked token now also clears saved pages**, the same as signing out.

**Changed**
- Text limits for names, notes, search and descriptions are kept in one place, so every screen uses the same values.

## RC X · Salvage

*12 December 2026*

**Added**
- **Deleted files** (repository ⋮ menu, for repositories you can write to): lists files deleted in the last 50 commits. Tap one to put it back where it was, as a new commit. The old copy is reused from the repository's history, so any size works and nothing is downloaded.
- **Deleted repositories** (Settings → Account): opens GitHub's restore page. GitHub keeps deleted repositories for 90 days.

**Changed**
- The Files tab refreshes by itself after a file is restored.
- Removed unused imports left over from the old Settings design.

## RC IX · Pearl

*8 December 2026*

**Changed**
- **Settings redesigned to be minimal**: no boxed cards or pill buttons. Each section has a small icon and title, separated by thin lines.
- **Zoom** is now a slider (100%, 125%, 150%, 175%). The new size applies when you lift your finger, so the screen doesn't jump while dragging.
- **App lock** is a plain list with radio buttons: Off, PIN and Authenticator, now spelled out in full.
- **Lock again after** is a slider: every time, 5, 10, 15, 30 minutes or 1 hour. Choosing "every time" shows a note that the file picker counts as leaving.

**Fixed**
- "Authenticator" was cut off in the lock options.

## RC VIII · Lighthouse

*8 December 2026*

**Added**
- **Side rail** instead of the bottom bar on wide screens such as tablets and classroom panels.
- **Settings** (gear on Home): zoom, colours, app lock and sign out.
- **Zoom** from 100% to 175%: text, buttons and READMEs grow together, for reading from across a classroom.
- **Colours**: choose wallpaper colours or Octavia's indigo, for panels without wallpaper colours.
- **App lock** with a **PIN** or an **authenticator app** (Stratum, Aegis or any TOTP app): scan a QR code once, then unlock with the 6-digit code. Locks again after 1, 5, 15 (default) or 60 minutes closed.
- Wrong PINs or codes trigger a 30-second wait after 5 tries. "Sign out instead" on the lock screen if you forget the PIN or lose your phone.

**Changed**
- Content stays in a centred, readable column on wide screens instead of stretching edge to edge.
- Sign out moved from the Home top bar into Settings. Signing out also clears saved pages, so the next person can't read them offline.
- **APK is 76% smaller** (8.1 MB → 1.9 MB) and starts faster: unused code is now removed at build time.
- Lists parse on a background thread, and leaving a screen cancels its download.

**Fixed**
- Rotating the screen could open a second copy of the page cache.
- A failed sign-in said "You're offline and this page hasn't been saved yet". It now says GitHub couldn't be reached.
- Rotating right after unlocking showed the lock again.
- The live chart redrew the whole card on every animation frame.

## RC VII · Leviathan

*8 December 2026*

**Added**
- **New repository** from the Repos tab: name, description, public or private, README, licence (Apache 2.0 by default) and .gitignore.
- Repository **Settings** (⋮ menu, admins only): description, website and topics.
- **Rename**, **make public or private**, and **archive or unarchive**, each with a confirm step.
- **Delete** in a Danger zone: archive is offered first, and the full name must be typed to confirm. Needs a token with `delete_repo`.

**Changed**
- Lists and repository pages refresh by themselves after a repository is created, changed or deleted.
- Repository page actions moved into a ⋮ menu (Open on GitHub, Settings).

## RC VI · Kraken

*8 December 2026*

**Added**
- Upload files to your repositories in three ways: the **Upload** button in the Files tab, **Share → Octavia** from any app, and **drag and drop** in split screen.
- A confirm sheet before anything is sent: folder, branch, editable commit message, and a warning when a file will be replaced.
- Progress for each file, a clear message if one fails, and **Retry failed**.
- **Releases** tab on every repository, with Draft, Pre-release and Latest badges.
- Release page with rendered notes and attached files showing size, download count and SHA-256.
- **Draft release**: tag, branch, title, notes and pre-release switch. **Import notes from .md file** fills the notes, and the title from its first heading.
- **Attach files** to a release with the same sheet as uploads. Files up to 1 GB.
- **Edit**, **Publish** and **Delete** a release, each with a confirm step. Deleting keeps the tag.

**Changed**
- New icon: the octopus now has a terminal prompt `>_` for a face, slightly smaller with more space around it. Black on white in light mode, white on black in dark mode, instead of following the wallpaper. Themed icons still work on Android 13 and newer.
- Splash screen matches: white in light mode, black in dark mode.
- Files stream straight from your phone to GitHub, so large files (up to 25 MB) don't load into memory at once.
- Upload controls only appear on repositories you can write to.

**Security**
- Release builds are now signed with a private key kept in GitHub Secrets. The old shared key has been removed from the repository.
- Builds without the secrets (forks, pull requests) use a debug key and can't update the official app.
- Releases include `SHA1SUMS.txt` alongside `SHA256SUMS.txt`.
- Coming from an earlier build? Uninstall it once before installing RC VI.

## RC V · Tidal

*7 December 2026*

**Added**
- Pull to refresh on repository pages, on the README, the Files list and the header, with a circular spinner.
- One pull reloads the repository details, licence, README, files and star state together.

**Changed**
- The current page stays on screen while it reloads, instead of going blank.
- Licences GitHub can't match to a standard one now show by name instead of being hidden.

**Fixed**
- A repository page kept showing old details, such as a changed licence, until the app was reopened.

## RC IV · Tetrix

*7 December 2026*

**Changed**
- On Android 12 and newer, the app icon and splash screen take their colours from your wallpaper, even without themed icons.
- The tall title bar on every tab is replaced by a compact one. It slides away as you scroll down and comes back as you scroll up, so more of the screen shows content.

## RC III · Pulse

*7 December 2026*

**Added**
- README in the F3Nyx layout, with new banner, How It Works and features graphics.
- Each release now includes `SHA256SUMS.txt`.
- Live contribution chart: tap it to replay. Squares pop in from today back through the year while the total counts up.
- Light haptic tap, and the chart scrolls back to the latest weeks before it plays.

**Changed**
- The animation plays only when tapped, never on its own.
- Android's "Remove animations" setting shows the chart instantly.
- The first month label shows when the chart begins early in that month.

## RC II · Bastion

*7 December 2026*

**Added**
- Crash reports: any crash is saved and shown on the next launch, with a Share button.
- Offline mode: pages you've opened are saved and shown with an "Offline" notice when there's no network.
- Readable messages for GitHub's hourly limit (with reset time), slow-down requests, missing pages and server errors.
- Repositories, stars, notifications, search and profiles now load more as you scroll instead of stopping at 100.
- Copy button in the file viewer.
- Unit tests and lint checks run on every build.

**Changed**
- New launcher icon: octopus with curled tentacles and commit-tipped branches.
- Screen data is kept in ViewModels, so it survives rotation and switching apps.
- Every request is checked against GitHub's saved copy. Unchanged pages load instantly and don't use up the hourly limit.
- The token is encrypted with the Android Keystore. RC I tokens are moved over automatically.
- Repos filter uses GitHub's own Public/Private filter.

**Fixed**
- An expired or revoked token now returns to sign-in with a clear message instead of failing on every screen.
- Duplicate items while paging could crash a list.
- Very long lines (such as minified code) are clipped so the file viewer stays responsive.
- Text selection across a long scrolling file is removed, as it could crash.
- README pages no longer reload on every redraw.
- A quick double back tap could empty the screen stack.

## RC I · Genesis

*7 December 2026*

**Added**
- Token sign-in, Home with profile and contribution chart, Repos, Stars, Inbox and Search tabs.
- Repository page with README and file browser; code, Markdown, image and SVG viewer.
- Material 3 with dynamic colour, themed adaptive icon, splash screen.
- GitHub Actions build that publishes the APK on `RC-*` tags.

<p align="center"><sub><a href="README.md">README</a> · <a href="https://github.com/Entomonyx-Adi/Octavia/releases">Releases</a></sub></p>
