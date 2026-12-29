"""Prayer Times' home line and the Weather add-on show the same place's weather, so both must ask Open-Meteo for the
same model and use the same words, units and rain-to-snow rule."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = (ROOT / "addons/prayer-times/app/src/main/java/com/majnioui/tv/prayer/HomeWeather.java").read_text(encoding="utf-8")
APP = ROOT / "addons/weather/app/src/main"
PAGE = (APP / "java/io/github/sumyabazar1/weather/Forecast.java").read_text(encoding="utf-8")
STRINGS = dict(re.findall(r'<string name="(\w+)">([^<]*)<', (APP / "res/values/strings.xml").read_text(encoding="utf-8")))


def method(java, start):
    """The body of the method whose signature starts with start, as one line."""
    body = java[java.index(start):]
    return " ".join(body[:body.index("\n    }")].split())


def words(java, start, word):
    """{WMO code: what it is called} from a switch; a day/night pair stays a pair."""
    out = {}
    for cases, result in re.findall(r"((?:case \d+: ?)+)return ([^;]+);", method(java, start)):
        said = tuple(word(w) for w in re.findall(r'R\.string\.\w+|"[^"]+"', result))
        for code in re.findall(r"\d+", cases):
            out[int(code)] = said
    return out


class HomeAndWeatherAgreeTest(unittest.TestCase):
    def test_the_same_model(self):
        model = re.findall(r"models=(\w+)", PAGE)
        self.assertEqual(1, len(model))
        self.assertEqual(model, re.findall(r"models=(\w+)", HOME))

    def test_the_same_words(self):
        page = words(PAGE, "static int sky(", lambda w: STRINGS[w.split(".")[-1]])
        self.assertGreater(len(page), 20)
        self.assertEqual(page, words(HOME, "static String describe(", lambda w: w.strip('"')))

    def test_the_same_snow_rule(self):
        for start in ("static int snowIfCold(", "double wetBulb("):
            self.assertEqual(method(PAGE, start), method(HOME, start))

    def test_the_same_countries_in_fahrenheit(self):
        self.assertEqual(re.findall(r'"([A-Z]{2})"', method(PAGE, "static boolean usesFahrenheit(")),
                         re.findall(r'"([A-Z]{2})"\.equals\(where\.country\)', HOME))


if __name__ == "__main__":
    unittest.main()
