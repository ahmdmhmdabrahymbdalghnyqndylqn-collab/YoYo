set -ex
timeout 320 adb logcat -s Duration:I AndroidRuntime:E RoseVoice:I > trace.txt 2>&1 &
adb shell am force-stop com.yoyo.rose
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez duration true
sleep 25
adb shell input keyevent 3
sleep 12
adb shell input keyevent 223
sleep 118
adb shell input keyevent 224
adb shell input keyevent 82
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez resumeCall true
sleep 55
adb exec-out screencap -p > duration.png
adb logcat -d -s AndroidRuntime:E Duration:I | tail -50 >> runtime.txt
adb logcat -d -s AndroidRuntime:E RoseVoice:I | tail -40 >> runtime.txt
