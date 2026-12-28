"""Muslim TV Setup: the Windows app that sets up a TV with no Git, Java or terminal.

It asks a few things in one window, then runs muslim-tv/setup.sh (the same steps as the terminal setup) with the
answers given ahead, using the ready-made apps in app/prebuilt/, the portable Python in app/tools/venv/ and the
bash of the portable Git in git/. build.py puts that folder together. The city, the azan voices and the
Calendar's holidays are then chosen on the TV itself.

Run from source for testing:  python muslim_tv_setup.py --bundle <folder build.py made>
"""
import ipaddress
import os
import queue
import re
import socket
import subprocess
import sys
import threading
import tkinter as tk
import json
import urllib.request
import webbrowser
from concurrent.futures import ThreadPoolExecutor
from tkinter import ttk, messagebox

GREEN = "#0F5132"
GOLD = "#E8C468"
BG = "#F6F7F4"
NO_WINDOW = 0x08000000 if os.name == "nt" else 0
LANGS = [("en", "English"), ("bn", "বাংলা (Bangla)"), ("ur", "اردو (Urdu)"), ("id", "Bahasa Indonesia"),
         ("tr", "Türkçe"), ("fr", "Français"), ("ar", "العربية only")]
STEPS = {1: "Getting ready", 2: "Connecting to the TV", 3: "Reading your choices", 4: "Switching off unused apps",
         5: "Installing the home screen", 6: "Installing Prayer Times, Calendar and Weather",
         7: "Making the hadith pictures", 8: "Finishing"}


def bundle_dir():
    if "--bundle" in sys.argv:
        return os.path.abspath(sys.argv[sys.argv.index("--bundle") + 1])
    if getattr(sys, "frozen", False):
        return os.path.dirname(sys.executable)
    return os.path.dirname(os.path.abspath(__file__))


BASE = bundle_dir()
APP = os.path.join(BASE, "app")
PY = os.path.join(APP, "tools", "venv", "Scripts", "python.exe")
BASH = os.path.join(BASE, "git", "usr", "bin", "bash.exe")
RELEASES = "https://github.com/ruwaidatech-hash/Muslim-tv/releases/latest"


def my_version():
    try:
        with open(os.path.join(APP, "muslim-tv", "VERSION"), encoding="utf-8") as f:
            return f.read().strip()
    except OSError:
        return ""


def as_numbers(v):
    try:
        return tuple(int(p) for p in v.strip().lstrip("vV").split("."))
    except ValueError:
        return ()


def newer_version():
    """The newest release's version when it is newer than this folder's, else None. Asks GitHub once, quietly."""
    mine = as_numbers(my_version())
    try:
        req = urllib.request.Request("https://api.github.com/repos/ruwaidatech-hash/Muslim-tv/releases/latest",
                                     headers={"Accept": "application/vnd.github+json", "User-Agent": "MuslimTV-Setup"})
        with urllib.request.urlopen(req, timeout=8) as r:
            tag = json.load(r).get("tag_name", "")
    except Exception:
        return None
    latest = as_numbers(tag)
    return tag.lstrip("vV") if mine and latest and latest > mine else None


def env(**extra):
    e = dict(os.environ)
    e["PATH"] = os.pathsep.join([os.path.join(BASE, "git", "usr", "bin"), os.path.join(BASE, "git", "mingw64", "bin"),
                                 e.get("PATH", "")])
    e.update({"PYTHONIOENCODING": "utf-8", "MSYS_NO_PATHCONV": "1", "FRIBIDI_DIR": os.path.join(APP, "fribidi")})
    e.update({k: str(v) for k, v in extra.items()})
    return e


def run(args, host=None, timeout=90):
    """Runs a tool in the app folder; returns (exit code, output)."""
    try:
        p = subprocess.run(args, cwd=APP, env=env(**({"TV_HOST": host} if host else {})), capture_output=True,
                           text=True, encoding="utf-8", errors="replace", timeout=timeout, creationflags=NO_WINDOW)
        return p.returncode, (p.stdout or "") + (p.stderr or "")
    except subprocess.TimeoutExpired:
        return 124, ""
    except OSError as e:
        return 127, str(e)


def tv(host, command, timeout=60):
    code, out = run([PY, "-I", "tools/tv.py", command], host, timeout)
    return out.replace("\r", "") if code == 0 else ""


def helper(*args):
    code, out = run([PY, "-I", "muslim-tv/setup_helper.py", *args])
    return out.replace("\r", "") if code == 0 else ""


def local_networks():
    nets = set()
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("192.0.2.1", 9))
        nets.add(s.getsockname()[0])
        s.close()
    except OSError:
        pass
    try:
        for ip in socket.gethostbyname_ex(socket.gethostname())[2]:
            nets.add(ip)
    except OSError:
        pass
    out = []
    for ip in nets:
        if ip.startswith(("127.", "169.254.")):
            continue
        out.append(ipaddress.ip_network(ip + "/24", strict=False))
    return out


def find_tvs():
    """Addresses on this computer's networks that answer on ADB's port 5555."""
    def open5555(ip):
        try:
            with socket.create_connection((str(ip), 5555), timeout=0.4):
                return str(ip)
        except OSError:
            return None
    hosts = [h for n in local_networks() for h in n.hosts()]
    with ThreadPoolExecutor(96) as pool:
        return [ip for ip in pool.map(open5555, hosts) if ip]


class App(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title("Muslim TV Setup")
        self.geometry("760x560")
        self.minsize(700, 520)
        self.configure(bg=BG)
        st = ttk.Style(self)
        st.theme_use("clam")
        st.configure(".", background=BG, font=("Segoe UI", 11))
        st.configure("TLabel", background=BG)
        st.configure("Title.TLabel", font=("Segoe UI Semibold", 18), foreground=GREEN)
        st.configure("Small.TLabel", font=("Segoe UI", 10), foreground="#555")
        st.configure("Go.TButton", font=("Segoe UI Semibold", 12), foreground="white", background=GREEN, padding=10)
        st.map("Go.TButton", background=[("active", "#146C43"), ("disabled", "#9BB5A6")])
        st.configure("TCheckbutton", background=BG)
        st.configure("TRadiobutton", background=BG)
        st.configure("green.Horizontal.TProgressbar", background=GREEN)

        head = tk.Frame(self, bg=GREEN, height=64)
        head.pack(fill="x")
        # The Muslim TV logo (muslim-tv/brand), with the plain name if the picture can't be read.
        brand = os.path.join(APP, "muslim-tv", "brand")
        try:
            self.logo = tk.PhotoImage(file=os.path.join(brand, "setup-header.png"))
            tk.Label(head, image=self.logo, bg=GREEN).pack(side="left", padx=(16, 8), pady=4)
            self.icon = tk.PhotoImage(file=os.path.join(brand, "setup-window-icon.png"))
            self.iconphoto(True, self.icon)
        except (tk.TclError, OSError):
            tk.Label(head, text="☾  Muslim TV", bg=GREEN, fg=GOLD, font=("Segoe UI Semibold", 20)).pack(
                side="left", padx=20, pady=12)
        tk.Label(head, text="Setup", bg=GREEN, fg="white", font=("Segoe UI", 14)).pack(side="left", pady=12)
        if my_version():
            tk.Label(head, text="v" + my_version(), bg=GREEN, fg="#CFE3D8", font=("Segoe UI", 11)).pack(
                side="right", padx=20, pady=12)
        self.update_bar = tk.Frame(self, bg=GOLD)
        self.body = ttk.Frame(self, padding=24)
        self.body.pack(fill="both", expand=True)

        self.host = tk.StringVar()
        self.example = tk.StringVar()
        self.mode = tk.StringVar(value="full")
        self.lang = tk.StringVar(value="en")
        self.behind = tk.BooleanVar(value=False)
        self.calendar = tk.BooleanVar(value=True)
        self.google_tv = 0
        self.matches = []
        self.keep = {}
        self.q = queue.Queue()
        if not (os.path.isfile(PY) and os.path.isfile(BASH)):
            self.page_broken()
        else:
            self.page_welcome()
            self.background(newer_version, self.show_update)

    def show_update(self, newer):
        """A gold bar under the title when GitHub has a newer version: this folder only installs its own."""
        if not newer:
            return
        tk.Label(self.update_bar, text=f"Version {newer} is out. This folder installs v{my_version()}, so download "
                 "the new one to put the newest version on your TV.", bg=GOLD, fg="#1A1A1A", wraplength=520,
                 justify="left", font=("Segoe UI", 10)).pack(side="left", padx=16, pady=8)
        tk.Button(self.update_bar, text="Download it", relief="flat", bg=GREEN, fg="white", padx=12,
                  font=("Segoe UI Semibold", 10), command=lambda: webbrowser.open(RELEASES)).pack(
            side="right", padx=16, pady=8)
        self.update_bar.pack(fill="x", before=self.body)

    # -- helpers ---------------------------------------------------------------------------------------------------
    def clear(self):
        for w in self.body.winfo_children():
            w.destroy()

    def title_text(self, text, sub=None):
        ttk.Label(self.body, text=text, style="Title.TLabel").pack(anchor="w")
        if sub:
            ttk.Label(self.body, text=sub, wraplength=680, justify="left").pack(anchor="w", pady=(6, 14))

    def buttons(self, next_text, next_cmd, back_cmd=None):
        bar = ttk.Frame(self.body)
        bar.pack(side="bottom", fill="x", pady=(12, 0))
        b = ttk.Button(bar, text=next_text, style="Go.TButton", command=next_cmd)
        b.pack(side="right")
        if back_cmd:
            ttk.Button(bar, text="Back", command=back_cmd).pack(side="right", padx=10)
        return b

    def background(self, work, done):
        """Runs work() off the window's thread, then done(result) on it."""
        def go():
            r = work()
            self.after(0, lambda: done(r))
        threading.Thread(target=go, daemon=True).start()

    # -- pages -----------------------------------------------------------------------------------------------------
    def page_broken(self):
        self.clear()
        self.title_text("Something is missing", "This folder is not complete. Download Muslim TV Setup again "
                        "and unzip the whole folder before opening it.")

    def page_welcome(self):
        self.clear()
        self.title_text("Set up your TV", "This puts the Muslim TV home screen on your Android or Google TV: prayer "
                        "times with the azan, hadith pictures, the Hijri date and a Calendar. Nothing is deleted from "
                        "the TV, and it can all be undone.")
        steps = ("1.  On the TV, open Settings > System > About, and press OK on 'Android TV OS build' 7 times.\n"
                 "2.  Go back to Settings > System > Developer options, and turn on 'USB debugging'.\n"
                 "3.  Keep the TV and this computer on the same Wi-Fi.")
        ttk.Label(self.body, text=steps, justify="left").pack(anchor="w", pady=(0, 18))
        row = ttk.Frame(self.body)
        row.pack(anchor="w")
        ttk.Label(row, text="TV address:").pack(side="left")
        ttk.Entry(row, textvariable=self.host, width=18, font=("Segoe UI", 12)).pack(side="left", padx=8)
        self.find_btn = ttk.Button(row, text="Find my TV", command=self.find)
        self.find_btn.pack(side="left")
        self.status = ttk.Label(self.body, text="The address is in the TV's Settings > Network & Internet > your "
                                "Wi-Fi, e.g. 192.168.1.50. Or press Find my TV.", style="Small.TLabel",
                                wraplength=680, justify="left")
        self.status.pack(anchor="w", pady=10)
        self.next_btn = self.buttons("Connect", self.connect)

    def find(self):
        self.find_btn.state(["disabled"])
        self.status.config(text="Looking for your TV on this Wi-Fi (about 20 seconds)...")

        def done(found):
            self.find_btn.state(["!disabled"])
            if found:
                self.host.set(found[0])
                more = f" Others: {', '.join(found[1:])}." if len(found) > 1 else ""
                self.status.config(text=f"Found a TV at {found[0]}.{more} Press Connect.")
            else:
                self.status.config(text="No TV answered. Check that USB debugging is on, then type the address "
                                   "from the TV's network settings.")
        self.background(find_tvs, done)

    def connect(self):
        host = self.host.get().strip()
        if not re.fullmatch(r"[0-9]{1,3}(\.[0-9]{1,3}){3}", host):
            self.status.config(text="Type the TV's address as four numbers with dots, e.g. 192.168.1.50.")
            return
        self.host.set(host)
        self.next_btn.state(["disabled"])
        self.status.config(text="Connecting... If the TV asks 'Allow USB debugging?', tick 'Always allow from "
                           "this computer' and press Allow with the remote.")

        def work():
            for _ in range(4):
                code, _out = run([PY, "-I", "tools/tv.py", "--probe"], host, 60)
                if code == 0:
                    return self.read_tv(host)
            return None

        def done(info):
            self.next_btn.state(["!disabled"])
            if info is None:
                self.status.config(text="The TV did not answer. Check the address and that USB debugging is on, "
                                   "press Allow on the TV if it asks, then press Connect again.")
                return
            self.page_tv(info)
        self.background(work, done)

    def read_tv(self, host):
        who = tv(host, "getprop ro.product.manufacturer; getprop ro.product.brand; getprop ro.product.model; "
                       "getprop ro.product.device").split()
        matches = [line.split("\t") for line in helper("find", *who).splitlines() if "\t" in line]
        installed = "package:com.gathin.tvhome" in tv(host, "pm list packages com.gathin.tvhome")
        gtv = "package:com.google.android.apps.tv.launcherx" in tv(
            host, "pm list packages -e com.google.android.apps.tv.launcherx").splitlines()
        loc = [x for x in tv(host, "settings get system system_locales; getprop persist.sys.locale").splitlines()
               if x and x != "null"]
        # An update keeps the hadith language chosen on the TV (Prayer Times > Settings).
        chosen = re.search(r"\bhadith_lang=(en|bn|ur|ar|id|tr|fr)\b", tv(
            host, "content query --uri content://com.majnioui.tv.prayer.homeline/hadith_lang 2>/dev/null; true")) if installed else None
        lang = chosen.group(1) if chosen else helper("lang", loc[0] if loc else "en").strip() or "en"
        return {"who": " ".join(dict.fromkeys(who)), "matches": matches, "installed": installed, "gtv": gtv,
                "lang": lang}

    def page_tv(self, info):
        self.clear()
        self.info = info
        self.google_tv = 1 if info["gtv"] else 0
        self.lang.set(info["lang"])
        self.title_text("Connected", f"Your TV: {info['who']}" + ("  (Google TV)" if info["gtv"] else ""))
        if info["installed"]:
            self.mode.set("update")
            box = ttk.LabelFrame(self.body, text=" Muslim TV is already on this TV ", padding=12)
            box.pack(fill="x", pady=(0, 14))
            ttk.Radiobutton(box, text="Update it to the newest version (recommended)", variable=self.mode,
                            value="update").pack(anchor="w")
            ttk.Radiobutton(box, text="Set it up again from the start (also choose apps to switch off)",
                            variable=self.mode, value="full").pack(anchor="w", pady=(4, 0))
            ttk.Radiobutton(box, text="Go back to the TV's own Home screen (undo Muslim TV)",
                            variable=self.mode, value="undo").pack(anchor="w", pady=(4, 0))
        else:
            self.mode.set("full")
        ttk.Label(self.body, text="Your TV's model, from the tested list:").pack(anchor="w")
        names = [f"{m[-1]}  ({m[1]})" if len(m) > 2 else m[0] for m in info["matches"]]
        self.model_box = ttk.Combobox(self.body, values=names, state="readonly", width=80)
        self.model_box.pack(anchor="w", pady=6)
        if names:
            self.model_box.current(0)
            note = "The closest match is picked. Change it if you know a better one."
        else:
            note = ("No tested list matches this TV yet, so it can't be set up safely with this app. "
                    "Ask for help on the Muslim TV GitHub page.")
        ttk.Label(self.body, text=note, style="Small.TLabel", wraplength=680).pack(anchor="w")
        b = self.buttons("Next", self.after_tv, self.page_welcome)
        if not names:
            b.state(["disabled"])

    def after_tv(self):
        i = self.model_box.current()
        self.example.set(self.info["matches"][i][0])
        if self.mode.get() == "undo":
            if messagebox.askyesno("Muslim TV Setup", "Put the TV back as it was before Muslim TV?\n\n"
                                   "Every app that was switched off comes back, the TV's own Home screen returns, "
                                   "and Muslim TV's Home, Prayer Times, Calendar and Weather are removed. "
                                   "You can set Muslim TV up again later."):
                self.page_undo()
            return
        if self.mode.get() == "full":
            self.page_apps()
        else:
            self.page_options()

    def page_apps(self):
        self.clear()
        self.title_text("Apps to keep", "These apps that came with the TV will be switched off (not deleted; they "
                        "can be turned on again). Tick the ones your family uses, so they stay on.")
        rows = [line.split("\t") for line in helper("apps", f"examples/{self.example.get()}/debloat.txt").splitlines()
                if line.count("\t") >= 2]
        frame = ttk.Frame(self.body)
        frame.pack(fill="both", expand=True)
        canvas = tk.Canvas(frame, bg=BG, highlightthickness=0)
        bar = ttk.Scrollbar(frame, orient="vertical", command=canvas.yview)
        inner = ttk.Frame(canvas)
        inner.bind("<Configure>", lambda e: canvas.configure(scrollregion=canvas.bbox("all")))
        canvas.create_window((0, 0), window=inner, anchor="nw")
        canvas.configure(yscrollcommand=bar.set)
        canvas.pack(side="left", fill="both", expand=True)
        bar.pack(side="right", fill="y")
        canvas.bind_all("<MouseWheel>", lambda e: canvas.yview_scroll(int(-e.delta / 120), "units"))
        self.keep = {}
        for num, pkg, note in rows:
            v = tk.BooleanVar(value=False)
            self.keep[num] = v
            label = note.strip().lstrip("#").strip() or pkg
            ttk.Checkbutton(inner, text=f"{label}   ({pkg})", variable=v).pack(anchor="w", pady=1)
        self.buttons("Next", self.page_options, lambda: self.page_tv(self.info))

    def page_options(self):
        self.clear()
        self.title_text("A few choices", "Your city, the azan voice for each prayer and the Calendar's holidays "
                        "are chosen later on the TV itself, in Prayer Times and Calendar.")
        ttk.Label(self.body, text="Hadith pictures: the Arabic, with its meaning in").pack(anchor="w")
        names = [n for _c, n in LANGS]
        box = ttk.Combobox(self.body, values=names, state="readonly", width=30)
        box.current([c for c, _n in LANGS].index(self.lang.get()) if self.lang.get() in dict(LANGS) else 0)
        box.bind("<<ComboboxSelected>>", lambda e: self.lang.set(LANGS[box.current()][0]))
        box.pack(anchor="w", pady=(4, 16))
        ttk.Checkbutton(self.body, text="Our local Hijri date is usually one day behind Saudi Arabia's "
                        "(common in Bangladesh, Pakistan, India)", variable=self.behind).pack(anchor="w", pady=4)
        ttk.Checkbutton(self.body, text="Add the Calendar (a whole month with Islamic days and holidays)",
                        variable=self.calendar).pack(anchor="w", pady=4)
        what = ("Update: the home screen, Prayer Times, Calendar, Weather and the hadith pictures are replaced with "
                "the newest version. Nothing else on the TV changes."
                if self.mode.get() == "update" else
                "Setup: a backup of the TV's app list is saved on this computer, the apps you didn't tick are "
                "switched off, then the home screen, Prayer Times, Calendar, Weather and the hadith pictures are "
                "installed.")
        ttk.Label(self.body, text=what, wraplength=680, justify="left", style="Small.TLabel").pack(anchor="w",
                                                                                                   pady=(18, 0))
        back = self.page_apps if self.mode.get() == "full" else (lambda: self.page_tv(self.info))
        self.buttons("Install" if self.mode.get() == "full" else "Update", self.page_install, back)

    def page_install(self):
        self.clear()
        self.title_text("Installing", "This takes about 5 minutes. Keep the TV on, and don't touch its remote "
                        "until it's done.")
        self.step_label = ttk.Label(self.body, text="Starting...", font=("Segoe UI Semibold", 12))
        self.step_label.pack(anchor="w")
        self.bar = ttk.Progressbar(self.body, maximum=8, style="green.Horizontal.TProgressbar")
        self.bar.pack(fill="x", pady=10)
        self.log = tk.Text(self.body, height=14, font=("Consolas", 9), bg="white", relief="flat", wrap="word")
        self.log.pack(fill="both", expand=True)
        for f in ("setup-answers.txt", "setup-resume.txt"):
            try:
                os.remove(os.path.join(APP, "muslim-tv", f))
            except OSError:
                pass
        keep = " ".join(n for n, v in self.keep.items() if v.get())
        answers = {"TV_HOST": self.host.get(), "EXAMPLE": self.example.get(), "KEEP_NUMBERS": keep,
                   "GOOGLE_TV": self.google_tv, "CITY_LAT": "-", "HADITH_LANG": self.lang.get(),
                   "HIJRI_OFFSET": -1 if self.behind.get() else 0, "CALENDAR": 1 if self.calendar.get() else 0,
                   "AZAN_VOICE": "regular", "AZAN_FAJR_VOICE": "fajr", "GO": 1,
                   "PREBUILT": os.path.join(APP, "prebuilt").replace("\\", "/"),
                   "FROM": 5 if self.mode.get() == "update" else 1}
        threading.Thread(target=self.run_setup, args=(answers,), daemon=True).start()
        self.after(200, self.pump)

    def page_undo(self):
        self.clear()
        self.title_text("Going back", "This takes a few minutes. Keep the TV on, and don't touch its remote "
                        "until it's done.")
        self.step_label = ttk.Label(self.body, text="Switching the TV's own apps back on...",
                                    font=("Segoe UI Semibold", 12))
        self.step_label.pack(anchor="w")
        self.bar = ttk.Progressbar(self.body, maximum=2, style="green.Horizontal.TProgressbar")
        self.bar.pack(fill="x", pady=10)
        self.log = tk.Text(self.body, height=14, font=("Consolas", 9), bg="white", relief="flat", wrap="word")
        self.log.pack(fill="both", expand=True)
        # The list this computer switched off, else the TV's tested list (switching on an app that is on is harmless).
        mine = os.path.join(APP, "muslim-tv", "my-tv-list.txt")
        lst = "muslim-tv/my-tv-list.txt" if os.path.isfile(mine) else f"examples/{self.example.get()}/debloat.txt"
        answers = {"TV_HOST": self.host.get(), "LIST": lst}
        stock = helper("stock", lst).strip()
        if stock:
            answers["STOCK"] = stock
        self.undoing = True
        threading.Thread(target=self.run_setup, args=(answers, "muslim-tv/go-back.sh"), daemon=True).start()
        self.after(200, self.pump)

    def run_setup(self, answers, script="muslim-tv/setup.sh"):
        try:
            p = subprocess.Popen([BASH, script], cwd=APP, env=env(**answers), stdin=subprocess.DEVNULL,
                                 stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8",
                                 errors="replace", creationflags=NO_WINDOW)
            for line in p.stdout:
                self.q.put(("line", line.rstrip("\r\n")))
            self.q.put(("done", p.wait()))
        except OSError as e:
            self.q.put(("line", str(e)))
            self.q.put(("done", 127))

    def pump(self):
        try:
            while True:
                kind, val = self.q.get_nowait()
                if kind == "line":
                    m = re.match(r"== Step (\d) of 8", val)
                    u = re.match(r"== (\d)\. (.*)", val)
                    if u:
                        self.bar["value"] = int(u.group(1)) - 1
                        self.step_label.config(text=u.group(2))
                    elif m:
                        n = int(m.group(1))
                        self.bar["value"] = n - 1
                        self.step_label.config(text=f"Step {n} of 8: {STEPS.get(n, '')}")
                    self.log.insert("end", val + "\n")
                    self.log.see("end")
                else:
                    self.finished(val)
                    return
        except queue.Empty:
            pass
        self.after(200, self.pump)

    def finished(self, code):
        if getattr(self, "undoing", False):
            self.undoing = False
            if code != 0:
                self.step_label.config(text="It stopped before the end. The last lines say why.")
                messagebox.showwarning("Muslim TV Setup", "Going back stopped. The last lines in the window say "
                                       "why. Often the TV asks you to press Home and choose its own home screen: "
                                       "do that, then choose 'Go back' again.")
                return
            self.bar["value"] = 2
            self.page_undone()
            return
        if code != 0:
            self.step_label.config(text="It stopped before the end. Nothing after that point was changed.")
            messagebox.showwarning("Muslim TV Setup", "The setup stopped. The last lines in the window say why. "
                                   "Fix that (often: the TV went to sleep, or its address changed) and run the "
                                   "setup again.")
            return
        self.bar["value"] = 8
        self.page_done()

    def page_done(self):
        self.clear()
        self.title_text("Done, alhamdulillah", "Now on the TV:")
        todo = ("1.  Press Home. For each new card it asks about, choose 'Show card'.\n"
                "2.  Open Prayer Times and pick your city. Choose Settings (top right) > Azan voices: choose one\n"
                "     for Fajr and one for Dhuhr to Isha (or each prayer on its own). Choosing a voice plays it.\n"
                "3.  Open Calendar and press Up to choose your country's holidays.\n"
                "4.  Open Weather once and pick your city.\n"
                "5.  Last, for safety: Settings > System > Developer options > turn USB debugging OFF.")
        ttk.Label(self.body, text=todo, justify="left").pack(anchor="w")
        self.check = ttk.Label(self.body, text="", style="Small.TLabel", wraplength=680)
        self.check.pack(anchor="w", pady=14)
        self.buttons("I turned USB debugging off: check", self.check_closed)

    def page_undone(self):
        self.clear()
        self.title_text("Done: the TV is back as it was", "Now on the TV:")
        ttk.Label(self.body, text="1.  Press Home: the TV's own Home screen is back.\n"
                  "2.  For safety: Settings > System > Developer options > turn USB debugging OFF.",
                  justify="left").pack(anchor="w")
        self.check = ttk.Label(self.body, text="", style="Small.TLabel", wraplength=680)
        self.check.pack(anchor="w", pady=14)
        self.buttons("I turned USB debugging off: check", self.check_closed)

    def check_closed(self):
        self.check.config(text="Checking...")

        def done(r):
            code, out = r
            if code == 0:
                self.check.config(text="Closed: the TV no longer accepts connections. Restart the TV once. "
                                  "You can close this window.")
            else:
                self.check.config(text="The TV still accepts connections. Turn USB debugging (and Network or "
                                  "Wireless debugging, if you see them) off, then press the button again.")
        self.background(lambda: run([PY, "-I", "tools/adb-closed.py", self.host.get()], timeout=60), done)


if __name__ == "__main__":
    App().mainloop()
