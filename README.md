# One Reminder
**Never miss what matters.**

One Reminder is a standalone, offline-first Android app for schedules, reminders and alarms. It is separate from Fin UniQ and uses its own application ID, local database, assets and backup format.

## Official brand
- Logo: Calendar + Clock
- Palette: Sky Blue + White
- App name: One Reminder

## Android project
- Native Kotlin + Jetpack Compose
- Permanent application ID and namespace: `com.pronereminder.app`
- Minimum Android: API 23
- Target Android: API 36 (Android 16) for current Google Play submission requirements
- Compile SDK: 36
- Local Room database: `one_reminder.db`
- AlarmManager scheduling and reboot/time/timezone restoration receiver
- Notification channel: One Reminder alerts

## Included in this source milestone
- Native agenda-first Home dashboard and monthly Calendar grid
- Sky Blue + White branding and Calendar + Clock launcher vector
- Local Room storage for schedules
- Create schedule form with date, time, category, repeat choice, advance alert and alarm toggle
- Smart Quick Add with a review-before-save preview
- Android speech recognition entry for Quick Add (availability depends on device speech services and installed language support)
- Daily, weekdays, weekly, monthly and yearly repeat advancement when an occurrence is marked complete
- Reminder notifications and full-screen ringing alarm activity with 5/10/15-minute snooze and dismiss
- AlarmManager exact scheduling when permitted, with an inexact fallback
- Reboot/time/timezone restoration for future pending alarms
- Local JSON export/import through Android document picker
- No login, cloud sync, Android automatic cloud backup or app network permission
- Local reminder data stays on-device; users can export/import a JSON backup explicitly through the system document picker

## Privacy policy
- Public policy page: https://pradeepchada1.github.io/PR-One-Reminder/privacy-policy.html
- The policy is maintained in `docs/privacy-policy.html` and linked from the app's Settings screen.
- GitHub Pages must be enabled once in repository Settings → Pages with **GitHub Actions** as the deployment source. The `Deploy privacy policy to GitHub Pages` workflow publishes updates from `docs/`.
- Support contact: prmakers1@gmail.com

## Build
Open the repository in Android Studio with JDK 17. Sync Gradle and run the `app` configuration on an Android device. Android Gradle Plugin 8.10.1, Kotlin 2.0.21 and compile SDK 36 are configured.

## New in the current development milestone
- Room schema v2 migration adds distinct Reminder/Task entry types and recurrence metadata without discarding existing local records
- Dedicated Tasks screen and Completed & Missed history screen
- One-time pending reminders are marked Overdue on app launch
- Recurrence engine and schedule form support intervals, weekdays, selected weekdays, monthly/yearly date clamping, optional end dates and occurrence limits
- JSON backup now preserves the new task and recurrence fields

## Remaining before a public release
- Add schedule editing and rescheduling controls
- Add UI controls for recurrence interval, selected weekdays, end date and repeat count
- Improve natural-language parsing and date/time ambiguity confirmation
- Add editable schedules, rescheduling and richer reminder actions
- Add custom alarm sound/vibration/volume controls and a permission education screen
- Test notification, alarm, reboot, time-change and battery behavior across physical Android devices
- Add Gradle wrapper, automated tests, accessibility review and release signing configuration
- Complete Play Console app-content, Data safety, privacy-policy, exact-alarm and full-screen-intent declarations as applicable
- Produce and verify a signed Android App Bundle (AAB) and complete pre-launch testing

## Reliability and privacy
Core data is stored locally. Android exact-alarm and notification permissions are controlled by the OS. Battery optimization, OEM background limits, Do Not Disturb and device settings can affect delivery. The app does not claim to override silent mode or Do Not Disturb. JSON backup files are user-managed through Android's document picker.
