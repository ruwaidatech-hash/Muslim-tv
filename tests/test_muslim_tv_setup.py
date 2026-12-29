"""muslim-tv/setup.sh, the one-command setup, and the pieces it leans on.

- muslim-tv/setup_helper.py finds a TV's list in examples/, numbers the apps a list switches off, writes the
  person's copy with the apps they keep turned into comments (the copy tools/disable.sh and go-back.sh read),
  reads the "Stock launcher:" line and turns a geocoding answer into places. All of that is read offline here;
  the network call itself is not made.
- muslim-tv/install-addons.sh writes the starting city and the Hijri offset into the add-ons' config.xml for
  one build. Its Python block is run here on copies of the real files: the values land in the right elements,
  odd characters are escaped for Android, and bad values are refused.
- The scripts are executable in the checkout, the answers and the copied list stay out of git, and SETUP.md
  and the README point at the one command.

Nothing here reaches a TV. Run from the repository root: python3 -m unittest discover -s tests -v
"""
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MT = ROOT / "muslim-tv"

spec = importlib.util.spec_from_file_location("setup_helper", MT / "setup_helper.py")
helper = importlib.util.module_from_spec(spec)
spec.loader.exec_module(helper)

LIST = """# Some TV, Google TV 14
# Stock launcher: com.google.android.apps.tv.launcherx (Google TV); pass it to restore.sh as above.
#
com.vendor.promos                 # promos
# com.vendor.kept                 # kept by the list's author
com.netflix.ninja                 # Netflix
com.vendor.store
"""


class SetupHelperTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.tmp)
        self.list = self.tmp / "debloat.txt"
        self.list.write_text(LIST, encoding="utf-8")

    def test_apps_numbers_only_active_lines(self):
        rows = helper.active_lines(self.list)
        self.assertEqual([r[1] for r in rows], ["com.vendor.promos", "com.netflix.ninja", "com.vendor.store"])
        self.assertEqual(rows[1][2], "Netflix")

    def test_keep_comments_out_the_chosen_apps(self):
        out = self.tmp / "mine.txt"
        kept, off = helper.keep(self.list, out, ["2"])
        self.assertEqual((kept, off), (["com.netflix.ninja"], 2))
        text = out.read_text(encoding="utf-8")
        self.assertIn("# kept on by muslim-tv/setup.sh: com.netflix.ninja", text)
        self.assertRegex(text, r"(?m)^com\.vendor\.promos")
        self.assertRegex(text, r"(?m)^com\.vendor\.store")
        self.assertEqual([r[1] for r in helper.active_lines(out)], ["com.vendor.promos", "com.vendor.store"])
        self.assertIn("go-back.sh", text)

    def test_keep_refuses_numbers_off_the_list(self):
        for bad in (["0"], ["4"], ["two"]):
            with self.assertRaises(ValueError):
                helper.keep(self.list, self.tmp / "x.txt", bad)

    def test_stock_launcher_line(self):
        self.assertEqual(helper.stock(self.list), "com.google.android.apps.tv.launcherx")
        self.list.write_text("com.a.b\n", encoding="utf-8")
        self.assertEqual(helper.stock(self.list), "")

    def test_find_matches_brand_and_model(self):
        ex = self.tmp / "examples"
        for name, tv in (("sony-bravia-vu31", "Sony BRAVIA VU31 4K"), ("tcl-55c645", "TCL 55C645")):
            (ex / name).mkdir(parents=True)
            (ex / name / "debloat.txt").write_text("com.a.b\n", encoding="utf-8")
            (ex / name / "tv.json").write_text('{"tv": "%s", "os": "Google TV 14", "brand": "x"}' % tv,
                                               encoding="utf-8")
        found = helper.find(["Sony", "BRAVIA_VU31_4K"], examples=ex)
        self.assertEqual(found[0][1], "sony-bravia-vu31")
        self.assertEqual(helper.find(["zzz"], examples=ex), [])

    def test_find_on_the_real_examples(self):
        self.assertEqual(helper.find(["sony", "bravia", "vu31"])[0][1][:16], "sony-bravia-vu31")

    def test_find_and_apps_print_any_alphabet(self):
        """As the Windows app runs them: python -I into a pipe, where Windows would use its old code page."""
        env = dict(os.environ, PYTHONIOENCODING="cp1252", LC_ALL="C")
        for args in (["find", "TCL", "TCL", "43S5K"], ["apps", "examples/tcl-43s5k/debloat.txt"]):
            out = subprocess.run([sys.executable, "-I", "muslim-tv/setup_helper.py", *args], cwd=ROOT, env=env,
                                 capture_output=True)
            self.assertEqual(out.returncode, 0, out.stderr)
            self.assertTrue(out.stdout.decode("utf-8").strip())

    def test_places_from_a_geocoding_answer(self):
        answer = {"results": [{"name": "Dhanmondi", "admin1": "Dhaka Division", "country": "Bangladesh",
                               "country_code": "bd", "latitude": 23.7461, "longitude": 90.3742},
                              {"name": "Dhaka", "admin1": "Dhaka", "country": "Bangladesh",
                               "country_code": "BD", "latitude": 23.7104, "longitude": 90.40744}]}
        self.assertEqual(helper.places(answer), [
            ("23.7461", "90.3742", "BD", "Dhanmondi, Dhaka Division, Bangladesh"),
            ("23.7104", "90.4074", "BD", "Dhaka, Bangladesh")])
        self.assertEqual(helper.places({}), [])

    def test_hadith_language_from_locale(self):
        for loc, want in (("bn-BD", "bn"), ("ur_PK", "ur"), ("in-ID,en-US", "id"), ("de-DE", "en"), ("", "en")):
            self.assertEqual(helper.lang(loc), want, loc)


def config_block():
    text = (MT / "install-addons.sh").read_text(encoding="utf-8")
    m = re.search(r"<<'PYEOF'\n(.*?)\nPYEOF", text, re.S)
    return m.group(1)


class InstallAddonsConfigTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.tmp)
        self.prayer = self.tmp / "prayer.xml"
        self.cal = self.tmp / "calendar.xml"
        shutil.copy(ROOT / "addons/prayer-times/app/src/main/res/values/config.xml", self.prayer)
        shutil.copy(ROOT / "addons/calendar/app/src/main/res/values/config.xml", self.cal)

    def run_block(self, **env):
        e = {k: v for k, v in os.environ.items() if not k.startswith("CITY_") and k != "HIJRI_OFFSET"}
        e.update(env)
        return subprocess.run([sys.executable, "-I", "-c", config_block(), str(self.prayer), str(self.cal)],
                              env=e, capture_output=True, text=True, encoding="utf-8")

    def test_nothing_given_changes_nothing(self):
        before = self.prayer.read_bytes(), self.cal.read_bytes()
        self.assertEqual(self.run_block().returncode, 0)
        self.assertEqual((self.prayer.read_bytes(), self.cal.read_bytes()), before)

    def test_city_and_offset_land_in_their_elements(self):
        r = self.run_block(CITY_LAT="23.71044", CITY_LON="90.4074", CITY_CC="bd",
                           CITY_NAME="O'Hare & \"Dhaka\"", HIJRI_OFFSET="-1")
        self.assertEqual(r.returncode, 0, r.stderr)
        p = self.prayer.read_text(encoding="utf-8")
        self.assertIn('<string name="latitude" translatable="false">23.7104</string>', p)
        self.assertIn('<string name="longitude" translatable="false">90.4074</string>', p)
        self.assertIn('<string name="country" translatable="false">BD</string>', p)
        self.assertIn('<string name="place" translatable="false">O\\\'Hare &amp; \\"Dhaka\\"</string>', p)
        self.assertIn('<integer name="hijri_offset">-1</integer>', self.cal.read_text(encoding="utf-8"))

    def test_bad_values_are_refused(self):
        for env in ({"CITY_LAT": "x", "CITY_LON": "1"}, {"CITY_LAT": "95", "CITY_LON": "1"},
                    {"CITY_LAT": "1", "CITY_LON": "1", "CITY_CC": "BGD"}, {"HIJRI_OFFSET": "3"},
                    {"HIJRI_OFFSET": "one"}):
            self.assertNotEqual(self.run_block(**env).returncode, 0, env)

    def test_config_files_are_put_back(self):
        text = (MT / "install-addons.sh").read_text(encoding="utf-8")
        self.assertIn("trap put_back EXIT", text)
        # The copies are taken before the block that edits the files runs.
        self.assertLess(text.index('cp "$PRAYER_CFG" "$KEEP/prayer.xml"'), text.index("<<'PYEOF'"))


class SetupScriptTest(unittest.TestCase):
    def test_scripts_are_executable_in_git(self):
        out = subprocess.run(["git", "ls-files", "-s", "muslim-tv/setup.sh", "muslim-tv/setup_helper.py"],
                             cwd=ROOT, capture_output=True, text=True)
        if out.returncode != 0 or not out.stdout.strip():
            self.skipTest("not a git checkout, or the files are not added yet")
        for line in out.stdout.splitlines():
            if line.endswith("setup.sh"):
                self.assertTrue(line.startswith("100755"), line)

    def test_private_files_stay_out_of_git(self):
        ignore = (MT / ".gitignore").read_text(encoding="utf-8").split()
        for name in ("setup-answers.txt", "setup-resume.txt", "my-tv-list.txt"):
            self.assertIn(name, ignore)

    def test_asks_before_changing_the_tv(self):
        text = (MT / "setup.sh").read_text(encoding="utf-8")
        self.assertLess(text.index('yes_no "Go ahead?" N'), text.index("tools/disable.sh"))
        self.assertLess(text.index("backup/setup-"), text.index('tools/disable.sh "$MYLIST"'))
        self.assertNotIn("pm uninstall", text)

    def test_bash_syntax(self):
        bash = shutil.which("bash")
        if not bash:
            self.skipTest("no bash")
        for name in ("setup.sh", "install-addons.sh"):
            # A relative path with forward slashes: Windows' bash.exe (WSL) cannot read C:\... paths.
            r = subprocess.run([bash, "-n", "muslim-tv/" + name], cwd=ROOT, capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, name + ": " + r.stderr)

    def test_fajr_voices_are_listed_and_the_default_exists(self):
        voices = MT / "azan-voices"
        self.assertTrue((voices / "fajr.mp3").is_file(), "the default Fajr voice is fajr.mp3")
        readme = (voices / "README.md").read_text(encoding="utf-8")
        self.assertIn("permission", readme)
        for mp3 in voices.glob("*.mp3"):
            self.assertIn("`%s`" % mp3.name, readme, mp3.name + " needs a row in azan-voices/README.md")
            self.assertRegex(mp3.stem, r"^[a-z0-9-]+$", "install-addons.sh only takes such names")
            self.assertLess(mp3.stat().st_size, 7 * 1024 * 1024, mp3.name + " is too big for a TV app")
            self.assertEqual(mp3.read_bytes()[:3], b"ID3", mp3.name + " is not an MP3 with a tag")

    def test_install_uses_a_voice_only_without_an_own_fajr_file(self):
        text = (MT / "install-addons.sh").read_text(encoding="utf-8")
        own = text.index('for f in muslim-tv/azan/*; do')
        voice = text.index('cp "muslim-tv/azan-voices/$voice.mp3" "$RAW/azan_fajr.mp3"')
        self.assertLess(own, voice, "your own files are copied first, so an own azan_fajr wins")
        self.assertIn('if ! ls "$RAW"/azan_fajr.* >/dev/null 2>&1; then', text)
        self.assertIn("${AZAN_FAJR_VOICE:-fajr}", text)

    def test_regular_azan_is_the_default_for_the_other_prayers(self):
        self.assertTrue((MT / "azan-voices" / "regular.mp3").is_file())
        text = (MT / "install-addons.sh").read_text(encoding="utf-8")
        self.assertIn("${AZAN_VOICE:-regular}", text)
        self.assertLess(text.index('for f in muslim-tv/azan/*; do'),
                        text.index('cp "muslim-tv/azan-voices/$voice.mp3" "$RAW/azan.mp3"'),
                        "your own azan.mp3 is copied first, so it wins")
        setup = (MT / "setup.sh").read_text(encoding="utf-8")
        self.assertIn("muslim-tv/azan-voices/fajr*.mp3", setup, "the Fajr question lists Fajr voices only")

    def test_docs_point_at_the_one_command(self):
        self.assertIn("muslim-tv/setup.sh", (MT / "SETUP.md").read_text(encoding="utf-8"))
        self.assertIn("muslim-tv/setup.sh", (ROOT / "README.md").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
