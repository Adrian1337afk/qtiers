#!/bin/sh
# Usage: ./test-jar.sh <version project> <jar> [extra gradle args, e.g. -Pminecraft_version=1.21]
# Runs that Minecraft version with only <jar> in run/mods plus the test driver (testdriver/), which clicks every
# control on every QTiers screen, prints QTEST ok/BAD lines and saves versions/<v>/run/screenshots/t*.png.
v=$1; jar=$2; shift 2
run=versions/$v/run
rm -rf "$run/mods" "$run/saves" "$run/config/qtiers.json" "$run/screenshots"/t*.png && mkdir -p "$run/mods" && cp "$jar" "$run/mods/"
# Light test client: 2 chunks, 60 fps, no tutorial or onboarding screens (the heap is -Xmx1G, see build.gradle)
printf 'renderDistance:2
simulationDistance:5
maxFps:60
tutorialStep:none
onboardAccessibility:false
joinedFirstServer:true
' > "$run/options.txt"
# extra option lines from the environment, e.g. QTEST_OPTIONS=guiScale:4
printf '%b' "${QTEST_OPTIONS:-}" >> "$run/options.txt"
timeout 900 ./gradlew ":$v:runClient" -Pqtest "$@" --configure-on-demand --no-daemon -q --args="--username qdran --uuid 66315ff7f6e64c639ebb6667294d31c1" > "$run/qtest.log" 2>&1
grep -vE "QTEST (ok|shot)" "$run/qtest.log" | grep -E "QTEST|Mixin apply failed|InvalidInjectionException|Incompatible mods|crash|FAILURE" | head -40
ls "$run/screenshots" 2>/dev/null | grep "^t"
