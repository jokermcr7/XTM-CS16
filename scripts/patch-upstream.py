from pathlib import Path

p = Path("engine/xash3d-fwgs/scripts/configure-ninja.py")
s = p.read_text()

def replace_once(old, new):
    global s
    if s.count(old) != 1:
        raise SystemExit(f"STOP: expected exactly one match: {old[:100]!r}")
    s = s.replace(old, new, 1)

replace_once(
    '\tparser.add_argument("--ndk-root")\n',
    '\tparser.add_argument("--ndk-root")\n'
    '\tparser.add_argument("--xtm-jni-libs-dir", required=True)\n'
)

replace_once(
    '\tsdl_out_path = os.path.join(args.configuration_dir, "SDL")\n',
    '\tsdl_out_path = os.path.join(args.configuration_dir, "SDL")\n'
    '\tsdl_jni_path = os.path.join(args.xtm_jni_libs_dir, abi)\n'
    '\tos.makedirs(sdl_jni_path, exist_ok=True)\n'
)

replace_once(
    '\t\t\t  "-DSDL_VULKAN=OFF", "-DSDL_OFFSCREEN=OFF", "-DSDL_STATIC=OFF")\n',
    '\t\t\t  "-DSDL_VULKAN=OFF", "-DSDL_OFFSCREEN=OFF", "-DSDL_STATIC=OFF",\n'
    '\t\t\t  "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY={}".format(sdl_jni_path))\n'
)

replace_once(
    '\tenv["BUILD_CMAKE_LIBRARY_OUTPUT_DIRECTORY"] = sdl_out_path\n',
    '\tenv["BUILD_CMAKE_LIBRARY_OUTPUT_DIRECTORY"] = sdl_jni_path\n'
)

p.write_text(s)
print("Patched upstream SDL2 output:", p)
