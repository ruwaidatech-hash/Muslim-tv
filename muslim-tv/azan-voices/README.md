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

**Choosing one.** `muslim-tv/setup.sh` asks which voice you want. With the step-by-step guide, put the voice's name
in front of the install command, for example:

```bash
AZAN_FAJR_VOICE=fajr-mishary-alafasy muslim-tv/install-addons.sh
```

`AZAN_VOICE=<file name>` does the same for the other four prayers (default `regular`). A recording of your own still
wins: an `azan_fajr.mp3` or `azan.mp3` in `muslim-tv/azan/` plays instead of the voices here
(see `muslim-tv/azan/README.md`).

**Rights.** These recordings are shared in this repository with permission. They are not covered by the repository's
MIT licence: don't reuse them outside Muslim TV without the reciters' or publishers' permission. A rights holder who
wants a recording removed can open an issue, and it will be taken out.
