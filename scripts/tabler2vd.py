"""Converts Tabler outline SVG icons (paths only) to Android vector drawables named ti_<name>.xml."""
import re, sys, pathlib
src = pathlib.Path(sys.argv[1]); out = pathlib.Path(sys.argv[2]); names = sys.argv[3].split()
missing = []
for name in names:
    f = src / f"{name}.svg"
    if not f.exists():
        missing.append(name); continue
    svg = f.read_text()
    paths = [m.group(1) for m in re.finditer(r'<path\s+d="([^"]+)"\s*/>', svg)]
    body = "\n".join(
        f'    <path android:pathData="{d}" android:strokeColor="#FF000000" android:strokeWidth="2" '
        f'android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000"/>' for d in paths)
    (out / f"ti_{name.replace('-', '_')}.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<!-- Tabler Icons (MIT): ' + name + ' -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" '
        'android:viewportWidth="24" android:viewportHeight="24">\n' + body + '\n</vector>\n')
print("missing:", missing)
