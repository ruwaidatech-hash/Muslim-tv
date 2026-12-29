#!/usr/bin/env python3
"""The small jobs muslim-tv/setup.sh hands to Python. Each prints plain tab-separated lines for the script.

    setup_helper.py find <words ...>               the examples/ folders that best match a TV's brand and model
    setup_helper.py apps <list>                     the list's active lines: number, package, its comment
    setup_helper.py keep <list> <out> [numbers]     copy the list to <out> with those lines turned off ("#")
    setup_helper.py stock <list>                    the package on the list's "Stock launcher:" line, if any
    setup_helper.py city <name>                     up to 8 places from Open-Meteo's geocoding (no key):
                                                    latitude, longitude, country code, "City, Region, Country"
    setup_helper.py lang <locale>                   the hadith language for a TV locale (bn-BD -> bn; else en)

Only `city` uses the network, and it sends only the typed name, as the Prayer Times app does on the TV.
"""
import json
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
EXAMPLES = ROOT / "examples"
PACKAGE = re.compile(r"^([A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)\s*(?:#\s?(.*))?$")
HADITH_LANGS = {"bn": "bn", "ur": "ur", "in": "id", "id": "id", "tr": "tr", "fr": "fr", "ar": "ar"}


def words(text):
    return [w for w in re.split(r"[^a-z0-9]+", text.lower()) if len(w) >= 2]


def find(query, examples=EXAMPLES, limit=10):
    """[(score, folder, os, tv)] for the folders whose name or tv.json shares words with the query."""
    q = set(words(" ".join(query)))
    out = []
    for d in sorted(p for p in examples.iterdir() if (p / "debloat.txt").is_file()):
        meta = {}
        if (d / "tv.json").is_file():
            try:
                meta = json.loads((d / "tv.json").read_text(encoding="utf-8"))
            except ValueError:
                meta = {}
        text = " ".join([d.name, meta.get("tv", ""), meta.get("brand", ""), meta.get("os", "")]).lower()
        have = set(words(text))
        score = 0
        for w in q:
            if w in have:
                score += 2
            elif len(w) >= 4 and w in text:
                score += 1
        if score:
            out.append((score, d.name, meta.get("os", ""), meta.get("tv", d.name)))
    out.sort(key=lambda r: (-r[0], r[1]))
    return out[:limit]


# Muslim TV always keeps these on, whatever the TV's list says: Google's Ambient screensaver, without which the
# TV goes to sleep where it used to show the screensaver.
ALWAYS_KEEP = {"com.google.android.apps.tv.dreamx"}


def active_lines(path, always_keep=False):
    """[(line index, package, comment)] for every line the list switches off (and that Muslim TV lets go)."""
    rows = []
    for i, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines()):
        m = PACKAGE.match(line.strip())
        if m and (always_keep or m.group(1) not in ALWAYS_KEEP):
            rows.append((i, m.group(1), (m.group(2) or "").strip()))
    return rows


def keep(path, out, numbers):
    """Write the list to out with the chosen apps (1-based, as `apps` numbers them) commented out.

    Returns (kept packages, number still switched off). Numbers that are not on the list are refused.
    """
    rows = active_lines(path)
    chosen = set()
    for n in numbers:
        if not n.isdigit() or not 1 <= int(n) <= len(rows):
            raise ValueError("%s is not a number from 1 to %d" % (n, len(rows)))
        chosen.add(int(n))
    lines = Path(path).read_text(encoding="utf-8").splitlines()
    kept = []
    for k, (i, pkg, _) in enumerate(rows, 1):
        if k in chosen:
            lines[i] = "# kept on by muslim-tv/setup.sh: " + lines[i]
            kept.append(pkg)
    for i, pkg, _ in active_lines(path, always_keep=True):
        if pkg in ALWAYS_KEEP:
            lines[i] = "# kept on by Muslim TV (the screensaver): " + lines[i]
    head = ["# Your copy of %s, made by muslim-tv/setup.sh." % Path(path).as_posix(),
            "# Keep this file: muslim-tv/go-back.sh needs it (LIST=muslim-tv/my-tv-list.txt) to switch these apps back on.",
            "#"]
    Path(out).write_text("\n".join(head + lines) + "\n", encoding="utf-8", newline="\n")
    return kept, len(rows) - len(kept)


def stock(path):
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        m = re.match(r"#\s*Stock launcher:\s*([A-Za-z][A-Za-z0-9_.]+[A-Za-z0-9_])", line)
        if m:
            return m.group(1)
    return ""


def places(answer):
    """The geocoding answer (parsed JSON) as [(lat, lon, country code, label)]."""
    out = []
    for r in answer.get("results") or []:
        region = r.get("admin1") or ""
        label = r.get("name", "") + (", " + region if region and region != r.get("name") else "") \
            + (", " + r["country"] if r.get("country") else "")
        out.append(("%.4f" % r["latitude"], "%.4f" % r["longitude"], (r.get("country_code") or "").upper(), label))
    return out


def city(name):
    url = "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json&name=" + urllib.parse.quote(name.strip())
    req = urllib.request.Request(url, headers={"User-Agent": "MuslimTV-setup/1.0"})
    with urllib.request.urlopen(req, timeout=15) as r:
        return places(json.loads(r.read().decode("utf-8")))


def lang(locale):
    return HADITH_LANGS.get(re.split(r"[-_,]", locale.strip().lower() or "en")[0], "en")


def main(argv):
    if len(argv) < 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    cmd, args = argv[1], argv[2:]
    clean = lambda s: s.replace("\t", " ").replace("\n", " ")
    try:
        if cmd == "find":
            for score, folder, os_name, tv in find(args):
                print("%s\t%s\t%s" % (folder, clean(os_name), clean(tv)))
        elif cmd == "apps" and len(args) == 1:
            for k, (_, pkg, comment) in enumerate(active_lines(args[0]), 1):
                print("%d\t%s\t%s" % (k, pkg, clean(comment)))
        elif cmd == "keep" and len(args) >= 2:
            kept, off = keep(args[0], args[1], " ".join(args[2:]).replace(",", " ").split())
            print("%d\t%s" % (off, " ".join(kept)))
        elif cmd == "stock" and len(args) == 1:
            print(stock(args[0]))
        elif cmd == "city" and args:
            for row in city(" ".join(args)):
                print("\t".join(clean(x) for x in row))
        elif cmd == "lang" and len(args) <= 1:
            print(lang(args[0] if args else ""))
        else:
            print(__doc__.strip(), file=sys.stderr)
            return 2
    except (OSError, ValueError) as e:
        print("error: %s" % e, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    # Lists name TVs in many alphabets. On Windows a pipe would use the PC's old code page and stop at the first letter
    # it lacks, so the setup window said "No tested list". (python -I also ignores PYTHONIOENCODING.)
    for _stream in (sys.stdout, sys.stderr):
        _stream.reconfigure(encoding="utf-8", errors="replace")
    sys.exit(main(sys.argv))
