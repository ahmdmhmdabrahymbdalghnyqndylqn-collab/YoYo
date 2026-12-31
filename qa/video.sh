set -ex
adb shell pm grant com.yoyo.rose android.permission.CAMERA
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez duration true --ez video true
sleep 8
adb exec-out screencap -p > video.png
sleep 5
adb exec-out screencap -p > switched.png
for step in {1..55}; do
  if adb logcat -d -s AndroidRuntime:E Duration:I | grep -Eq "PASS camera cycles|FATAL EXCEPTION"; then break; fi
  sleep 2
done
adb logcat -d -s AndroidRuntime:E Duration:I | tail -60 > runtime.txt
