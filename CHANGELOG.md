# Changelog

All notable changes to **Ludo Premium** are documented in this file.

## [1.2.0] — Build `12`

### Added
- **Firebase Remote Config In-App Update System** (`latest_version_code`, `latest_version_name`, `minimum_version_code`, `update_title`, `update_message`, `download_url`, `force_update`, `maintenance_mode`, `maintenance_message`).
- **Secure APK Downloader & Installer** with HTTPS validation, redirect checks, archive/package verification, live progress bar, unknown-app-sources permission guidance, and scoped `FileProvider` handoff to Android's official package installer.
- **Maintenance Mode Screen** blocking gameplay until disabled remotely.
- **3-Player Matches** (online & offline Solo vs 2 CPU / Pass & Play).
- **Pooled Online Entry Stakes** (`Free`, `500`, `5,000`, `10,000`, `25,000`, `50,000` Gold Coins) awarded to the winner across human players; offline matches stay free.
- **Royal Leaderboard** ranked by Coins, Wins, ELO, and Captures/Kills via email-free `/leaderboard/{uid}` documents.
- **Classic & Quick Modes**, **Stacked 6s** (choose which banked die value to move), and customizable **Room Rules Dialog**.
- **Gold Coins Economy**, Daily Bonus claim, and **Admin Console** (Players, Tables, Economy tabs).
- **Upgraded 3D Dice Physics** (multi-pass 8-corner solver, velocity-based restitution, wall ricochet with spin, ivory clack audio) and expanded **3D Character Customization**.
- Organized GitHub repository layout (`docs/`, `docs/images/`, issue/PR templates).

### Changed
- Renamed app to **Ludo Premium** with custom adaptive launcher icon across all densities.
- Bumped Android `versionCode` to **`12`** (`versionName = "1.2.0"`).
- Replaced all user-facing non-human labels with **CPU** / **Offline**.
