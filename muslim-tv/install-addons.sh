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
# They are built into the Prayer Times app on your computer. None ship with this repo (recordings have their own
# rights), and .gitignore keeps muslim-tv/azan/ out of git.
set -euo pipefail
# Git Bash on Windows: don't turn TV paths such as /data/local/tmp into C:/Program Files/Git/... paths.
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/.."
: "${TV_HOST:?Set TV_HOST to the IP address of the TV, e.g. TV_HOST=192.168.1.50}"
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe   # Windows (Git Bash)
[ -x "$PY" ] || { echo "Run first: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt"; exit 2; }

# 1. Copy the azan files into the app (lower-case names only; Android resource rules).
RAW=addons/prayer-times/app/src/main/res/raw
rm -f "$RAW"/azan*.mp3 "$RAW"/azan*.m4a "$RAW"/azan*.ogg
found=0
for f in muslim-tv/azan/*; do
  [ -f "$f" ] || continue
  name=$(basename "$f" | tr 'A-Z' 'a-z')
  case "$name" in
    azan.mp3|azan.m4a|azan.ogg|azan_fajr.*|azan_dhuhr.*|azan_asr.*|azan_maghrib.*|azan_isha.*)
      cp "$f" "$RAW/$name"; echo "azan file: $name"; found=1 ;;
    *) echo "skipped $f (name it azan.mp3 or azan_fajr.mp3 ...)" ;;
  esac
done
[ "$found" = 1 ] || echo "WARNING: no azan file in muslim-tv/azan/: the TV's notification sound will play instead."

install_addon() {
  local dir=$1 pkg=$2
  echo "== $dir"
  (cd "addons/$dir" && ./gradlew --no-daemon -q assembleRelease)
  "$PY" -I tools/b64push.py "addons/$dir/app/build/outputs/apk/release/app-release.apk" /data/local/tmp/addon.apk
  "$PY" -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
  "$PY" -I tools/tv.py "pm list packages $pkg" | grep -q "$pkg" || { echo "install of $pkg failed"; exit 1; }
}

install_addon prayer-times com.majnioui.tv.prayer
if [ "${CALENDAR:-1}" = 1 ]; then install_addon calendar io.github.cleanyourtv.calendar; else echo "== calendar skipped (CALENDAR=0)"; fi
install_addon weather io.github.sumyabazar1.weather

# 2. Permissions the azan needs on Google TV 14: show over other apps, exact alarm times, notifications.
P=com.majnioui.tv.prayer
"$PY" -I tools/tv.py "appops set $P SYSTEM_ALERT_WINDOW allow"
"$PY" -I tools/tv.py "appops set $P SCHEDULE_EXACT_ALARM allow"
"$PY" -I tools/tv.py "pm grant $P android.permission.POST_NOTIFICATIONS" || true
# Keep the TV's battery saver from delaying the alarms.
"$PY" -I tools/tv.py "cmd deviceidle whitelist +$P" || true

# 3. Open Prayer Times once: that loads today's times and schedules the first azan.
"$PY" -I tools/tv.py "am start -n $P/.MainActivity"
echo
echo "Done. On the TV, pick your city in Prayer Times (it asks the first time), then press Home and answer"
echo "'Show card' for each app"
echo "('Keep hidden' for any you don't want). Open Weather once to pick your city."
