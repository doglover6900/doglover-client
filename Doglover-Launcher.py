#!/usr/bin/env python3
"""Doglover Launcher - one-click setup for Doglover Client (Minecraft 26.2 or 26.3, Fabric).

Pick a Minecraft version, then press Install: it creates a "Doglover Client <version>" profile in the
official Minecraft launcher and downloads Fabric API, Simple Voice Chat and the Doglover Client jar.
26.2 uses your normal mods folder; 26.3 gets its own game folder (.minecraft/doglover-26.3), so both can stay installed.
Press Play: it opens the Minecraft launcher.
Standard library only. Needs Python 3.8+ (or build the .exe with the GitHub workflow).
"""
import glob, hashlib, json, os, platform, shutil, subprocess, sys, threading, time
import urllib.parse, urllib.request
import tkinter as tk
from tkinter import filedialog, messagebox, scrolledtext

# Each Minecraft version has its own jar in the latest GitHub release.
# folder: "" = the normal .minecraft folder; otherwise a separate game folder inside .minecraft.
BUILDS = {
    "26.2": {"jar": "doglover-client.jar", "fabric_api": "0.160.0", "voice_chat": "2.6.24", "folder": "", "profile": "doglover-client"},
    "26.3": {"jar": "doglover-client-26.3.jar", "fabric_api": "0.169.0", "voice_chat": "2.6.27", "folder": "doglover-26.3", "profile": "doglover-client-26.3"},
}
RELEASE = "https://github.com/doglover6900/doglover-client/releases/latest/download/"
# The version picked when the window opens.
DEFAULT_VERSION = "26.2"
# True = download the jar from the latest release; False = pick a local jar.
USE_RELEASE = True
# True = also install Simple Voice Chat; False = no Voice Chat (an old copy is moved to the backup folder).
WITH_VOICE_CHAT = True
OLD_PREFIXES = ("fabric-api-", "voicechat-fabric-", "spectre-", "doglover-client-")
UA = "DogloverLauncher/1.1"

BG, PANEL, FG, MUTED, AMBER, GREEN = "#0d0a14", "#1c1420", "#f6eee6", "#c2ab9c", "#ffb347", "#8be28f"


def mc_dir():
    s = platform.system()
    if s == "Windows":
        return os.path.join(os.environ.get("APPDATA", os.path.expanduser("~")), ".minecraft")
    if s == "Darwin":
        return os.path.expanduser("~/Library/Application Support/minecraft")
    return os.path.expanduser("~/.minecraft")


def game_dir(version):
    folder = BUILDS[version]["folder"]
    return os.path.join(mc_dir(), folder) if folder else mc_dir()


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read()


def modrinth_file(slug, wanted, version):
    q = urllib.parse.urlencode({"loaders": json.dumps(["fabric"]), "game_versions": json.dumps([version])})
    vs = json.loads(fetch("https://api.modrinth.com/v2/project/%s/version?%s" % (slug, q)))
    if not vs:
        raise RuntimeError("No Fabric build for Minecraft %s found for %s" % (version, slug))
    v = next((x for x in vs if wanted in x["version_number"]), vs[0])
    f = next((x for x in v["files"] if x.get("primary")), v["files"][0])
    return f["url"], f["filename"], f["hashes"].get("sha512")


class App(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title("Doglover Launcher")
        self.configure(bg=BG)
        self.geometry("560x560")
        self.minsize(480, 500)
        tk.Label(self, text="\U0001F43E Doglover Client", bg=BG, fg=AMBER, font=("Segoe UI", 24, "bold")).pack(pady=(22, 0))
        tk.Label(self, text="Fabric \u00b7 updated by doglover6900", bg=BG, fg=MUTED, font=("Segoe UI", 10)).pack()
        pick = tk.Frame(self, bg=BG); pick.pack(pady=(14, 0))
        tk.Label(pick, text="Minecraft version:", bg=BG, fg=FG, font=("Segoe UI", 11)).pack(side="left", padx=(0, 8))
        self.version = tk.StringVar(value=DEFAULT_VERSION if DEFAULT_VERSION in BUILDS else "26.2")
        for v in BUILDS:
            tk.Radiobutton(pick, text=v, value=v, variable=self.version, bg=BG, fg=FG, selectcolor=PANEL,
                           activebackground=BG, activeforeground=AMBER, font=("Segoe UI", 11)).pack(side="left", padx=4)
        row = tk.Frame(self, bg=BG); row.pack(pady=18)
        self.btn_install = tk.Button(row, text="Install / Update", command=self.start_install, bg=AMBER, fg="#20130a", activebackground="#ffc56b", relief="flat", font=("Segoe UI", 12, "bold"), padx=22, pady=10)
        self.btn_install.grid(row=0, column=0, padx=8)
        self.btn_play = tk.Button(row, text="Play", command=self.play, bg=PANEL, fg=GREEN, activebackground="#2a1d2e", relief="flat", font=("Segoe UI", 12, "bold"), padx=26, pady=10)
        self.btn_play.grid(row=0, column=1, padx=8)
        self.log = scrolledtext.ScrolledText(self, bg=PANEL, fg=FG, insertbackground=FG, relief="flat", height=14, font=("Consolas", 10), wrap="word")
        self.log.pack(fill="both", expand=True, padx=18, pady=(0, 18))
        self.log.configure(state="disabled")
        self.say("Pick a Minecraft version and press Install / Update. Your Minecraft folder: " + mc_dir())

    def say(self, msg):
        def w():
            self.log.configure(state="normal"); self.log.insert("end", msg + "\n"); self.log.see("end"); self.log.configure(state="disabled")
        self.after(0, w)

    def busy(self, on):
        self.after(0, lambda: self.btn_install.configure(state="disabled" if on else "normal"))

    # ---------- install ----------
    def start_install(self):
        version = self.version.get()
        if not messagebox.askyesno("Allow changes?", "Doglover Launcher will add a 'Doglover Client %s' profile to the Minecraft launcher and put mod files in:\n\n%s\n\nOlder copies of these mods are moved to a backup folder. Continue?" % (version, os.path.join(game_dir(version), "mods"))):
            return
        self.busy(True)
        threading.Thread(target=self.install, args=(version,), daemon=True).start()

    def install(self, version):
        build = BUILDS[version]
        mc = mc_dir(); gdir = game_dir(version); mods = os.path.join(gdir, "mods"); stage = os.path.join(mods, ".installer_tmp")
        jar_file = "doglover-client-0.9.24+mc%s.jar" % version
        modrinth = [("Fabric API", "fabric-api", build["fabric_api"])]
        if WITH_VOICE_CHAT:
            modrinth.append(("Simple Voice Chat", "simple-voice-chat", build["voice_chat"]))
        try:
            os.makedirs(mods, exist_ok=True)
            shutil.rmtree(stage, ignore_errors=True); os.makedirs(stage)
            self.say("Setting up Fabric for Minecraft %s ..." % version)
            vid = self.fabric_profile(mc, version, gdir)
            self.say("  OK Fabric version " + vid)
            staged = []
            for label, slug, want in modrinth:
                self.say("Downloading %s %s ..." % (label, want))
                url, name, sha = modrinth_file(slug, want, version)
                data = fetch(url)
                if sha and hashlib.sha512(data).hexdigest().lower() != sha.lower():
                    raise RuntimeError("Checksum mismatch for " + name)
                open(os.path.join(stage, name), "wb").write(data); staged.append(name)
                self.say("  OK " + name)
            self.say("Getting Doglover Client ...")
            dest = os.path.join(stage, jar_file)
            if USE_RELEASE:
                open(dest, "wb").write(fetch(RELEASE + build["jar"]))
            else:
                local = self.find_local(version)
                if not local:
                    self.say("  Pick the Doglover Client jar in the window that opened.")
                    local = self.ask_file()
                if not local:
                    raise RuntimeError("No Doglover Client jar chosen.")
                shutil.copyfile(local, dest)
            staged.append(jar_file); self.say("  OK " + jar_file)
            backup = os.path.join(mods, "_old_" + time.strftime("%Y%m%d-%H%M%S"))
            for jar in glob.glob(os.path.join(mods, "*.jar")):
                if os.path.basename(jar).startswith(OLD_PREFIXES):
                    os.makedirs(backup, exist_ok=True); shutil.move(jar, os.path.join(backup, os.path.basename(jar)))
            for n in staged:
                shutil.move(os.path.join(stage, n), os.path.join(mods, n))
            self.say("\nDone. Press Play, then pick the 'Doglover Client %s' profile if it isn't selected." % version)
        except Exception as e:
            self.say("\nInstall failed: %s\nNothing in your mods folder was replaced." % e)
        finally:
            shutil.rmtree(stage, ignore_errors=True); self.busy(False)

    def find_local(self, version):
        here = os.path.dirname(os.path.abspath(sys.argv[0]))
        for d in (here, os.getcwd(), os.path.expanduser("~/Downloads"), os.path.expanduser("~/Desktop")):
            hits = sorted(glob.glob(os.path.join(d, "doglover-client-*mc%s*.jar" % version)))
            if hits: return hits[-1]
        return None

    def ask_file(self):
        box = {}; ev = threading.Event()
        def ask():
            box["p"] = filedialog.askopenfilename(title="Select the Doglover Client jar", filetypes=[("Jar files", "*.jar")]); ev.set()
        self.after(0, ask); ev.wait(); return box.get("p")

    def fabric_profile(self, mc, version, gdir):
        loaders = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s" % version))
        if not loaders:
            raise RuntimeError("Fabric has no loader for Minecraft %s yet." % version)
        loader = next((l for l in loaders if l["loader"].get("stable")), loaders[0])["loader"]["version"]
        prof = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s/%s/profile/json" % (version, loader)))
        vid = prof["id"]
        vdir = os.path.join(mc, "versions", vid); os.makedirs(vdir, exist_ok=True)
        with open(os.path.join(vdir, vid + ".json"), "w", encoding="utf-8") as f:
            json.dump(prof, f)
        now = time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime())
        # The Microsoft Store launcher keeps its own profiles file; update whichever ones exist.
        files = [os.path.join(mc, n) for n in ("launcher_profiles.json", "launcher_profiles_microsoft_store.json")]
        files = [p for p in files if os.path.exists(p)] or files[:1]
        for lp in files:
            if os.path.exists(lp):
                with open(lp, encoding="utf-8") as f:
                    data = json.load(f)
                shutil.copyfile(lp, lp + ".before-doglover.bak")
            else:
                data = {"profiles": {}, "version": 3}
            entry = {"name": "Doglover Client " + version, "type": "custom", "created": now, "lastUsed": now, "lastVersionId": vid, "icon": "Dirt"}
            if gdir != mc:
                entry["gameDir"] = gdir
            # 4 GB of memory and the low-pause ZGC collector (the launcher default is 2 GB); keeps Java arguments you set yourself
            entry["javaArgs"] = data.get("profiles", {}).get(BUILDS[version]["profile"], {}).get("javaArgs") or "-Xms2G -Xmx4G -XX:+UseZGC"
            data.setdefault("profiles", {})[BUILDS[version]["profile"]] = entry
            with open(lp, "w", encoding="utf-8") as f:
                json.dump(data, f, indent=2)
        return vid

    # ---------- play ----------
    def play(self):
        name = "Doglover Client " + self.version.get()
        try:
            s = platform.system()
            if s == "Windows":
                for exe in (r"C:\Program Files (x86)\Minecraft Launcher\MinecraftLauncher.exe", r"C:\Program Files\Minecraft Launcher\MinecraftLauncher.exe"):
                    if os.path.exists(exe):
                        subprocess.Popen([exe]); break
                else:
                    subprocess.Popen(["explorer.exe", r"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft"])
            elif s == "Darwin":
                subprocess.Popen(["open", "-a", "Minecraft"])
            else:
                subprocess.Popen(["minecraft-launcher"])
            self.say("Opened the Minecraft launcher. Choose the '%s' profile and press Play." % name)
        except Exception as e:
            self.say("Could not open the launcher (%s). Open it yourself and pick '%s'." % (e, name))


if __name__ == "__main__":
    App().mainloop()
