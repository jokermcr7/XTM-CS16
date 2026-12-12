#!/bin/sh
# Downloads the pinned upstream sources with all submodules, applies the XTM patch and prepares assets.
set -eu
cd "$(dirname "$0")/.."
ROOT=$PWD
. ./upstream.env

fetch() { # dir url commit
    if [ ! -d "$1/.git" ]; then
        git init -q "$1"
        git -C "$1" remote add origin "$2"
    fi
    git -C "$1" fetch -q --depth 1 origin "$3"
    git -C "$1" checkout -q -f "$3"
    git -C "$1" submodule update --init --recursive
}

fetch engine/xash3d-fwgs https://github.com/FWGS/xash3d-fwgs "$XASH_COMMIT"
# not checked out by default; Android builds ref_gles1 and ref_gl4es
git -C engine/xash3d-fwgs submodule update --init --checkout 3rdparty/nanogl 3rdparty/gl4es/gl4es
fetch client/cs16-client https://github.com/FWGS/cs16-client "$CS16_COMMIT"

if [ ! -d engine/xash3d-fwgs/3rdparty/SDL ]; then
    curl -fsSL "https://github.com/libsdl-org/SDL/releases/download/release-$SDL_VERSION/SDL2-$SDL_VERSION.tar.gz" \
        | tar -xzf - -C engine/xash3d-fwgs/3rdparty
    mv "engine/xash3d-fwgs/3rdparty/SDL2-$SDL_VERSION" engine/xash3d-fwgs/3rdparty/SDL
fi

# XTM input bridge (checkout -f above restored the originals; remove the previous copy of the new file)
rm -f engine/xash3d-fwgs/engine/platform/android/xtm_bridge.c
git -C engine/xash3d-fwgs apply --verbose "$ROOT/patches/xash3d-xtm-bridge.patch"
python3 "$ROOT/scripts/patch-sdl-output.py"

# CS16Client extras + YaPB config and bot navigation graphs, packed the same way upstream does for desktop
CS=client/cs16-client
GRAPHS=$(mktemp -d)
python3 "$CS/scripts/yapb_graph_dl.py" "$GRAPHS/addons/yapb/data/graph"
mkdir -p android/app/src/main/assets
python3 "$CS/scripts/pack_extras.py" android/app/src/main/assets/xtm_extras.pk3 \
    "$CS/3rdparty/cs16client-extras" "$CS/3rdparty/yapb/cfg" "$GRAPHS"
rm -rf "$GRAPHS"
echo "Upstream sources ready."
