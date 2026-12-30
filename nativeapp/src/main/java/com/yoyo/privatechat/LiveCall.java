package com.yoyo.privatechat;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import static com.yoyo.privatechat.Ui.*;

final class LiveCall {
    static Intent intent(Context c){
        return new Intent(c,CallActivity.class).setAction("com.yoyo.RETURN_CALL")
            .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    static boolean bring(Activity a){
        if(RealtimeService.activeCall.isEmpty())return false;
        a.startActivity(intent(a));return true;
    }
    static void banner(Activity a,LinearLayout parent){
        if(RealtimeService.activeCall.isEmpty())return;
        String id=RealtimeService.activeCall;
        LinearLayout card=row(a);Rose.glass(card,true,26);pad(card,8,6,12,6);
        card.addView(icon(a,"phone",Color.WHITE,36,null));
        card.addView(bold(a,"العودة للمكالمة",16,Color.WHITE),new LinearLayout.LayoutParams(0,-2,1));
        TextView end=bold(a,"إنهاء",15,C_ACCENT);end.setGravity(Gravity.CENTER);Rose.glass(end,false,23);
        end.setOnClickListener(v->a.sendBroadcast(new Intent(RealtimeService.ACTION_EVENT).setPackage(a.getPackageName()).putExtra("endCall",id)));
        card.addView(end,new LinearLayout.LayoutParams(dp(a,65),dp(a,46)));
        card.setOnClickListener(v->bring(a));parent.addView(card);space(parent,12);
    }
}
