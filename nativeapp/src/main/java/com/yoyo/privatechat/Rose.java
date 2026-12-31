package com.yoyo.privatechat;

import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.List;
import static com.yoyo.privatechat.Ui.*;

final class Rose {
    static TextView center(Context c,String value,int size){
        TextView t=bold(c,value,size,C_TEXT);
        t.setGravity(Gravity.CENTER);
        return t;
    }
    static FrameLayout portrait(Context c,String data,int size){
        FrameLayout f=new FrameLayout(c);
        ImageView photo=new ImageView(c);Avatar.into(photo,data);
        round(photo,C_SOFT,size);photo.setClipToOutline(true);
        int d=dp(c,size-10);
        f.addView(photo,new FrameLayout.LayoutParams(d,d,Gravity.CENTER));
        f.addView(new PearlRing(c),new FrameLayout.LayoutParams(dp(c,size),dp(c,size),Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c,size),dp(c,size)));
        return f;
    }
    static void orb(View v){
        GradientDrawable orb=new GradientDrawable();orb.setShape(GradientDrawable.OVAL);
        orb.setGradientType(GradientDrawable.RADIAL_GRADIENT);orb.setGradientCenter(.33f,.22f);
        orb.setGradientRadius(dp(v.getContext(),41));orb.setColors(new int[]{0xffffffff,0xfff3e3f3,0xffdcbde3,0xfffff6f6});
        orb.setStroke(dp(v.getContext(),1),0xedffffff);
        v.setBackground(orb);v.setElevation(dp(v.getContext(),5));
    }
    static void glass(View v,boolean deep,int radius){
        Context c=v.getContext();
        v.setBackground(new Crystal(dp(c,radius),c.getResources().getDisplayMetrics().density*1.3f,deep));
        v.setElevation(dp(c,deep?5:3));
        if(android.os.Build.VERSION.SDK_INT>=28){v.setOutlineSpotShadowColor(0xff673878);v.setOutlineAmbientShadowColor(0xff804e90);}
    }
    static void shell(MainActivity a){
        LinearLayout root=a.root=col(a);
        String[] labels={"الشات","لحظاتنا","المكالمات","حسابي"};
        String[] icons={"chat","story","phone","settings"};
        LinearLayout top=row(a);pad(top,20,16,20,12);
        LinearLayout title=col(a);
        TextView heading=bold(a,labels[a.tab],29,C_TEXT);title.addView(heading);
        a.connection=text(a,"",12,C_MUTED);title.addView(a.connection);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout logo=row(a);glass(logo,false,32);pad(logo,6,5,14,5);
        ImageView image=new ImageView(a);Avatar.into(image,"");round(image,C_SOFT,24);image.setClipToOutline(true);
        logo.addView(image,new LinearLayout.LayoutParams(dp(a,39),dp(a,39)));
        TextView word=bold(a," YOYO ",15,C_ACCENT);word.setLetterSpacing(.06f);logo.addView(word);
        logo.setOnClickListener(v->{a.tab=3;a.render();});
        top.addView(logo);root.addView(top);
        ScrollView sc=new ScrollView(a);sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);
        a.body=col(a);pad(a.body,18,10,18,24);sc.addView(a.body);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        PearlDock bar=new PearlDock(a,labels,icons,sc,heading);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(dp(a,12),dp(a,4),dp(a,12),dp(a,14));root.addView(bar,lp);
        page(a,root);a.renderContent();
    }
    static void person(MainActivity a,JSONObject peer,boolean calls){
        String id=peer.optString("id"),name=peer.optString("name");
        Runnable chat=()->a.startActivity(new Intent(a,ChatActivity.class).putExtra("phone",id).putExtra("name",name));
        Runnable video=()->{if(!LiveCall.bring(a))a.startActivity(new Intent(a,CallActivity.class).putExtra("mode","outgoing").putExtra("video",true).putExtra("phone",id).putExtra("name",name));};
        if(!calls){
            LinearLayout card=row(a);glass(card,false,32);pad(card,12,14,12,14);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);card.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(portrait(a,peer.optString("avatar"),70));
            LinearLayout copy=col(a);pad(copy,10,0,10,0);copy.addView(bold(a,name,20,C_TEXT));
            String summary="ابدأ المحادثة";
            List<JSONObject> history=EventStore.get(a).list(a,id,"chat");
            for(int n=history.size()-1;n>=0;n--){JSONObject m=history.get(n);if(!m.has("op")){
                summary=Quote.of(m).text;
                for(int j=n+1;j<history.size();j++){
                    JSONObject op=history.get(j);
                    if(m.optString("id").equals(op.optString("target"))&&m.optString("from").equals(op.optString("from"))){
                        if("delete".equals(op.optString("op"))){summary="تم حذف الرسالة";break;}
                        if("edit".equals(op.optString("op")))summary=op.optString("text");
                    }
                }break;
            }}
            TextView last=text(a,summary,15,C_MUTED);last.setMaxLines(2);copy.addView(last);
            card.addView(copy,new LinearLayout.LayoutParams(0,-2,1));card.addView(icon(a,"chat",C_ACCENT,42,chat));
            card.setOnClickListener(v->chat.run());a.body.addView(card);space(a.body,16);
            LinearLayout pair=row(a);
            for(boolean cam:new boolean[]{false,true}){
                LinearLayout button=col(a);button.setGravity(Gravity.CENTER);glass(button,false,25);
                button.addView(icon(a,cam?"video":"phone",C_TEXT,46,null));button.addView(center(a,cam?"مكالمة فيديو":"مكالمة صوتية",15));
                button.setOnClickListener(v->{if(cam)video.run();else if(!LiveCall.bring(a))a.startActivity(new Intent(a,CallActivity.class).putExtra("mode","outgoing").putExtra("phone",id).putExtra("name",name));});
                LinearLayout.LayoutParams param=new LinearLayout.LayoutParams(0,dp(a,90),1);param.setMargins(8,0,8,0);pair.addView(button,param);
            }
            a.body.addView(pair);space(a.body,30);return;
        }
        LinearLayout panel=col(a);glass(panel,false,36);panel.setGravity(Gravity.CENTER);pad(panel,18,23,18,22);
        FrameLayout avatar=portrait(a,peer.optString("avatar"),108);
        FrameLayout crystal=new FrameLayout(a);glass(crystal,false,72);
        crystal.addView(avatar,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        panel.addView(crystal,new LinearLayout.LayoutParams(dp(a,130),dp(a,130)));space(panel,6);panel.addView(center(a,name,25));
        if(!calls){
            List<JSONObject> messages=EventStore.get(a).list(a,id,"chat");
            String preview="ابدأ المحادثة";
            if(!messages.isEmpty()){
                JSONObject last=messages.get(messages.size()-1);String kind=last.optString("media");
                preview=kind.equals("voice")?"رسالة صوتية":kind.equals("image")?"صورة":last.optString("text");
            }
            TextView message=text(a,preview,16,C_MUTED);message.setGravity(Gravity.CENTER);
            message.setMaxLines(2);message.setEllipsize(android.text.TextUtils.TruncateAt.END);panel.addView(message);
            panel.setOnClickListener(v->chat.run());
        }
        space(panel,19);
        LinearLayout actions=row(a);actions.setGravity(Gravity.CENTER);
        for(int i=0;i<3;i++){
            boolean main=i==0;
            String kind=calls?(main?"phone":i==1?"video":"chat"):(main?"chat":i==1?"phone":"video");
            Runnable run=kind.equals("chat")?chat:kind.equals("phone")?()->a.call(peer):video;
            LinearLayout btn=row(a);btn.setGravity(Gravity.CENTER);glass(btn,main,28);
            btn.addView(icon(a,kind,main?Color.WHITE:C_ACCENT,31,null));
            String caption=kind.equals("phone")?"مكالمة صوتية":kind.equals("video")?"مكالمة فيديو":"المحادثة";
            btn.setContentDescription(caption);
            if(main)btn.addView(bold(a,calls?"  اتصال":"  فتح الشات",16,Color.WHITE));
            btn.setOnClickListener(v->run.run());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(main?0:dp(a,52),dp(a,52),main?1:0);
            if(!main)lp.setMarginStart(dp(a,9));actions.addView(btn,lp);
        }
        panel.addView(actions);a.body.addView(panel);space(a.body,22);
    }
}
