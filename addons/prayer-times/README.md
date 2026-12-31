# Prayer Times

Today's five prayer times and sunrise for one city, full screen on the TV. On the left: the city, today's Gregorian
and Hijri dates, a gold ring that fills up to the next prayer with its time and a countdown, and a hadith about prayer
(one a day, in Arabic, Bangla, Urdu, Indonesian, Turkish or French when the TV is set to that language). On the right:
the six times with their Arabic names, the next one in gold and the ones gone dimmed; with a masjid timetable each
row shows its iqamah. For the
[Clean Your TV](../../README.md) launcher it declares a [module card](../../docs/modules.md), so once you answer
**Show card** its tile reads "Prayer Times" with a green glow; on any other Android TV home it is an ordinary app.

![The prayer times page](screenshot.jpg)

- **Data** comes from [Aladhan](https://aladhan.com/), which needs no account or key. Without the internet the TV
  works the times out itself (`PrayerCalc.java`, the same method, within a minute of Aladhan's).
- **The city** is picked on the TV: the first time the page opens it asks for it (type with the remote's
  keyboard or voice, pick from the matches, from Open-Meteo's geocoding, no key). There is no built-in city, so
  nothing is scheduled until one is picked. Dhaka and Chittagong, or Toronto and Montreal, get their own times
  and weather: the times are calculated from the city's coordinates.
- **Settings on the TV** (the **Settings** button at the top right, or **Menu**):

  | Setting | Choices | Starts at |
  |---|---|---|
  | Your city | any city or town | asked on first start |
  | Prayer times follow | Picked for your city, or one of Aladhan's [methods](https://aladhan.com/calculation-methods) | Picked for your city: its country's (Karachi for Bangladesh, Pakistan and India; ISNA for the US and Canada; Umm al-Qura for Saudi Arabia; Kemenag for Indonesia; Diyanet for Turkey; ... the Muslim World League elsewhere) |
  | Hadith language | Same as the TV, English, Bangla, Urdu, Arabic, Indonesian, Turkish, French | The one picked in the setup, else the TV's. A change also redraws the hadith pictures on the Muslim TV home screen |
  | Azan voices | A screen of its own: the prayers on the left (Fajr, Dhuhr to Isha, each prayer on its own), the voices on the right. OK on a voice plays it, OK again chooses it; Left goes back to the prayers. The azan volume is at the bottom (Left and Right, in tens) | The sound set up with the app, `azan_volume` |
  | Test the azan in 1 minute | Plays the azan a minute later, to check it over other apps | |

  The Asr school is not asked: it goes with the rules picked (Karachi's is the Hanafi Asr; "picked for your city"
  brings the Hanafi Asr in South Asia, Turkey and Central Asia; any other method the standard Asr). The azan delay,
  the iqamah and a Jumu'ah time are not on the TV: a build can set them in `config.xml` (below). With an iqamah set,
  each card shows it and the home screen's line says "Pray Maghrib now" from the iqamah.
  If the TV's time zone is not the city's, the page says so: set the TV's time zone in its Settings.
- **Starting values for a build** are in `app/src/main/res/values/config.xml`: a starting city (`latitude`,
  `longitude`, `place`, `country`), `method` and `school` (`auto` or a number), `azan_delay_minutes`,
  `iqamah_after_minutes` and `jumuah_minutes`. All are empty, `auto` or off in this copy.
- **Reminders switch**: In `app/src/main/res/values/config.xml`, `reminders` controls whether to schedule
  on-screen alert cards and notifications when a prayer time arrives. It is `false` (off) by default. When
  enabled (`true`), an unobtrusive, frameless compact card appears at the top-right corner of the screen
  displaying the prayer name, time, and city, accompanied by a single notification chime.
  It dismisses automatically after 10 seconds or immediately on any remote button press.
- It reads Aladhan when the page opens and again after midnight. The countdown updates every minute.
  Offline, the TV calculates the day's times itself and the status line says "Calculated on this TV"; the azan
  still plays. The Hijri date then comes from Android's own Umm al-Qura calendar.
- **On the page:** two buttons at the top right, **Settings** and **Test azan** (plays or stops the azan, to try it). Menu, or Left from the Settings button, also opens the settings.
- 24-hour times, localized prayer names and strings for English, Indonesian (`values-in`), and Arabic (`values-ar`).

## Azan

With `azan` set to `true` in `config.xml` (it is, along with `reminders`), the azan plays at each of the five prayers,
but **only while the TV is on**: in standby nothing plays and the TV is not woken (`azan_only_when_screen_on`).
Whatever is playing (Netflix, YouTube, live TV) pauses or goes quiet for the azan and resumes after it.

With `azan_mandatory` (`true` in this copy) a centred box shows the prayer and its time, and the picture behind it is
blurred (where the TV allows window blur; otherwise it is dimmed). The volume keys change the volume, Left and Right skip
15 seconds, and any other button on the remote, Back and Home included, stops the azan. Buttons pressed before the box has
been up for a second are ignored, so a press meant for the film doesn't stop it. Another app can't take the sound from it.
Switching the TV off stops it too. With `azan_mandatory` `false`, a small card shows in the corner instead, with the same
buttons, and another app may take the sound.

On the Prayer Times page, **OK** plays it now, to try the sound and the volume (`azan_volume` in `config.xml` is the
starting value, 0 to 100, relative to the TV volume; the slider on the Azan voices screen changes it); OK again stops
this test.

No recording is bundled (rights). Supply your own MP3, M4A or OGG, named by prayer; a prayer without its own file uses
`azan`, and with no file at all the TV's notification sound plays:

| File | Used for |
|---|---|
| `azan_fajr.mp3` | Fajr |
| `azan_dhuhr.mp3`, `azan_asr.mp3`, `azan_maghrib.mp3`, `azan_isha.mp3` | That prayer |
| `azan.mp3` | Every prayer without its own file |

Put them either in `app/src/main/res/raw/` before building (they become part of the APK), or on the TV without
rebuilding, in `/sdcard/Android/data/com.majnioui.tv.prayer/files/` (a file there wins over the built-in one).

## Masjid timetable (optional)

A masjid that publishes its timetable as JSON in the format `Masjid.java` describes (as MCC Masjid in Toronto
does at `mccmasjid.ca/api/content`) can drive the azan: set `masjid_timetable_url` and `masjid_name` in
`config.xml` before building. The azan then plays at the masjid's own adhan times (its iqamah minus its
`adhanBeforeIqamah` minutes; Maghrib's at sunset; on Fridays at the Jumu'ah khutbah), each card shows the
iqamah, and the build's azan delay, iqamah and Jumu'ah values are not used. The timetable is read at most once a
day and kept on the TV. Empty in this copy: calculated times and the TV's settings.

## Home screen line

With `home_line` on and the launcher's `game_day` key set to `com.majnioui.tv.prayer` (in
`launcher/app/src/main/res/values/config.xml` or a theme), the Clean Your TV home screen shows one line under its
clock, and it walks through each prayer in turn:

| When | It reads |
|---|---|
| Until the azan | "DHUHR 12:20 PM", the weather, "Dhuhr in 5h 15m" |
| From the azan until the iqamah | "DHUHR 12:20 PM", the weather, "Iqamah 12:45 PM · in 25m" |
| From the iqamah, for `iqamah_live_minutes` (10) | "DHUHR · IQAMAH 12:45 PM", the weather, a pulsing "● Pray Dhuhr now" |
| Then | the next prayer: "ASR 3:10 PM", the weather, "Asr in 2h 15m" (after Isha, tomorrow's Fajr) |

Without an iqamah, "Pray Dhuhr now" starts at the azan. Sunrise is skipped. Under it, the new Home's line of the
five prayers lights the same prayer. The provider behind it is
exported without a permission and holds only prayer names and times, and the hadith language (which the setup apps read,
so an update keeps it).

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Aladhan: today's times for the chosen city's coordinates; Open-Meteo: the city search, and the current weather for the home screen's prayer line (every 15 minutes while Home is on screen, from the same model as the Weather add-on). |
| `com.gathin.tvhome.permission.WRITE_WALLPAPERS` | Redraws the hadith pictures on the Muslim TV home screen when the hadith language changes. The home screen gives it only to apps signed with its own key. |
| `SCHEDULE_EXACT_ALARM` | Exact alarm scheduling for prayer time reminders. |
| `RECEIVE_BOOT_COMPLETED` | Reschedules prayer alarms automatically when the TV boots. |
| `WAKE_LOCK` | Briefly wakes the screen to deliver the on-screen alert card. |
| `SYSTEM_ALERT_WINDOW` | Displays the unobtrusive top-right alert card over other apps and video playback on Android 10+. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Plays the azan to the end after the alarm, as a foreground service (with a Stop button unless `azan_mandatory`). |
| `POST_NOTIFICATIONS` | The prayer notification and the azan's Stop button (Android 13+; grant with `pm grant`). |

That is all. What is sent: to Aladhan, today's date, the chosen city's latitude and longitude, the method number and
the Asr school number; to Open-Meteo, the city name you type when choosing the city and, for the home line's weather, the city's latitude and longitude. No account, no telemetry, no ads, no location permission; the only background service is the azan player, while an azan plays. Backups are off.

## Build and install

JDK 17 and Android SDK platform 34 with build-tools 34.0.0, as for the launcher:

```bash
cd addons/prayer-times && ./gradlew assembleRelease
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/tv.py --push app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

If `reminders` is set to `true`, grant the overlay permission so the on-screen alert card can display over playing video and other apps:

```bash
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/tv.py 'appops set com.majnioui.tv.prayer SYSTEM_ALERT_WINDOW allow'
```

On Android 14+ (API 34), exact alarms are off by default. The add-on safely falls back to `setAndAllowWhileIdle`, or exact timing can be explicitly granted via:

```bash
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/tv.py 'appops set com.majnioui.tv.prayer SCHEDULE_EXACT_ALARM allow'
```

> **Note:** Force-stopping the app (`am force-stop com.majnioui.tv.prayer`) removes all pending alarms scheduled in Android's `AlarmManager`. When testing real alarms, do not force-stop the app.

Press Home: the launcher asks once whether to show the card. Change the answer later by holding OK on
Settings, then Module cards.

The release build is signed with the debug key so it installs over ADB like the launcher. Sign your own builds
with your own key if you hand them out; the launcher pins its Show answer to the signing key.

## Credits

Prayer icons: [Lucide](https://lucide.dev) (ISC) and [Feather](https://feathericons.com) (MIT). Font: Outfit
(SIL Open Font License, `FONT-LICENSE-OFL.txt`).

## Tested on

- Xiaomi TV (MiTV-MOOR2), Google TV 11, RTM5.220609.003: the page, the countdown, the card prompt and the card shown in the launcher's dock.
- TCL 43A50 (Smart TV Pro), Android 11 (build RP1A.200622.001): background prayer alarms, top-right unobtrusive alert card over active apps and home screen, and auto-dismiss after 10 seconds.

## Maintainer

[@majnioui](https://github.com/majnioui)
