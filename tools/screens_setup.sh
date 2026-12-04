#!/usr/bin/env bash
# Sets the emulator up the way one person's phone might be, before the screen check (screens.py) goes through
# every screen. Usage: screens_setup.sh <setup>
#   standard        a Pixel 6, normal text (screens.py does light and dark itself)
#   small-big-text  a small phone (360 x 640 dp) with the biggest text Android offers: where labels get cut off
#   sideways        the phone turned on its side: where buttons end up under the status or gesture bar
#   tablet          a 10-inch tablet (800 x 1280 dp), upright
# The screen stays at least 1920 pixels tall, because screens.py scrolls by swiping at fixed points.
set -u
setup="$1"
adb wait-for-device
case "$setup" in
  standard) ;;
  small-big-text)
    adb shell wm size 1080x1920
    adb shell wm density 480
    adb shell settings put system font_scale 1.3
    ;;
  sideways)
    adb shell settings put system accelerometer_rotation 0
    adb shell wm user-rotation lock 1 || adb shell settings put system user_rotation 1
    ;;
  tablet)
    adb shell wm size 1600x2560
    adb shell wm density 320
    ;;
  *) echo "unknown setup: $setup"; exit 1 ;;
esac
# the home screen redraws for the new size: let it settle (else Android says it isn't responding, over the app)
adb shell input keyevent KEYCODE_HOME
sleep 20
adb shell wm size
adb shell wm density
adb shell settings get system font_scale
