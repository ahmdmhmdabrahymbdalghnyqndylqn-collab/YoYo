package com.yoyo.privatechat;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.view.inputmethod.InputMethodManager;
import org.json.JSONObject;
import static com.yoyo.privatechat.Ui.*;

final class Quote {
    final String id,from,text;
    Quote(String id,String from,String text){this.id=id;this.from=from;this.text=text;}
    static Quote of(JSONObject m){
        String value=m.optString("media").equals("image")?"صورة":m.optString("media").equals("voice")?"رسالة صوتية":m.optString("text");
        if(value.length()>8000)value=value.substring(0,value.offsetByCodePoints(0,Math.min(200,value.codePointCount(0,value.length()))))+"…";
        return new Quote(m.optString("id"),m.optString("from"),value);
    }
    static void choose(ChatActivity a,JSONObject message){
        a.quoted=of(message);a.replyView.removeAllViews();
        a.replyView.addView(a.quoted.card(a,true,false));a.replyView.setVisibility(View.VISIBLE);
        a.input.requestFocus();
        a.input.post(()->((InputMethodManager)a.getSystemService("input_method")).showSoftInput(a.input,InputMethodManager.SHOW_IMPLICIT));
    }
    LinearLayout card(ChatActivity a,boolean editing,boolean dark){
        boolean self=Prefs.phone(a).equals(from);
        int accent=self?0xffa5335a:0xff763d79;
        LinearLayout box=row(a);box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable shape=new GradientDrawable();shape.setColor(editing?0xd9fff7fa:dark?0xeaffeff4:0xaff5eaff);
        shape.setCornerRadius(dp(a,15));box.setBackground(shape);pad(box,9,6,10,6);
        View line=new View(a);line.setBackgroundColor(accent);
        box.addView(line,new LinearLayout.LayoutParams(dp(a,4),dp(a,40)));
        LinearLayout label=col(a);pad(label,9,0,9,0);
        TextView sender=bold(a,from.isEmpty()?"رد":self?"أنت":a.name,14,accent);
        TextView excerpt=Ui.text(a,text,14,C_TEXT);
        for(TextView t:new TextView[]{sender,excerpt}){
            if(editing)t.setMaxLines(3);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setGravity(Gravity.RIGHT);
            label.addView(t);
        }
        box.addView(label,new LinearLayout.LayoutParams(editing?0:dp(a,Math.min(202,a.getResources().getConfiguration().screenWidthDp-140)),-2,editing?1:0));
        if(editing){
            TextView cancel=bold(a,"×",24,C_MUTED);cancel.setGravity(Gravity.CENTER);cancel.setContentDescription("إلغاء الرد");
            cancel.setOnClickListener(v->a.clearQuote());
            box.addView(cancel,new LinearLayout.LayoutParams(dp(a,44),dp(a,44)));
        }
        box.setOnClickListener(v->{
            View original=a.messages.findViewWithTag(id);
            if(original==null){toast(a,"الرسالة الأصلية غير متوفرة");return;}
            a.scroll.smoothScrollTo(0,Math.max(0,original.getTop()-dp(a,50)));
            original.setBackgroundColor(0x55ffffff);original.postDelayed(()->original.setBackgroundColor(Color.TRANSPARENT),1000);
        });
        return box;
    }
    static final class Swipe extends LinearLayout {
        final ChatActivity a;final JSONObject item;
        float x,y;boolean dragging;
        Swipe(ChatActivity a,JSONObject m){
            super(a);this.a=a;item=m;setOrientation(VERTICAL);
            setOnLongClickListener(v->{choose(a,item);return true;});
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e){
            if(e.getActionMasked()==0){x=e.getRawX();y=e.getRawY();dragging=false;}
            if(e.getActionMasked()==2&&Math.abs(e.getRawX()-x)>dp(a,12)&&Math.abs(e.getRawX()-x)>1.6f*Math.abs(e.getRawY()-y)){
                dragging=true;getParent().requestDisallowInterceptTouchEvent(true);return true;
            }
            return false;
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(e.getActionMasked()==0){x=e.getRawX();y=e.getRawY();dragging=false;}
            float dx=e.getRawX()-x;
            if(e.getActionMasked()==2&&(dragging||Math.abs(dx)>dp(a,12)&&Math.abs(dx)>1.6f*Math.abs(e.getRawY()-y))){
                dragging=true;cancelLongPress();getParent().requestDisallowInterceptTouchEvent(true);
                setTranslationX(Math.signum(dx)*Math.min(dp(a,68),Math.abs(dx)*.7f));return true;
            }
            if(dragging&&(e.getActionMasked()==1||e.getActionMasked()==3)){
                dragging=false;setPressed(false);animate().translationX(0).setDuration(160).start();
                if(e.getActionMasked()==1&&Math.abs(dx)>dp(a,54)){performHapticFeedback(0);choose(a,item);}
                return true;
            }
            return super.onTouchEvent(e);
        }
    }
}
