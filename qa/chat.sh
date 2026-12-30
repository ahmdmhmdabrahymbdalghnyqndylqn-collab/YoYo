set -ex
timeout 320 adb logcat -s Duration:I AndroidRuntime:E RoseVoice:I > trace.txt 2>&1 &
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.LaunchActivity
sleep 9
adb exec-out screencap -p > welcome.png
adb shell dumpsys activity activities | grep 'mResumedActivity\|topResumedActivity' || true
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez fixture true
sleep 10
adb exec-out screencap -p > chat.png
adb shell input swipe 540 570 540 1720 600
sleep 1
adb exec-out screencap -p > photo.png
sleep 5
adb exec-out screencap -p > typing.png
sleep 6
adb exec-out screencap -p > sent.png
sleep 10
adb shell input keyevent 3
sleep 2
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.yoyo.rose/com.yoyo.privatechat.LaunchActivity
sleep 7
adb exec-out screencap -p > pin.png
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez teststory true
sleep 7
sleep 1
sleep 9
adb logcat -d -s AndroidRuntime:E RoseVoice:I > runtime.txt
adb shell am force-stop com.yoyo.rose
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez ringTest true
sleep 3
adb exec-out screencap -p > ringing.png
sleep 4
adb logcat -d -s AndroidRuntime:E Duration:I >> runtime.txt
