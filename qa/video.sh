set -ex
adb shell pm grant com.yoyo.rose android.permission.CAMERA
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez duration true --ez video true
sleep 15
adb exec-out screencap -p > video.png
sleep 12
adb logcat -d -s AndroidRuntime:E Duration:I | tail -60 > runtime.txt
