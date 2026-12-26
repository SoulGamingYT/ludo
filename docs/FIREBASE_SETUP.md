# Firebase & GitHub CI Setup Guide

This guide covers connecting **Ludo Premium** to Firebase Auth (Google Sign-In), Cloud Firestore, and GitHub Actions APK builds.

## 1. Existing Project Details

- **Package Name (`applicationId`):** `com.aistudio.ludo3d.kvrtxm`
- **Firebase Project ID:** `gen-lang-client-0378064067`
- **Firestore Database ID:** `ai-studio-android-ludo3d-787ed9bf-07e8-49a1-a24e-c3d799444c2a`
- **Admin Email:** configured in `firestore.rules` and `AdminConfig.ADMIN_EMAIL`

## 2. Google Sign-In Fingerprints (SHA-1 & SHA-256)

Add the signing certificate fingerprints of your APK to **Firebase Console → Project Settings → Your Android App (`com.aistudio.ludo3d.kvrtxm`)**.

- As long as your GitHub Actions workflow restores the **same** keystore via `DEBUG_KEYSTORE_BASE64` (or a persistent `debug.keystore`), your **SHA-1 and SHA-256 stay identical** across builds — you do **not** need to update Firebase every time you build an APK.
- If a build runs without a saved keystore, CI generates a random one and prints a warning; save the uploaded `debug-keystore-base64` artifact into the GitHub Secret **`DEBUG_KEYSTORE_BASE64`** once so future builds keep the exact same fingerprint.

## 3. GitHub Secrets

Configure these under **GitHub Repo → Settings → Secrets and variables → Actions**:

| Secret Name | Purpose |
| :--- | :--- |
| `DEBUG_KEYSTORE_BASE64` | Base64-encoded `debug.keystore` so every CI APK keeps the same signing signature (required for in-place updates and Google Sign-In). |
| `GOOGLE_SERVICES_JSON` | Optional fallback if `app/google-services.json` is not committed to the repository. |

## 4. Firestore Security Rules

- Rules live in `firestore.rules` and are verified automatically in CI using the Firebase Emulator (`firestore.test.js`).
- `/users/{uid}` stores private account data including email (owner or verified admin only).
- `/leaderboard/{uid}` stores **email-free** public stats for the Royal Leaderboard.
- `/matches/{matchId}` supports 2P, 3P, and 4P matches with stakes up to `50,000` Gold Coins.
