package com.yoyo.privatechat;
import android.view.*;
import static com.yoyo.privatechat.Ui.dp;

final class HoldToTalk implements View.OnTouchListener {
    final ChatActivity chat;
    float x,y;
    boolean held;
    HoldToTalk(ChatActivity a){chat=a;}
    public boolean onTouch(View v,MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                held=false;
                if(chat.recorder!=null){chat.stopRecord(true);return true;}
                x=e.getRawX();y=e.getRawY();chat.locked=false;chat.record();
                held=chat.recorder!=null;
                if(held){v.getParent().requestDisallowInterceptTouchEvent(true);v.performHapticFeedback(0);}
                return true;
            case MotionEvent.ACTION_MOVE:
                if(!held||chat.recorder==null)return true;
                float dy=y-e.getRawY();
                if(!chat.locked&&Math.abs(e.getRawX()-x)>dp(chat,100)){
                    chat.stopRecord(false);held=false;Ui.toast(chat,"تم إلغاء التسجيل");return true;
                }
                if(!chat.locked&&dy>dp(chat,65)){
                    chat.locked=true;v.performHapticFeedback(0);chat.recordInfo.setText("🔒 تسجيل مثبّت  ·  انزل للإرسال   × إلغاء");
                }
                v.setTranslationY(-Math.max(0,Math.min(dp(chat,48),dy*.65f)));
                if(chat.locked&&dy<dp(chat,18)){held=false;chat.stopRecord(true);}
                return true;
            case MotionEvent.ACTION_UP:
                if(held&&!chat.locked){if(android.os.SystemClock.elapsedRealtime()-chat.recordAt<350)chat.locked=true;else chat.stopRecord(true);}
                break;
            case MotionEvent.ACTION_CANCEL:
                if(held&&!chat.locked)chat.stopRecord(false);
                break;
        }
        v.animate().translationY(0).setDuration(120).start();held=false;return true;
    }
}
