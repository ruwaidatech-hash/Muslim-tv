# Muslim TV: set it up on your Android TV or Google TV

What this sets up:

| | What you get |
|---|---|
| Clean home screen | The TV maker's and Google's ads, promos and tracking switched off (disabled, not deleted, so you can undo it), and a simple home screen: clock, date, your apps along the bottom, rotating wallpapers. |
| Prayer line on Home | Under the clock: the **coming prayer and its azan time** (e.g. **"DHUHR 12:20 PM"**), **today's weather** under it, and a countdown (**"Dhuhr in 5h 15m"**, then from the azan **"Iqamah 12:45 PM · in 25m"** if you set an iqamah). At the iqamah it says **"DHUHR · IQAMAH 12:45 PM"** and a gently pulsing **"● Pray Dhuhr now"** for 10 minutes, then moves on to the next prayer. |
| Prayer Times | **Your city's times**, calculated by the [Aladhan](https://aladhan.com) service, or by the TV itself when the internet is down. You pick the city on the TV the first time. The calculation method and the Asr time follow your country (Karachi with Hanafi Asr in Bangladesh, Pakistan and India, ISNA in North America, Umm al-Qura in Saudi Arabia, and so on), and you can change both on the TV. |
| Azan | Plays at each prayer **only while the TV is on**. Whatever is playing pauses behind a blurred background and a clean box showing the prayer and its time. Volume buttons change the sound, ◀ ▶ skip 15 seconds and any other button stops it; when it ends you are back where you were. **Choose the voice on the TV:** in Prayer Times choose the Settings button (top right), then Azan voices: one for Fajr, one for Dhuhr to Isha, or each prayer on its own. OK on a voice plays it, OK again chooses it, and the azan volume is at the bottom. 4 Fajr voices, the regular azan, 17 Sunni and 12 Shia voices. |
| Hadith wallpapers | 81 short hadith from Bukhari, Muslim, Tirmidhi, Abu Dawud and Ibn Majah, **in Arabic with the meaning in your TV's language** (Bangla, Urdu, Indonesian, Turkish, French or English), drawn over Islamic patterns. Each shows once before any comes back. |
| Calendar (optional) | A whole month: each day with its Hijri date, the Islamic days in green, Ramadan shaded, and your country's public holidays in blue (press Up to choose: Canada, Ontario, US, UK, France, Germany, Italy, Spain, Netherlands, Belgium, Sweden, Austria, Australia, Japan, South Korea, China, Bangladesh, Pakistan, India). Left and Right change the month. |
| Weather | Your city now and the next days. |
| Your screensaver | Left as it is, if you keep it on in your list (step 4). |

You need:

- An **Android TV or Google TV** (Sony, TCL, Hisense, Xiaomi, Philips, Walton and many more) with Android 8 or newer.
  Samsung (Tizen), LG (webOS), Roku and VIDAA TVs are not Android: this does not work on them.
- A computer (Windows, Mac or Linux) on the **same Wi-Fi** as the TV. Nothing gets plugged into the TV.
- About an hour the first time, mostly waiting for builds.

**On Windows there is an easier way:** download **MuslimTV-Setup-v….zip** from the
[latest release](https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest), unzip it and double-click
**Muslim TV Setup.exe**. No Git, Java or Android tools needed, and no terminal. The rest of this guide is for setting it
up from the source, on any computer.

This project is built on [CleanYourTV](https://github.com/Gathin23/cleanyourtv). Its `README.md`, `PROMPT.md` and
`docs/` explain the clean-up part in more detail.

---

## The quick way: one command

Do these first: **step 1** (the tools), the two commands at the top of **step 2** (`git clone` and `cd muslim-tv`),
**step 3** items 1 to 3 (USB debugging on, the TV's address written down) and, if you have them, your azan
recordings (**step 5**). Then, in Git Bash (Windows) or a terminal (Mac, Linux), run:

```bash
muslim-tv/setup.sh
```

It asks a few questions first and **changes nothing on the TV until you answer yes**:

1. The TV's address. The first time, the TV asks **"Allow USB debugging?"**: tick **Always allow from this computer** and press **OK**.
2. Your TV's list. It reads the TV's brand and model and suggests the closest tested lists from `examples/`; pick one by its number, or type other words to search.
3. Which of that list's apps your family uses (a streaming app, the screensaver, Play Games): type their numbers and they stay on.
4. On a Google TV, whether to set it up the Google TV way (recommended: the remote's app buttons keep working).
5. Your city, for example *Dhanmondi*: pick it from the matches, so Prayer Times shows its times straight away. Type `-` to pick it on the TV instead.
6. The language under the Arabic on the hadith pictures (Bangla, Urdu, Indonesian, Turkish, French, English or Arabic alone). It suggests the TV's language.
7. Whether your Hijri date is usually a day behind Saudi Arabia's, and whether you want the Calendar card.
8. Which Fajr azan voice you want (unless you put your own `azan_fajr.mp3` in `muslim-tv/azan/`).

Then it shows what it will do and asks **Go ahead?**. After your yes it saves a backup of the TV's app list and
settings in `backup/`, and does steps 4, 6, 7 and 8 below by itself: switches off the apps you don't use (disabled,
never deleted), builds and installs the clean home screen (10 to 15 minutes the first time), installs Prayer
Times, Calendar and Weather, and sends the hadith wallpapers. At the end it tells you what to press on the TV and
walks you through closing ADB (step 9).

- **If it stops on a problem**, it says what went wrong. Fix it and run `muslim-tv/setup.sh` again: it offers your
  answers from last time and goes on from the step that stopped.
- **It keeps two files on your computer** (git ignores them): `muslim-tv/setup-answers.txt` (your answers) and
  `muslim-tv/my-tv-list.txt` (your copy of the TV's list). Keep the list: going back needs it (see the end of this guide).
- **Test with the real remote** afterwards: Home, Back, the app buttons, holding volume up and down.

The steps below do the same thing by hand, one at a time, with more choices.

---

## Step 1. Install the tools on your computer (once)

1. **Git**: https://git-scm.com/downloads. On Windows this also installs **Git Bash**. Run every command below in Git Bash.
2. **Python 3**: https://www.python.org/downloads/. On Windows, tick **"Add Python to PATH"** in the installer.
3. **Android Studio**: https://developer.android.com/studio. Install it, open it once and finish the first-run wizard. Then go to **More Actions (or Settings) → SDK Manager**:
   - On **SDK Platforms**, tick **Android 14.0 ("UpsideDownCake") API 34**.
   - On **SDK Tools**, tick **Show Package Details**. Under **Android SDK Build-Tools**, tick **34.0.0**. Make sure **Android SDK Platform-Tools** is ticked.
   - Click **Apply**, wait for the download, then click **OK**.
4. Tell the build where Java and the SDK are. On Windows, from the project folder (step 2), run this in **every new Git Bash window**:

   ```bash
   source muslim-tv/pc-env.sh
   ```

   It finds a JDK 17 and the Android SDK and sets `JAVA_HOME` and `ANDROID_HOME`. If it can't find them, set them yourself, with your own paths, for example:

   ```bash
   export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
   ```

   ```bash
   export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
   ```

   On a Mac, use `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` and `export ANDROID_HOME="$HOME/Library/Android/sdk"`.

## Step 2. Put this project on your computer

```bash
git clone https://github.com/ruwaidatech-hash/Muslim-tv muslim-tv
```

```bash
cd muslim-tv
```

```bash
python -m venv tools/venv
```

```bash
tools/venv/Scripts/python.exe -m pip install -r tools/requirements.txt
```

On a Mac or Linux, use `python3 -m venv tools/venv` and then `tools/venv/bin/pip install -r tools/requirements.txt`. On those systems, write `tools/venv/bin/python` wherever this guide says `tools/venv/Scripts/python.exe`.

## Step 3. Turn on ADB debugging on the TV (over Wi-Fi)

1. On the TV, go to **Settings → System → About** (on some TVs **Settings → Device Preferences → About**). Scroll to **Android TV OS build** (or **Build**) and press **OK seven times**, until it says "You are now a developer".
2. Go back to **Developer options** and turn on **USB debugging**. If you also see a separate **Network debugging** or **ADB over network** switch, turn that on too.
3. Find the TV's IP address: **Settings → Network & Internet →** your Wi-Fi network. It shows something like `192.168.1.50`. Write it down.
4. In Git Bash, set the address for this window (use your TV's number):

   ```bash
   export TV_HOST=192.168.1.50
   ```

5. Test the connection:

   ```bash
   tools/venv/Scripts/python.exe -I tools/tv.py --probe
   ```

   The TV asks **"Allow USB debugging?"**. Tick **Always allow from this computer**, press **OK**, then run the command again. It should print your TV's model and Android version. If nothing answers on port 5555, see CleanYourTV's `docs/TROUBLESHOOTING.md`.

## Step 4. Clean up the TV and install the new home screen

This project's launcher already has the **prayer line under the clock** switched on (the `game_day` line in `launcher/app/src/main/res/values/config.xml`), so build the launcher **from this project**.

**Find your TV's list.** Look in `examples/` for your TV (for example `examples/sony-bravia-vu31/`, `examples/tcl-…`, `examples/hisense-…`). `examples/README.md` lists them all with the model names. Each folder has a `debloat.txt`: one preinstalled app per line that will be switched off (disabled, not deleted), and notes at the top for that TV. No folder for your exact model? Use the closest one from the same brand and Android version, or let an AI agent build the list with you (below).

**With an AI agent (easiest).** Open Claude Code, Codex or another coding agent in the `muslim-tv` folder, paste the whole of `PROMPT.md`, and add at the end:

> My TV is at 192.168.1.50 (change to yours). Don't change the game_day line in launcher/app/src/main/res/values/config.xml. Don't install add-ons; I'll run muslim-tv/install-addons.sh and muslim-tv/make-theme.sh myself after the launcher.

It backs up the TV, asks which apps your family uses (Netflix, YouTube, Assistant and so on), switches off only what you don't tick, installs the launcher, and checks each step with a screenshot.

**By hand**, from the `muslim-tv` folder:

1. Open your TV's list in Notepad, for example `examples/sony-bravia-vu31/debloat.txt` (use your folder). If you use an app that is on it (a streaming app, the screensaver `dreamx`, Play Games), put a `#` in front of its line. Save it. Read the notes at the top: some TVs need a step in a certain order.
2. Switch the preinstalled apps off (with your folder's list). The TV's own home screen stays on for now:

   ```bash
   tools/disable.sh examples/sony-bravia-vu31/debloat.txt
   ```

   If it refuses to switch something off, that's a safety check: stop and don't force it.
3. Build and install the clean home screen. The first build takes 10 to 15 minutes.
   - **Most TVs:**

     ```bash
     launcher/build-and-install.sh
     ```

   - **Google TV** (the home screen says "For you" and has a Google TV logo): Google TV's own home app is best left on in the background, where it keeps answering the remote's Netflix, YouTube and other app buttons, and a held volume key keeps ramping. The clean home screen steps in front of it:

     ```bash
     STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1 launcher/build-and-install.sh
     ```

     It ends with "Home stays com.google.android.apps.tv.launcherx …", which is expected. Keep the three settings in front whenever you run the script again. In step 8 add `KEEP_GOOGLE_HOME=1`.

**Test with the real remote** afterwards: Home, Back, the app buttons, holding volume up and down. A key sent from the computer doesn't prove a remote button works.

You can undo all of this at any time: see **Going back to the old setup** at the end.

## Step 5. Your azan recordings

**Fajr comes with three voices** in `muslim-tv/azan-voices/` (its `README.md` says who recited each). `setup.sh` asks
which one you want; the default is `fajr`. With the step-by-step guide, add `AZAN_FAJR_VOICE=fajr-mishary-alafasy`
(or another file name from that folder) in front of the command in step 6.

**The other four prayers** get the regular azan from the same folder (`AZAN_VOICE=regular`, the default), or one of
17 Sunni and 12 Shia voices that `setup.sh` lists. A Shia voice plays at Fajr too.

To use your own recordings instead, put them in `muslim-tv/azan/` (they stay on your computer; git ignores them).
A file of your own always wins over a voice:

| File name | Plays at |
|---|---|
| `azan.mp3` | every prayer without its own file |
| `azan_fajr.mp3` | Fajr only (a Fajr azan has "as-salatu khayrun min an-nawm") |

You can give any prayer its own file too: `azan_dhuhr.mp3`, `azan_asr.mp3`, `azan_maghrib.mp3` or `azan_isha.mp3`. Keep each file under about 5 MB. Without any file, the TV's notification sound plays instead.

## Step 6. Install Prayer Times, Calendar and Weather

```bash
muslim-tv/install-addons.sh
```

**Don't want the Calendar?** Run `CALENDAR=0 muslim-tv/install-addons.sh` instead. The script builds the three apps with your azan files inside Prayer Times, installs them, lets Prayer Times show its box over videos, ring on time and keep its alarms when the TV saves power, and opens Prayer Times once.

Then, on the TV:

1. **Prayer Times asks for your city.** Type it (for example *Dhanmondi*, *Chittagong*, *Lahore* or *Birmingham*) and choose it from the list. The times load for that place.
2. Press **Left** (or Menu) for **Settings**, if you want to change anything:

   | Setting | What it does |
   |---|---|
   | City | Pick another place. |
   | Calculation | **Automatic** follows your country. Or pick one: Karachi, ISNA, Muslim World League, Umm al-Qura, Egypt, Gulf, Kuwait, Qatar, Singapore, Turkey, Moonsighting Committee and more. Follow your local masjid. |
   | Asr | **Automatic**, **Standard** (Shafi'i, Maliki, Hanbali) or **Hanafi** (later). |
   | Azan delay | Play the azan a few minutes after the calculated time, as many masjids do. |
   | Iqamah | Minutes after the azan for the iqamah line on Home (Maghrib at most 5). **Off** hides it. |
   | Jumu'ah | On Fridays, use this time for Dhuhr. |

3. Choose **Test azan** (top right) to hear the azan now. Set a comfortable TV volume, then choose it again to stop it.
4. Press **Home**. The home screen asks about each new app: choose **Show card** for Prayer Times, Calendar and Weather, or **Keep hidden** for any you don't want on the bottom row.
5. Within a minute the **prayer line** appears under the clock.
6. Weather shows the city chosen during setup. If you skipped it there, open **Weather** once, type your city and pick it.

**The clock and time zone:** Prayer Times, the Calendar and the home clock all use the TV's time zone. Check **Settings → System → Date & time**. If it differs from your city's, Prayer Times shows a warning.

More options (azan volume, whether the azan is mandatory, the home line, a masjid's own timetable) are in `addons/prayer-times/README.md`. For the Calendar, `hijri_offset` in `addons/calendar/app/src/main/res/values/config.xml` moves the Hijri date to match your local moon sighting (`-1` is common in South Asia). Change a file, then run the install command again.

## Step 7. Hadith in your language

The hadith wallpapers show the **Arabic** with its **meaning in your TV's language**: step 8 reads the TV's language and picks Bangla, Urdu, Indonesian, Turkish, French or Arabic alone, and English for any other. To choose yourself, add `HADITH_LANG=bn` (or `en`, `ur`, `id`, `tr`, `fr`, `ar`) in front of the command in step 8.

Arabic, Bangla and Urdu letters must be joined by a text library called **FriBiDi**. On Linux and a Mac with Homebrew Python it is usually there already. **On Windows**, install it once:

1. Install **MSYS2** from https://www.msys2.org.
2. Open **MSYS2 UCRT64** from the Start menu and run `pacman -S mingw-w64-ucrt-x86_64-fribidi`.

The wallpaper script finds it in `C:/msys64/ucrt64/bin` by itself. Without it, step 8 says so and draws the meaning alone, in English for Bangla and Urdu, so nothing comes out broken.

The hadith are in `muslim-tv/hadith/hadith.json`, from the public-domain [hadith-api](https://github.com/fawazahmed0/hadith-api) collection, numbered as on Sunnah.com and trimmed to fit a screen. To add one, add an entry with `source`, `ar` and the languages you need.

## Step 8. Wallpapers and your TV's buttons

```bash
EXAMPLE=sony-bravia-vu31 muslim-tv/make-theme.sh
```

Use your own TV's folder name from step 4 in `EXAMPLE` (some folders have a `config.json` with that TV's remote buttons and dock; if yours doesn't, the launcher's own settings are used). On Google TV, installed the Google TV way in step 4, add `KEEP_GOOGLE_HOME=1` in front.

The wallpaper changes every 5 minutes in a mixed order, and every picture shows once before any comes back: the hadith pictures plus free pictures from the repo's themes.

- **Your own photos:** put them in `muslim-tv/my-pictures/` and run the command again. They are cropped to fit and darkened a little, so the clock stays readable. They stay on your computer.
- **A different pace:** `ROTATE=10` changes the picture every 10 minutes instead.
- **No hadith:** `HADITH=0`. **Plain pictures too** (auroras, space, mountains, without a hadith): `SETS="twilight aerial scenes ridgelines"`. **No pictures at all:** `WALLPAPER=0`.
- **Everything back to the launcher's defaults:** `tools/theme.sh --reset`.

## Step 9. Close ADB when you're done (for safety)

1. On the TV, go to **Developer options** and turn **USB debugging** off. Turn off Network debugging or Wireless debugging too if you turned it on.
2. Check that the connection is closed (with your TV's address):

   ```bash
   tools/venv/Scripts/python.exe -I tools/adb-closed.py 192.168.1.50
   ```

   It must say **closed**. Then restart the TV. Port 5555 is unencrypted, so don't leave it open. Turn it on again only when you want to change something.

---

## Good to know

- **The azan plays only when the TV is on.** If the TV is in standby at prayer time, nothing plays and the TV stays off.
- **Stopping the azan.** Volume buttons change the sound, ◀ ▶ skip 15 seconds, and any other button stops it, Back and Home included. Switching the TV off (Power) stops it too. If the TV can't blur, the picture behind the box is dimmed instead.
- **The times are calculated**, so they can differ from your masjid's printed timetable by a minute or two. Use **Azan delay** and **Iqamah** in Settings to follow your masjid. A masjid that publishes its timetable online in the right format can drive the times directly: see `addons/prayer-times/README.md`.
- **If the times are wrong after a power cut,** open Prayer Times once. It reloads the times and schedules the azan again. It also reschedules by itself after every restart.
- **To hide the Calendar later,** hold **OK** on the Settings button on the home screen, choose **Module cards**, then **Keep hidden**.
- **Photos as the screensaver:** `addons/photo-screensaver` and `addons/photo-prints`. Each README says how.

---

## Going back to the old setup

One command puts the TV back the way it was. It turns every built-in app back on and gives Home back to the TV's own home screen, then removes the clean home screen, Prayer Times, Calendar and Weather. Nothing built-in was ever deleted.

1. Turn ADB on again and connect, as in steps 1 to 3.
2. Run, with the list you used in step 4 (your folder in place of `sony-bravia-vu31`):

   ```bash
   LIST=examples/sony-bravia-vu31/debloat.txt muslim-tv/go-back.sh
   ```

   If you used `muslim-tv/setup.sh`, your list is `LIST=muslim-tv/my-tv-list.txt` (the script printed the whole
   command at the end). Run it on **the same computer** that switched the apps off, because it keeps the record of what was switched off. If your TV is not a Google TV, add `STOCK=` with the home app named on the "Stock launcher:" line at the top of your list. To keep Prayer Times, Calendar and Weather and only give back the home screen, add `KEEP_APPS=1`.
3. Close ADB again (step 9).

The script removes the clean home screen only after the TV's own home screen is back as Home. If the TV asks you to choose a home app, pick the TV's own and **Always**, then run the command again.
