#!/usr/bin/env bash
# Whether a Claude Code binary still names each text the adapter relies on: the token URL and client id a
# subscription login is renewed with, and the waiver notice's key and words the log drops. Each is looked for as text
# alone, since a binary such as 2.1.345 packs its texts end to end, with no key or quote beside a value; so it can no
# longer tell the production endpoints' values from others, only that the binary holds them. Prints one line,
# "missing:" and each text it lacks.
# usage: cli-names.sh <binary> <text>...; exit 0 when it names all of them, 1 when it lacks one, 2 when it was called
# wrong or the binary could not be read
set -euo pipefail

[ $# -ge 2 ] && [ -r "$1" ] || { echo "usage: cli-names.sh <readable binary> <text>..." >&2; exit 2; }
bin=$1
shift
missing=""

for text in "$@"; do
    [ -n "$text" ] || { echo "cli-names.sh: an empty text proves nothing" >&2; exit 2; }
    status=0
    LC_ALL=C grep -aqF -e "$text" -- "$bin" || status=$?
    case $status in
        0) ;;
        1) missing="$missing [$text]" ;;
        *) echo "cli-names.sh: $bin could not be read" >&2; exit 2 ;;
    esac
done

if [ -n "$missing" ]; then
    echo "missing:$missing"
    exit 1
fi
