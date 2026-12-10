#!/bin/sh
# Usage: ./test-universal.sh <jar> [results dir]
# Tests one jar (e.g. the merged qtiers-*_1.21-26.4.jar) on every Minecraft version 1.21 - 26.4, at most 5 games at once.
# Runs in rounds so no version project runs twice at the same time (they share run/ and build/).
jar=$1; out=${2:-build/universal-test}; mkdir -p "$out"
# round project minecraft yarn fabric_api (- = project default)
cat > "$out/matrix.txt" <<'M'
1 1.21.1 1.21 1.21+build.9 0.102.0+1.21
1 1.21.3 1.21.2 1.21.2+build.1 0.106.1+1.21.2
1 1.21.4 - - -
1 1.21.5 - - -
1 1.21.8 1.21.6 1.21.6+build.1 0.128.2+1.21.6
1 1.21.10 1.21.9 1.21.9+build.1 0.134.1+1.21.9
1 1.21.11 - - -
1 26.1 26.1 - 0.145.1+26.1
1 26.2 - - -
1 26.3 - - -
1 26.4 - - -
2 1.21.1 - - -
2 1.21.3 - - -
2 1.21.8 1.21.7 1.21.7+build.8 0.129.0+1.21.7
2 1.21.10 - - -
2 26.1 26.1.1 - 0.145.4+26.1.1
3 1.21.8 - - -
3 26.1 - - -
M
for r in 1 2 3; do
  grep "^$r " "$out/matrix.txt" | cut -d" " -f2- | xargs -P5 -L1 sh -c '
    p=$1; mc=$2; [ "$mc" = - ] && mc=$(grep "^minecraft_version=" versions/$p/gradle.properties | cut -d= -f2)
    args=""; [ "$2" != - ] && args="-Pminecraft_version=$2"
    [ "$3" != - ] && args="$args -Pyarn_mappings=$3"; [ "$4" != - ] && args="$args -Pfabric_version=$4"
    ./test-jar.sh "$p" "'"$jar"'" $args > "'"$out"'/r-$mc.txt" 2>&1
    mkdir -p "'"$out"'/$mc" && cp versions/$p/run/screenshots/t*.png "'"$out"'/$mc/" 2>/dev/null
    echo "$mc: $(grep -oE "QTEST (DONE|FAILED[^\"]{0,150})" "'"$out"'/r-$mc.txt" | tail -1)"
  ' _ 
done
