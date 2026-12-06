"""Check compiled manifest components against DEX definitions. Put Android Build Tools on PATH."""
import re
import subprocess
import sys

apk = sys.argv[1]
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
dex = subprocess.check_output(["dexdump", apk], text=True, errors="replace")
defined = {name.replace("/", ".") for name in re.findall(r"Class descriptor\s*: 'L([^;]+);'", dex)}
missing = required - defined
if missing:
    sys.exit("Missing from DEX: " + ", ".join(sorted(missing)))
print(f"OK: {len(required)} classes including {len(initializers)} AndroidX initializers")
