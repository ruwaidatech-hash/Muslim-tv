# Azan voices that come with Muslim TV

Fajr azans you can pick for your TV. Each is a full Fajr azan, with "as-salatu khayrun min an-nawm", so it plays at
Fajr only.

| Voice | File | Length |
|---|---|---|
| Azan fajr (the default) | `fajr.mp3` | 3 min 9 s |
| Sheikh Mishary Rashid Alafasy | `fajr-mishary-alafasy.mp3` | 3 min 4 s |
| Sheikh Abdul Wali Al-Arkani | `fajr-abdul-wali-al-arkani.mp3` | 2 min 39 s |

**Choosing one.** `muslim-tv/setup.sh` asks which voice you want. With the step-by-step guide, put the voice's name
in front of the install command, for example:

```bash
AZAN_FAJR_VOICE=fajr-mishary-alafasy muslim-tv/install-addons.sh
```

A recording of your own still wins: an `azan_fajr.mp3` in `muslim-tv/azan/` plays instead of any voice here. The
other four prayers use your `azan.mp3` (see `muslim-tv/azan/README.md`); with none, the TV's notification sound plays.

**Rights.** These recordings are shared in this repository with permission. They are not covered by the repository's
MIT licence: don't reuse them outside Muslim TV without the reciters' or publishers' permission. A rights holder who
wants a recording removed can open an issue, and it will be taken out.
