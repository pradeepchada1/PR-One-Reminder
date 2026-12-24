# One Reminder
**Never miss what matters.**

One Reminder is a standalone, offline-first Android app for schedules, reminders, tasks, trips and alarms. It is separate from Fin UniQ and uses its own application ID, local database, assets and backup format.

## Official brand
- App name: One Reminder
- Logo: Calendar + Clock
- Palette: Sky Blue + White

## Android project
- Native Kotlin + Jetpack Compose
- Permanent application ID and namespace: `com.pronereminder.app`
- Minimum Android: API 23
- Target Android: API 36
- Compile SDK: 36
- Local Room database: `one_reminder.db`
- AlarmManager scheduling with reboot, time and timezone recovery
- Notification channel: One Reminder alerts

## Current implemented features
- Agenda-first Home dashboard and monthly Calendar
- Create, edit, reschedule, pause, resume, complete and delete schedules
- Reminder, Task and Trip entry types
- Quick Add with a review-before-save step and optional Android speech recognition
- Recurrence intervals, weekdays, selected weekdays, monthly/yearly date clamping, optional end dates and occurrence limits
- Notifications with completion actions and full-screen alarm experience
- Alarm snooze, dismiss, custom sound selection, vibration and volume settings
- Exact alarm scheduling when Android permission is available, with an inexact fallback
- Recovery after device reboot, time change and timezone change
- Completed and overdue history, search, and alarm list
- Trip planner details, itinerary, packing checklist, expenses and map links
- User-initiated JSON export/import through Android's system document picker
- No account, cloud sync, advertising, analytics or app-operated backend
- Android automatic backup disabled

Voice recognition may use an on-device Android service when available. Otherwise, the selected Android speech provider may process audio under its own privacy terms. See the privacy policy for details.

## Privacy policy
- Public policy URL: https://pradeepchada1.github.io/PR-One-Reminder/privacy-policy.html
- Source: `docs/privacy-policy.html`
- The policy is linked from Settings in the app.
- Support: prmakers1@gmail.com

## Build locally
Open the repository in Android Studio with JDK 17. Sync Gradle and run the `app` configuration on a device. The CI workflow currently uses Gradle 8.11.1, Android Gradle Plugin 8.10.1, Kotlin 2.0.21 and compile SDK 36.

## CI workflows
- **Android build** runs unit tests and assembles a debug APK on pushes and pull requests to `main`.
- **Deploy privacy policy to GitHub Pages** publishes the `docs/` directory.
- **Signed Android App Bundle** is manually triggered from GitHub Actions after upload-signing secrets have been configured.

## Preparing a signed Play release

The release workflow expects these GitHub Actions repository secrets:

1. `ANDROID_UPLOAD_KEYSTORE_BASE64` — base64-encoded private upload keystore file.
2. `ANDROID_UPLOAD_STORE_PASSWORD` — keystore password.
3. `ANDROID_UPLOAD_KEY_ALIAS` — upload-key alias.
4. `ANDROID_UPLOAD_KEY_PASSWORD` — upload-key password.

Create and securely back up the upload key before configuring these secrets. Never commit the keystore, passwords, or signing files to this repository. Keep the same upload key for future updates, unless you deliberately use Google Play App Signing key reset procedures.

After adding all four secrets, run **Actions → Signed Android App Bundle → Run workflow**. The workflow runs unit tests, creates a signed `app-release.aab`, and uploads it as the `One-Reminder-release-aab` artifact.

The current app version is `1.0.1` / versionCode `2`. Increase versionCode for each subsequent Play upload; do not reuse a previously uploaded version code.

## Before submitting in Google Play Console
- Open and verify the public privacy policy URL in a signed-out browser.
- Complete App access, Ads, Content rating, Target audience and Data safety declarations accurately.
- Disclose the optional Android speech-recognition provider behavior in Data safety where applicable.
- Review exact-alarm and full-screen-intent declarations against actual core app functionality and current Play Console prompts.
- Confirm store listing, screenshots, app icon, support contact and developer contact details.
- Install and test the signed release on physical devices, including notifications, exact/inexact alarm behavior, snooze, dismiss, recurrence, reboot recovery, permission denial, backup/restore and accessibility.
- Complete Play's pre-launch report and address blocking issues before production rollout.

## Reliability and privacy
Schedules are stored in the app's private local database. Android permissions, battery restrictions, OEM background limits, Do Not Disturb and device settings can affect alert delivery. The app does not claim to override silent mode or Do Not Disturb. JSON backups are user-managed files and may contain personal schedule details.
