# Calendar

Today on one glass card over the home screen, offline: the weekday, the date, the Hijri date with the month
names in Egypt's Dar al-Ifta spelling, and the next three occasions: Islamic days with
a green dot (Ramadan, Eid al-Fitr, Day of Arafah, Eid al-Adha, Islamic New Year, Day of Ashura) and, if you switch them on, Ontario's
public holidays with a blue one. For the [Clean Your TV](../../README.md) launcher it declares a
[module card](../../docs/modules.md) ("Calendar"); on any other Android TV home it is an ordinary app. Don't want
it? Answer **Keep hidden** when Home asks, or don't install it.

- **Remote:** Back closes it. The card turns to the next day at midnight on its own.
- **Hijri date:** Umm al-Qura from Android's own ICU, moved by `hijri_offset` days to follow the local moon
  sighting (`0` follows Saudi Arabia; `-1` is a day behind, common in South Asia). A sighting can still differ by a day;
  change the offset when it does.
- **Options** in `app/src/main/res/values/config.xml`: `hijri_offset`, `ontario_holidays` (off; the only public holidays it knows are Ontario's) and the colours.

## Permissions

None. Nothing is sent anywhere; there is no network permission.

## Build and install

JDK 17 and Android SDK platform 34 with build-tools 34.0.0, as for the launcher:

```bash
cd addons/calendar && ./gradlew assembleRelease
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/b64push.py app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> ../../tools/venv/bin/python -I ../../tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Press Home: the launcher asks once whether to show the card.

## Tested on

Android TV 14 emulator (x86, API 34): the card over the home screen, the Hijri date and the next occasions. Not yet on a real TV.
