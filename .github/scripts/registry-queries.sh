#!/usr/bin/env bash
# Whether a Claude Code binary still asks the registry as the task image's reg.exe stand-in answers: the fixed
# reg.exe path, the two managed-settings keys, the answer it takes for "no policy", how it decides it runs under WSL
# and the warning it gives when the registry cannot be read. Prints one line, "missing:" and each text it lacks.
# usage: registry-queries.sh <binary>; exit 0 when it names all of them, 1 when it lacks one, 2 when it was called
# wrong or the binary could not be read
set -euo pipefail

[ $# -eq 1 ] && [ -r "$1" ] || { echo "usage: registry-queries.sh <readable binary>" >&2; exit 2; }
bin=$1
missing=""

# Whether grep finds a pattern (-E) or a text (-F); a binary grep cannot read ends the check, and never reads as one
# that lacks it.
finds() {
    local status=0
    LC_ALL=C grep -aq "$1" -e "$2" -- "$bin" || status=$?
    [ "$status" -le 1 ] || { echo "registry-queries.sh: $bin could not be read" >&2; exit 2; }
    return "$status"
}

# A key is named written out in full, or, from Claude Code 2.1.332 on, in exactly this form of its source: a template
# on the variable declared as ClaudeCode, var r="ClaudeCode",k=`HKLM\\SOFTWARE\\Policies\\${r}`. Another form, let or
# const among them, stops the job. In a template nothing may follow the variable; a key written out is found as text
# alone, since a binary such as 2.1.346 packs its texts end to end and the next one starts right after ClaudeCode.
for hive in HKLM HKCU; do
    if ! finds -F "$hive\\SOFTWARE\\Policies\\ClaudeCode" &&
        ! finds -E "var ([A-Za-z_\$][A-Za-z0-9_\$]*)=\"ClaudeCode\",([A-Za-z0-9_\$]+=\`[^\`]*\`,)*[A-Za-z0-9_\$]+=\`$hive"'\\\\SOFTWARE\\\\Policies\\\\\$\{\1\}`'; then
        missing="$missing [$hive\\SOFTWARE\\Policies\\ClaudeCode]"
    fi
done

for text in '/mnt/c/Windows/System32/reg.exe' \
    'unable to find the specified registry key or value' \
    'WSL_DISTRO_NAME' \
    'has no effect while the Windows registry cannot be read for managed settings'; do
    finds -F "$text" || missing="$missing [$text]"
done

if [ -n "$missing" ]; then
    echo "missing:$missing"
    exit 1
fi
