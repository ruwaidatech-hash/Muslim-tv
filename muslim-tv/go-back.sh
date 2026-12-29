#!/usr/bin/env bash
# Go back to the old setup: the TV's own home screen, every built-in app switched back on, and the
# apps this guide added (CleanYourTV, Prayer Times, Calendar, Weather) removed. Run from the repo root,
# on the same PC that ran tools/disable.sh (it keeps the record of what was switched off):
#
#   TV_HOST=<tv ip> LIST=examples/<your tv>/debloat.txt muslim-tv/go-back.sh
#
# LIST is the list you switched off in step 4 of muslim-tv/SETUP.md (your own copy, if you edited one).
# STOCK is your TV's own home app: the "Stock launcher:" line at the top of your list names it. Without it, or when
# this TV doesn't have that app, it is the known one that is on the TV, Google TV's first.
#
# Keep Prayer Times, Calendar and Weather installed (only the home screen goes back): KEEP_APPS=1
# Nothing built-in was ever deleted, so this puts the TV back as it was. Your screensaver is not touched.
# To come back to the clean setup later, run muslim-tv/SETUP.md from step 4 again.
set -euo pipefail
# Git Bash on Windows: don't turn TV paths such as /data/local/tmp into C:/Program Files/Git/... paths.
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/.."
: "${TV_HOST:?Set TV_HOST to the IP address of the TV, e.g. TV_HOST=192.168.1.50}"
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe   # Windows (Git Bash)
[ -x "$PY" ] || { echo "Run first: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt"; exit 2; }

: "${LIST:?Set LIST to the debloat list you applied, e.g. LIST=examples/sony-bravia-vu31/debloat.txt}"
have=$("$PY" -I tools/tv.py "pm list packages --user 0" | tr -d '\r') || have=""
if [ -z "${STOCK:-}" ] || ! grep -qxF "package:$STOCK" <<<"$have"; then
  for p in com.google.android.apps.tv.launcherx com.google.android.tvlauncher com.google.android.leanbacklauncher com.mitv.tvhome com.droidlogic.mboxlauncher; do
    if grep -qxF "package:$p" <<<"$have"; then STOCK=$p; break; fi
  done
fi
STOCK=${STOCK:-com.google.android.apps.tv.launcherx}
NEW_HOME=com.gathin.tvhome

echo "== 1. Switching the built-in apps back on and giving Home back to the TV's own home screen"
if ! tools/restore.sh "$LIST" "$STOCK"; then
  echo
  echo "The restore did not finish, so nothing was removed: the clean home screen stays as your Home."
  echo "Check that ADB is on and TV_HOST is right, and run this on the PC that ran tools/disable.sh."
  exit 1
fi

# Home guard: remove the clean home screen only once Google TV's home screen owns Home again.
home=$("$PY" -I tools/tv.py "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME" | tr -d '\r' | grep -v "^$" | tail -n 1 | tr -d '\r')
case "$home" in
  "$STOCK"/*) echo "Home is the TV's own home screen again ($home)." ;;
  *)
    echo "Home is not the TV's own home screen yet (it reads: $home), so nothing was removed."
    echo "Press Home on the remote, choose the TV's own home and Always, then run this script again."
    exit 1 ;;
esac

if [ "${KEEP_APPS:-0}" = 1 ]; then
  echo "== 2. Keeping Prayer Times, Calendar and Weather (KEEP_APPS=1)"
  apps=("$NEW_HOME")
else
  echo "== 2. Removing the apps this guide added"
  apps=(com.majnioui.tv.prayer io.github.cleanyourtv.calendar io.github.sumyabazar1.weather "$NEW_HOME")
fi
# Only these sideloaded apps; nothing that came with the TV is ever uninstalled.
for p in "${apps[@]}"; do
  if "$PY" -I tools/tv.py "pm list packages $p" | tr -d '\r' | grep -qx "package:$p"; then
    "$PY" -I tools/tv.py "pm uninstall $p" && echo "removed $p"
  else
    echo "$p was not installed"
  fi
done

"$PY" -I tools/tv.py "input keyevent KEYCODE_HOME" >/dev/null || true
echo
echo "Done: the TV's own home screen is back and the remote's buttons work the usual way."
echo "Now close ADB (muslim-tv/SETUP.md step 9): Developer options, USB debugging off, then"
echo "  $PY -I tools/adb-closed.py $TV_HOST"
echo "must say closed. Then restart the TV."
