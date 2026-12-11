#!/usr/bin/env python3
"""Frost Launcher - installs and starts Frost Client (Minecraft 26.2 or 26.3, Fabric).

Install sets up Fabric, Fabric API (and optionally Simple Voice Chat) and the Frost Client jar, adds a
"Frost Client <version>" profile to the official Minecraft launcher, and checks every download.
26.2 uses your normal mods folder; 26.3 gets its own game folder (.minecraft/frost-26.3), so both can stay installed.
Play selects that profile and opens the Minecraft launcher.

UI: ui.html in a native window (pywebview, Edge WebView2 on Windows).
"""
import glob, hashlib, json, os, platform, shutil, subprocess, sys, threading, time, webbrowser
import urllib.parse, urllib.request

LAUNCHER_VERSION = "1.0.0"
REPO = "doglover6900/frost-client"
RELEASE = "https://github.com/%s/releases/latest/download/" % REPO
API_LATEST = "https://api.github.com/repos/%s/releases/latest" % REPO
LINKS = {
    "website": "https://frost-client.doglover6900.workers.dev",
    "discord": "https://discord.gg/uRVc49cARC",
    "github": "https://github.com/%s" % REPO,
    "spectre": "https://github.com/cody-raves/Spectre",
}
BUILDS = {
    "26.2": {"jar": "frost-client.jar", "fabric_api": "0.160.0", "voice_chat": "2.6.24", "folder": "", "profile": "frost-client"},
    "26.3": {"jar": "frost-client-26.3.jar", "fabric_api": "0.169.0", "voice_chat": "2.6.27", "folder": "frost-26.3", "profile": "frost-client-26.3"},
}
OLD_PREFIXES = ("fabric-api-", "voicechat-fabric-", "spectre-", "doglover-client-", "frost-client-")
UA = "FrostLauncher/" + LAUNCHER_VERSION


def here(*p):
    base = getattr(sys, "_MEIPASS", os.path.dirname(os.path.abspath(__file__)))
    return os.path.join(base, *p)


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


def settings_path():
    root = os.environ.get("APPDATA") or os.path.expanduser("~/.config")
    return os.path.join(root, "FrostLauncher", "settings.json")


DEFAULTS = {"version": "26.2", "memory": 4, "voice_chat": True, "close_on_play": False}


def load_settings():
    try:
        with open(settings_path(), encoding="utf-8") as f:
            return {**DEFAULTS, **json.load(f)}
    except Exception:
        return dict(DEFAULTS)


def fetch(url, timeout=60):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()


def modrinth_file(slug, wanted, version):
    q = urllib.parse.urlencode({"loaders": json.dumps(["fabric"]), "game_versions": json.dumps([version])})
    vs = json.loads(fetch("https://api.modrinth.com/v2/project/%s/version?%s" % (slug, q)))
    if not vs:
        raise RuntimeError("No Fabric build of %s for Minecraft %s yet." % (slug, version))
    v = next((x for x in vs if wanted in x["version_number"]), vs[0])
    f = next((x for x in v["files"] if x.get("primary")), v["files"][0])
    return f["url"], f["filename"], f["hashes"].get("sha512")


# ---------------- migration from the old dog-themed build ----------------
OLD_CHARS = {"Dog", "Husky", "Pug", "Donald Trump", "Corgi", "Dalmatian", "Robo Dog", "Hot Dog", "Astronaut", "Frog", "Alien"}
CAPES = {"None", "Snowflake", "Candy Cane", "Christmas Tree", "Santa", "Reindeer", "Gingerbread", "Ugly Sweater", "Northern Lights",
         "Frozen", "Holly", "Present", "Snowman", "Blizzard", "Icicle", "Starry Night", "Peppermint", "Glacier"}
SKINS = {"Default", "Ice", "Candy Cane", "Gingerbread", "Holly", "Snowflake", "Aurora", "Glacier", "Ornament", "Present",
         "Evergreen", "Starlight", "Frostbite", "Peppermint", "Golden Star"}
MODULE_IDS = {"dog_pack": "frost_pack", "paw_trail": "snow_trail", "dog_sight": "frost_sight", "dog-wardrobe": "frost-wardrobe"}


def _key(k):
    if k in MODULE_IDS: return MODULE_IDS[k]
    if k == "bark": return "chime"
    if k == "dog-bark": return "frost-chime"
    if k == "pet-dog-coat": return "pet-wolf-coat"
    if k.startswith("dog-"): return "frost-" + k[4:]
    if k.startswith("dog_"): return "frost_" + k[4:]
    return k


def _text(v):
    return v.replace("Doglover Client", "Frost Client").replace("DOGLOVER", "FROST").replace("Doglover", "Frost").replace("doglover", "frost")


def _walk(o):
    if isinstance(o, dict):
        out = {}
        for k, v in o.items():
            nk = _key(k); nv = _walk(v)
            if nk == "character" and nv in OLD_CHARS: nv = "Snowman"
            if nk == "wardrobe-cape" and isinstance(nv, str) and nv not in CAPES: nv = "Snowflake"
            if nk[9:] in ("pickaxe", "axe", "shovel", "hoe", "sword") and nk.startswith("wardrobe-") and isinstance(nv, str) and nv not in SKINS: nv = "Default"
            if nk == "pet-type" and nv == "Dog": nv = "Wolf"
            out[nk] = nv
        return out
    if isinstance(o, list): return [_walk(v) for v in o]
    if isinstance(o, str): return _text(o)
    return o


def migrate_config(gdir):
    d = os.path.join(gdir, "config", "spectre")
    f = os.path.join(d, "modules.json")
    if os.path.isfile(f):
        raw = open(f, encoding="utf-8").read()
        if "dog" in raw.lower():
            if not os.path.exists(f + ".pre-frost"): shutil.copy2(f, f + ".pre-frost")
            j = _walk(json.loads(raw))
            json.dump(j, open(f, "w", encoding="utf-8"), indent=2)
    o = os.path.join(d, "dogsight-restore.txt")
    if os.path.exists(o) and not os.path.exists(os.path.join(d, "frostsight-restore.txt")):
        os.rename(o, os.path.join(d, "frostsight-restore.txt"))
    tf = os.path.join(d, "theme.json")
    if os.path.isfile(tf):
        try:
            th = json.load(open(tf, encoding="utf-8")); vals = th.get("values", {})
            def same(c, rgb): return isinstance(c, dict) and all(abs(c.get(k, -1) - v / 255) < 0.01 for k, v in zip("rgb", rgb))
            def put(k, rgb): vals[k] = {"r": rgb[0] / 255, "g": rgb[1] / 255, "b": rgb[2] / 255, "a": 1.0}
            if same(vals.get("accent"), (255, 179, 71)): put("accent", (127, 212, 255))
            if same(vals.get("panels.color"), (28, 20, 32)): put("panels.color", (16, 28, 44))
            for k in ("cards.color", "tabbar.color"):
                if same(vals.get(k), (20, 14, 26)): put(k, (10, 18, 32))
            json.dump(th, open(tf, "w", encoding="utf-8"), indent=2)
        except Exception:
            pass
    opt = os.path.join(gdir, "options.txt")
    if os.path.isfile(opt):
        t = open(opt, encoding="utf-8", errors="replace").read()
        n = t.replace("spectre:dogsight_pvp", "spectre:frostsight_pvp").replace("spectre:dogpack_", "spectre:frostpack_")
        if n != t: open(opt, "w", encoding="utf-8").write(n)


# ---------------- the API the page calls ----------------
class Api:
    def __init__(self):
        self.window = None
        self.busy = False
        self.settings = load_settings()

    # -- helpers --
    def _ui(self, fn, *args):
        if self.window:
            self.window.evaluate_js("window.ui && ui.%s(%s)" % (fn, ",".join(json.dumps(a) for a in args)))

    def _progress(self, pct, text):
        self._ui("progress", pct, text)

    def _installed(self, version):
        mods = os.path.join(game_dir(version), "mods")
        jars = glob.glob(os.path.join(mods, "frost-client-*mc%s*.jar" % version))
        return bool(jars)

    # -- called from the page --
    def state(self):
        return {
            "launcher": LAUNCHER_VERSION,
            "mc": mc_dir(),
            "settings": self.settings,
            "links": LINKS,
            "builds": {v: {"installed": self._installed(v), "folder": game_dir(v),
                           "voice": bool(glob.glob(os.path.join(game_dir(v), "mods", "voicechat-*.jar"))),
                           "legacy": bool(glob.glob(os.path.join(game_dir(v) if v == "26.2" else os.path.join(mc_dir(), "doglover-26.3"), "mods", "doglover-client-*.jar")))}
                       for v in BUILDS},
            "busy": self.busy,
        }

    def release(self):
        try:
            r = json.loads(fetch(API_LATEST, timeout=15))
            return {"tag": r.get("tag_name", ""), "name": r.get("name", ""), "body": r.get("body", ""), "date": r.get("published_at", "")}
        except Exception as e:
            return {"error": str(e)}

    def save_settings(self, s):
        self.settings.update({k: s[k] for k in DEFAULTS if k in s})
        os.makedirs(os.path.dirname(settings_path()), exist_ok=True)
        with open(settings_path(), "w", encoding="utf-8") as f:
            json.dump(self.settings, f, indent=2)
        return self.settings

    def open_url(self, key):
        url = LINKS.get(key, key)
        if url.startswith("https://"):
            webbrowser.open(url)

    def open_folder(self, version):
        p = os.path.join(game_dir(version), "mods")
        os.makedirs(p, exist_ok=True)
        if platform.system() == "Windows": os.startfile(p)
        elif platform.system() == "Darwin": subprocess.Popen(["open", p])
        else: subprocess.Popen(["xdg-open", p])

    def install(self, version):
        if self.busy or version not in BUILDS:
            return False
        self.busy = True
        threading.Thread(target=self._install, args=(version,), daemon=True).start()
        return True

    def _install(self, version):
        build = BUILDS[version]
        mc = mc_dir()
        try:
            # an old dog-themed 26.3 folder becomes the Frost one (worlds, settings and screenshots move with it)
            if version == "26.3":
                old = os.path.join(mc, "doglover-26.3")
                if os.path.isdir(old) and not os.path.exists(game_dir(version)):
                    os.rename(old, game_dir(version))
            gdir = game_dir(version); mods = os.path.join(gdir, "mods"); stage = os.path.join(mods, ".frost_tmp")
            os.makedirs(mods, exist_ok=True)
            shutil.rmtree(stage, ignore_errors=True); os.makedirs(stage)
            steps = [("Fabric API", "fabric-api", build["fabric_api"])]
            if self.settings.get("voice_chat", True):
                steps.append(("Simple Voice Chat", "simple-voice-chat", build["voice_chat"]))
            total = 2 + len(steps) + 1
            n = 0
            self._progress(3, "Setting up Fabric for Minecraft %s" % version)
            vid = self._fabric_profile(mc, version, gdir)
            n += 1
            staged = []
            for label, slug, want in steps:
                self._progress(int(100 * n / total), "Downloading %s" % label)
                url, name, sha = modrinth_file(slug, want, version)
                data = fetch(url)
                if sha and hashlib.sha512(data).hexdigest().lower() != sha.lower():
                    raise RuntimeError("%s failed its checksum check." % label)
                open(os.path.join(stage, name), "wb").write(data); staged.append(name)
                n += 1
            self._progress(int(100 * n / total), "Downloading Frost Client")
            data = fetch(RELEASE + build["jar"], timeout=180)
            try:
                want = fetch(RELEASE + build["jar"] + ".sha256", timeout=30).decode().split()[0].lower()
            except Exception:
                want = None
            if want and hashlib.sha256(data).hexdigest() != want:
                raise RuntimeError("Frost Client failed its checksum check. Nothing was changed.")
            jar_file = "frost-client-0.9.24+mc%s.jar" % version
            open(os.path.join(stage, jar_file), "wb").write(data); staged.append(jar_file)
            n += 1
            self._progress(int(100 * n / total), "Finishing")
            backup = os.path.join(mods, "_old_" + time.strftime("%Y%m%d-%H%M%S"))
            for jar in glob.glob(os.path.join(mods, "*.jar")):
                if os.path.basename(jar).startswith(OLD_PREFIXES):
                    os.makedirs(backup, exist_ok=True); shutil.move(jar, os.path.join(backup, os.path.basename(jar)))
            for f in staged:
                shutil.move(os.path.join(stage, f), os.path.join(mods, f))
            migrate_config(gdir)
            self._progress(100, "Installed")
            self._ui("done", version, True, "Frost Client %s is installed." % version)
        except Exception as e:
            self._ui("done", version, False, "Install failed: %s" % e)
        finally:
            try: shutil.rmtree(os.path.join(game_dir(version), "mods", ".frost_tmp"), ignore_errors=True)
            except Exception: pass
            self.busy = False

    def _profiles_files(self, mc):
        files = [os.path.join(mc, n) for n in ("launcher_profiles.json", "launcher_profiles_microsoft_store.json")]
        return [p for p in files if os.path.exists(p)] or files[:1]

    def _fabric_profile(self, mc, version, gdir):
        loaders = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s" % version))
        if not loaders:
            raise RuntimeError("Fabric does not support Minecraft %s yet." % version)
        loader = next((l for l in loaders if l["loader"].get("stable")), loaders[0])["loader"]["version"]
        prof = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s/%s/profile/json" % (version, loader)))
        vid = prof["id"]
        vdir = os.path.join(mc, "versions", vid); os.makedirs(vdir, exist_ok=True)
        with open(os.path.join(vdir, vid + ".json"), "w", encoding="utf-8") as f:
            json.dump(prof, f)
        now = time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime())
        mem = max(2, min(16, int(self.settings.get("memory", 4))))
        for lp in self._profiles_files(mc):
            if os.path.exists(lp):
                data = json.load(open(lp, encoding="utf-8"))
                if not os.path.exists(lp + ".before-frost.bak"): shutil.copyfile(lp, lp + ".before-frost.bak")
            else:
                data = {"profiles": {}, "version": 3}
            profiles = data.setdefault("profiles", {})
            for old in ("doglover-client", "doglover-client-26.3"):
                profiles.pop(old, None)
            entry = {"name": "Frost Client " + version, "type": "custom", "created": now, "lastUsed": now,
                     "lastVersionId": vid, "icon": "Snow_Block", "javaArgs": "-Xms2G -Xmx%dG -XX:+UseZGC" % mem}
            if gdir != mc:
                entry["gameDir"] = gdir
            profiles[BUILDS[version]["profile"]] = entry
            json.dump(data, open(lp, "w", encoding="utf-8"), indent=2)
        return vid

    def play(self, version):
        mc = mc_dir(); now = time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime())
        key = BUILDS[version]["profile"]
        for lp in self._profiles_files(mc):
            try:
                data = json.load(open(lp, encoding="utf-8"))
                if key in data.get("profiles", {}):
                    data["profiles"][key]["lastUsed"] = now
                    json.dump(data, open(lp, "w", encoding="utf-8"), indent=2)
            except Exception:
                pass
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
        except Exception as e:
            return "Could not open the Minecraft Launcher (%s). Open it and choose Frost Client %s." % (e, version)
        if self.settings.get("close_on_play") and self.window:
            threading.Timer(1.5, self.window.destroy).start()
        return "The Minecraft Launcher is opening with Frost Client %s selected. Press Play there." % version


def main():
    import webview
    api = Api()
    import base64
    html = open(here("ui.html"), encoding="utf-8").read()
    try:
        hero = base64.b64encode(open(here("hero.jpg"), "rb").read()).decode()
        html = html.replace("__HERO__", "data:image/jpeg;base64," + hero)
    except OSError:
        html = html.replace('url("__HERO__")', "none")
    win = webview.create_window("Frost Launcher", html=html, js_api=api, width=1100, height=700, min_size=(960, 620),
                                background_color="#0A0F1A")
    api.window = win
    webview.start(debug=bool(os.environ.get("FROST_DEBUG")))


if __name__ == "__main__":
    main()
