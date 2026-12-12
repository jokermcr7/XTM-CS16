from pathlib import Path

p = Path("engine/xash3d-fwgs/scripts/build-ninja.py")
s = p.read_text()

old = '\t\t\tshutil.copyfile(src, dest)'
new = '''\t\t\tif not os.path.isfile(src):
\t\t\t\tmatches = []
\t\t\t\tfor root, dirs, files in os.walk(bin_path):
\t\t\t\t\tif os.path.basename(src) in files:
\t\t\t\t\t\tmatches.append(os.path.join(root, os.path.basename(src)))
\t\t\t\tif len(matches) != 1:
\t\t\t\t\traise RuntimeError("SDL2 source not found uniquely: {}".format(matches))
\t\t\t\tsrc = matches[0]

\t\t\tshutil.copy2(src, dest)
\t\t\tprint("Native library copied: {} -> {}".format(src, dest))'''

if s.count(old) != 1:
    raise SystemExit("ERROR: copy line mismatch; no Engine changes made")

p.write_text(s.replace(old, new, 1))

f = Path("scripts/fetch-upstream.sh")
t = f.read_text()
anchor = 'git -C engine/xash3d-fwgs apply --verbose "$ROOT/patches/xash3d-xtm-bridge.patch"\n'
if t.count(anchor) != 1:
    raise SystemExit("ERROR: fetch-upstream insertion point mismatch")

patch_call = 'python3 "$ROOT/scripts/patch-sdl-output.py"\n'
if patch_call not in t:
    t = t.replace(anchor, anchor + patch_call, 1)
    f.write_text(t)

print("SDL output patch installed and connected to fetch-upstream.")
