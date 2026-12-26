# Firebase Remote Config — In-App Update & Maintenance Guide

Ludo Premium uses **Firebase Remote Config** on your existing Firebase project (`gen-lang-client-0378064067`) to deliver optional updates, mandatory force updates, and maintenance mode without requiring a Play Store listing.

## Current Baseline Version

| Setting | Value | Location |
| :--- | :--- | :--- |
| `applicationId` | `com.aistudio.ludo3d.kvrtxm` | `app/build.gradle.kts` |
| `versionName` | `1.2.0` | `app/build.gradle.kts` |
| `versionCode` | `12` | `app/build.gradle.kts` |

> **Rule:** Always increment `versionCode` as an integer for every release (`12` → `13` → `14`, etc.). Never trigger an update when the installed `versionCode` is equal to or greater than `latest_version_code` (and `minimum_version_code`).

---

## 1. Remote Config Parameters (Firebase Console)

Go to **Firebase Console → Remote Config** and create these parameters:

| Parameter Key | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `latest_version_code` | Number | `12` | Latest published integer `versionCode`. |
| `latest_version_name` | String | `1.2.0` | Semantic version displayed in the popup (e.g., `1.3.0`). |
| `minimum_version_code` | Number | `12` | Users below this code are forced to update even if `force_update` is `false`. |
| `update_title` | String | `New Update Available!` | Dialog heading. |
| `update_message` | String | `A new version of Ludo is available.` | Release notes / message shown to players. |
| `download_url` | String | *(empty)* | **HTTPS** direct link to the signed `.apk` (e.g., GitHub Releases asset URL). |
| `force_update` | Boolean | `false` | If `true` and an update is available, blocks gameplay until updated. |
| `maintenance_mode` | Boolean | `false` | If `true`, displays a full-screen maintenance wall across the whole app. |
| `maintenance_message` | String | `We're currently improving the game.` | Message shown on the maintenance screen. |

Click **Publish changes** after editing any parameter.

---

## 2. How to Publish a New Update

1. **Bump versions in `app/build.gradle.kts`:**
   ```kotlin
   versionCode = 13
   versionName = "1.3.0"
   ```
2. **Build the APK** using the **same signing key** (`debug.keystore` for debug builds or your release keystore for release builds — Android requires matching signatures to upgrade in place).
3. **Host the APK over HTTPS** — for example, create a GitHub Release (e.g. `v1.3.0`), upload `LudoPremium-v1.3.0.apk`, and copy the direct download asset URL:
   ```text
   https://github.com/<owner>/<repo>/releases/download/v1.3.0/LudoPremium-v1.3.0.apk
   ```
4. **Update Firebase Remote Config:**
   - `latest_version_code` → `13`
   - `latest_version_name` → `1.3.0`
   - `download_url` → your HTTPS APK link
   - `update_title` → `Ludo Premium v1.3.0 Is Live!`
   - `update_message` → short list of new features & fixes
   - `force_update` → `false` (optional) or `true` (mandatory)
   - `minimum_version_code` → `12` (optional for `v1.2.0` users) or `13` (required for everyone)
5. Click **Publish changes**.

> Debug builds use `minimumFetchIntervalInSeconds = 0` for instant testing; release builds cache for **1 hour** (`3600s`).

---

## 3. How to Test Each Scenario

On an installed **`1.2.0` (Build `12`)** APK:

1. **No Update (baseline):**
   - `latest_version_code = 12`, `minimum_version_code = 12`, `force_update = false`, `maintenance_mode = false`.
   - Launch app → goes straight to sign-in / lobby with no popup (even if `force_update = true`, because installed `12 >= 12`).
2. **Optional Update:**
   - Set `latest_version_code = 13`, `latest_version_name = 1.3.0`, `minimum_version_code = 12`, `force_update = false`, valid HTTPS `download_url`.
   - Launch app → shows **Update Available** popup with **Update Now** and **Later**.
   - Tap **Later** → dismissed for the rest of the current session.
3. **Mandatory Update (two ways):**
   - **Option A:** `latest_version_code = 13`, `force_update = true`.
   - **Option B:** `minimum_version_code = 13`, `force_update = false`.
   - Launch app → gameplay is hidden, back button is blocked, no **Later** button is shown.
4. **Maintenance Mode:**
   - Set `maintenance_mode = true`, custom `maintenance_message`.
   - Launch app → shows full-screen **Under Maintenance** screen; tap **Check Again** after setting `maintenance_mode = false` to re-enter the game.
5. **APK Download & Install Flow:**
   - Tap **Update Now** → shows live download progress → checks **Install unknown apps** permission on Android 8.0+ (prompts **Allow & Continue** if disabled) → launches Android's official package installer via `FileProvider`.
