<div align="center">

<img src="docs/images/hero-banner.jpg" alt="Ludo Premium 3D Tabletop Banner" width="100%" />

<br />
<br />

<img src="docs/images/app-icon.jpg" alt="Ludo Premium App Icon" width="108" style="border-radius: 24px;" />

# Ludo Premium

**A luxury 3D OpenGL ES tabletop Ludo game for Android — realistic dice physics, Classic & Quick modes, stacked 6s, custom 3D seated characters, pooled Gold Coin stakes, global leaderboards, real-time Firebase multiplayer, and remote in-app updates.**

<br />

![Version](https://img.shields.io/badge/Version-1.2.0_(Build_12)-E6B84C?style=for-the-badge&logo=android&logoColor=0F0D14)
![Platform](https://img.shields.io/badge/Platform-Android_7.0%2B_(API_24--37)-25B062?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-2C82FF?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Auth_%7C_Firestore_%7C_Remote_Config-FFCA28?style=for-the-badge&logo=firebase&logoColor=0F0D14)
![Developer](https://img.shields.io/badge/Developer-~Unknown-2E2838?style=for-the-badge)

</div>

---

## ✨ Visual Showcase

<div align="center">
  <img src="docs/images/features-showcase.jpg" alt="Ludo Premium Dice Physics, 3D Characters, Gold Coins & Trophy" width="100%" />
</div>

<br />

| Engine & Graphics | Characters & Customization | Economy & Competition |
| :--- | :--- | :--- |
| Full **OpenGL ES 2.0** 3D walnut & gold tabletop with orbit/zoom camera | Stylized **3D seated characters** positioned around the table edges | **Gold Coins** wallet, daily bonuses, and match/capture rewards |
| **Multi-pass rigid-body dice physics** with velocity-based restitution, wall ricochet & spin | Custom outfits, skin tones, hairstyles, accessories, titles & bios | **Pooled online stake tables:** Free · 500 · 5K · 10K · 25K · 50K |
| Tactile ivory clack audio, coin chimes & haptic feedback | Live profile & character preview synced to Firestore | **Royal Leaderboard:** Coins, Wins, ELO & Captures/Kills |

---

## 🎮 Game Modes & Rules

Play online with friends worldwide, host private rooms with 6-character codes, or enjoy **free offline matches** locally.

| Feature | Details |
| :--- | :--- |
| **Table Sizes** | **2 Players** · **3 Players** · **4 Players** (online & local Pass & Play / CPU) |
| **Classic Mode** | Capture (kill) at least one opponent pawn to unlock your Home lane — otherwise loop the outer track again. All 4 pawns Home wins. |
| **Quick Mode** | No kill required to enter Home. First player to finish **1 pawn** wins immediately. |
| **Stacked 6s** | Roll a `6`, roll again, and **choose which banked die value to spend first**. Three consecutive `6`s cancel the turn. |
| **Room Settings** | Toggle *Kill Required*, *Single Pawn Wins*, *Stack Rolls on 6*, *Safe Star Tiles*, *Open on 1 or 6*, and *Three 6s Cancel*. |
| **Online Stakes** | Optional entry fee (`500` / `5,000` / `10,000` / `25,000` / `50,000` coins). All human players' stakes combine into the **winner's prize pot** (offline play is always free). |
| **Admin Console** | Restricted server-side in Firestore Security Rules to the verified admin account (Players, Tables & Economy tabs). |

---

## 🚀 Firebase Remote Config In-App Update System

**Ludo Premium** ships with a built-in native Android update & maintenance system powered by **Firebase Remote Config** — no Play Store required for direct APK updates:

- **Automatic Launch Checks** — Fetches and activates Remote Config on launch, reading the real installed `versionCode` from Android `PackageManager`.
- **Smart Version Logic** — Current build: **`1.2.0` (`versionCode = 12`)**. Never prompts when installed ≥ latest.
- **Optional & Mandatory Updates** — Supports both dismissible updates (`Later` button, remembered for the session) and non-dismissible force updates (`force_update = true` or installed version below `minimum_version_code`).
- **Secure In-App APK Downloader** — Enforces HTTPS-only URLs, validates redirects, verifies APK archive & package name match, streams live download progress, and launches Android's official package installer via scoped `FileProvider` (with `"Install unknown apps"` settings guidance on Android 8.0+).
- **Maintenance Mode** — Remote toggle displays a dedicated full-screen maintenance screen blocking gameplay until re-enabled.

📖 Full setup & release guide → **[docs/REMOTE_CONFIG_UPDATES.md](docs/REMOTE_CONFIG_UPDATES.md)**

---

## 🏗️ Tech Stack

- **Language:** Kotlin `2.4.21` (Coroutines & `StateFlow`)
- **UI:** Jetpack Compose (Material 3, edge-to-edge, adaptive sizing)
- **3D Rendering & Physics:** Custom OpenGL ES 2.0 renderer (`LudoRenderer`, `DicePhysicsEngine`, `CharacterLook`)
- **Backend:** Firebase Authentication (Google Sign-In via Jetpack Credential Manager), Cloud Firestore (named database), Firebase Remote Config
- **Build System:** Gradle `9.3.1` (Kotlin DSL) + AGP `9.1.1` + Version Catalog (`gradle/libs.versions.toml`)
- **Testing:** JUnit 4 + Robolectric unit tests & Firebase Emulator Firestore rules tests
- **CI/CD:** GitHub Actions (`.github/workflows/android-ci.yml`)

---

## 📂 Repository Structure

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/
│   │   ├── bug_report.yml          # Structured bug report template
│   │   └── feature_request.yml     # Feature proposal template
│   ├── PULL_REQUEST_TEMPLATE.md    # PR checklist
│   └── workflows/
│       └── android-ci.yml          # Build, unit tests, APK artifact & rules tests
├── docs/
│   ├── images/                     # README artwork & app icon
│   ├── FIREBASE_SETUP.md           # Auth SHA-1/SHA-256, Firestore rules & CI secrets
│   └── REMOTE_CONFIG_UPDATES.md    # Remote Config keys, publishing & test guide
├── app/
│   ├── src/main/
│   │   ├── java/com/example/
│   │   │   ├── data/               # AuthHelper, Models, LudoRepository, error handler
│   │   │   ├── game3d/             # OpenGL ES board, dice physics, game engine, audio
│   │   │   ├── ui/                 # Compose screens, HUD, Leaderboard, Wallet, Admin, Update UI
│   │   │   ├── update/             # Remote Config update manager & evaluator
│   │   │   └── MainActivity.kt     # Edge-to-edge root host & navigation
│   │   └── res/                    # Adaptive icon, themes, strings, XML defaults & FileProvider
│   └── src/test/java/com/example/  # Game engine & Remote Config evaluator unit tests
├── firestore.rules                 # Zero-trust Firestore Security Rules
├── firestore.test.js               # Automated rules test suite (Firebase Emulator)
├── firebase-blueprint.json         # Database schema reference
├── CHANGELOG.md                    # Release notes
└── README.md                       # You are here
```

---

## 🛠️ Getting Started

### Prerequisites
- **JDK 21**
- **Android SDK 37** (minimum supported device: Android 7.0 / API 24)
- Firebase project with **Google Sign-In**, **Cloud Firestore**, and **Remote Config** enabled

### Build & Run Tests

```bash
# Run JVM unit tests (game engine, dice physics & update evaluator)
./gradlew :app:testDebugUnitTest --no-daemon

# Build debug APK (output: app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug --no-daemon

# Run Firestore Security Rules tests (requires Node.js 22 + Firebase CLI)
firebase emulators:exec --only firestore --project demo-no-project \
  "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"
```

### Firebase & CI Setup
For Google Sign-In SHA-1/SHA-256 fingerprints, GitHub Actions secrets (`DEBUG_KEYSTORE_BASE64`, `GOOGLE_SERVICES_JSON`), and Firestore rules deployment, see **[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md)**.

---

## 🔒 Security & Privacy

- **Zero-trust Firestore rules** — User emails stay private in `/users/{uid}` (owner or verified admin only).
- **Email-free Leaderboard** — Public rankings read from `/leaderboard/{uid}` with strict schema validation blocking any `email` field.
- **Google Sign-In via Credential Manager** — No anonymous login or hardcoded passwords.
- **Safe APK Updates** — HTTPS-only URL validation, private/loopback host blocking, redirect re-validation, package-name verification, and scoped `FileProvider` URIs using Android's official package installer.

---

## 🖼️ Atmosphere Preview

<div align="center">
  <img src="docs/images/table-backdrop.jpg" alt="Candlelit Dark Walnut Table Backdrop" width="100%" />
</div>

---

## 👨‍💻 Developer

**Developed by ~Unknown**

- Current Release: **`v1.2.0` (Build `12`)** — see [CHANGELOG.md](CHANGELOG.md)
- Issues & Ideas: Use the organized templates in [`.github/ISSUE_TEMPLATE/`](.github/ISSUE_TEMPLATE/)
