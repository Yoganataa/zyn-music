#!/usr/bin/env bash
# Deterministic repository hygiene audit. No third-party tools.
# Existing findings are reported for review; only a tracked secret fails the run.
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

files="$(mktemp)"
trap 'rm -f "$files"' EXIT
git ls-files -- '*.kt' '*.kts' '*.xml' '*.yml' '*.yaml' '*.md' '*.sh' '*.pro' > "$files"

section() { printf '\n== %s ==\n' "$1"; }

section "Source size (>= 1500 lines)"
size_hits=0
while IFS= read -r f; do
    case "$f" in *.kt|*.kts) ;; *) continue ;; esac
    n=$(wc -l < "$f")
    if [ "$n" -ge 1500 ]; then
        printf '%6d  %s\n' "$n" "$f"
        size_hits=$((size_hits + 1))
    fi
done < "$files"
[ "$size_hits" -eq 0 ] && printf 'none\n'

section "Empty catches and broad catches without log/rethrow"
catch_hits=0
while IFS= read -r f; do
    case "$f" in *.kt) ;; *) continue ;; esac
    empty=$(awk '
        /catch[ \t]*\(/ { start=NR; pending=1; next }
        pending && /^[ \t]*$/ { next }
        pending && /^[ \t]*\}[ \t]*$/ { print start; pending=0; next }
        { pending=0 }
    ' "$f")
    broad=$(grep -nE 'catch[ \t]*\([^)]*(Exception|Throwable)' "$f" | cut -d: -f1 |
        while IFS= read -r line; do
            window=$(sed -n "${line},$((line + 12))p" "$f")
            if ! printf '%s\n' "$window" | grep -qE 'throw|Log\.|onStatus|_statusMessage'; then
                printf '%s\n' "$line"
            fi
        done)
    while IFS= read -r line; do
        printf '%s:%s\n' "$f" "$line"
        catch_hits=$((catch_hits + 1))
    done < <({ printf '%s\n' "$empty"; printf '%s\n' "$broad"; } |
        sed '/^$/d' | sort -n -u)
done < "$files"
[ "$catch_hits" -eq 0 ] && printf 'none\n'

section "TODO/FIXME markers"
markers=$(git grep -nE '\b(TODO|FIXME|XXX)\b' -- '*.kt' '*.kts' '*.xml' '*.sh' '*.pro' \
    ':(exclude)scripts/audit.sh' || true)
if [ -n "$markers" ]; then
    printf '%s\n' "$markers"
else
    printf 'none\n'
fi

section "Secrets"
secret_fail=0
env_files=$(git ls-files | grep -E '(^|/)\.env($|\.)' || true)
key_material=$(git grep -nI 'BEGIN [A-Z ]*PRIVATE KEY' -- . ':(exclude)scripts/audit.sh' || true)
if [ -n "$env_files" ]; then
    printf 'tracked env file:\n%s\n' "$env_files"
    secret_fail=1
fi
if [ -n "$key_material" ]; then
    printf 'private key material:\n%s\n' "$key_material"
    secret_fail=1
fi
candidates=$(git grep -nIiE '(api[_-]?key|client[_-]?secret|password|passwd)[[:space:]]*[:=][[:space:]]*"[^"]{8,}"' -- \
    '*.kt' '*.kts' '*.xml' '*.yml' '*.yaml' '*.sh' ':(exclude)scripts/audit.sh' || true)
if [ -n "$candidates" ]; then
    printf 'candidate literals (review):\n%s\n' "$candidates"
fi
if [ "$secret_fail" -eq 0 ] && [ -z "$candidates" ]; then
    printf 'none\n'
fi

section "Brand and project names"
other_names=$(git grep -nIiE 'mochy|metrolist|innertune' -- . ':(exclude)scripts/audit.sh' |
    grep -vE '(^|/)CREDITS\.md:' || true)
brand_files=$(git ls-files | while IFS= read -r f; do
    case "${f##*/}" in *[Zz]yn*) printf '%s\n' "$f" ;; esac
done)
if [ -n "$other_names" ]; then
    printf 'other project names outside CREDITS.md:\n%s\n' "$other_names"
fi
if [ -n "$brand_files" ]; then
    printf 'brand in file names:\n%s\n' "$brand_files"
fi
if [ -z "$other_names" ] && [ -z "$brand_files" ]; then
    printf 'none\n'
fi

section "Inventory"
sources=$(git ls-files -- '*.kt' '*.kts' | wc -l | tr -d ' ')
tests=$(git grep -h '@Test' -- 'app/src/test' | wc -l | tr -d ' ')
deps=$(awk '
    /^\[libraries\]/ { found=1; next }
    /^\[/ { found=0 }
    found && /^[A-Za-z0-9_.-]+[ \t]*=/ { count++ }
    END { print count + 0 }
' gradle/libs.versions.toml)
printf 'source files: %s\n' "$sources"
printf 'tests (@Test): %s\n' "$tests"
printf 'dependencies (libs.versions.toml): %s\n' "$deps"

if [ "$secret_fail" -ne 0 ]; then
    printf '\naudit: tracked secret found\n' >&2
    exit 1
fi
printf '\naudit: no tracked secrets\n'
