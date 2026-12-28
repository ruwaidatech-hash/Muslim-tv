#!/usr/bin/env bash
# The whole Muslim TV setup in one command (muslim-tv/SETUP.md steps 2 to 9). Run it from the project folder,
# in Git Bash on Windows or a terminal on a Mac or Linux, with ADB debugging on at the TV (SETUP.md step 3):
#
#   muslim-tv/setup.sh
#
# It asks its questions first and changes nothing on the TV until you answer yes. Then it:
#   4. saves a backup of the TV's app list and settings in backup/, and switches off the preinstalled apps
#      you don't use (disabled, never deleted)
#   5. builds and installs the clean home screen
#   6. builds and installs Prayer Times (with your azan files and your city), Calendar and Weather
#   7. makes the hadith wallpapers in your language and sends the theme to the TV
#   8. helps you close ADB again
#
# Stopped by a problem? Fix it and run it again: it offers to reuse your answers and start at the step that
# stopped (or say FROM=6 muslim-tv/setup.sh). Answers can also be given ahead: TV_HOST, EXAMPLE, CITY,
# HADITH_LANG, HIJRI_OFFSET, GOOGLE_TV=1 or 0, CALENDAR=0, AZAN_FAJR_VOICE, AZAN_VOICE.
# Undo everything later with muslim-tv/go-back.sh; this script prints the exact command at the end.
set -euo pipefail
# Git Bash on Windows: don't turn TV paths such as /data/local/tmp into C:/Program Files/Git/... paths.
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/.."
ANSWERS=muslim-tv/setup-answers.txt
RESUME=muslim-tv/setup-resume.txt
MYLIST=muslim-tv/my-tv-list.txt
STEP=0

say() { printf '%s\n' "$*"; }
step() { STEP=$1; shift; say; say "== Step $STEP of 8: $*"; }
die() { say; say "STOPPED: $*"; exit 1; }
# ask VAR "question" default: keeps a value given ahead (VAR=... muslim-tv/setup.sh).
ask() {
  local var=$1 q=$2 def=${3:-} reply
  if [ -n "${!var:-}" ]; then return; fi
  if [ ! -t 0 ]; then
    if [ -n "$def" ]; then printf -v "$var" '%s' "$def"; return; fi
    [ -n "${!var+set}" ] && return   # given ahead as empty, e.g. KEEP_NUMBERS= for "keep none"
    die "$q (no keyboard to answer on: give $var=... in front of the command)"
  fi
  if [ -n "$def" ]; then read -r -p "$q [$def] " reply || true; else read -r -p "$q " reply || true; fi
  printf -v "$var" '%s' "${reply:-$def}"
}
yes_no() {  # yes_no "question" Y|N
  local reply
  [ -t 0 ] || { [ "$2" = Y ]; return; }
  if [ "$2" = Y ]; then read -r -p "$1 [Y/n] " reply || true; else read -r -p "$1 [y/N] " reply || true; fi
  case "${reply:-$2}" in [Yy]*) return 0 ;; *) return 1 ;; esac
}
on_exit() {
  local rc=$?
  if [ "$rc" != 0 ] && [ "$STEP" -ge 4 ] && [ "$STEP" -le 7 ]; then
    printf '%s\n' "$STEP" > "$RESUME"
    say
    say "The setup stopped in step $STEP. Nothing after it was done. When it's fixed, run muslim-tv/setup.sh"
    say "again: it starts at step $STEP with your answers."
  fi
}
save_answers() {
  local v
  for v in TV_HOST EXAMPLE KEEP_NUMBERS GOOGLE_TV CITY CITY_LAT CITY_LON CITY_CC CITY_NAME HADITH_LANG HIJRI_OFFSET CALENDAR AZAN_FAJR_VOICE AZAN_VOICE; do
    printf '%s=%q\n' "$v" "${!v:-}"
  done > "$ANSWERS"
}
trap on_exit EXIT

say "Muslim TV setup. Press Ctrl+C at any time to stop."

# ---------------------------------------------------------------------------------------------------------------
step 1 "the tools on this computer"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) WINDOWS=1 ;;
  *) WINDOWS=0 ;;
esac
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe
if [ ! -x "$PY" ]; then
  SYS_PY=""
  for p in python3 python py; do
    if command -v "$p" >/dev/null 2>&1 && "$p" -c 'import sys; sys.exit(sys.version_info < (3, 9))' 2>/dev/null; then
      SYS_PY=$p; break
    fi
  done
  [ -n "$SYS_PY" ] || die "Python 3 is not installed (SETUP.md step 1). On Windows, tick 'Add Python to PATH'."
  say "Making the Python tools folder (tools/venv), once..."
  "$SYS_PY" -m venv tools/venv
  PY=tools/venv/bin/python
  [ -x "$PY" ] || PY=tools/venv/Scripts/python.exe
  "$PY" -m pip install -q -r tools/requirements.txt
fi
say "OK  Python tools: $PY"
# PREBUILT=<folder> (the Windows setup app): ready-made apps, so no Java or Android SDK is needed here.
if [ -n "${PREBUILT:-}" ]; then
  [ -f "$PREBUILT/launcher.apk" ] || die "No ready-made apps in $PREBUILT."
  mkdir -p launcher/app/build/outputs/apk/release
  cp "$PREBUILT/launcher.apk" launcher/app/build/outputs/apk/release/app-release.apk
  export SKIP_BUILD=1 PREBUILT REPLACE_OTHER_KEY=1
  say "OK  ready-made apps: $PREBUILT"
elif [ "$WINDOWS" = 1 ]; then
  # shellcheck source=/dev/null
  source muslim-tv/pc-env.sh >/dev/null
  [ -n "${JAVA_HOME:-}" ] || die "No JDK 17 found. Install Android Studio (SETUP.md step 1), or set JAVA_HOME."
  [ -d "$ANDROID_HOME/platforms/android-34" ] || die "No Android SDK 34 in $ANDROID_HOME. In Android Studio's SDK Manager tick Android 14 (API 34) (SETUP.md step 1)."
  [ -d "$ANDROID_HOME/build-tools/34.0.0" ] || die "No build-tools 34.0.0 in $ANDROID_HOME. Tick it in Android Studio's SDK Manager (SETUP.md step 1)."
  say "OK  Java: $JAVA_HOME"
  say "OK  Android SDK: $ANDROID_HOME"
fi

# ---------------------------------------------------------------------------------------------------------------
# Answers from last time, so a run that stopped can go on where it was.
FROM=${FROM:-}
LOADED=""
if [ -f "$ANSWERS" ]; then
  if [ -n "$FROM" ] || yes_no "Use your answers from last time (TV, list, city, language)?" Y; then
    # shellcheck source=/dev/null
    source "$ANSWERS"
    LOADED=1
  fi
fi
if [ -z "$FROM" ] && [ -n "$LOADED" ]; then
  FROM=$(tr -dc '0-9' < "$RESUME" 2>/dev/null || true)
  FROM=${FROM:-4}
  say "Starting at step $FROM. (To start elsewhere: FROM=4 muslim-tv/setup.sh)"
fi
FROM=${FROM:-1}
case "$FROM" in [1-8]) ;; *) die "FROM must be a step number from 1 to 8." ;; esac

step 2 "connecting to the TV"
say "On the TV, USB debugging must be on (SETUP.md step 3). The TV's address is under"
say "Settings > Network & Internet > your Wi-Fi, for example 192.168.1.50."
ask TV_HOST "TV address:"
export TV_HOST
tries=0
until "$PY" -I tools/tv.py --probe; do
  tries=$((tries + 1))
  [ "$tries" -lt 5 ] && [ -t 0 ] || die "The TV did not answer at $TV_HOST. Check the address, that USB debugging is on, and docs/TROUBLESHOOTING.md."
  say
  say "No answer yet. If the TV asks 'Allow USB debugging?', tick 'Always allow from this computer' and press OK."
  say "TVs can get a new address after a restart: check it in the TV's network settings."
  reply=""
  read -r -p "Press Enter to try again, or type the TV's new address: " reply || true
  if [ -n "$reply" ]; then TV_HOST=$reply; export TV_HOST; [ -z "$LOADED" ] || save_answers; fi
done
tv() { "$PY" -I tools/tv.py "$1" | tr -d '\r'; }

# ---------------------------------------------------------------------------------------------------------------
if [ "$FROM" -le 3 ]; then
  step 3 "a few questions (nothing is changed yet)"

  # Your TV's list.
  if [ -z "${EXAMPLE:-}" ]; then
    who=$(tv "getprop ro.product.manufacturer; getprop ro.product.brand; getprop ro.product.model; getprop ro.product.device" | tr '\n' ' ')
    say
    say "Your TV says it is: $who"
    matches=$("$PY" -I muslim-tv/setup_helper.py find $who || true)
    while :; do
      if [ -n "$matches" ]; then
        say "Tested lists that match (examples/README.md has them all):"
        printf '%s\n' "$matches" | awk -F'\t' '{ printf "  %2d  %-40s %s\n", NR, $1, $2 }'
        say "Type a number, or other words to search (brand, model, chip), or a folder name from examples/."
      else
        say "No tested list matched. Type your TV's brand and model words to search, e.g. 'tcl 55c645' or 'sony bravia'."
      fi
      [ -t 0 ] || die "Give your TV's folder from examples/ ahead: EXAMPLE=<folder> muslim-tv/setup.sh"
      pick=""
      ask pick ">"
      if [[ "$pick" =~ ^[0-9]+$ ]] && [ -n "$matches" ]; then
        EXAMPLE=$(printf '%s\n' "$matches" | awk -F'\t' -v n="$pick" 'NR == n { print $1 }')
        [ -n "$EXAMPLE" ] && break
      elif [ -n "$pick" ] && [ -f "examples/$pick/debloat.txt" ]; then
        EXAMPLE=$pick; break
      elif [ -n "$pick" ]; then
        matches=$("$PY" -I muslim-tv/setup_helper.py find $pick || true)
      fi
    done
  fi
  SRC_LIST=examples/$EXAMPLE/debloat.txt
  [ -f "$SRC_LIST" ] || die "No list at $SRC_LIST."
  say
  say "The notes at the top of $SRC_LIST (some TVs need a step in a certain order):"
  awk '/^#/ { print "  " $0; n++ } !/^#/ && n { exit } n >= 40 { print "  ... (more in the file)"; exit }' "$SRC_LIST"

  # The apps your family uses stay on.
  say
  say "These preinstalled apps will be switched off (disabled, not deleted; go-back.sh turns them on again):"
  "$PY" -I muslim-tv/setup_helper.py apps "$SRC_LIST" | awk -F'\t' '{ printf "  %3d  %-45s %s\n", $1, $2, $3 }'
  say "Does your family use any of them (a streaming app, the screensaver, Play Games, the Assistant)?"
  KEEP_NUMBERS=${KEEP_NUMBERS:-}
  while :; do
    ask KEEP_NUMBERS "Numbers to KEEP ON, with spaces (or just Enter for none):"
    # shellcheck disable=SC2086  # the numbers are separate words on purpose
    if out=$("$PY" -I muslim-tv/setup_helper.py keep "$SRC_LIST" "$MYLIST" $KEEP_NUMBERS); then break; fi
    [ -t 0 ] || die "KEEP_NUMBERS must be numbers from the list above."
    KEEP_NUMBERS=""
  done
  OFF_COUNT=${out%%$'\t'*}
  KEPT=${out#*$'\t'}

  # Google TV keeps its own home app in the background (SETUP.md step 4).
  if [ -z "${GOOGLE_TV:-}" ]; then
    enabled=$(tv "pm list packages -e com.google.android.apps.tv.launcherx" || true)
    if printf '%s\n' "$enabled" | grep -qx "package:com.google.android.apps.tv.launcherx"; then
      say
      say "This is a Google TV. Its own home app stays on in the background, where it keeps the remote's"
      say "Netflix and YouTube buttons working; the clean home screen steps in front of it (recommended)."
      if yes_no "Set it up the Google TV way?" Y; then GOOGLE_TV=1; else GOOGLE_TV=0; fi
    else
      GOOGLE_TV=0
    fi
  fi

  # The city, for the prayer times.
  say
  CITY_LAT=${CITY_LAT:-}
  while [ -z "$CITY_LAT" ]; do
    if [ ! -t 0 ] && [ -n "${TRIED_CITY:-}" ]; then
      die "Give the city ahead: CITY_LAT=... CITY_LON=... CITY_CC=.. CITY_NAME=..."
    fi
    TRIED_CITY=1
    ask CITY "Your city or area (e.g. Dhanmondi, Lahore, Birmingham):"
    places=$("$PY" -I muslim-tv/setup_helper.py city "$CITY" || true)
    if [ -z "$places" ]; then
      say "Nothing found for '$CITY' (or no internet). Try another spelling, or a bigger town nearby."
      say "Or type - to skip: then Prayer Times asks for the city on the TV."
      CITY=""; ask CITY ">"
      [ "$CITY" = "-" ] && { CITY_LAT=-; break; }
      continue
    fi
    printf '%s\n' "$places" | awk -F'\t' '{ printf "  %d  %s\n", NR, $4 }'
    n=""; ask n "Which one? (number, or Enter to search again)"
    if [[ "$n" =~ ^[0-9]+$ ]]; then
      row=$(printf '%s\n' "$places" | awk -v n="$n" 'NR == n')
      if [ -n "$row" ]; then
        IFS=$'\t' read -r CITY_LAT CITY_LON CITY_CC CITY_NAME <<< "$row"
      fi
    fi
    [ -n "$CITY_LAT" ] || CITY=""
  done
  [ "$CITY_LAT" = "-" ] && { CITY_LAT=""; CITY_LON=""; CITY_CC=""; CITY_NAME=""; }

  # The language under the Arabic on the hadith pictures, from the TV's language unless you pick one.
  if [ -z "${HADITH_LANG:-}" ]; then
    loc=$(tv "settings get system system_locales; getprop persist.sys.locale" | grep -v '^null$' | grep -v '^$' | head -n 1 || true)
    guess=$("$PY" -I muslim-tv/setup_helper.py lang "${loc:-en}")
    # A TV that already has Prayer Times keeps the language chosen there.
    chosen=$(tv "content query --uri content://com.majnioui.tv.prayer.homeline/hadith_lang 2>/dev/null; true" | tr -d '\r' | sed -nE 's/.*hadith_lang=(en|bn|ur|ar|id|tr|fr)$/\1/p' | head -n 1 || true)
    [ -n "$chosen" ] && guess=$chosen
    say
    say "Hadith pictures: the Arabic, with its meaning in"
    say "  en English   bn বাংলা (Bangla)   ur اردو (Urdu)   id Bahasa Indonesia   tr Türkçe   fr Français   ar العربية only"
    while :; do
      ask HADITH_LANG "Which? (Enter for: $guess)" "$guess"
      case "$HADITH_LANG" in en|bn|ur|id|tr|fr|ar) break ;; *) HADITH_LANG="" ;; esac
    done
  fi

  # The Hijri date: local moon sighting is often a day behind Saudi Arabia's calendar.
  if [ -z "${HIJRI_OFFSET:-}" ]; then
    say
    if yes_no "Is your local Hijri date usually a day behind Saudi Arabia's (common in Bangladesh, Pakistan, India)?" N; then
      HIJRI_OFFSET=-1
    else
      HIJRI_OFFSET=0
    fi
  fi
  if [ -z "${CALENDAR:-}" ]; then
    if yes_no "Add the Calendar card (the Hijri date and the coming Islamic days)?" Y; then CALENDAR=1; else CALENDAR=0; fi
  fi

  # The azan for Dhuhr, Asr, Maghrib and Isha, unless you put your own azan.mp3 in muslim-tv/azan/. A Shia voice
  # plays at Fajr too, so the Fajr question is skipped.
  if [ -z "${AZAN_VOICE:-}" ] && ! ls muslim-tv/azan/[Aa][Zz][Aa][Nn].* >/dev/null 2>&1; then
    voices=$( { echo regular; ls muslim-tv/azan-voices/sunni-*.mp3 muslim-tv/azan-voices/shia-*.mp3 2>/dev/null | sed 's#.*/##; s#\.mp3$##'; } )
    say
    say "The azan for Dhuhr, Asr, Maghrib and Isha (sunni- and shia- voices; shia- plays at Fajr too):"
    printf '%s\n' "$voices" | awk '{ printf "  %2d  %s\n", NR, $0 }'
    while [ -z "${AZAN_VOICE:-}" ]; do
      n=""; ask n "Which one?" 1
      [[ "$n" =~ ^[0-9]+$ ]] && AZAN_VOICE=$(printf '%s\n' "$voices" | awk -v n="$n" 'NR == n')
    done
  fi
  case "${AZAN_VOICE:-}" in shia-*) AZAN_FAJR_VOICE=${AZAN_FAJR_VOICE:-none} ;; esac

  # The Fajr azan voice, unless you put your own azan_fajr in muslim-tv/azan/.
  if [ -z "${AZAN_FAJR_VOICE:-}" ] && ! ls muslim-tv/azan/[Aa][Zz][Aa][Nn]_[Ff][Aa][Jj][Rr].* >/dev/null 2>&1; then
    voices=$(ls muslim-tv/azan-voices/fajr*.mp3 2>/dev/null | sed 's#.*/##; s#\.mp3$##' | sort | awk '$0 == "fajr" { print; next } { rest = rest $0 "\n" } END { printf "%s", rest }')
    if [ -n "$voices" ]; then
      say
      say "The Fajr azan (muslim-tv/azan-voices/README.md has who recited each):"
      printf '%s\n' "$voices" | awk '{ printf "  %d  %s\n", NR, $0 }'
      while [ -z "${AZAN_FAJR_VOICE:-}" ]; do
        n=""; ask n "Which one?" 1
        [[ "$n" =~ ^[0-9]+$ ]] && AZAN_FAJR_VOICE=$(printf '%s\n' "$voices" | awk -v n="$n" 'NR == n')
      done
    fi
  fi

  save_answers
  rm -f "$RESUME"

  # Nothing has changed on the TV yet: say what will happen, and ask.
  azan=""
  for f in muslim-tv/azan/*.mp3 muslim-tv/azan/*.m4a muslim-tv/azan/*.ogg; do
    [ -f "$f" ] && azan="$azan$(basename "$f") "
  done
  say
  say "Ready. This will:"
  say "  - save a backup of the TV's app list and settings in backup/"
  say "  - switch off $OFF_COUNT preinstalled apps from $SRC_LIST${KEPT:+ (keeping on: $KEPT)}"
  if [ "$GOOGLE_TV" = 1 ]; then
    say "  - install the clean home screen the Google TV way (Google's home app stays on in the background)"
  else
    say "  - install the clean home screen and make it Home (the TV's own home app is switched off, not deleted)"
  fi
  say "  - install Prayer Times for ${CITY_NAME:-the city you pick on the TV}, $([ "$CALENDAR" = 1 ] && echo "Calendar, ")and Weather"
  [ -n "${AZAN_FAJR_VOICE:-}" ] && [ "$AZAN_FAJR_VOICE" != none ] && azan="${azan}Fajr: $AZAN_FAJR_VOICE "
  case "${AZAN_VOICE:-}" in shia-*) azan="${azan}all five prayers: $AZAN_VOICE " ;; ?*) azan="${azan}other prayers: $AZAN_VOICE " ;; esac
  [ -n "$azan" ] || azan="none in muslim-tv/azan/, so the TV's notification sound plays (SETUP.md step 5)"
  say "  - azan: $azan"
  say "  - hadith wallpapers in Arabic with: $HADITH_LANG; Hijri offset: $HIJRI_OFFSET"
  say "The first build takes 10 to 15 minutes."
  [ "${GO:-}" = 1 ] || yes_no "Go ahead?" N || { say "Nothing was changed. Your answers are saved; run muslim-tv/setup.sh again when ready."; trap - EXIT; exit 0; }
  FROM=4
fi

# From step 5 on only the TV's folder is needed (an update); switching apps off needs the list made in step 3.
[ -n "${EXAMPLE:-}" ] || die "No answers saved yet: run muslim-tv/setup.sh without FROM first."
[ "$FROM" -ge 5 ] || [ -f "$MYLIST" ] || die "No answers saved yet: run muslim-tv/setup.sh without FROM first."
STOCK=""
[ -f "$MYLIST" ] && STOCK=$("$PY" -I muslim-tv/setup_helper.py stock "$MYLIST")
# An update (FROM=5 and on) skips the questions, so fill what they would have set: "-" means "choose the city on the TV".
CITY_LAT=${CITY_LAT:-}; CITY_LON=${CITY_LON:-}; CITY_CC=${CITY_CC:-}; CITY_NAME=${CITY_NAME:-}
[ "$CITY_LAT" = "-" ] && { CITY_LAT=""; CITY_LON=""; CITY_CC=""; CITY_NAME=""; }
CALENDAR=${CALENDAR:-1}; GOOGLE_TV=${GOOGLE_TV:-0}; HIJRI_OFFSET=${HIJRI_OFFSET:-0}; HADITH_LANG=${HADITH_LANG:-en}
export HIJRI_OFFSET HADITH_LANG EXAMPLE

# ---------------------------------------------------------------------------------------------------------------
if [ "$FROM" -le 4 ]; then
  step 4 "backup, then switching off the apps you don't use"
  dir="backup/setup-$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$dir"
  tv "pm list packages" > "$dir/packages.txt"
  tv "pm list packages -d" > "$dir/disabled-before.txt"
  tv "getprop" > "$dir/getprop.txt"
  for ns in global secure system; do tv "settings list $ns" > "$dir/settings-$ns.txt"; done
  cp "$MYLIST" "$dir/"
  say "Backup in $dir (it stays on this computer)."
  tools/disable.sh "$MYLIST"
fi

if [ "$FROM" -le 5 ]; then
  step 5 "building and installing the clean home screen (10 to 15 minutes the first time)"
  if [ "$GOOGLE_TV" = 1 ]; then
    STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 RESTORE_KEY_SERVICES=1 launcher/build-and-install.sh
  else
    launcher/build-and-install.sh
  fi
  # A screensaver that was switched off (Google's Ambient one, dreamx, is on most lists) leaves Android with none,
  # and then the TV goes to sleep where it used to show the screensaver. Use the launcher's clock instead.
  # Google's Ambient screensaver stays on with Muslim TV: switch it back on if an earlier setup switched it off.
  if tv "pm list packages -d com.google.android.apps.tv.dreamx" | grep -q dreamx; then
    tv "pm enable --user 0 com.google.android.apps.tv.dreamx" >/dev/null && say "Ambient screensaver switched back on."
  fi
  saver=$(tv "settings get secure screensaver_components" | head -n 1)
  saver_pkg=${saver%%/*}
  off=$(tv "pm list packages -d")
  if [ -z "$saver" ] || [ "$saver" = null ] || printf "%s\n" "$off" | grep -qx "package:$saver_pkg"; then
    tv "settings put secure screensaver_components com.gathin.tvhome/.ClockDream; settings put secure screensaver_enabled 1" >/dev/null
    say "Screensaver: the clock over the wallpapers (the TV's own one is switched off)."
  fi
fi

if [ "$FROM" -le 6 ]; then
  step 6 "Prayer Times, $([ "$CALENDAR" = 1 ] && echo "Calendar, ")Weather"
  CALENDAR=$CALENDAR AZAN_FAJR_VOICE=${AZAN_FAJR_VOICE:-} AZAN_VOICE=${AZAN_VOICE:-regular} CITY_LAT=$CITY_LAT CITY_LON=$CITY_LON CITY_CC=$CITY_CC CITY_NAME=$CITY_NAME \
    muslim-tv/install-addons.sh
fi

if [ "$FROM" -le 7 ]; then
  step 7 "hadith wallpapers and your TV's buttons"
  KEEP_GOOGLE_HOME=$GOOGLE_TV muslim-tv/make-theme.sh
fi

# ---------------------------------------------------------------------------------------------------------------
step 8 "closing ADB (for safety)"
rm -f "$RESUME"
say "All installed. Now on the TV:"
say "  1. Press Home. For each new app choose 'Show card' (or 'Keep hidden')."
if [ -n "$CITY_LAT" ]; then say "  2. Prayer Times and Weather already show ${CITY_NAME:-your city}."; else say "  2. Open Prayer Times and Weather once and pick your city in each."; fi
say "  3. Try the real remote: Home, Back, the app buttons, holding volume up and down."
say "  4. Then go to Developer options and turn USB debugging off (and Network or Wireless debugging, if on)."
if [ -t 0 ]; then
  read -r -p "Press Enter once USB debugging is off (or type s to keep it on for now). " reply || true
  if [ "${reply:-}" != s ]; then
    "$PY" -I tools/adb-closed.py "$TV_HOST" || say "It must say closed: check Developer options again, restart the TV, and run: $PY -I tools/adb-closed.py $TV_HOST"
  fi
fi
say
say "Done. Restart the TV once. To undo everything later, turn ADB on again and run:"
if [ "$GOOGLE_TV" = 1 ] || [ -z "$STOCK" ]; then
  say "  TV_HOST=<tv ip> LIST=$MYLIST muslim-tv/go-back.sh"
else
  say "  TV_HOST=<tv ip> LIST=$MYLIST STOCK=$STOCK muslim-tv/go-back.sh"
fi
say "Keep $MYLIST: it is the record of what was switched off."
