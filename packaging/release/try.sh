#!/bin/bash
# try.sh <folder with the release jar and the game> <folder with the test kit> <parts...>
# Starts the release the way a player does, but with the test kit as the only other mod, and plays the real rules with no window.
set -u
jar=$(ls "$1"/spd-coop-*.jar) home="$PWD/home of the tests" kit="$2" rc=0
shift 2
mkdir -p "$home/mods" seen
cp "$kit"/testkit-*.jar "$home/mods/"
for part in "$@"; do
  start=$SECONDS
  java -Dspdcoop.silent=true "-Dspdcoop.home=$home" "-Dspdcoop.only=$part" "-Dspdcoop.saves=$home/saves-$part" -jar "$jar" --quiet --headless spdcoop.testkit.HeadlessMain > "seen/$part.txt" 2>&1
  code=$?
  echo "$part: exit $code after $((SECONDS - start)) s, $(grep -c '^ok' "seen/$part.txt") checks"
  if [ $code != 0 ]; then rc=1; grep '^FAIL' "seen/$part.txt"; tail -40 "seen/$part.txt"; fi
done
exit $rc
