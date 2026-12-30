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
    static void glass(View v,boolean deep,int radius){
        Context c=v.getContext();
        v.setBackground(new Crystal(dp(c,radius),c.getResources().getDisplayMetrics().density*1.3f,deep));
        v.setElevation(dp(c,deep?5:3));
        if(android.os.Build.VERSION.SDK_INT>=28){v.setOutlineSpotShadowColor(0xff8d3353);v.setOutlineAmbientShadowColor(0xffa85b74);}
    }
    static void shell(MainActivity a){
        LinearLayout root=a.root=col(a);
        String[] labels={"الشات","لحظاتنا","المكالمات","حسابي"};
        String[] icons={"chat","story","phone","settings"};
        LinearLayout top=row(a);pad(top,20,16,20,12);
        LinearLayout title=col(a);
        title.addView(bold(a,labels[a.tab],29,C_TEXT));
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
        LinearLayout bar=row(a);glass(bar,false,36);pad(bar,6,6,6,6);
        for(int i=0;i<4;i++){
            int item=i;boolean active=i==a.tab;
            LinearLayout tab=col(a);tab.setGravity(Gravity.CENTER);
            if(active)glass(tab,true,30);
            int ink=active?Color.WHITE:C_TEXT;
            tab.addView(icon(a,icons[i],ink,29,null));
            TextView label=bold(a,labels[i],12,ink);label.setGravity(Gravity.CENTER);label.setMaxLines(1);
            tab.addView(label);tab.setSelected(active);tab.setContentDescription(labels[i]);
            tab.setOnClickListener(v->{a.tab=item;a.render();});
            bar.addView(tab,new LinearLayout.LayoutParams(0,dp(a,60),1));
        }
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(dp(a,12),dp(a,4),dp(a,12),dp(a,14));root.addView(bar,lp);
        page(a,root);a.renderContent();
    }
    static void person(MainActivity a,JSONObject peer,boolean calls){
        String id=peer.optString("id"),name=peer.optString("name");
        Runnable chat=()->a.startActivity(new Intent(a,ChatActivity.class).putExtra("phone",id).putExtra("name",name));
        Runnable video=()->a.startActivity(new Intent(a,CallActivity.class).putExtra("mode","outgoing").putExtra("video",true).putExtra("phone",id).putExtra("name",name));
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
