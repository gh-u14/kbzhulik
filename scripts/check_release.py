"""Verify the signed release and update metadata before publication. Requires Android Build Tools."""
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / "kbzhulik-latest.apk"
URL = "https://raw.githubusercontent.com/gh-u14/kbzhulik/main/kbzhulik-latest.apk"
SIGNER = "e3a9cf83f5da5aa715e3204b6e80661b5121f007000c3c81e6d34999664755a1"
PERMISSIONS = {
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.INTERNET",
    "android.permission.REQUEST_INSTALL_PACKAGES",
    "app.kbzhulik.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
# Only the two original aliases may use their historical names.
ICON_BACKGROUNDS = (
    "White", "Graphite", "Black", "Cream", "Lemon", "Peach", "Rose", "Lilac",
    "Mint", "Lime", "Sky", "Blue", "Teal", "Navy", "Plum", "Wine", "Pine",
)
EXPORTED = {
    ("activity-alias", f"app.kbzhulik.{shape}{style}{background}Launcher", None)
    for shape in ("Fork", "Bowl", "Flame")
    for style in ("Green", "Dark", "Glass")
    for background in ("White", "Graphite", "Black", "Cream", "Mint", "Pine")
} | {
    ("activity-alias", f"app.kbzhulik.Glass{background}Launcher", None)
    for background in ("White", "Graphite", "Black", "Cream", "Peach", "Lilac", "Sky", "Navy", "Mint", "Pine")
} | {
    ("activity-alias", f"app.kbzhulik.{drawing}{background}Launcher", None)
    for drawing in ("Green", "Dark")
    for background in ICON_BACKGROUNDS
    if (drawing, background) not in {("Green", "Cream"), ("Dark", "Graphite")}
} | {
    ("activity-alias", "app.kbzhulik.MainActivity", None),
    ("activity-alias", "app.kbzhulik.DarkLauncher", None),
    ("receiver", "androidx.profileinstaller.ProfileInstallReceiver", "android.permission.DUMP"),
}


def require(condition, message):
    if not condition:
        sys.exit("Release check failed: " + message)


def check_manifest(xml, release):
    permissions = set()
    exported = set()
    tags = set()
    for block in re.split(r"(?m)^\s*E: ", xml)[1:]:
        tag = block.split()[0]
        tags.add(tag)
        attrs = dict(re.findall(r'android:(\w+)\(0x[0-9a-f]+\)=("[^"]*"|\S+)', block))
        attrs = {key: value.strip('"') for key, value in attrs.items()}
        if tag == "manifest":
            require('A: package="app.kbzhulik"' in block, "package name")
            require(attrs.get("versionName") == release["versionName"], "versionName")
            require(attrs.get("versionCode") == str(release["versionCode"]), "versionCode")
        elif tag.startswith("uses-permission"):
            permissions.add(attrs["name"])
        elif tag == "application":
            for key in ("debuggable", "testOnly", "usesCleartextTraffic"):
                require(attrs.get(key, "false") == "false", key)
            require(attrs.get("allowBackup") == "false", "allowBackup")
        elif tag in {"activity", "activity-alias", "receiver", "provider", "service"}:
            require(attrs.get("exported") in {"true", "false"}, "review exported flag: " + attrs["name"])
            if attrs["exported"] == "true":
                exported.add((tag, attrs["name"], attrs.get("permission")))
    require({"manifest", "application"} <= tags, "cannot read compiled manifest")
    require(permissions == PERMISSIONS, f"review changed permissions: {permissions ^ PERMISSIONS}")
    require(exported == EXPORTED, f"review changed exported components: {exported ^ EXPORTED}")


def main():
    subprocess.run([sys.executable, ROOT / "scripts/generate_launcher_icons.py", "--check"], check=True)
    release = json.loads((ROOT / "update/latest.json").read_text())
    require(release["apkUrl"] == URL, "unexpected download URL")
    data = APK.read_bytes()
    require(hashlib.sha256(data).hexdigest() == release["sha256"], "APK does not match latest.json")
    certs = subprocess.check_output(["apksigner", "verify", "--print-certs", APK], text=True)
    require(re.findall(r"certificate SHA-256 digest: ([0-9a-f]+)", certs) == [SIGNER], "release signer")
    require(data.startswith(b"PK\x03\x04"), "unexpected ZIP header")
    with ZipFile(APK) as archive:
        names = archive.namelist()
        require(len(names) == len(set(names)), "duplicate archive entries")
        require(archive.testzip() is None, "corrupt ZIP entry")
        for name in names:
            if name.lower().endswith((".apk", ".jar", ".dex", ".so")):
                require(re.fullmatch(r"classes\d*\.dex|lib/[^/]+/libandroidx\.graphics\.path\.so", name),
                        "review packaged code: " + name)
    xml = subprocess.check_output(["aapt2", "dump", "xmltree", APK, "--file", "AndroidManifest.xml"], text=True)
    check_manifest(xml, release)
    subprocess.run(["zipalign", "-c", "-P", "16", "4", APK], check=True)
    subprocess.run([sys.executable, ROOT / "scripts/check_apk_startup.py", APK], check=True)
    print(f"Release checks passed: {release['versionName']} ({release['versionCode']}) {release['sha256']}")


if __name__ == "__main__":
    main()
