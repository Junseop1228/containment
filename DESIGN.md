# DESIGN.md — CONTAINMENT

Team design document required by the course agent supplement.

## 1. Overview
A sensor-driven mystery game simulating a second-hand Samsung phone running a One UI based simulated OS. The player discovers strange messages and files left by the previous owner (UNKNOWN), solves physical puzzles (tilt, shake, rotate, classify), restores records, and makes a final physical choice between two endings.
Detailed scenario: `docs/spec/overview.md`.

## 2. Visual Scope & Theme Strategy (owner: B)
The UI separates everyday smartphone experience from SF mystery elements:

- **Everyday Simulated OS Screens (Home, Messages, Files, Settings, Archive)**:
  - Strictly follows Samsung One UI design principles, layout grids, typography, and interaction patterns (`oneui_design_guide_kor.pdf`).
  - Uses system sans-serif fonts (`FontFamily.SansSerif`), standard rounded corners (16dp), continuous lists with dividers, and clean app icons.
  - SF story elements are expressed naturally through sender names, message content, and file records, NOT through sci-fi glowing HUD widgets.
- **Containment App, Puzzle Screens & System Error States**:
  - Uses the SF visual language (dark `#08080A` background, Cyan `#00E5FF` core signals, Monospace `#00E5FF` diagnostic numbers, Canvas signal rings).

## 3. Screen Structure & Navigation (owner: B1)
Main flow: Intro (Second-hand phone narrative) → Reset Error (`07-114-C`) → Recovery Guide (manual Next) → Home Launcher with first-contact banner → Messages (UNKNOWN Conversation) → Home Launcher → P1 (Sensor Alignment) → Restored Record Detail → Home / Apps / Puzzles (P2 Morse, P3 Light Sensor Puzzle, P4, QR) → Final Choice → Ending → New Game.
- Detailed routes, arguments, back-stack management, and puzzle-abort rules are specified in `docs/spec/contracts.md` section 1.
- Tapping the first notification banner opens `messages?conversationId=UNKNOWN`; the home entry remains underneath. Dismissing the banner never marks the message read or replays it on return.
- Navigation accepts actions only from a RESUMED entry; home launches use launchSingleTop. Existing fade transitions are preserved.
- TutorialScreen manual progression via Next button is restricted to `BuildConfig.DEBUG` builds as a debug fallback. In release builds, manual progression and auto-passing are blocked until C group sensor judgment integration.

## 4. Design System & One UI Guidelines (owner: B)

### 4.1 Grid, Margins & Layout Structure
- **Screen Margins**: Horizontal margin 20dp across all OS screens (*One UI Guide p.12*).
- **Content Grouping & Vertical Spacing**: Gap between major content groups 16dp; gap between list items 8dp–12dp (*One UI Guide p.7–8*).
- **Corner Roundness**: Container cards and app icon boxes use 16dp rounded corners (`RoundedCornerShape(16.dp)`) (*One UI Guide p.64–66*).
- **Home Launcher Layout** (*project design decision*):
  - Top Area: Clock & Date Widget ("Monday, November 4", "03:17").
  - Main Grid Area: 3x2 App Grid with standardized 60dp x 60dp icon cells and 11sp app labels below.
  - Bottom Hotseat / Dock Area: Fixed bottom bar containing primary app shortcuts (Phone, Messages, Settings).
  - Single-page layout without unnecessary multi-page indicators or non-functional filler icons.

### 4.2 Initial Reset Screen Structure (`IntroScreen.kt`) (*project design decision*)
- **Layout Structure**:
  - Top Header: Clean, concise title (`Factory Reset` / `Reset Device`) in 22sp Bold (`FontFamily.SansSerif`).
  - Story Subtext: Narrative explaining the second-hand phone purchase displayed as secondary gray text directly on the dark background (14sp Regular, `FontFamily.SansSerif`). No decorative card containers or blank boxes.
  - System Notice: System message stating reset was incomplete (14sp Regular, `FontFamily.SansSerif`).
  - Bottom Action: `Factory Reset` button (`CyanAccent` container with `#08080A` bold text).
  - Content separated cleanly by vertical margins and spacing without artificial HUD borders or dev step labels (`DEVICE SETUP / 01`).

### 4.3 Typography Hierarchy
- **System Sans-Serif (`FontFamily.SansSerif`)**: Applied to all standard OS screens (Home, Messages, Settings, Files) (*One UI Guide p.64–66*).
  - Header / App Bar Title: 20sp–22sp Bold
  - List Primary Text (Sender, App Name): 15sp Medium
  - List Secondary Text (Message Preview, Subtitle): 13sp Regular
  - Body Text / Chat Message: 14sp Regular (line height 20sp)
  - Secondary Caption / Timestamp: 11sp–12sp Regular
  - App Label: 11sp Medium below icon
- **Monospace Font (`FontFamily.Monospace`)**: Strictly limited to system error codes (`07-114-C`), diagnostic sensor readouts, and SF containment log entries (*project design decision*).

### 4.4 App Icons & Alert Badges (*project design decision*)
- **Icon Shapes**: Uses familiar, recognizable geometric shapes inside standardized 60dp x 60dp, 16dp rounded corner containers:
  - Messages: Chat speech bubble icon
  - Files: Folder icon
  - Device Info: Phone/Info icon
  - Maps: Map/Location pin icon
  - Archive: Storage box icon
  - Containment: Minimal shield/core icon within the exact same size & corner radius system
- **Alert Badges**: Red/Cyan dot badge shown ONLY for actual unread/unseen states (e.g. 1 unread message). Containment app uses natural lock/unlock icon states without artificial thick glowing selection borders on the home launcher.

### 4.5 Conversation List & Messaging UI (*One UI Guide p.41–43 & real messaging apps*)
- **Conversation List**:
  - Continuous list layout with 8dp spacing and horizontal dividers (NOT separate floating card boxes per conversation row).
  - Row Structure: Left 44dp x 44dp avatar circle, Center Sender Name (15sp Medium) & Recent Message preview (13sp Regular), Right Timestamp (11sp) & Unread badge.
- **Conversation Detail (Chat View)**:
  - Top App Bar: Left Back Arrow (`←`), Center Sender Name (`UNKNOWN`), Right In-Game Home Button (`⌂` / "Game Home"). Sub-status (`Active just now`) removed.
  - Received Messages & Timestamp Alignment (*project design decision*):
    - Speech Bubble: Left-aligned speech bubble (`PanelBackground` / `#1E1E24`).
    - Timestamp Placement: Timestamp MUST be placed OUTSIDE the speech bubble on the RIGHT side, aligned to the BOTTOM of the bubble.
    - Layout Rule: Message row consists of `[Bubble] [4~6dp Gap] [Timestamp]`. Reserved single-line width for timestamp is allocated first so timestamp NEVER line-wraps or breaks vertically into single characters.
    - Bubble Width: Max bubble width restricted to 70%–75% screen width. Short text uses compact bubble; long text wraps inside.
  - Date Divider: Centered date header between date groups (e.g., "Monday, November 4, 2024").
  - Consecutive Messages: Sender name is shown once at the top of a message block and omitted for consecutive bubbles.
  - Removed artificial status panels (`ACTIVE SIGNAL`, `MSG / 01`) and glued bottom quest buttons.
  - Reply Footer: Small non-intrusive hint (`"This sender does not accept replies."`). No non-functional fake input boxes.

### 4.6 In-Game Home Navigation Button & Entry Route Rules (*project design decision*)
- **App Entry Route Distinction**:
  - **Tapping App Icon on Home Screen**: ALWAYS displays the app's First/Root Screen (e.g., Messages Conversation List). Automatic opening of conversation details is prohibited.
  - **Tapping Notification Banner**: Directly opens the target Conversation Detail (e.g., UNKNOWN chat detail).
  - **Read & Unlock Triggers**: Opening the conversation list does NOT mark messages as read or trigger story unlock events. Events trigger ONLY when the user explicitly opens and views the UNKNOWN chat detail.
- **Top App Bar Layout Rules**:
  - **Virtual OS App First/Root Screen (e.g. Messages Conversation List)**:
    - Leftmost Item: In-Game Home Icon Button (`⌂`, 28dp icon, min 48dp x 48dp touch area, `contentDescription = "Game Home"`).
    - Right of Home Button: Screen Title (`"Messages"`).
  - **Virtual OS App Sub/Detail Screen (e.g. UNKNOWN Chat Detail)**:
    - Leftmost Item: Left Back Arrow (`←`, min 48dp x 48dp touch area).
    - Center: Screen Title (`"UNKNOWN"`).
    - Rightmost Item: In-Game Home Icon Button (`⌂`, 28dp icon, min 48dp x 48dp touch area, `contentDescription = "Game Home"`).
  - **Backstack Behavior**:
    - Detail View Back Arrow (`←`) -> Conversation List.
    - List View Back Arrow (`←`) -> In-Game Home (`HomeScreen`).
    - Home Button (`⌂`) on any OS screen -> Directly returns to `HomeScreen` with `popUpTo(Routes.HOME)`.
  - **Exceptions**: Home button is NOT displayed on `HomeScreen` itself, nor on Puzzles (`P1PuzzleScreen`), Sensor Diagnostic (`TutorialScreen`), or Final Choice screens.

### 4.7 Real-time Message Arrival Timestamp (*project design decision*)
- Newly delivered in-game messages record the exact arrival timestamp (`System.currentTimeMillis()`) when first delivered.
- Re-opening screens, orientation changes, or recompositions maintain the SAME recorded timestamp.
- Formatted matching device locale (12/24 hour setting).
- Historical records (SF archive files) preserve original lore dates.

### 4.8 System Bars & Edge-to-Edge Safe Area (*One UI Guide p.16–22*)
- Standard Compose `WindowInsets.statusBars` and `WindowInsets.navigationBars` (Edge-to-edge) are used with `Modifier.statusBarsPadding()` and `Modifier.navigationBarsPadding()`.
- Hardcoded duplicated status bar text (`03:17 NO SIM 82%`) and artificial home gesture bars are removed to prevent double status bars on real Android devices.

## 5. Architecture
- Packages by group: A `content/ story/ save/`, B `ui/ navigation/`, C `sensor/ judge/`. Unassigned: `feedback/`, `qr/`, subsequent puzzles, and final choice.
- Data flow: sensor → judge → judgment state (UI) and one-shot events (story) → saved progress.
- `judge/` is pure Kotlin and unit-tested with fake input and a fake clock.
- Contracts between groups: `docs/spec/contracts.md`.

## 6. Android Features: Real vs Simulated
- Real: gravity and linear acceleration sensors, camera QR scan, notifications (with runtime permission on Android 13+), vibration, local storage, lifecycle handling, optional consent-based local photo display (up to four permitted images; no upload).
- Simulated: home launcher, in-game messages, story records, and bundled recorder samples. Optional gallery permission displays permitted device photos locally; contacts, messages, and device recordings are never read.

## 7. External Libraries
- AndroidX Credentials / Credentials Play Services 1.5.0 and Google ID 1.1.1 — explicit Google sign-in button flow. [Android integration guide](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation).
- Firebase Android BoM 34.0.0 / Firebase Authentication — pinned with user approval for compatibility with the existing Kotlin 2.2 compiler. BoM 35.2.0 resolves Auth 25.0.0 with incompatible Kotlin 2.4 metadata. [Firebase integration guide](https://firebase.google.com/docs/auth/android/google-signin). No Firestore or backup adapter is included in TASK-B1-06.
- Google Services Gradle plugin 4.6.0 — explicitly declared in the root build file and applied in the app module as requested. Building now requires the excluded app configuration file; no configuration content is read by agent scripts.
- Firebase Cloud Firestore (version managed by BoM 34.0.0) — TASK-B1-07 writes only the authenticated user's profile with merge semantics. No game-save or ending-history backup is included. [Firestore write guide](https://firebase.google.com/docs/firestore/manage-data/add-data).
- kotlinx-coroutines-core 1.10.2 — StateFlow for observable WIP progress and atomic snapshot updates. The [1.10 line uses Kotlin 2.1](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.10.0); [1.10.2 contains fixes](https://github.com/Kotlin/kotlinx.coroutines/releases/tag/1.10.2). Selected for the project's previously observed Kotlin 2.2.10 compiler without upgrading AGP/Kotlin/SDK. Current compilation verification is blocked by JDK 25 provisioning (HTTP 504), so compatibility is not yet verified by this build. No Android dispatcher or additional test library is required by the story store.
- org.jetbrains.kotlinx:kotlinx-coroutines-play-services 1.10.2 — Provides Task.await() extension for coroutine-based Google Play Services Task integration.
- com.google.android.gms:play-services-location 21.3.0 — Provides FusedLocationProviderClient and SettingsClient for high-accuracy one-shot location requests and settings resolution.
- com.google.maps.android:maps-compose 6.12.0 — Renders the in-game Maps screen with destination/current-location markers and radius overlays. It does not enable the SDK's location layer or request location itself. Enable Maps SDK for Android in a billing-enabled Google Cloud project, create an Android-restricted API key (application ID `com.example.containment` and your signing certificate SHA-1), and set `MAPS_API_KEY` in the project root's Git-ignored `secrets.properties` (see README). Do not commit the key; without it, map tiles will not load. Keep the existing external `geo:` action available.
- Secrets Gradle Plugin 2.0.1 — Google's plugin supplies Maps properties to the manifest and BuildConfig. `secrets.properties.example` is the shared template; `local.defaults.properties` contains a safe placeholder for keyless debug builds. Optional Git-ignored `debug.properties` and `release.properties` override the common file. `MAPS_CONFIGURED` rejects blank/example/default values and release builds require a configured key; this does not validate Cloud authorization. SDK paths remain in `local.properties`. [Official guide](https://developers.google.com/maps/documentation/android-sdk/secrets-gradle-plugin).
- androidx.datastore:datastore-preferences 1.1.2 — Local persistence for game progress facts and pending message queue with Kotlin Coroutines/Flow integration, atomic updates, and corruption error handling.
- com.airbnb.android:lottie-compose 6.7.1 — Vector Lottie animations for tutorial restoration, stabilization, noise, warning, and P1 wave/ripple signal rendering.
- org.json:json 20240303 — Test-only dependency for JVM unit testing of JSON parsing logic, as Android's embedded org.json is a stub during local JVM unit tests.
- Jetpack Compose, Material 3
- ML Kit Google Code Scanner (QR) — proposed

## 8. Decisions
Decision IDs (DEC-01 to DEC-08) and their values: `docs/spec/c-sensor-judge.md` and the team Notion page.
