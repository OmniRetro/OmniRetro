#!/bin/sh
# Tests of fetch-cores.sh, with a folder in place of GitHub.
set -eu

script="$(cd "$(dirname "$0")" && pwd)/fetch-cores.sh"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/site/core/releases/download/r1" "$work/libs/arm64-v8a"
echo published > "$work/site/core/releases/download/r1/arm64-v8a-libcore.so"
sha256=$(sha256sum "$work/site/core/releases/download/r1/arm64-v8a-libcore.so" | cut -d ' ' -f 1)
export CORES_LIST="$work/cores.tsv" CORES_LIBS="$work/libs" CORES_ADDRESS="file://$work/site"
installed="$work/libs/arm64-v8a/libcore.so"

fail() {
    echo "FAIL: $1" >&2
    exit 1
}

printf 'core\tr1\tarm64-v8a\tlibcore.so\t%s\n' "$sha256" > "$CORES_LIST"
if "$script" --check 2> /dev/null; then fail "a missing core passes the check"; fi
[ ! -e "$installed" ] || fail "the check installs a core"
"$script" > /dev/null
[ "$(cat "$installed")" = published ] || fail "the core is not installed"
"$script" --check || fail "the installed core does not pass the check"
echo changed > "$installed"
if "$script" --check 2> /dev/null; then fail "a changed core passes the check"; fi

printf 'core\tr1\tarm64-v8a\tlibcore.so\t%064d\n' 0 > "$CORES_LIST"
if "$script" 2> /dev/null; then fail "a core of another SHA-256 is accepted"; fi
[ "$(cat "$installed")" = changed ] || fail "a refused core replaces the one in place"

printf 'core\tr2\tarm64-v8a\tlibcore.so\t%s\n' "$sha256" > "$CORES_LIST"
if "$script" 2> /dev/null; then fail "a release that does not exist is accepted"; fi
echo "fetch-cores: all tests passed"
