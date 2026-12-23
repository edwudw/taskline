# TaskLine

A native Android reminder app built with Kotlin and Jetpack Compose, inspired by Google Tasks. Type an entire reminder in one line and TaskLine automatically extracts the date, time, and recurrence.

Example:
> `"buy gift for mum tomorrow 7am"` → **Buy gift for mum** · *Tomorrow, 7:00 AM*

## Features

- **Natural Language Date/Time Parsing (`NaturalDateParser`)** — Runs completely on-device with no internet required:
  - Relative days & weekdays: `today`, `tomorrow`/`tmrw`, `tonight`, `day after tomorrow`, `next week`, `this weekend`, `next Friday`
  - Relative durations: `in 30 mins`, `in 1 hour 30 mins`, `in half an hour`, `in 2 days`
  - Explicit dates: `2027-03-10`, `Jan 15`, `15th Jan`, `25/12`, `1st of next month` (respects device locale for `DD/MM` vs `MM/DD`)
  - Times: `7am`, `2:30pm`, `14:30`, `at 5`, `noon`, `morning`, `afternoon`, `eod`, `evening`, `night`, `midnight`
  - Recurrence: `every weekday`, `every monday`, `every 3 days`, `daily`, `weekly`, `monthly`, `yearly`
- **Live Inline Highlighting** — Detected date/time phrases are highlighted in the input bar with a preview chip you can tap to adjust or clear.
- **Google Tasks-Style UI** — Starred tab, custom lists, grouped sections (*Overdue*, *Today*, *Tomorrow*, *Upcoming*, *No date*), collapsible *Completed* section, search, swipe-to-delete with Undo, and Material 3 light/dark themes.
- **Reliable Local Reminders** — SQLite persistence with `AlarmManager` notifications featuring **Done**, **Snooze 15m**, and **1 hr** actions, plus automatic rescheduling on device reboot.

## Building

Requires JDK 17+, Android SDK 35, and Gradle 8.8+.

```bash
gradle testDebugUnitTest assembleRelease
```

The release build uses `keystore/taskline-release.jks` if present (otherwise falls back to the debug signing config).
