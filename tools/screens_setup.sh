#!/usr/bin/env bash
# Sets the emulator up the way one person's phone might be, before the screen check (screens.py) goes through
# every screen. Usage: screens_setup.sh <setup>
#   standard        a Pixel 6, normal text (screens.py does light and dark itself)
#   small-big-text  a small phone (360 x 640 dp) with the biggest text Android offers: where labels get cut off
#   sideways        the phone turned on its side: where buttons end up under the status or gesture bar
#   tablet          a 10-inch tablet, on its side
set -u
setup="$1"
adb wait-for-device
case "$setup" in
  standard) ;;
  small-big-text)
    adb shell wm size 720x1280
    adb shell wm density 320
    adb shell settings put system font_scale 1.3
    ;;
  sideways)
    adb shell settings put system accelerometer_rotation 0
    adb shell settings put system user_rotation 1
    ;;
  tablet)
    adb shell wm size 2560x1600
    adb shell wm density 320
    adb shell settings put system accelerometer_rotation 0
    adb shell settings put system user_rotation 0
    ;;
  *) echo "unknown setup: $setup"; exit 1 ;;
esac
sleep 3
adb shell wm size
adb shell wm density
adb shell settings get system font_scale
