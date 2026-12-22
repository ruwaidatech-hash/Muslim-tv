# Muslim TV Setup for Windows

The Windows app families download from [GitHub Releases](https://github.com/ruwaidatech-hash/Muslim-tv/releases):
one zip, no Git, Java, Android tools or terminal. It asks a few things in one window (the TV's address, which of the
TV's apps the family uses, the hadith language), then runs the same `muslim-tv/setup.sh` steps as the terminal setup,
with ready-made apps. The city, the azan voices and the Calendar's holidays are chosen on the TV.

| File | What it is |
|---|---|
| `muslim_tv_setup.py` | The window (tkinter). Run from source: `python muslim_tv_setup.py --bundle <folder build.py made>` |
| `build.py` | Builds and signs the apps and puts the folder and zip together (its first lines say how) |

The ready-made apps are signed with the Muslim TV release key, which never goes in the repo. A TV only accepts an
update signed with the same key as the app it has, so keep that key and its password backed up. A TV set up from the
source before (signed with that computer's own key) gets its Muslim TV apps replaced once, the first time it is
updated with this app: Prayer Times then asks for the city again.

What the zip holds besides the repo's own files: a portable [Python](https://www.python.org) 3.13 (PSF licence) with
the packages in `tools/requirements*.txt`, [MinGit](https://github.com/git-for-windows/git) (GPL-2.0, its bash runs the
setup scripts) and [GNU FriBiDi](https://github.com/fribidi/fribidi) (LGPL-2.1, for Arabic, Bangla and Urdu letters).
