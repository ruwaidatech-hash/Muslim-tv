#!/usr/bin/env bash
# Builds and installs Prayer Times (with azan), Calendar and Weather on the TV, then sets the permissions
# the azan needs. Run from the repo root, after the launcher is installed:
#
#   TV_HOST=<tv ip> muslim-tv/install-addons.sh
#
# Don't want the Calendar? Add CALENDAR=0:   TV_HOST=<tv ip> CALENDAR=0 muslim-tv/install-addons.sh
#
# Azan sound files: put your own in muslim-tv/azan/ before running (see muslim-tv/SETUP.md):
#   azan.mp3        used for every prayer without its own file
#   azan_fajr.mp3   Fajr only; also azan_dhuhr / azan_asr / azan_maghrib / azan_isha
# They are built into the Prayer Times app on your computer, and .gitignore keeps muslim-tv/azan/ out of git.
# Without your own azan_fajr, a Fajr voice from muslim-tv/azan-voices/ is used: AZAN_FAJR_VOICE=<name> picks one;
# without your own azan.mp3, the regular azan there plays at the other prayers (AZAN_VOICE=<name>).
#
# A starting city, so the TV shows its times straight away (muslim-tv/setup.sh fills these in for you):
#   CITY_LAT=23.7104 CITY_LON=90.4074 CITY_CC=BD CITY_NAME="Dhaka, Bangladesh"
# HIJRI_OFFSET=-1 moves the Calendar's Hijri date a day for the local moon sighting (-2 to 2).
# Both go into this build only; the config files are put back as they were, so git sees no change.
set -euo pipefail
# Git Bash on Windows: don't turn TV paths such as /data/local/tmp into C:/Program Files/Git/... paths.
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/.."
: "${TV_HOST:?Set TV_HOST to the IP address of the TV, e.g. TV_HOST=192.168.1.50}"
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe   # Windows (Git Bash)
[ -x "$PY" ] || { echo "Run first: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt"; exit 2; }

# 1. Copy the azan files into the app (lower-case names only; Android resource rules).
# Ready-made apps (PREBUILT) already carry the Fajr and regular azan, and the voice is changed on the TV.
RAW=addons/prayer-times/app/src/main/res/raw
if [ -n "${PREBUILT:-}" ]; then
  echo "Azan: the Fajr and regular voices built into the ready-made app (change them on the TV: Prayer Times > Left > Azan voices)."
else
  RAW=addons/prayer-times/app/src/main/res/raw
  rm -f "$RAW"/azan*.mp3 "$RAW"/azan*.m4a "$RAW"/azan*.ogg
  found=0
  for f in muslim-tv/azan/*; do
    [ -f "$f" ] || continue
    case "$(basename "$f")" in README.md) continue ;; esac   # the folder's own note, not a recording
    name=$(basename "$f" | tr 'A-Z' 'a-z')
    case "$name" in
      azan.mp3|azan.m4a|azan.ogg|azan_fajr.*|azan_dhuhr.*|azan_asr.*|azan_maghrib.*|azan_isha.*)
        cp "$f" "$RAW/$name"; echo "azan file: $name"; found=1 ;;
      *) echo "skipped $f (name it azan.mp3 or azan_fajr.mp3 ...)" ;;
    esac
  done
  # Fajr: with no azan_fajr of your own, one of the voices that come with Muslim TV (muslim-tv/azan-voices/):
  # AZAN_FAJR_VOICE=fajr-mishary-alafasy picks one by its file name; the default is fajr. AZAN_FAJR_VOICE=none: none.
  if ! ls "$RAW"/azan_fajr.* >/dev/null 2>&1; then
    # A Shia azan has no Fajr version: with AZAN_VOICE=shia-..., Fajr plays that same azan.
    case "${AZAN_VOICE:-}" in shia-*) voice=${AZAN_FAJR_VOICE:-none} ;; *) voice=${AZAN_FAJR_VOICE:-fajr} ;; esac
    voice=${voice%.mp3}
    case "$voice" in *[!a-z0-9-]*|"") echo "AZAN_FAJR_VOICE takes a file name from muslim-tv/azan-voices/, e.g. fajr"; exit 2 ;; esac
    if [ "$voice" != none ]; then
      [ -f "muslim-tv/azan-voices/$voice.mp3" ] || { echo "No voice $voice in muslim-tv/azan-voices/ (see its README.md)"; exit 2; }
      cp "muslim-tv/azan-voices/$voice.mp3" "$RAW/azan_fajr.mp3"
      echo "Fajr azan: $voice (muslim-tv/azan-voices/)"
    fi
  fi
  # Dhuhr, Asr, Maghrib and Isha: with no azan.mp3 of your own, the regular azan that comes with Muslim TV
  # (AZAN_VOICE=<file name in muslim-tv/azan-voices/>, default regular; AZAN_VOICE=none: the TV's notification sound).
  if ! ls "$RAW"/azan.* >/dev/null 2>&1; then
    voice=${AZAN_VOICE:-regular}
    voice=${voice%.mp3}
    case "$voice" in *[!a-z0-9-]*|"") echo "AZAN_VOICE takes a file name from muslim-tv/azan-voices/, e.g. regular"; exit 2 ;; esac
    if [ "$voice" != none ]; then
      [ -f "muslim-tv/azan-voices/$voice.mp3" ] || { echo "No voice $voice in muslim-tv/azan-voices/ (see its README.md)"; exit 2; }
      cp "muslim-tv/azan-voices/$voice.mp3" "$RAW/azan.mp3"
      case "$voice" in shia-*) echo "Azan for all five prayers: $voice (muslim-tv/azan-voices/)" ;; *) echo "Azan for the other prayers: $voice (muslim-tv/azan-voices/)" ;; esac
    elif ls "$RAW"/azan_fajr.* >/dev/null 2>&1; then
      echo "Note: prayers without their own file play the TV's notification sound."
    else
      echo "WARNING: no azan file at all: the TV's notification sound will play instead."
    fi
  fi
fi

# 2. The starting city and the Hijri offset, for this build only. The two config files are copied aside and put
# back when the script ends, even after an error or Ctrl+C.
# Ready-made apps (PREBUILT) are not built here: their city is chosen on the TV.
if [ -z "${PREBUILT:-}" ]; then
PRAYER_CFG=addons/prayer-times/app/src/main/res/values/config.xml
CAL_CFG=addons/calendar/app/src/main/res/values/config.xml
KEEP=$(mktemp -d)
cp "$PRAYER_CFG" "$KEEP/prayer.xml"
cp "$CAL_CFG" "$KEEP/calendar.xml"
put_back() { cp "$KEEP/prayer.xml" "$PRAYER_CFG"; cp "$KEEP/calendar.xml" "$CAL_CFG"; rm -rf "$KEEP"; }
trap put_back EXIT
"$PY" -I - "$PRAYER_CFG" "$CAL_CFG" <<'PYEOF'
import os, re, sys
from xml.sax.saxutils import escape

def android(s):
    # XML first, then the characters Android's string parser treats specially.
    return escape(s).replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("@", "\\@")

def put(path, kind, name, value):
    with open(path, encoding="utf-8", newline="") as f:
        text = f.read()
    pat = re.compile(r'(<%s name="%s"[^>]*>)[^<]*(</%s>)' % (kind, name, kind))
    text, n = pat.subn(lambda m: m.group(1) + value + m.group(2), text, count=1)
    if n != 1:
        sys.exit("%s has no <%s name=\"%s\">" % (path, kind, name))
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(text)

e = os.environ
if e.get("CITY_LAT") or e.get("CITY_LON"):
    try:
        lat, lon = float(e.get("CITY_LAT", "")), float(e.get("CITY_LON", ""))
    except ValueError:
        sys.exit("CITY_LAT and CITY_LON must be numbers, e.g. CITY_LAT=23.7104 CITY_LON=90.4074")
    cc = e.get("CITY_CC", "").strip().upper()
    if not (-90 <= lat <= 90 and -180 <= lon <= 180) or (cc and not re.fullmatch(r"[A-Z]{2}", cc)):
        sys.exit("CITY_LAT/CITY_LON out of range, or CITY_CC is not a two-letter country code")
    name = e.get("CITY_NAME", "").strip() or "%.4f, %.4f" % (lat, lon)
    put(sys.argv[1], "string", "latitude", "%.4f" % lat)
    put(sys.argv[1], "string", "longitude", "%.4f" % lon)
    put(sys.argv[1], "string", "place", android(name))
    put(sys.argv[1], "string", "country", cc)
    print("Starting city: %s (%s); the TV can still change it in Prayer Times." % (name, cc or "country unknown"))
    # The Calendar's public holidays follow the city's country (Ontario's own for a city there).
    hol = {"CA": "CA-ON" if "ontario" in name.lower() else "CA", **{k: k for k in "US GB FR DE IT ES NL BE SE AT AU JP KR CN BD PK IN".split()}}.get(cc, "")
    put(sys.argv[2], "string", "holidays", hol)
    if hol:
        print("Calendar holidays: %s" % hol)
if e.get("HIJRI_OFFSET", "").strip():
    try:
        off = int(e["HIJRI_OFFSET"])
    except ValueError:
        off = 99
    if not -2 <= off <= 2:
        sys.exit("HIJRI_OFFSET must be a whole number from -2 to 2")
    put(sys.argv[2], "integer", "hijri_offset", str(off))
PYEOF
fi

# PREBUILT=<folder>: install the ready-made APKs there (<dir>.apk, as the Windows setup app ships them) instead
# of building. Their city, voices and holidays are chosen on the TV. REPLACE_OTHER_KEY=1: an add-on on the TV
# signed with another key is removed first (its own settings go with it), as Android refuses the update.
install_addon() {
  local dir=$1 pkg=$2 apk out
  echo "== $dir"
  if [ -n "${PREBUILT:-}" ]; then
    apk=$PREBUILT/$dir.apk
    [ -f "$apk" ] || { echo "no ready-made $apk"; exit 1; }
  else
    (cd "addons/$dir" && ./gradlew --no-daemon -q assembleRelease)
    apk=addons/$dir/app/build/outputs/apk/release/app-release.apk
  fi
  "$PY" -I tools/push_many.py "$apk" /data/local/tmp/addon.apk
  out=$("$PY" -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk' | tr -d '\r')
  echo "$out"
  case "$out" in
    *INSTALL_FAILED_UPDATE_INCOMPATIBLE*)
      [ "${REPLACE_OTHER_KEY:-0}" = 1 ] || { echo "$pkg on the TV was signed with another key: build it on the computer that installed it"; exit 1; }
      echo "$pkg on the TV was signed with another key: removing it, then installing this one."
      "$PY" -I tools/tv.py "pm uninstall $pkg; pm install /data/local/tmp/addon.apk" ;;
  esac
  "$PY" -I tools/tv.py 'rm -f /data/local/tmp/addon.apk' >/dev/null
  "$PY" -I tools/tv.py "pm list packages $pkg" | grep -q "$pkg" || { echo "install of $pkg failed"; exit 1; }
}

install_addon prayer-times com.majnioui.tv.prayer
if [ "${CALENDAR:-1}" = 1 ]; then install_addon calendar io.github.cleanyourtv.calendar; else echo "== calendar skipped (CALENDAR=0)"; fi
install_addon weather io.github.sumyabazar1.weather

# 3. Permissions the azan needs on Google TV 14: show over other apps, exact alarm times, notifications.
P=com.majnioui.tv.prayer
"$PY" -I tools/tv.py "appops set $P SYSTEM_ALERT_WINDOW allow"
"$PY" -I tools/tv.py "appops set $P SCHEDULE_EXACT_ALARM allow"
"$PY" -I tools/tv.py "pm grant $P android.permission.POST_NOTIFICATIONS" || true
# Keep the TV's battery saver from delaying the alarms.
"$PY" -I tools/tv.py "cmd deviceidle whitelist +$P" || true

# Weather takes the same city, so the TV doesn't ask for it again.
if [ -n "${CITY_LAT:-}" ] && [ -n "${CITY_LON:-}" ]; then
  wname=$(printf '%s' "${CITY_NAME:-$CITY_LAT, $CITY_LON}" | tr -d "'\"\\\\\$\`" | tr -d '[:cntrl:]')
  wcc=$(printf '%s' "${CITY_CC:-}" | tr -cd 'A-Za-z' | cut -c1-2)
  "$PY" -I tools/tv.py "am start -S -n io.github.sumyabazar1.weather/.WeatherActivity --es city_lat $CITY_LAT --es city_lon $CITY_LON${wcc:+ --es city_cc $wcc} --es city_name '$wname'" || true
fi

# 4. Open Prayer Times once: that loads today's times and schedules the first azan. It also takes the hadith
#    language picked for the pictures, so its own page shows the hadith in that language too.
case "${HADITH_LANG:-}" in
  en|bn|ur|id|tr|fr|ar) "$PY" -I tools/tv.py "am start -S -n $P/.MainActivity --es hadith_lang $HADITH_LANG" ;;
  *) "$PY" -I tools/tv.py "am start -n $P/.MainActivity" ;;
esac
echo
if [ -n "${CITY_LAT:-}" ]; then
  echo "Done. Prayer Times and Weather show your city. On the TV, press Home and answer 'Show card' for each app"
  echo "('Keep hidden' for any you don't want)."
else
  echo "Done. On the TV, pick your city in Prayer Times (it asks the first time), then press Home and answer"
  echo "'Show card' for each app ('Keep hidden' for any you don't want). Open Weather once to pick your city."
fi
