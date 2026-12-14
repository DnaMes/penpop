#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 André Semek (erdlabs)
#
# Every gate this project has, in one command.
#
# Unit tests run on the JVM and cannot see the on-device drawing path (issue #1:
# a report of "210 tests green" meant the unit suite while two instrumented
# tests had been failing for a day). Running one suite and calling it green is
# the failure mode, so this runs both where it can.
#
#   scripts/check.sh                 # unit tests, then the device suite on a lone emulator
#   scripts/check.sh --quick         # unit tests only
#   scripts/check.sh --serial SERIAL # device suite on one named device
#
# The device is chosen by --serial, else ANDROID_SERIAL, else the one attached
# emulator. A physical device is used only when it is named: a run reinstalls the
# app, force-stops it and its cleanup can erase drawings, so a device in someone
# else's hands must never be picked up by accident.
#
# Set PENPOP_PREFLIGHT to an executable (path or command name) to run it as an
# extra gate with the argument "penpop" (maintainers: the label's preflight.sh).
#
# A stage that did not run is reported as "skip", never as "pass". The exit
# code is the number of failed stages.

set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
readonly PROJECT_DIR

for arg in "$@"; do
    if [[ "$arg" == "-h" || "$arg" == "--help" ]]; then
        sed -n '5,/^$/p' "${BASH_SOURCE[0]}"
        exit 0
    fi
done

quick=false
serial=""
while [[ $# -gt 0 ]]; do
    case "$1" in
        --quick)  quick=true; shift ;;
        --serial) serial="${2:?--serial needs a device serial}"; shift 2 ;;
        *) printf 'unknown argument: %s\n' "$1" >&2; exit 2 ;;
    esac
done

failures=0
skips=0
declare -a summary=()

note() { printf '\n\033[1m== %s\033[0m\n' "$1"; }
pass() { summary+=("  ok    $1"); }
fail() { summary+=("  FAIL  $1"); failures=$((failures + 1)); }
skip() { summary+=("  skip  $1"); skips=$((skips + 1)); }

cd "$PROJECT_DIR"

note "Unit tests"
if ./gradlew --no-configuration-cache :app:testDebugUnitTest; then
    pass "unit tests"
else
    fail "unit tests"
fi

# A device whose screen is locked accepts the install, starts no Compose
# activity, and fails every UI test with "No compose hierarchies found". That
# is not a result about the code, so it is reported apart from a real failure.
device_is_usable() {
    local dev="$1"
    if ! adb -s "$dev" shell true >/dev/null 2>&1; then
        printf 'unreachable\n'
        return
    fi
    if adb -s "$dev" shell dumpsys window 2>/dev/null | grep -q 'isKeyguardShowing=true'; then
        printf 'locked\n'
        return
    fi
    printf 'ok\n'
}

run_device_suite() {
    local dev="$1"
    local state
    state="$(device_is_usable "$dev")"
    case "$state" in
        unreachable)
            skip "device $dev — unreachable"
            return ;;
        locked)
            # Deliberately a skip, not a pass: nothing was verified here.
            skip "device $dev — screen locked, no Compose activity starts"
            return ;;
    esac
    if ANDROID_SERIAL="$dev" ./gradlew --no-configuration-cache :app:connectedDebugAndroidTest; then
        pass "device tests on $dev"
    else
        fail "device tests on $dev"
    fi
}

# Prints the device to use, or nothing when the choice is not unambiguous.
choose_device() {
    if [[ -n "$serial" ]]; then
        printf '%s\n' "$serial"
        return
    fi
    if [[ -n "${ANDROID_SERIAL:-}" ]]; then
        printf '%s\n' "$ANDROID_SERIAL"
        return
    fi
    command -v adb >/dev/null 2>&1 || return 0
    local -a attached
    # Emulators only: a physical device must be named (see the header).
    mapfile -t attached < <({ adb devices || true; } | awk 'NR>1 && $2=="device" && $1 ~ /^emulator-/ {print $1}')
    if [[ ${#attached[@]} -eq 1 ]]; then
        printf '%s\n' "${attached[0]}"
    fi
}

note "Device tests"
if [[ "$quick" == true ]]; then
    skip "device tests — --quick"
else
    dev="$(choose_device)"
    if [[ -n "$dev" ]]; then
        run_device_suite "$dev"
    else
        count=0
        if command -v adb >/dev/null 2>&1; then
            count="$({ adb devices || true; } | awk 'NR>1 && $2=="device"' | wc -l)"
        fi
        if [[ "$count" -eq 0 ]]; then
            skip "device tests — no device attached (use --serial, or start an emulator)"
        else
            skip "device tests — $count device(s) attached but no single emulator: pass --serial or set ANDROID_SERIAL"
        fi
    fi
fi

note "Preflight"
if [[ -n "${PENPOP_PREFLIGHT:-}" ]] && ! command -v "$PENPOP_PREFLIGHT" >/dev/null 2>&1; then
    fail "preflight — PENPOP_PREFLIGHT is not an executable: $PENPOP_PREFLIGHT"
elif [[ -n "${PENPOP_PREFLIGHT:-}" ]]; then
    # The label's preflight takes the project name.
    if "$PENPOP_PREFLIGHT" penpop; then
        pass "preflight"
    else
        # The preflight script exits with its failure count.
        fail "preflight"
    fi
else
    skip "preflight — PENPOP_PREFLIGHT not set (maintainer script)"
fi

printf '\n\033[1mSummary\033[0m\n'
printf '%s\n' "${summary[@]}"

if [[ "$failures" -eq 0 && "$skips" -eq 0 ]]; then
    printf '\nAll gates passed.\n'
elif [[ "$failures" -eq 0 ]]; then
    # Exit 0 on purpose (a missing device is not a code failure), but never say
    # "passed" about a stage that did not run.
    printf '\nNo gate failed, but %d stage(s) were skipped: nothing was verified there.\n' "$skips"
else
    printf '\n%d stage(s) failed.\n' "$failures"
fi
exit "$failures"
