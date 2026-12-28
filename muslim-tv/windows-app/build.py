"""Puts the Windows "Muslim TV Setup" folder together, and zips it for GitHub Releases.

Run on a Windows computer that has the build tools (JDK 17, Android SDK 34), from the repo root:

    set MUSLIMTV_KEYSTORE=C:\\path\\release.jks
    set MUSLIMTV_KEYPASS=...
    tools\\venv\\Scripts\\python.exe muslim-tv\\windows-app\\build.py <work folder>

It makes <work folder>/MuslimTV-Setup-v<version>/ and <work folder>/MuslimTV-Setup-v<version>.zip, the version
being muslim-tv/VERSION. Each version is its own GitHub release (tag v<version>); older ones stay there as the archive.

    Muslim TV Setup.exe     the window (muslim_tv_setup.py, made with PyInstaller)
    app/                    the repo's setup scripts, tools and TV lists (from git, so nothing private)
    app/prebuilt/           the launcher, Prayer Times, Calendar and Weather, built here and signed with the
                            Muslim TV release key (keep that key safe: a TV only takes updates signed with it)
    app/tools/venv/Scripts/ a portable Python 3.13 with the tools' packages
    app/fribidi/            FriBiDi, so the hadith pictures can join Arabic, Bangla and Urdu letters
    git/                    MinGit (Git for Windows' portable bash and commands), to run the setup scripts

Downloads Python, MinGit and FriBiDi from python.org, GitHub and MSYS2 the first time (kept in <work>/dl/).
"""
import glob
import json
import os
import shutil
import subprocess
import sys
import tarfile
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
PY_VERSION = "3.13.17"
FRIBIDI = "mingw-w64-ucrt-x86_64-fribidi-1.0.18-1-any.pkg.tar.zst"
ADDONS = [("prayer-times", "prayer-times"), ("calendar", "calendar"), ("weather", "weather")]
# What goes into app/: tracked files only, so nothing private (backups, keys, answers) can slip in.
INCLUDE = ("tools/", "muslim-tv/", "examples/", "launcher/build-and-install.sh", "launcher/app/build.gradle",
           "LICENSE")
EXCLUDE = ("muslim-tv/azan-voices/", "muslim-tv/windows-app/", "tools/venv/")


def sh(args, cwd=ROOT, **kw):
    print("+", " ".join(str(a) for a in args), flush=True)
    subprocess.run(args, cwd=cwd, check=True, **kw)


def fetch(url, path):
    if not os.path.isfile(path):
        print("download", url, flush=True)
        urllib.request.urlretrieve(url, path)
    return path


def gradle(project):
    gw = os.path.join(ROOT, project, "gradlew.bat")
    sh([gw, "--no-daemon", "-q", "assembleRelease"], cwd=os.path.join(ROOT, project))
    return os.path.join(ROOT, project, "app", "build", "outputs", "apk", "release", "app-release.apk")


def apksigner():
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    found = sorted(glob.glob(os.path.join(sdk or "", "build-tools", "*", "apksigner.bat")))
    if not found:
        sys.exit("No apksigner: set ANDROID_HOME to the Android SDK.")
    return found[-1]


def build_apks(out):
    ks, pw = os.environ.get("MUSLIMTV_KEYSTORE"), os.environ.get("MUSLIMTV_KEYPASS")
    if not (ks and pw and os.path.isfile(ks)):
        sys.exit("Set MUSLIMTV_KEYSTORE and MUSLIMTV_KEYPASS: the ready-made apps are signed with the release key.")
    os.makedirs(out, exist_ok=True)
    signer = apksigner()
    raw = os.path.join(ROOT, "addons", "prayer-times", "app", "src", "main", "res", "raw")
    voices = os.path.join(ROOT, "muslim-tv", "azan-voices")
    for project, name in [("launcher", "launcher")] + [("addons/" + d, n) for d, n in ADDONS]:
        # Prayer Times carries the default azan (as setup.sh builds it): Fajr for Fajr, the regular one for the rest.
        added = []
        if name == "prayer-times":
            for src, dst in (("fajr.mp3", "azan_fajr.mp3"), ("regular.mp3", "azan.mp3")):
                shutil.copy2(os.path.join(voices, src), os.path.join(raw, dst))
                added.append(os.path.join(raw, dst))
        try:
            apk = gradle(project)
        finally:
            for f in added:
                os.remove(f)
        dst = os.path.join(out, name + ".apk")
        sh([signer, "sign", "--ks", ks, "--ks-pass", "env:MUSLIMTV_KEYPASS", "--key-pass", "env:MUSLIMTV_KEYPASS",
            "--out", dst, apk])
        sh([signer, "verify", dst])
    size = os.path.getsize(os.path.join(out, "launcher.apk"))
    if size >= 655360:
        sys.exit(f"launcher.apk is {size} bytes, over the 655,360 limit")


def copy_repo(app):
    files = subprocess.run(["git", "ls-files"], cwd=ROOT, check=True, capture_output=True, text=True).stdout.split("\n")
    n = 0
    for f in files:
        if not f or not f.startswith(INCLUDE) or f.startswith(EXCLUDE):
            continue
        dst = os.path.join(app, f)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(os.path.join(ROOT, f), dst)
        n += 1
    print(f"{n} repo files", flush=True)


def portable_python(app, dl):
    target = os.path.join(app, "tools", "venv", "Scripts")
    os.makedirs(target, exist_ok=True)
    z = fetch(f"https://www.python.org/ftp/python/{PY_VERSION}/python-{PY_VERSION}-embed-amd64.zip",
              os.path.join(dl, f"python-{PY_VERSION}-embed-amd64.zip"))
    zipfile.ZipFile(z).extractall(target)
    pth = glob.glob(os.path.join(target, "python3*._pth"))[0]
    with open(pth, "a", encoding="utf-8") as f:
        f.write("\nLib/site-packages\nimport site\n")
    site = os.path.join(target, "Lib", "site-packages")
    tag = "".join(PY_VERSION.split(".")[:2])
    # adb-shell comes as source only: make it a (pure Python) wheel here first, so the rest can be wheels for
    # the portable Python's version.
    wheels = os.path.join(dl, "wheels")
    sh([sys.executable, "-m", "pip", "wheel", "-q", "--no-deps", "-w", wheels, "-r", "tools/requirements.txt"])
    sh([sys.executable, "-m", "pip", "install", "-q", "--target", site, "--only-binary=:all:", "--platform",
        "win_amd64", "--python-version", tag, "--find-links", wheels, "-r", "tools/requirements.txt",
        "-r", "tools/requirements-photos.txt"])


def fribidi(app, dl):
    from compression import zstd  # Python 3.14+
    pkg = fetch("https://repo.msys2.org/mingw/ucrt64/" + FRIBIDI, os.path.join(dl, FRIBIDI))
    out = os.path.join(app, "fribidi")
    os.makedirs(out, exist_ok=True)
    with zstd.open(pkg, "rb") as raw, tarfile.open(fileobj=raw, mode="r|") as tar:
        for m in tar:
            if m.name.endswith(".dll"):
                with open(os.path.join(out, os.path.basename(m.name)), "wb") as f:
                    f.write(tar.extractfile(m).read())
    with open(os.path.join(out, "README.txt"), "w", encoding="utf-8") as f:
        f.write("GNU FriBiDi (LGPL-2.1), from MSYS2's " + FRIBIDI + ". Source: https://github.com/fribidi/fribidi\n")


def mingit(bundle, dl):
    rel = json.load(urllib.request.urlopen("https://api.github.com/repos/git-for-windows/git/releases/latest"))
    asset = next(a for a in rel["assets"] if a["name"].startswith("MinGit-") and a["name"].endswith("-64-bit.zip")
                 and "busybox" not in a["name"])
    z = fetch(asset["browser_download_url"], os.path.join(dl, asset["name"]))
    out = os.path.join(bundle, "git")
    zipfile.ZipFile(z).extractall(out)
    # The setup scripts start with "#!/usr/bin/env bash": MinGit's sh.exe is bash, under that name too.
    shutil.copy2(os.path.join(out, "usr", "bin", "sh.exe"), os.path.join(out, "usr", "bin", "bash.exe"))


def window(bundle, work):
    venv = os.path.join(work, "pyi-venv")
    if not os.path.isdir(venv):
        sh([sys.executable, "-m", "venv", venv])
        sh([os.path.join(venv, "Scripts", "python.exe"), "-m", "pip", "install", "-q", "pyinstaller"])
    src = os.path.join(ROOT, "muslim-tv", "windows-app", "muslim_tv_setup.py")
    # The .exe's icon: the Muslim TV logo (muslim-tv/brand/icon.png) at the sizes Windows asks for.
    # Pillow comes from tools/requirements-photos.txt; without it the .exe keeps PyInstaller's own icon.
    icon = []
    try:
        from PIL import Image
        ico = os.path.join(work, "muslim-tv.ico")
        Image.open(os.path.join(ROOT, "muslim-tv", "brand", "icon.png")).save(
            ico, sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
        icon = ["--icon", ico]
    except ImportError:
        print("Pillow is not installed (pip install -r tools/requirements-photos.txt): the .exe gets no logo icon.")
    sh([os.path.join(venv, "Scripts", "pyinstaller.exe"), "--noconfirm", "--windowed", "--onedir",
        "--name", "Muslim TV Setup"] + icon + ["--distpath", os.path.join(work, "pyi-dist"),
        "--workpath", os.path.join(work, "pyi-build"), "--specpath", work, src])
    made = os.path.join(work, "pyi-dist", "Muslim TV Setup")
    for item in os.listdir(made):
        s, d = os.path.join(made, item), os.path.join(bundle, item)
        (shutil.copytree if os.path.isdir(s) else shutil.copy2)(s, d)


def version():
    with open(os.path.join(ROOT, "muslim-tv", "VERSION"), encoding="utf-8") as f:
        v = f.read().strip()
    if not v or not all(p.isdigit() for p in v.split(".")):
        sys.exit("muslim-tv/VERSION must be numbers with dots, such as 1.1, not " + repr(v))
    return v


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    work = os.path.abspath(sys.argv[1])
    dl = os.path.join(work, "dl")
    name = "MuslimTV-Setup-v" + version()
    bundle = os.path.join(work, name)
    app = os.path.join(bundle, "app")
    os.makedirs(dl, exist_ok=True)
    shutil.rmtree(bundle, ignore_errors=True)
    os.makedirs(app)
    prebuilt = os.path.join(work, "prebuilt")
    if os.environ.get("SKIP_APKS") != "1" or not os.path.isfile(os.path.join(prebuilt, "launcher.apk")):
        build_apks(prebuilt)
    shutil.copytree(prebuilt, os.path.join(app, "prebuilt"))
    copy_repo(app)
    portable_python(app, dl)
    fribidi(app, dl)
    mingit(bundle, dl)
    window(bundle, work)
    with open(os.path.join(bundle, "READ ME FIRST.txt"), "w", encoding="utf-8") as f:
        f.write(f"Muslim TV Setup {name[len('MuslimTV-Setup-'):]}\r\n\r\nDouble-click 'Muslim TV Setup.exe' and follow the window.\r\n"
                "Keep this whole folder together: the app needs the 'app', 'git' and '_internal' folders.\r\n"
                "To update the TV later, download the newest version from the Releases page and unzip it into a new\r\n"
                "folder: this folder always installs the version it came with.\r\n"
                "Free and open source (MIT): https://github.com/ruwaidatech-hash/Muslim-tv\r\n")
    z = shutil.make_archive(os.path.join(work, name), "zip", work, name)
    print("Made", z, os.path.getsize(z) // (1024 * 1024), "MB", flush=True)


if __name__ == "__main__":
    main()
