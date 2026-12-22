#!/usr/bin/env bash
# Builds the home-screen theme: many pictures, a different one every ROTATE minutes in a mixed order with no
# repeats (like Google's Ambient screensaver, but behind the apps on Home), with each picture's name under the
# buttons. Then pushes it to the TV. Run from the repo root:
#
#   TV_HOST=<tv ip> muslim-tv/make-theme.sh                  build and push
#   TV_HOST=<tv ip> muslim-tv/make-theme.sh --build-only     build muslim-tv/theme/ only, to look at it first
#   TV_HOST=<tv ip> ROTATE=10 muslim-tv/make-theme.sh        a new picture every 10 minutes (default 5)
#   TV_HOST=<tv ip> WALLPAPER=0 muslim-tv/make-theme.sh      no pictures: only your TV's buttons and dock settings
#
# Pictures:
# - Hadith pictures drawn in code from muslim-tv/hadith/hadith.json: the Arabic with its meaning in the TV's
#   language (Bangla, Urdu, Indonesian, Turkish, French or Arabic; English otherwise). HADITH_LANG=bn picks one
#   yourself (en, bn, ur, id, tr, fr, ar); HADITH=0 leaves them out.
# - Only if you ask: the repo's plain picture themes, e.g. SETS="twilight aerial" (all free to use: see each
#   theme's CREDITS.md). By default every picture carries a hadith.
# - Any photos of your own in muslim-tv/my-pictures/ (JPEG, PNG, WebP, HEIC), cropped to 16:9, shrunk and
#   darkened by tools/wallpaper_prep.py so the clock and apps stay readable.
#
# The settings start from your TV's folder in examples/ when it has a config.json (EXAMPLE=sony-bravia-vu31),
# or from THEME_BASE=path/to/config.json. KEEP_GOOGLE_HOME=1 is for a Google TV whose launcher was installed
# with STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 (see muslim-tv/SETUP.md). muslim-tv/theme/ and
# muslim-tv/my-pictures/ are not committed to git. Undo: TV_HOST=<tv ip> tools/theme.sh --reset
set -euo pipefail
cd "$(dirname "$0")/.."
SETS=${SETS:-}
ROTATE=${ROTATE:-5}
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe   # Windows (Git Bash)
[ -x "$PY" ] || { echo "Run first: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt"; exit 2; }

OUT=muslim-tv/theme
rm -rf "$OUT"
mkdir -p "$OUT/wallpapers"
if [ "${WALLPAPER:-1}" = 0 ]; then SETS=""; HADITH=0; fi
CAP="$OUT/wallpapers/captions.txt"
: > "$CAP"
n=0
for set in $SETS; do
  src=themes/$set/wallpapers
  [ -d "$src" ] || { echo "no theme $set, skipped"; continue; }
  for f in "$src"/*.jpg "$src"/*.jpeg "$src"/*.png "$src"/*.webp; do
    [ -f "$f" ] || continue
    name="$set-$(basename "$f")"
    cp "$f" "$OUT/wallpapers/$name"
    # Keep the picture's own caption, under its new name.
    cap=$(awk -F'\t' -v k="$(basename "$f")" '$1 == k { print $2 }' "$src/captions.txt" 2>/dev/null || true)
    [ -n "$cap" ] && printf '%s\t%s\n' "$name" "$cap" >> "$CAP"
    n=$((n + 1))
  done
done

# Hadith pictures drawn in code from muslim-tv/hadith/hadith.json (HADITH=0 leaves them out), in the TV's language.
if [ "${HADITH:-1}" = 1 ]; then
  "$PY" -c "import PIL" 2>/dev/null || "$PY" -m pip install -q -r tools/requirements-photos.txt
  lang=${HADITH_LANG:-}
  if [ -z "$lang" ] && [ -n "${TV_HOST:-}" ]; then
    # system_locales is "bn-BD,en-US" style; older TVs only have persist.sys.locale.
    loc=$("$PY" -I tools/tv.py "settings get system system_locales; getprop persist.sys.locale" 2>/dev/null \
          | tr -d '\r' | grep -v '^null$' | grep -v '^$' | head -n 1 || true)
    case "${loc%%[-_,]*}" in
      bn) lang=bn ;; ur) lang=ur ;; in|id) lang=id ;; tr) lang=tr ;; fr) lang=fr ;; ar) lang=ar ;; *) lang=en ;;
    esac
    echo "TV language: ${loc:-unknown}, so the hadith are in Arabic with: $lang (HADITH_LANG=en to change)"
  fi
  lang=${lang:-en}
  check=$("$PY" -I muslim-tv/hadith/make_wallpapers.py --check "$lang")
  case "$check" in
    *$'\t'*) echo "Note: ${check#*$'\t'}."
              echo "  Arabic, Bangla and Urdu need FriBiDi: see 'Hadith in your language' in muslim-tv/SETUP.md." ;;
  esac
  # Inside the repo, not /tmp: with MSYS_NO_PATHCONV=1 (setup.sh) Windows Python and Git Bash see different /tmp.
  tmp=$(mktemp -d muslim-tv/.tmp-XXXXXX)
  "$PY" -I muslim-tv/hadith/make_wallpapers.py "$tmp" "$lang" >/dev/null
  for f in "$tmp"/*.jpg; do
    [ -f "$f" ] || continue
    # No caption under the buttons: the source is already on the picture.
    cp "$f" "$OUT/wallpapers/hadith-$(basename "$f")"
    n=$((n + 1))
  done
  rm -rf "$tmp"
fi

if [ "${WALLPAPER:-1}" = 1 ] && ls muslim-tv/my-pictures/* >/dev/null 2>&1; then
  "$PY" -c "import PIL" 2>/dev/null || "$PY" -m pip install -q -r tools/requirements-photos.txt
  # Inside the repo, not /tmp: with MSYS_NO_PATHCONV=1 (setup.sh) Windows Python and Git Bash see different /tmp.
  tmp=$(mktemp -d muslim-tv/.tmp-XXXXXX)
  "$PY" -I tools/wallpaper_prep.py muslim-tv/my-pictures "$tmp"
  for f in "$tmp"/*.jpg; do
    [ -f "$f" ] || continue
    cp "$f" "$OUT/wallpapers/mine-$(basename "$f")"
    n=$((n + 1))
  done
  rm -rf "$tmp"
fi

# No repeats: shuffle the whole set once here, number the files in that order, and let the TV walk through
# them one by one. Every picture (and every hadith) shows once before any comes back. Run again for a new order.
"$PY" -I - "$OUT/wallpapers" <<'PYEOF'
import os, random, sys
d = sys.argv[1]
cap_path = os.path.join(d, "captions.txt")
caps = dict(l.rstrip("\n").split("\t", 1) for l in open(cap_path, encoding="utf-8") if "\t" in l)
files = sorted(f for f in os.listdir(d) if f != "captions.txt")
random.shuffle(files)
out = []
for i, f in enumerate(files, 1):
    new = "%03d-%s" % (i, f)
    os.rename(os.path.join(d, f), os.path.join(d, new))
    if f in caps:
        out.append(new + "\t" + caps[f])
open(cap_path, "w", encoding="utf-8").write("\n".join(out) + "\n")
PYEOF

# The theme starts from your TV's own settings when its examples/ folder has them (EXAMPLE=<folder>), or from
# THEME_BASE; the wallpaper keys go on top. KEEP_GOOGLE_HOME=1: Google TV's home app stays enabled and answers the
# remote's app buttons as before, Home goes on to this launcher (stock_home_redirect, HomeKeyService), and with
# key_filter off a held volume key ramps; on other TVs volume_pauses_filter makes it ramp.
base=${THEME_BASE:-}
if [ -z "$base" ] && [ -n "${EXAMPLE:-}" ]; then base="examples/$EXAMPLE/config.json"; fi
if [ -n "$base" ] && [ ! -f "$base" ]; then echo "No $base: starting from the launcher's own settings."; base=""; fi
"$PY" -I - "$base" "$OUT/config.json" "$ROTATE" "${WALLPAPER:-1}" "${KEEP_GOOGLE_HOME:-0}" <<'PYEOF'
import json, os, sys
src, dst, rotate, wallpaper = sys.argv[1], sys.argv[2], int(sys.argv[3]), sys.argv[4] == "1"
cfg = json.load(open(src, encoding="utf-8")) if src else {}
# The Hijri date above the date (hijri_offset moves it a day for the local moon sighting: HIJRI_OFFSET=-1).
cfg.update({"hijri_date": True, "hijri_offset": int(os.environ.get("HIJRI_OFFSET", "0"))})
# A held volume key ramps on every TV: where the key helpers filter keys, a volume press pauses them for 4 s
# (docs/TROUBLESHOOTING.md, volume_pauses_filter). With key_filter off (the Google TV way) it does nothing.
cfg["volume_pauses_filter"] = True
if sys.argv[5] == "1":
    # With the TV's app buttons in app_keys (the Sony lists have them), the helper filters keys and catches Home
    # itself, so Google's home screen never flashes up first; volume_pauses_filter keeps a held volume key ramping.
    # Without app_keys the filter stays off and Google's home app answers the buttons, with a brief flash on Home.
    cfg.update({"stock_home_redirect": "com.google.android.apps.tv.launcherx",
                "key_filter": bool(cfg.get("app_keys")), "restore_key_services": True})
if wallpaper:
    cfg.update({"wallpaper": True, "wallpaper_rotation_minutes": rotate, "wallpaper_order": "sequential",
                "wallpaper_captions": True, "wallpaper_dim": 30, "ambient_glow": False,
                "dock_glass": True, "dock_opacity": 60,
                # No big app name over the prayer line, and round Wi-Fi and Settings buttons clear of the hadith.
                "dock_title": False, "icon_only_buttons": True,
                # The next prayer and the day's five on a dark glass card, one cell each.
                "day_card": True})
json.dump(cfg, open(dst, "w", encoding="utf-8"), indent=2)
PYEOF
if [ "$n" = 0 ]; then echo "Theme in $OUT: the remote buttons and dock, no pictures."; else echo "Theme in $OUT: $n pictures, a new one every $ROTATE minutes in a mixed order, each once before any repeats."; fi

if [ "$n" = 0 ]; then rm -rf "$OUT/wallpapers"; fi

[ "${1:-}" = "--build-only" ] && exit 0
: "${TV_HOST:?Set TV_HOST to the IP address of the TV, e.g. TV_HOST=192.168.1.50}"
tools/theme.sh "$OUT"
