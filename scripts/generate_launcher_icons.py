"""Regenerate the additional launcher variants. Run with --check to detect drift."""
import argparse
from pathlib import Path

MAIN = Path(__file__).resolve().parents[1] / "app/src/main"
RES = MAIN / "res"
BACKGROUNDS = {"White": "white", "Graphite": "dark", "Black": "black",
               "Cream": "green", "Mint": "mint", "Pine": "pine"}
# Each layer is a palette index, vertical gradient bounds and a path in a 200x200 viewport.
SHAPES = {
    "Fork": [
        (2, 95, 179, "M 90,124 L 117,103 L 161,149 C 179,166 156,191 138,175 Z"),
        (1, 39, 130, "M 75,91 L 137,42 C 156,27 179,53 160,69 L 75,136 Z"),
        (0, 20, 180, "M 33,26 C 33,18 45,18 45,26 L 45,51 C 45,57 54,57 54,51 L 54,26 C 54,18 66,18 66,26 L 66,51 C 66,57 75,57 75,51 L 75,26 C 75,18 87,18 87,26 L 87,59 Q 87,74 75,82 L 75,165 C 75,185 45,185 45,165 L 45,82 Q 33,74 33,59 Z"),
    ],
    "Bowl": [
        (0, 105, 181, "M 23,105 H 177 Q 182,105 181,110 C 176,151 144,181 100,181 C 56,181 24,151 19,110 Q 18,105 23,105 Z"),
        (0, 66, 98, "M 29,98 V 80 Q 29,66 43,66 H 53 Q 67,66 67,80 V 98 Z"),
        (1, 43, 98, "M 81,98 V 57 Q 81,43 95,43 H 105 Q 119,43 119,57 V 98 Z"),
        (2, 18, 98, "M 133,98 V 32 Q 133,18 147,18 H 157 Q 171,18 171,32 V 98 Z"),
    ],
    "Flame": [
        (1, 15, 185, "M 100,15 Q 100,10 105,14 C 129,30 145,56 143,82 Q 154,77 156,66 Q 157,62 160,66 C 200,121 159,195 87,184 Q 98,169 119,162 C 143,153 149,124 141,92 C 126,99 98,102 79,114 C 60,126 59,149 69,160 Q 89,134 119,120 Q 124,118 121,122 C 102,137 82,157 76,179 C 34,163 15,122 35,90 C 44,75 57,70 65,54 Q 67,50 69,54 Q 74,65 72,77 C 92,57 100,34 100,15 Z"),
    ],
}
PALETTES = {
    "green": ("#10593F", "#228B5C", "#65C994"),
    "green_night": ("#50B785", "#79DCA6", "#B0F6CB"),
    "dark": ("#242928", "#505654", "#858B89"),
    "dark_night": ("#E2E6E4", "#ABB3AF", "#858E89"),
}


def vector(shape, layers, style):
    # Keep the tips of the fork and bars within the round launcher mask.
    scale = {"fork": 0.55, "bowl": 0.55, "flame": 0.60}[shape]
    lines = ['<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp"',
             '    android:viewportWidth="200" android:viewportHeight="200">',
             f'  <group android:pivotX="100" android:pivotY="100" android:scaleX="{scale}" android:scaleY="{scale}">']
    for index, (tone, top, bottom, _) in enumerate(layers):
        path = f'@string/launcher_{shape}_path_{index}'
        if style != "glass":
            color = PALETTES[style][tone]
            lines.append(f'    <path android:pathData="{path}" android:fillColor="{color}"/>')
            continue
        coords = f'android:startX="90" android:startY="{top}" android:endX="110" android:endY="{bottom}"'
        lines.append(f'''    <path android:pathData="{path}" android:strokeWidth="3" android:strokeLineJoin="round">
      <aapt:attr name="android:fillColor">
        <gradient {coords}>
          <item android:offset="0" android:color="#B8FFFFFF"/>
          <item android:offset="0.45" android:color="#48FFFFFF"/>
          <item android:offset="0.72" android:color="#260C1726"/>
          <item android:offset="1" android:color="#690C1726"/>
        </gradient>
      </aapt:attr>
      <aapt:attr name="android:strokeColor">
        <gradient {coords}
            android:startColor="#E6BAC7D1" android:centerColor="#88949DA5" android:endColor="#C5627386"/>
      </aapt:attr>
    </path>''')
    return "\n".join(lines + ["  </group>", "</vector>", ""])


def section(path, start, end, body):
    before, rest = path.read_text().split(start)
    _, after = rest.split(end)
    return before + start + "\n" + body + "\n" + end + after


def resources():
    aliases, entries, paths = [], [], ["<resources>"]
    for shape, layers in SHAPES.items():
        key = shape.lower()
        for index, (_, _, _, path) in enumerate(layers):
            paths.append(f'  <string name="launcher_{key}_path_{index}" translatable="false">{path}</string>')
        for palette in (*PALETTES, "glass"):
            yield RES / f"drawable/launcher_{key}_{palette}.xml", vector(key, layers, palette)
        for style in ("Green", "Dark", "Glass"):
            for bg, color in BACKGROUNDS.items():
                variant = shape + style + bg
                icon = f"ic_{key}_{style.lower()}_{bg.lower()}"
                night = bg in ("Graphite", "Black", "Pine") and style != "Glass"
                palette = style.lower() + ("_night" if night else "")
                yield RES / f"mipmap-anydpi-v26/{icon}.xml", f'''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@color/launcher_{color}_background"/>
  <foreground android:drawable="@drawable/launcher_{key}_{palette}"/>
</adaptive-icon>
'''
                entries.append(f'    {variant}("{variant}Launcher", IconDrawing.{style}, '
                               f'IconBackground.{bg}, R.mipmap.{icon}, IconShape.{shape}),')
                aliases.append(f'''    <activity-alias
      android:name=".{variant}Launcher"
      android:targetActivity=".KbzhulikActivity"
      android:enabled="false"
      android:exported="true"
      android:icon="@mipmap/{icon}">
      <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
      </intent-filter>
      <meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts" />
    </activity-alias>''')
    yield RES / "values/launcher_shape_paths.xml", "\n".join(paths + ["</resources>", ""])
    manifest = MAIN / "AndroidManifest.xml"
    yield manifest, section(manifest, "    <!-- BEGIN generate_launcher_icons.py -->",
                            "    <!-- END generate_launcher_icons.py -->", "\n\n".join(aliases))
    icons = MAIN / "java/app/kbzhulik/data/LauncherIcons.kt"
    yield icons, section(icons, "    // BEGIN generate_launcher_icons.py",
                         "    // END generate_launcher_icons.py", "\n".join(entries)[:-1] + ";")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    for file, content in resources():
        if args.check:
            if not file.exists() or file.read_text() != content:
                raise SystemExit(f"Regenerate launcher resources: {file}")
        else:
            file.write_text(content)
