#!/usr/bin/env python3
"""Doglover6900 Installer - Doglover Client 0.9.24 for Minecraft 26.2 or 26.3 (Fabric).

Puts Doglover Client, Fabric API and Simple Voice Chat into your Minecraft mods folder.
26.3 gets its own game folder (.minecraft/doglover-26.3) and launcher profile, so both versions can stay installed.
Needs Python 3.8+ and an internet connection. Standard library only.
"""
import glob
import hashlib
import json
import os
import platform
import shutil
import subprocess
import sys
import time
import urllib.parse
import urllib.request

# Each Minecraft version has its own jar in the latest GitHub release.
# folder: "" = the normal .minecraft folder; otherwise a separate game folder inside .minecraft.
BUILDS = {
    "26.2": {"jar": "doglover-client.jar", "fabric_api": "0.160.0", "voice_chat": "2.6.24", "folder": "", "profile": "doglover-client"},
    "26.3": {"jar": "doglover-client-26.3.jar", "fabric_api": "0.169.0", "voice_chat": "2.6.27", "folder": "doglover-26.3", "profile": "doglover-client-26.3"},
}
RELEASE = "https://github.com/doglover6900/doglover-client/releases/latest/download/"
# Set to False to use a jar you already have instead of downloading it.
USE_RELEASE = True
# True = also install Simple Voice Chat; False = no Voice Chat (an old copy is moved to the backup folder).
WITH_VOICE_CHAT = True
UA = "Doglover6900Installer/1.1"
# Minecraft version: "26.2" or "26.3". Leave empty to be asked.
MC_VERSION = ""


def minecraft_dir():
    system = platform.system()
    if system == "Windows":
        return os.path.join(os.environ.get("APPDATA", os.path.expanduser("~")), ".minecraft")
    if system == "Darwin":
        return os.path.expanduser("~/Library/Application Support/minecraft")
    return os.path.expanduser("~/.minecraft")


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read()


def download(url, dest, sha512=None):
    data = fetch(url)
    if sha512 and hashlib.sha512(data).hexdigest().lower() != sha512.lower():
        raise RuntimeError("Download was corrupted (checksum mismatch): " + os.path.basename(dest))
    with open(dest, "wb") as f:
        f.write(data)


def modrinth_file(slug, wanted):
    query = urllib.parse.urlencode(
        {"loaders": json.dumps(["fabric"]), "game_versions": json.dumps([MC_VERSION])}
    )
    versions = json.loads(fetch("https://api.modrinth.com/v2/project/%s/version?%s" % (slug, query)))
    if not versions:
        raise RuntimeError("No Fabric build for Minecraft %s found for %s" % (MC_VERSION, slug))
    pick = next((v for v in versions if wanted in v["version_number"]), versions[0])
    files = pick["files"]
    f = next((x for x in files if x.get("primary")), files[0])
    return f["url"], f["filename"], f["hashes"].get("sha512")


def find_local_spectre():
    here = os.path.dirname(os.path.abspath(sys.argv[0])) if sys.argv and sys.argv[0] else os.getcwd()
    folders = [here, os.getcwd(), os.path.expanduser("~/Downloads"), os.path.expanduser("~/Desktop")]
    for folder in folders:
        hits = sorted(glob.glob(os.path.join(folder, "doglover-client-*.jar")))
        if hits:
            return hits[-1]
    return None


def check_java():
    try:
        out = subprocess.run(["java", "-version"], capture_output=True, text=True, timeout=15)
        text = (out.stderr or out.stdout).splitlines()[0]
        print("  Java found: " + text)
    except Exception:
        print("  Java not found on PATH. That is fine if you launch through the Minecraft launcher,")
        print("  which bundles Java 25. The client needs Java 25 or newer.")


def setup_fabric(mc, game_dir, profile_key):
    """Saves the Fabric profile for MC_VERSION and adds a launcher profile for it."""
    loaders = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s" % MC_VERSION))
    if not loaders:
        raise RuntimeError("Fabric has no loader for Minecraft %s yet." % MC_VERSION)
    loader = next((l for l in loaders if l["loader"].get("stable")), loaders[0])["loader"]["version"]
    prof = json.loads(fetch("https://meta.fabricmc.net/v2/versions/loader/%s/%s/profile/json" % (MC_VERSION, loader)))
    vid = prof["id"]
    vdir = os.path.join(mc, "versions", vid)
    os.makedirs(vdir, exist_ok=True)
    with open(os.path.join(vdir, vid + ".json"), "w", encoding="utf-8") as f:
        json.dump(prof, f)
    now = time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime())
    files = [os.path.join(mc, n) for n in ("launcher_profiles.json", "launcher_profiles_microsoft_store.json")]
    files = [p for p in files if os.path.exists(p)] or files[:1]
    for lp in files:
        if os.path.exists(lp):
            with open(lp, encoding="utf-8") as f:
                data = json.load(f)
            shutil.copyfile(lp, lp + ".before-doglover.bak")
        else:
            data = {"profiles": {}, "version": 3}
        entry = {"name": "Doglover Client " + MC_VERSION, "type": "custom", "created": now, "lastUsed": now, "lastVersionId": vid, "icon": "Dirt"}
        if game_dir != mc:
            entry["gameDir"] = game_dir
        # 4 GB of memory and the low-pause ZGC collector (the launcher default is 2 GB); keeps Java arguments you set yourself
        entry["javaArgs"] = data.get("profiles", {}).get(profile_key, {}).get("javaArgs") or "-Xms2G -Xmx4G -XX:+UseZGC"
        data.setdefault("profiles", {})[profile_key] = entry
        with open(lp, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)
    return vid


def main():
    global MC_VERSION
    if not MC_VERSION:
        MC_VERSION = input("Which Minecraft version? Type 26.2 or 26.3: ").strip()
    if MC_VERSION not in BUILDS:
        print("Doglover Client is made for Minecraft 26.2 and 26.3, not '%s'. Nothing was changed." % MC_VERSION)
        return
    build = BUILDS[MC_VERSION]
    spectre_url = RELEASE + build["jar"] if USE_RELEASE else ""
    spectre_file = "doglover-client-0.9.24+mc%s.jar" % MC_VERSION
    modrinth = [("Fabric API", "fabric-api", build["fabric_api"])]
    if WITH_VOICE_CHAT:
        modrinth.append(("Simple Voice Chat", "simple-voice-chat", build["voice_chat"]))
    mc = minecraft_dir()
    game_dir = os.path.join(mc, build["folder"]) if build["folder"] else mc
    mods = os.path.join(game_dir, "mods")
    print("=" * 56)
    print(" Doglover Client installer  (updated by doglover6900)")
    print(" Doglover Client 0.9.24 | Minecraft %s | Fabric" % MC_VERSION)
    print("=" * 56)
    print("\nThis will:")
    print("  - set up Fabric for Minecraft %s and add a 'Doglover Client %s' launcher profile" % (MC_VERSION, MC_VERSION))
    if build["folder"]:
        print("  - use its own game folder (%s), so your other installs are left alone" % game_dir)
    print("  - download " + " and ".join(m[0] for m in modrinth) + " from Modrinth")
    print("  - add Doglover Client 0.9.24")
    print("  - copy the jars into: " + mods)
    print("  - move older copies of these mods into a backup folder\n")
    if input("Allow this installer to make changes to your Minecraft folder? (y/n): ").strip().lower() not in ("y", "yes"):
        print("Cancelled. Nothing was changed.")
        return

    print("\nChecking your setup")
    check_java()

    os.makedirs(mods, exist_ok=True)
    stage = os.path.join(mods, ".installer_tmp")
    shutil.rmtree(stage, ignore_errors=True)
    os.makedirs(stage)
    staged = []
    try:
        print("\nSetting up Fabric for Minecraft %s" % MC_VERSION)
        print("  OK " + setup_fabric(mc, game_dir, build["profile"]))
        for label, slug, wanted in modrinth:
            print("\nDownloading %s %s" % (label, wanted))
            url, name, sha = modrinth_file(slug, wanted)
            download(url, os.path.join(stage, name), sha)
            staged.append(name)
            print("  OK " + name)

        print("\nGetting Doglover Client")
        spectre_dest = os.path.join(stage, spectre_file)
        if spectre_url:
            download(spectre_url, spectre_dest)
        else:
            local = find_local_spectre()
            if not local:
                local = input("  Path or link to the client jar: ").strip().strip('"')
            if local.lower().startswith(("http://", "https://")):
                download(local, spectre_dest)
            elif os.path.isfile(local):
                shutil.copyfile(local, spectre_dest)
            else:
                raise RuntimeError("Could not find the client jar.")
        staged.append(spectre_file)
        print("  OK " + spectre_file)

        prefixes = ["fabric-api-", "voicechat-fabric-", "spectre-", "doglover-client-"]
        backup = os.path.join(mods, "_old_" + time.strftime("%Y%m%d-%H%M%S"))
        for jar in glob.glob(os.path.join(mods, "*.jar")):
            if os.path.basename(jar).startswith(tuple(prefixes)):
                os.makedirs(backup, exist_ok=True)
                shutil.move(jar, os.path.join(backup, os.path.basename(jar)))
        for name in staged:
            shutil.move(os.path.join(stage, name), os.path.join(mods, name))
    except Exception as err:
        print("\nInstall failed: %s\nNothing in your mods folder was replaced." % err)
        return
    finally:
        shutil.rmtree(stage, ignore_errors=True)

    print("\nDone. Installed to " + mods)
    print("Open the Minecraft launcher, pick 'Doglover Client %s' next to Play, and press Play." % MC_VERSION)


if __name__ == "__main__":
    try:
        main()
    finally:
        try:
            input("\nPress Enter to close.")
        except EOFError:
            pass
