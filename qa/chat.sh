set -ex
timeout 320 adb logcat -s Duration:I AndroidRuntime:E RoseVoice:I > trace.txt 2>&1 &
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.LaunchActivity
sleep 6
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
sleep 10
adb shell input keyevent 3
sleep 2
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.yoyo.rose/com.yoyo.privatechat.LaunchActivity
sleep 7
adb exec-out screencap -p > pin.png
adb shell am start -W -n com.yoyo.rose/com.yoyo.privatechat.MainActivity --ez teststory true
sleep 7
adb shell screencap -p /sdcard/peer-story.png
adb pull /sdcard/peer-story.png peer-story.png
test -s peer-story.png
sleep 6
adb logcat -d -s AndroidRuntime:E RoseVoice:I > runtime.txt
