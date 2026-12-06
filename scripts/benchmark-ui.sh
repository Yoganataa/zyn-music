#!/usr/bin/env bash
# Measures UI frame timing, cold start, and memory for the Zyn motion work.
#
# Usage: scripts/benchmark-ui.sh [device-serial]
#
# Start playback before running so the mini player is on screen; the player and
# song-change phases drive it through the media session. The script prints a
# Markdown summary and leaves the raw dumps in /tmp/zyn-benchmark.
set -euo pipefail

SERIAL=${1:-}
ADB=(adb)
[[ -n "$SERIAL" ]] && ADB+=(-s "$SERIAL")
PKG=me.yoganata.zyn
OUT=/tmp/zyn-benchmark
mkdir -p "$OUT"

shell() { "${ADB[@]}" shell "$@"; }

if ! "${ADB[@]}" get-state >/dev/null 2>&1; then
    echo "No device. Pass a serial: scripts/benchmark-ui.sh 192.168.0.49:5555" >&2
    exit 1
fi

SIZE=$(shell wm size | awk '/Physical size/ {print $3}')
WIDTH=${SIZE%x*}
HEIGHT=${SIZE#*x}
DENSITY=$(shell wm density | awk '/Physical density/ {print $3}')
DP() { echo $(( $1 * DENSITY / 160 )); }

NAV_Y=$(( HEIGHT - $(DP 38) ))
MINI_Y=$(( HEIGHT - $(DP 108) ))
TAB_HOME_X=$(( WIDTH / 6 ))
TAB_EXPLORE_X=$(( WIDTH / 2 ))
TAB_COLLECTION_X=$(( WIDTH * 5 / 6 ))

shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
shell wm dismiss-keyguard >/dev/null 2>&1 || true

if ! shell dumpsys media_session | grep -q 'state=PlaybackState {state=3'; then
    echo "Start playback first: the song phase needs an active media session." >&2
    exit 1
fi

gfx_reset() { shell dumpsys gfxinfo "$PKG" reset >/dev/null; }

gfx_report() {
    local phase=$1
    shell dumpsys gfxinfo "$PKG" > "$OUT/$phase.txt"
    awk -v phase="$phase" '
        /Total frames rendered:/ { frames = $4 }
        /Janky frames:/ { jank = $3; percent = $4; gsub(/[()%]/, "", percent) }
        /50th percentile:/ { p50 = $3 }
        /90th percentile:/ { p90 = $3 }
        /95th percentile:/ { p95 = $3 }
        /99th percentile:/ { p99 = $3 }
        END {
            printf "| %s | %d | %s (%s%%) | %s | %s | %s | %s |\n",
                phase, frames, jank, percent, p50, p90, p95, p99
        }
    ' "$OUT/$phase.txt"
}

echo "Device: $(shell getprop ro.product.model) ($SIZE, ${DENSITY}dpi)"
echo
echo "| phase | frames | janky | p50 | p90 | p95 | p99 |"
echo "| --- | ---: | ---: | ---: | ---: | ---: | ---: |"

# Warm the tab and player compositions before measuring; the first open
# decodes covers and builds lists, which is not what the phases compare.
for _ in 1 2; do
    shell input tap "$TAB_EXPLORE_X" "$NAV_Y"; sleep 0.8
    shell input tap "$TAB_COLLECTION_X" "$NAV_Y"; sleep 0.8
    shell input tap "$TAB_HOME_X" "$NAV_Y"; sleep 0.8
done
shell input tap $(( WIDTH / 2 )) "$MINI_Y"; sleep 1
shell input keyevent KEYCODE_BACK; sleep 1
shell input keyevent KEYCODE_MEDIA_NEXT; sleep 1

# 1. Twelve tab switches: Home -> Explore -> Collection, repeated four times.
gfx_reset
for _ in 1 2 3 4; do
    shell input tap "$TAB_EXPLORE_X" "$NAV_Y"; sleep 0.4
    shell input tap "$TAB_COLLECTION_X" "$NAV_Y"; sleep 0.4
    shell input tap "$TAB_HOME_X" "$NAV_Y"; sleep 0.4
done
gfx_report tabs

# 2. Five open/close cycles through the mini player and Back.
gfx_reset
for _ in 1 2 3 4 5; do
    shell input tap $(( WIDTH / 2 )) "$MINI_Y"; sleep 0.7
    shell input keyevent KEYCODE_BACK; sleep 0.7
done
gfx_report player

# 3. Ten song changes through the media next action.
shell logcat -c >/dev/null 2>&1 || true
gfx_reset
for _ in $(seq 1 10); do
    shell input keyevent KEYCODE_MEDIA_NEXT; sleep 1
done
gfx_report songs

if shell logcat -d | grep -qi 'underrun'; then
    echo
    echo "Audio: underrun logged during song changes"
else
    echo
    echo "Audio: no underrun logged during song changes"
fi

# 4. Cold start, three runs.
echo
echo "| cold start | total ms |"
echo "| --- | ---: |"
for i in 1 2 3; do
    shell am force-stop "$PKG"
    sleep 1
    START=$(shell am start -W -n "$PKG/.MainActivity" | awk '/TotalTime:/ {print $2}')
    echo "| run $i | ${START:-timeout} |"
    sleep 1
done

# 5. Memory after a fresh start settles.
sleep 4
echo
shell dumpsys meminfo "$PKG" | grep -E 'TOTAL PSS|TOTAL RSS' | sed 's/^ */| /; s/$/ |/' || true
echo
echo "Raw dumps: $OUT"
