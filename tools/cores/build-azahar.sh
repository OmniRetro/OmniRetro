#!/bin/sh
# Rebuilds the Azahar core (Nintendo 3DS) with our patch, for arm64-v8a, into app/src/main/jniLibs, as its project builds
# its releases (.github/workflows/libretro.yml). Usage: ANDROID_HOME=… tools/cores/build-azahar.sh
# Needs the NDK 29.0.14206865 and CMake 3.30.3 of the Android SDK.
set -eu

# The release tag, not a commit of ours: the core refuses the save states of any other revision (ADR 071).
version=2127.1.1
revision=5f885223e336d9059835cc37255a3999f7dcb042

here=$(cd "$(dirname "$0")" && pwd)
ndk="$ANDROID_HOME/ndk/29.0.14206865"
cmake="$ANDROID_HOME/cmake/3.30.3/bin/cmake"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

git clone -q --depth 1 -b "$version" https://github.com/azahar-emu/azahar.git "$work"
cd "$work"
if [ "$(git rev-parse HEAD)" != "$revision" ]; then
    echo "The tag $version is no longer $revision" >&2
    exit 1
fi
git submodule update -q --init --recursive --depth 1 --jobs 8
# Not committed, so that the revision written in the core stays the one of the tag.
git apply "$here/azahar.patch"

GITHUB_REF_TYPE=tag GIT_TAG_NAME="$version" "$cmake" -DENABLE_LIBRETRO=ON -DANDROID_PLATFORM=android-21 \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" -DANDROID_STL=c++_static \
    -DANDROID_ABI=arm64-v8a . -B build/android
"$cmake" --build build/android --target azahar_libretro --config Release -j "$(nproc)"
"$ndk"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip -s build/android/bin/Release/azahar_libretro.so
cp build/android/bin/Release/azahar_libretro.so \
    "$here/../../app/src/main/jniLibs/arm64-v8a/libazahar_libretro_android.so"
