# Muslim TV Setup for phones

An Android phone app that sets up Muslim TV on an Android TV or Google TV over the TV's own **Wireless
debugging**, or over **USB debugging** on TVs before Android 13: no computer, no cable. The same app also runs on the TV itself, to set it up with an iPhone. It does on the TV what the Windows setup (`muslim-tv/setup.sh`) does,
with the same checks, and it can undo it all with **Remove Muslim TV**. People should start with the
[step-by-step guide](../../docs/muslim-tv/GUIDE.md).

| Screen | What happens |
|---|---|
| 1. Get the TV ready | On the TV: unlock Developer options, then say whether it has Wireless debugging. |
| 2. Type the code | Three boxes: the code, the IP address and the Port, filled in by the search below when it finds the TV; the TV is remembered (only on the same network). The phone finds the TV on the Wi-Fi (mDNS) and pairs with the 6-digit code. A TV paired before connects without a code. Where the Wi-Fi doesn't pass mDNS on, the phone asks each device with a TV's ports open (Cast 8008/8009, remote 6466, 5555) directly, by unicast mDNS, for its pairing port; failing that, the IP address & Port the TV shows under the code is typed in. After pairing the connection port is asked for the same way, else found among the TV's open ports 32768-60999, at no more than 200 new connections a second so the phone's own system isn't overwhelmed (`adb/Address.java`). |
| 2b. USB debugging | For a TV without Wireless debugging. With USB debugging on, the TV answers on port 5555: the phone looks for it there, or the TV's IP address is typed. No code: the TV asks "Allow USB debugging?" and the phone waits for the answer (`AdbTv.connectAsking`). On the TV itself (iPhone setup) the app connects to its own port 5555 the same way. |
| 3. Choose | Your city (the phone's location or a search; it also sets the Hijri offset), the hadith language, the Calendar and the apps to keep on. A TV that already has Muslim TV is offered Update Muslim TV, Choose my apps again (the full setup), or Remove Muslim TV (Go back). |
| 4. Installing, Done | Backup, apps switched off (disabled, never uninstalled), the home screen, Prayer Times, Calendar, Weather and the hadith pictures; then the debugging that was used is switched off. Port 5555 is not encrypted, so the app checks that the TV closed it, and says so if it didn't. |

The city is sent to Prayer Times; the azan voices are picked on the TV.

## What it does on the TV

`app/src/main/java/com/majnioui/tv/setup/engine/` is plain Java with no Android in it, a port of the scripts:

| Class | Port of |
|---|---|
| `Lists` | `muslim-tv/setup_helper.py` (finding the TV's list, the kept apps, the family's copy) and the list checks in `tools/disable.sh` |
| `Recovery` | `tools/recovery.py --save` and `--commands`: the record of each app's state before, and the plan that puts it back |
| `Disable` | `tools/disable.sh`: core packages refused, setupwraith kept when it owns the Wi-Fi network, the Home guard, the HDMI/AV input drivers and the apps that open the inputs and Settings left on |
| `Install` | `launcher/build-and-install.sh` (with its Home check and rollback), `muslim-tv/install-addons.sh`, `tools/theme.sh` and `tools/theme_restart.py` |
| `Setup` | `muslim-tv/setup.sh` and `muslim-tv/go-back.sh` |

The phone keeps the backup and the record of what was switched off in its private storage, so Go back
switches on only what was on before. Uninstalling the phone app deletes that record; Go back then switches
on every app the TV's list names, as the Windows setup does without its record.

The phone refuses a device that is not an Android TV, and suggests a TV list by itself only when the model
clearly matches; otherwise the family picks their TV from the list.

The hadith pictures are drawn on the phone (`HadithArt`, a port of `muslim-tv/hadith/make_wallpapers.py`),
so Arabic, Bangla and Urdu come out with their letters joined.

## Build

JDK 17, Android SDK platform 34. The ready-made TV apps are not in the repo: build them first (each
`addons/<name>` and `launcher/`) and put them in one folder as `launcher.apk`, `prayer-times.apk`,
`calendar.apk` and `weather.apk`.

```sh
cd muslim-tv/phone-app
MUSLIMTV_PREBUILT=/path/to/that/folder ./gradlew testReleaseUnitTest assembleRelease
```

The TV lists, the hadith backgrounds and fonts are packed from this repo at build time. `MUSLIMTV_KEYSTORE`
and `MUSLIMTV_KEYPASS` sign the release with the Muslim TV key; without them the debug key signs it.

The version is [`../VERSION`](../VERSION), as for the Windows setup; a release carries the app as
`MuslimTV-Phone-Setup-v<version>.apk`, and the app's first screen says when a newer version is out.

`PretendTvTest` runs the whole setup, update and Go back against a pretend TV when given
`-Dfaketv=<folder>`, and `app/src/androidTest` pairs with an emulator's own Wireless debugging and sends a
file over it.

## Licences

| Part | Licence |
|---|---|
| This app | MIT, as the repo |
| [libadb-android](https://github.com/MuntashirAkon/libadb-android) | Apache-2.0 (its dual licence's Apache option) |
| [Conscrypt](https://github.com/google/conscrypt) | Apache-2.0 |
| [Bouncy Castle](https://www.bouncycastle.org/) | MIT-style Bouncy Castle licence |
| Noto fonts in `muslim-tv/hadith/fonts/` | SIL Open Font Licence |
