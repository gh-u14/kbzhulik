"""Generate Android vectors for the raccoon. One contour per layer in reference coordinates."""
import argparse
from pathlib import Path
from xml.etree import ElementTree as ET

MAIN = Path(__file__).resolve().parents[1] / "app/src/main"
RES = MAIN / "res"
PATHS = {
    "coat": ("M200,448 C184,247 289,108 348,108 C397,108 463,168 525,238 "
             "Q627,199 729,238 C791,168 857,108 906,108 C965,108 1070,247 1054,448 "
             "C1103,515 1178,647 1178,700 C1178,773 946,1143 627,1143 "
             "C308,1143 76,773 76,700 C76,647 151,515 200,448 Z"),
    "face": ("M281,390 Q283,254 345,192 Q356,180 372,193 Q416,223 457,284 Q362,323 281,390 Z "
             "M973,390 Q971,254 909,192 Q898,180 882,193 Q838,223 797,284 Q892,323 973,390 Z "
             "M133,705 C163,607 249,472 383,472 C488,472 575,563 627,563 "
             "C679,563 766,472 871,472 C1005,472 1091,607 1121,705 "
             "C909,798 855,1073 627,1073 C399,1073 345,798 133,705 Z"),
    "mask": ("M183,679 Q251,542 383,542 C493,542 571,619 627,619 "
             "C683,619 761,542 871,542 Q1003,542 1071,679 "
             "C1008,682 929,782 827,782 C746,782 694,713 627,713 "
             "C560,713 508,782 427,782 C325,782 246,682 183,679 Z"),
    "eyes": ("M333,640 H482 C462,684 516,717 548,681 C497,760 346,748 333,640 Z "
             "M728,644 L881,641 C861,684 915,717 945,678 C895,760 741,748 728,644 Z"),
    "smile": ("M616,821 C550,792 555,747 627,747 C699,747 707,792 642,821 Q644,845 639,863 "
              "C670,901 758,865 778,829 C762,820 782,801 801,817 C819,831 810,850 796,843 "
              "C758,904 661,941 623,885 C588,914 527,892 517,862 C511,845 531,835 540,851 "
              "C554,875 610,882 615,848 Q618,834 616,821 Z"),
}
LIGHT = ("#009447", "#FFFFFF", "#003929", "#FFFFFF", "#003929")
DARK = ("#687671", "#DDE6E2", "#18221F", "#FFFFFF", "#18221F")
GLASS = (("#CC91FFDE", "#ED008865", "#C826B88A"), ("#FFFFFFFF", "#E1D1FFF3", "#F5FFFFFF"),
         ("#E43A8878", "#F0094136", "#EE18685B"), "#FFFFFF", "#083E34")


def vector(colors, scale):
    lines = ['<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp"',
             '    android:viewportWidth="1254" android:viewportHeight="1254">',
             f'  <group android:pivotX="627" android:pivotY="627" android:scaleX="{scale}" android:scaleY="{scale}">']
    for name, color in zip(PATHS, colors):
        path = f'    <path android:pathData="@string/raccoon_{name}"'
        if isinstance(color, str):
            lines.append(f'{path} android:fillColor="{color}"/>')
        else:
            top, bottom = {"coat": (108, 1143), "face": (188, 1073), "mask": (542, 782)}[name]
            lines.append(f'''{path} android:strokeColor="#BBEEFFFA" android:strokeWidth="10">
      <aapt:attr name="android:fillColor">
        <gradient android:startX="540" android:startY="{top}" android:endX="714" android:endY="{bottom}"
            android:startColor="{color[0]}" android:centerColor="{color[1]}" android:endColor="{color[2]}"/>
      </aapt:attr>
    </path>''')
    return '\n'.join(lines + ['  </group>', '</vector>', ''])


def resources(items):
    return '<resources>\n' + ''.join(f'  {item}\n' for item in items) + '</resources>\n'


def outputs():
    yield 'values/launcher_paths.xml', resources(
        f'<string name="raccoon_{key}" translatable="false">{path}</string>' for key, path in PATHS.items())
    for directory, colors in [('values', LIGHT), ('values-night', DARK)]:
        yield f'{directory}/kbzhulik_colors.xml', resources(
            f'<color name="raccoon_{key}">{color}</color>' for key, color in zip(PATHS, colors))
    yield 'drawable/kbzhulik_logo.xml', vector([f'@color/raccoon_{key}' for key in PATHS], 1)
    for suffix, colors in [('', LIGHT), ('_dark', DARK), ('_glass', GLASS)]:
        yield f'drawable/kbzhulik_foreground{suffix}.xml', vector(colors, 0.60)


def check_aliases():
    android = '{http://schemas.android.com/apk/res/android}'
    aliases = ET.parse(MAIN / 'AndroidManifest.xml').findall('application/activity-alias')
    icons = {a.get(android + 'name'): a.get(android + 'icon') for a in aliases}
    for style in ('Green', 'Dark', 'Glass'):
        for bg in ('White', 'Graphite', 'Black', 'Cream', 'Mint', 'Pine'):
            key = style + bg
            alias = {'GreenCream': 'MainActivity', 'DarkGraphite': 'DarkLauncher'}.get(key, key + 'Launcher')
            icon = icons['.' + alias]
            for prefix in ('Fork', 'Bowl', 'Flame'):
                if icons[f'.{prefix}{key}Launcher'] != icon:
                    raise SystemExit(f'Incorrect legacy icon: {prefix}{key}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    check = parser.parse_args().check
    for filename, xml in outputs():
        target = RES / filename
        if not check:
            target.write_text(xml)
        elif target.read_text() != xml:
            raise SystemExit(f'Stale icon resource: {target}')
    check_aliases()
