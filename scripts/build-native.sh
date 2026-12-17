#!/usr/bin/env bash
# Builds libandroid_spake2.so for every ABI into library/build/rustJniLibs/.
#   ANDROID_NDK_HOME=<ndk r28 or later> bash scripts/build-native.sh
# The NDK may be the one of this system (its own clang is used) or of another system, for instance a
# Windows NDK mounted in a Linux container: then the system clang links against its sysroot.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
ndk=${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to an Android NDK}
api=21

sysroot=""
for candidate in "$ndk"/toolchains/llvm/prebuilt/*/sysroot
do
  [ -d "$candidate" ] && sysroot=$candidate && break
done
[ -n "$sysroot" ] || { echo "no NDK sysroot under $ndk" >&2; exit 1; }
prebuilt=${sysroot%/sysroot}

wrappers=$(mktemp -d)
trap 'rm -rf "${wrappers:?}"' EXIT
out="$root/library/build/rustJniLibs"

# <rust target> <clang target> <Android ABI>
build() {
  local target=$1 triple=$2 abi=$3 linker="$prebuilt/bin/${2}${api}-clang"
  if ! "$linker" --version > /dev/null 2>&1
  then
    local resources lld
    resources=$(ls -d "$prebuilt"/lib/clang/* | head -1)
    lld="$(rustc --print sysroot)/lib/rustlib/$(rustc -vV | sed -n 's/^host: //p')/bin/gcc-ld/ld.lld"
    linker="$wrappers/$triple"
    printf '#!/bin/sh\nexec clang --target=%s%s --sysroot="%s" -resource-dir="%s" -fuse-ld="%s" "$@"\n' \
      "$triple" "$api" "$sysroot" "$resources" "$lld" > "$linker"
    chmod +x "$linker"
  fi
  local variable=CARGO_TARGET_${target^^}_LINKER
  variable=${variable//-/_}
  # 16 KB pages: required by recent Android devices.
  env "$variable=$linker" RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
    cargo build --release --locked --manifest-path "$root/rust/Cargo.toml" --target "$target"
  mkdir -p "$out/$abi"
  cp "${CARGO_TARGET_DIR:-$root/rust/target}/$target/release/libandroid_spake2.so" "$out/$abi/"
}

build aarch64-linux-android aarch64-linux-android arm64-v8a
build armv7-linux-androideabi armv7a-linux-androideabi armeabi-v7a
build i686-linux-android i686-linux-android x86
build x86_64-linux-android x86_64-linux-android x86_64
echo "native libraries in $out"
