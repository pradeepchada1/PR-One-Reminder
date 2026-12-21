# One Reminder
**Never miss what matters.**

One Reminder is a standalone, offline-first Android app for schedules, reminders, tasks and alarms. It is separate from Fin UniQ and uses its own application ID, local database, assets and backup namespace.

## Brand
- Official logo: Calendar + Clock
- Palette: Sky Blue + White
- App name: One Reminder

## Android project
- Native Kotlin + Jetpack Compose
- Application ID: `com.proneminder.app`
- Minimum Android: API 23
- Local Room database: `one_reminder.db`
- AlarmManager scheduling and reboot/time-change restoration
- Notification channel: One Reminder alerts

## Build
Open the repository in Android Studio with JDK 17. Sync Gradle, then run the `app` configuration on an Android device. The project uses Android Gradle Plugin 8.10.1 and compile SDK 36.

## Implemented in this first source drop
- Sky Blue + White branding and Calendar + Clock vector launcher mark
- Agenda-first Home dashboard and bottom navigation
- Local Room persistence for reminders
- Schedule creation with date, time, category, repeat selection, lead-time alert and optional alarm flag
- Completion and deletion actions
- AlarmManager exact-alarm scheduling where permission is available, with an inexact fallback
- Notification channel and reboot/time/timezone rescheduling receiver
- No login, account, cloud service or network permission

## Important current limitations
This is the initial Android source foundation, not a release-ready build. Repeat rules are currently stored as schedule metadata but do not yet generate a complete recurring series. Calendar month grid, voice-to-text/Smart Quick Add parsing, task-specific workflow, snooze/full-screen ringing UX, missed/completed history, and JSON export/import are not yet complete. These are the next implementation milestones and must be tested on physical Android devices before release.

Android exact-alarm and notification permissions are controlled by the OS. Battery optimization, OEM background limits, Do Not Disturb and device settings can affect delivery. One Reminder does not claim to override silent mode or Do Not Disturb.

## Privacy
Core data is stored locally on the device. No login or cloud sync is required. A documented export/import backup flow is still pending.
