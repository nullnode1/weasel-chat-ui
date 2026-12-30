#!/usr/bin/env bash
set -euo pipefail
: "${TEST_CP:?Set TEST_CP as described in docs/TESTING.md}"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
kotlinc -cp "$TEST_CP" tests/*Test.kt -d "$tmp/tests.jar"
for suite in Test NewsTest UpgradeTest FixTest LiveTest ReviewTest MediaTest RenderingTest ClockTest; do
    kotlin -cp "$tmp/tests.jar:$TEST_CP" "${suite}Kt"
done
