## Summary
Describe what this PR changes and why.

## Checklist
- [ ] `./gradlew :app:testDebugUnitTest --no-daemon` passes locally
- [ ] No hardcoded secrets, API keys, or private credentials added
- [ ] `applicationId`, `signingConfigs`, and `firestore_database_id` remain unchanged
- [ ] If releasing a new APK, bumped `versionCode` and `versionName` in `app/build.gradle.kts` and updated `CHANGELOG.md`
- [ ] Firestore Security Rules changes (if any) tested via `firestore.test.js`
