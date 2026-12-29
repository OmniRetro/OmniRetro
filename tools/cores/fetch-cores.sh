#!/bin/sh
# Puts the cores we change, built by GitHub in our organisation (ADR 073), into app/src/main/jniLibs, as cores.tsv lists
# them: repository, release, ABI, library, SHA-256. A file whose SHA-256 is not the one of the list is refused.
# Usage: tools/cores/fetch-cores.sh           downloads the files that are missing or different
#        tools/cores/fetch-cores.sh --check   only tells whether the files are the ones of the list, without the network
set -eu

here=$(cd "$(dirname "$0")" && pwd)
list=${CORES_LIST:-$here/cores.tsv}
libs=${CORES_LIBS:-$here/../../app/src/main/jniLibs}
address=${CORES_ADDRESS:-https://github.com/OmniRetro}
mode=${1:-fetch}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

matches() {
    [ -f "$1" ] && [ "$(sha256sum "$1" | cut -d ' ' -f 1)" = "$2" ]
}

while read -r repository release abi library sha256; do
    file="$libs/$abi/$library"
    if matches "$file" "$sha256"; then
        continue
    fi
    if [ "$mode" = --check ]; then
        echo "$abi/$library is not the one of $repository $release" >&2
        exit 1
    fi
    curl -fsSL -o "$work/core" "$address/$repository/releases/download/$release/$abi-$library"
    if ! matches "$work/core" "$sha256"; then
        echo "$abi/$library of $repository $release does not have the expected SHA-256" >&2
        exit 1
    fi
    cp "$work/core" "$file"
    echo "$abi/$library: $repository $release"
done < "$list"
