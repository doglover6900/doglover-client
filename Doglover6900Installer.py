#!/usr/bin/env python3
"""Doglover6900 Installer - Doglover Client 0.9.24 for Minecraft 26.2 (Fabric).

Puts Spectre, Fabric API and Simple Voice Chat into your Minecraft mods folder.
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

MC_VERSION = "26.2"
# Direct link to the Doglover Client jar (latest GitHub release). Leave empty to use a jar you already have.
SPECTRE_URL = "https://github.com/doglover6900/doglover-client/releases/latest/download/doglover-client.jar"
SPECTRE_FILE = "doglover-client-0.9.24+mc26.2.jar"
# True = also install Simple Voice Chat; False = no Voice Chat (an old copy is moved to the backup folder).
WITH_VOICE_CHAT = True
MODRINTH = [("Fabric API", "fabric-api", "0.160.0", "fabric-api-")]
if WITH_VOICE_CHAT:
    MODRINTH.append(("Simple Voice Chat", "simple-voice-chat", "2.6.24", "voicechat-fabric-"))
UA = "Doglover6900Installer/1.0"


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


def check_fabric(mc):
    versions = os.path.join(mc, "versions")
    found = os.path.isdir(versions) and any(
        n.startswith("fabric-loader") and n.endswith(MC_VERSION) for n in os.listdir(versions)
    )
    if found:
        print("  Fabric Loader profile for %s found." % MC_VERSION)
    else:
        print("  No Fabric Loader profile for %s found." % MC_VERSION)
        print("  Install Fabric Loader 0.19.3 or newer from https://fabricmc.net/use/installer/")


def main():
    mc = minecraft_dir()
    mods = os.path.join(mc, "mods")
    print("=" * 56)
    print(" Doglover Client installer  (updated by doglover6900)")
    print(" Doglover Client 0.9.24 | Minecraft %s | Fabric" % MC_VERSION)
    print("=" * 56)
    print("\nThis will:")
    print("  - download " + " and ".join(m[0] for m in MODRINTH) + " from Modrinth")
    print("  - add Doglover Client 0.9.24")
    print("  - copy all three jars into: " + mods)
    print("  - move older copies of these mods into a backup folder\n")
    if input("Allow this installer to make changes to your Minecraft folder? (y/n): ").strip().lower() not in ("y", "yes"):
        print("Cancelled. Nothing was changed.")
        return

    print("\nChecking your setup")
    check_java()
    check_fabric(mc)

    os.makedirs(mods, exist_ok=True)
    stage = os.path.join(mods, ".installer_tmp")
    shutil.rmtree(stage, ignore_errors=True)
    os.makedirs(stage)
    staged = []
    try:
        for label, slug, wanted, _prefix in MODRINTH:
            print("\nDownloading %s %s" % (label, wanted))
            url, name, sha = modrinth_file(slug, wanted)
            download(url, os.path.join(stage, name), sha)
            staged.append(name)
            print("  OK " + name)

        print("\nGetting Doglover Client")
        spectre_dest = os.path.join(stage, SPECTRE_FILE)
        if SPECTRE_URL:
            download(SPECTRE_URL, spectre_dest)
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
        staged.append(SPECTRE_FILE)
        print("  OK " + SPECTRE_FILE)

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
    print("Launch the Fabric %s profile in the Minecraft launcher." % MC_VERSION)


if __name__ == "__main__":
    try:
        main()
    finally:
        try:
            input("\nPress Enter to close.")
        except EOFError:
            pass
