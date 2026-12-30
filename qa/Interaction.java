package com.yoyo.privatechat;

import android.graphics.Rect;
import android.view.*;
import android.os.SystemClock;
import android.util.Log;
import org.json.JSONObject;

final class Interaction {
    static void test(ChatActivity c){
        c.stopVoice();
        JSONObject source=EventStore.get(c).list(c,"peer","chat").get(0);
        Quote.choose(c,source);
        c.input.setText("كيف");c.input.setSelection(3);
        c.h.postDelayed(()->{
            c.lastRender="";c.refresh();
            if(!c.input.hasFocus()||c.input.getSelectionStart()!=3)throw new AssertionError("cursor lost on incoming event");
            c.input.append(" حالك؟");
            c.h.postDelayed(()->verify(c),1400);
        },1200);
    }
    static void verify(ChatActivity c){
        WindowInsets in=c.input.getRootWindowInsets();
        int[] xy=new int[2];c.input.getLocationOnScreen(xy);
        int bottom=c.getWindow().getDecorView().getHeight()-in.getInsets(WindowInsets.Type.ime()).bottom;
        if(!in.isVisible(WindowInsets.Type.ime())||xy[1]+c.input.getHeight()>bottom||!c.input.hasFocus()
            ||!"كيف حالك؟".equals(c.input.getText().toString()))throw new AssertionError("keyboard layout or input");
        Log.i("RoseVoice","IME and quote passed");
        c.h.postDelayed(()->{
            try{c.sendNow("رد تجريبي","","",0);c.refresh();boolean ok=false;for(JSONObject m:c.kit.list())if("رد تجريبي".equals(m.optString("text"))&&!m.optString("reply").isEmpty())ok=true;if(!ok)throw new AssertionError("quote not saved");Log.i("RoseVoice","Outbound quote passed");}catch(Exception e){throw new AssertionError(e);}c.clearQuote();c.input.setText("");
            c.h.postDelayed(()->{for(JSONObject m:c.kit.list())if("رد تجريبي".equals(m.optString("text"))){android.view.ViewGroup line=c.messages.findViewWithTag(m.optString("id"));if(line==null||line.getChildAt(0).getWidth()<Ui.dp(c,185))throw new AssertionError("collapsed quote");Log.i("RoseVoice","Visible quote passed");}},900);
            ((android.view.inputmethod.InputMethodManager)c.getSystemService("input_method")).hideSoftInputFromWindow(c.input.getWindowToken(),0);
            c.h.postDelayed(()->record(c),900);
        },2600);
    }
    static void touch(ChatActivity c,int action,int y){
        long t=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(t,t,action,10,y,0);
        c.mic.dispatchTouchEvent(e);e.recycle();
    }
    static void verifyChanges(ChatActivity a)throws Exception{
        JSONObject orig=Api.base(a,"peer","chat").put("text","before");
        String id=orig.getString("id"); EventStore db=EventStore.get(a);db.save(a,orig);
        for(String op:new String[]{"edit","emoji","delete"}){
            db.save(a,Api.base(a,"peer","chat").put("op",op).put("target",id).put("text","after"));
            boolean ok=false;for(JSONObject m:a.kit.list())if(id.equals(m.optString("id")))ok=op.equals("delete")?m.optBoolean("deleted"):"after".equals(m.optString(op.equals("emoji")?"myEmoji":"text"));
            if(!ok)throw new AssertionError(op);
        } Log.i("RoseVoice","Mutation rendering passed");
    }
    static void record(ChatActivity c){
        touch(c,MotionEvent.ACTION_DOWN,450);
        c.h.postDelayed(()->{
            touch(c,MotionEvent.ACTION_MOVE,40);
            if(!c.locked||c.recorder==null)throw new AssertionError("microphone recording");
            touch(c,MotionEvent.ACTION_MOVE,450);touch(c,MotionEvent.ACTION_UP,450);
            c.h.postDelayed(()->{
                if(c.recorder!=null)throw new AssertionError("did not release recorder");
                for(JSONObject m:EventStore.get(c).list(c,"peer","chat")){
                    if("voice".equals(m.optString("media"))&&"self".equals(m.optString("from"))&&m.optString("data").length()>100){
                        try{verifyChanges(c);}catch(Exception ex){throw new AssertionError(ex);}Log.i("RoseVoice","Hold, lock, release and send passed");return;
                    }
                }
                throw new AssertionError("recording missing");
            },2000);
        },2000);
    }
}
