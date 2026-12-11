"""Check compiled manifest components against DEX definitions. Put Android Build Tools on PATH."""
import re
import subprocess
import sys
from zipfile import ZipFile

apk = sys.argv[1]
# Optional baseline for releases that should preserve packaged resources.
if len(sys.argv) == 3:
    with ZipFile(sys.argv[2]) as baseline, ZipFile(apk) as candidate:
        expected = {name for name in baseline.namelist() if name.startswith("res/")}
        missing_resources = expected.difference(candidate.namelist())
    if missing_resources:
        sys.exit("Missing baseline resources: " + ", ".join(sorted(missing_resources)))

manifest = subprocess.check_output(
    ["aapt2", "dump", "xmltree", apk, "--file", "AndroidManifest.xml"], text=True
)
package = re.search(r'A: package="([^"]+)"', manifest).group(1)
required = set()
initializers = set()
for block in re.split(r"(?m)^\s*E: ", manifest):
    tag = block.split()[0]
    attrs = dict(re.findall(r'android:(\w+)\(0x[0-9a-f]+\)="([^"]+)"', block))
    if tag in {"application", "activity", "provider", "receiver", "service"}:
        required.add(attrs["name"])
    if "appComponentFactory" in attrs:
        required.add(attrs["appComponentFactory"])
    if tag == "meta-data" and attrs.get("value") == "androidx.startup":
        initializers.add(attrs["name"])

if not initializers or not required:
    sys.exit("Could not identify startup classes in the APK manifest")
required.update(initializers)
required = {package + name if name.startswith(".") else name for name in required}
# Only definitions count. A class name can also occur in a string or reference.
dex = subprocess.check_output(["dexdump", "-d", apk], text=True, errors="replace")
defined = {name.replace("/", ".") for name in re.findall(r"Class descriptor\s*: 'L([^;]+);'", dex)}
missing = required - defined
if missing:
    sys.exit("Missing from DEX: " + ", ".join(sorted(missing)))
# EmojiCompat and ProfileInstaller load dependencies after the first frame.
# Obfuscated references use the renamed definitions and need no package-name check.
deferred_references = {
    name.replace("/", ".")
    for name in re.findall(
        r"L(androidx/(?:emoji2/text/flatbuffer/|concurrent/futures/)[^;]+);",
        dex,
    )
}
missing_deferred = deferred_references - defined
if missing_deferred:
    sys.exit("Missing deferred startup classes from DEX: " + ", ".join(sorted(missing_deferred)))

print(f"OK: {len(required)} classes including {len(initializers)} AndroidX initializers")
