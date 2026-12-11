#!/bin/sh
# Static checks on a built APK: required native libraries, ELF architecture, assets and the XTM JNI symbols.
set -eu
APK=$1
ABIS=${2:-"arm64-v8a armeabi-v7a"}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
unzip -q "$APK" -d "$TMP"
fail=0
bad() { echo "FAIL: $1"; fail=1; }
for abi in $ABIS; do
    d="$TMP/lib/$abi"
    for pattern in libSDL2.so libxash.so 'libclient_android_*.so' 'libmenu_android_*.so' 'libcs_android_*.so' \
                   'libyapb_android_*.so' 'libfilesystem_stdio*.so' 'libref_*.so'; do
        ls $d/$pattern >/dev/null 2>&1 || bad "$abi: missing $pattern"
    done
    case $abi in arm64-v8a) want=aarch64;; armeabi-v7a) want="ARM,";; *) want=;; esac
    for so in "$d"/*.so; do
        [ -e "$so" ] || continue
        file "$so" | grep -q "$want" || bad "wrong architecture: $so"
    done
    if [ -e "$d/libxash.so" ]; then
        nm -D "$d/libxash.so" | grep -q Java_io_xtm_cs16_game_XtmBridge_nativeCommand || bad "$abi: XTM bridge not exported"
    fi
done
[ -f "$TMP/assets/xtm_extras.pk3" ] || bad "missing assets/xtm_extras.pk3"
# no original game content may be shipped
if find "$TMP" -iname '*.bsp' -o -iname 'halflife.wad' -o -iname 'cstrike.wad' | grep -q .; then bad "game content found in APK"; fi
echo "Native libraries:"; (cd "$TMP/lib" && find . -name '*.so' | sort)
[ $fail -eq 0 ] && echo "APK checks passed."
exit $fail
