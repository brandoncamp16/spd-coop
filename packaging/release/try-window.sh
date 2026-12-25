#!/bin/bash
# try-window.sh <folder with the release jar and the game>
# Opens the real window, for a picture of it. A machine that cannot draw is told apart from a game that does not start.
set -u
jar=$(ls "$1"/spd-coop-*.jar) home="$PWD/home of the window"
mkdir -p seen
screen=(); [ "$(uname)" = Linux ] && screen=(xvfb-run -a -s "-screen 0 1280x800x24")
if [ "$(uname)" = Linux ]; then sudo apt-get install -y -qq xvfb imagemagick libgl1-mesa-dri > /dev/null 2>&1; fi
${screen[@]+"${screen[@]}"} java -Dspdcoop.silent=true "-Dspdcoop.home=$home" -Dspdcoop.profile=ci -jar "$jar" --quiet > seen/window.txt 2>&1 &
launcher=$!
up=no
for i in $(seq 60); do
  sleep 1
  if grep -q '^Controllers: SDL 3' seen/window.txt; then up=yes; break; fi # said in the game's first frame
  kill -0 $launcher 2>/dev/null || break
done
sleep 5
[ "$(uname)" = Darwin ] && screencapture -x seen/window.png
kill -0 $launcher 2>/dev/null && alive=yes || alive=no
if [ "$(uname)" = Darwin ]; then # the first start as a player sees it, which also asks the system for the Shift key
  java "-Dspdcoop.home=$PWD/home of the first start" -jar "$jar" > seen/first-start.txt 2>&1 &
  sleep 12
  screencapture -x seen/first-start.png
  cat seen/first-start.txt
fi
grep -v '^	\|INFO' seen/window.txt | tail -40
echo "first frame: $up, still running: $alive"
kill $launcher 2>/dev/null
if [ "${GITHUB_ACTIONS:-}" = true ]; then # this ends every Java, so only on a machine that is thrown away
  pkill java 2>/dev/null || { taskkill //F //IM javaw.exe; taskkill //F //IM java.exe; } > /dev/null 2>&1 || true
fi
[ $up = yes ] && [ $alive = yes ] && exit 0
if grep -qi 'glfw.*\(NSGL\|WGL\|pixel format\|opengl\)\|OpenGL is not supported\|not appear to support OpenGL\|Failed to find a suitable\|OpenGL 2.0 or higher' seen/window.txt; then
  echo "::warning::This machine cannot draw the game. The window has to be tried by a person."
  exit 0
fi
exit 1
