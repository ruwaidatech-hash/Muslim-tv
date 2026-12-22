# Azan voices that come with Muslim TV

**Fajr.** Each is a full Fajr azan, with "as-salatu khayrun min an-nawm", so it plays at Fajr only.

| Voice | File | Length |
|---|---|---|
| Azan fajr (the default) | `fajr.mp3` | 3 min 9 s |
| Fajr adhan, a second voice | `fajr-2.mp3` | 3 min 11 s |
| Sheikh Mishary Rashid Alafasy | `fajr-mishary-alafasy.mp3` | 3 min 4 s |
| Sheikh Abdul Wali Al-Arkani | `fajr-abdul-wali-al-arkani.mp3` | 2 min 39 s |

**Dhuhr, Asr, Maghrib and Isha.** The regular azan, without the Fajr words.

| Voice | File | Length |
|---|---|---|
| Regular azan (the default) | `regular.mp3` | 2 min 13 s |

**More voices for Dhuhr, Asr, Maghrib and Isha (Sunni).** From the PrayTimes.org collection. These have no separate
Fajr version: the Fajr voice above still plays at Fajr.

| Voice | File | Length |
|---|---|---|
| Abdul Basit | `sunni-abdul-basit.mp3` | 3 min 26 s |
| Abdul Ghaffar | `sunni-abdul-ghaffar.mp3` | 3 min 6 s |
| Abdul Hakam | `sunni-abdul-hakam.mp3` | 3 min 10 s |
| Al-Hussaini | `sunni-al-hussaini.mp3` | 3 min 16 s |
| Al-Aqsa adhan | `sunni-alaqsa.mp3` | 3 min 45 s |
| Bakir Bash | `sunni-bakir-bash.mp3` | 5 min 47 s |
| Egypt adhan | `sunni-egypt.mp3` | 3 min 3 s |
| Hafez | `sunni-hafez.mp3` | 2 min 47 s |
| Hafiz Murad | `sunni-hafiz-murad.mp3` | 1 min 42 s |
| Halab (Aleppo) adhan | `sunni-halab.mp3` | 3 min 43 s |
| Madinah adhan | `sunni-madinah.mp3` | 1 min 36 s |
| Makkah adhan | `sunni-makkah.mp3` | 3 min 21 s |
| Minshawi | `sunni-minshawi.mp3` | 3 min 55 s |
| Naghshbandi | `sunni-naghshbandi.mp3` | 2 min 42 s |
| Saber | `sunni-saber.mp3` | 2 min 29 s |
| Sharif Doman | `sunni-sharif-doman.mp3` | 4 min 41 s |
| Yusuf Islam | `sunni-yusuf-islam.mp3` | 1 min 39 s |

**Shia azans.** From the PrayTimes.org collection. A Shia azan has no "as-salatu khayrun min an-nawm", so the chosen
voice plays at all five prayers, Fajr included.

| Voice | File | Length |
|---|---|---|
| Aghati | `shia-aghati.mp3` | 3 min 47 s |
| Ghalwash | `shia-ghalwash.mp3` | 5 min 54 s |
| Kazem Zadeh | `shia-kazem-zadeh.mp3` | 5 min 26 s |
| Moazzen Zadeh | `shia-moazzen-zadeh.mp3` | 4 min 30 s |
| Mohammad Zadeh | `shia-mohammad-zadeh.mp3` | 3 min 26 s |
| Rezaeian | `shia-rezaeian.mp3` | 4 min 54 s |
| Rowhani Nejad | `shia-rowhani-nejad.mp3` | 4 min 1 s |
| Salimi | `shia-salimi.mp3` | 4 min 16 s |
| Sharif | `shia-sharif.mp3` | 3 min 39 s |
| Sobhdel | `shia-sobhdel.mp3` | 5 min 2 s |
| Tasvieh-Chi | `shia-tasvieh-chi.mp3` | 3 min 10 s |
| Tookhi | `shia-tookhi.mp3` | 3 min 27 s |

**Choosing one.** `muslim-tv/setup.sh` asks which voice you want. With the step-by-step guide, put the voice's name
in front of the install command, for example:

```bash
AZAN_FAJR_VOICE=fajr-mishary-alafasy muslim-tv/install-addons.sh
```

`AZAN_VOICE=<file name>` does the same for the other four prayers (default `regular`); with a `shia-` voice it plays
at Fajr too. A recording of your own still
wins: an `azan_fajr.mp3` or `azan.mp3` in `muslim-tv/azan/` plays instead of the voices here
(see `muslim-tv/azan/README.md`).

**Rights.** These recordings are shared in this repository with permission (the Sunni and Shia azans are
from the PrayTimes.org collection, under the licence the project holds). They are not covered by the repository's
MIT licence: don't reuse them outside Muslim TV without the reciters' or publishers' permission. A rights holder who
wants a recording removed can open an issue, and it will be taken out.
