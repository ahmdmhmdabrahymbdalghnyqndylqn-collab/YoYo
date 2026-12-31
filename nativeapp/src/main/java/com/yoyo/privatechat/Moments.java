package com.yoyo.privatechat;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.os.*;
import org.json.*;
import java.util.*;
import static com.yoyo.privatechat.Ui.*;

final class Moments {
    static void strip(MainActivity a){
        LinearLayout bar=row(a);
        bar.addView(bold(a,"لحظاتنا",21,C_TEXT),new LinearLayout.LayoutParams(0,-2,1));
        TextView all=bold(a,"كل الستوري  ‹",14,C_ACCENT);pad(all,8,12,8,12);
        bar.addView(all);bar.setOnClickListener(v->{a.tab=1;a.render();});a.body.addView(bar);space(a.body,8);
        tile(a);
    }
    static void tile(MainActivity a){
        LinearLayout card=row(a);Rose.glass(card,false,28);pad(card,14,15,14,15);
        card.addView(Rose.portrait(a,Prefs.avatar(a),62));
        LinearLayout desc=col(a);pad(desc,10,0,10,0);
        desc.addView(bold(a,"إضافة ستوري",18,C_TEXT));
        desc.addView(text(a,"صورة أو أغنية أو نص لمدة ٢٤ ساعة",13,C_MUTED));
        card.addView(desc,new LinearLayout.LayoutParams(0,-2,1));
        Icon add=icon(a,"plus",Color.WHITE,46,null);Rose.glass(add,true,24);card.addView(add);
        card.setOnClickListener(v->compose(a));a.body.addView(card);
    }
    static void compose(MainActivity a){
        SecureDialog.builder(a).setTitle("ستوري جديدة").setItems(new String[]{"صورة من المعرض","كتابة نص","أغنية من الهاتف · حتى ١٥ ثانية"},(d,n)->{
            if(n!=1){a.chooseFile(n==0?"story":"music");return;}
            EditText input=Ui.input(a,"شو حاب تشارك؟",false);input.setSingleLine(false);input.setMinLines(4);
            input.setGravity(Gravity.CENTER);input.setTextSize(21);input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
            LinearLayout pad=col(a);Ui.pad(pad,16,16,16,16);pad.setBackgroundResource(R.drawable.garden);pad.addView(input);
            AlertDialog editor=SecureDialog.builder(a).setTitle("لحظة جديدة").setView(pad).setPositiveButton("نشر",null).setNegativeButton("إلغاء",null).show();
            editor.getButton(-1).setOnClickListener(v->{
                String value=input.getText().toString().trim();
                if(value.isEmpty()){input.setError("اكتب نصًا أولًا");return;}
                v.setEnabled(false);
                Api.job(()->a.publishStory(value,""),error->{
                    if(a.isDestroyed())return;
                    v.setEnabled(true);if(error!=null){toast(a,error);return;}
                    editor.dismiss();a.renderContent();
                });
            });
        }).show();
    }
    static void confirm(MainActivity a,String purpose,String data){
        boolean music=purpose.equals("music");
        LinearLayout box=col(a);pad(box,16,16,16,16);box.setBackgroundResource(R.drawable.garden);
        android.media.MediaPlayer[] preview={null};
        if(music){
            TextView hear=Ui.button(a,"♫   استمع للمقطع",()->{
                try{
                    if(preview[0]==null)preview[0]=StoryAudio.prepare(a,data);
                    if(preview[0].isPlaying())preview[0].pause();else preview[0].start();
                }catch(Exception ex){toast(a,"تعذر تشغيل المقطع");}
            });box.addView(hear);
        }else{
            ImageView im=new ImageView(a);Avatar.into(im,data);im.setScaleType(ImageView.ScaleType.FIT_CENTER);
            box.addView(im,new LinearLayout.LayoutParams(-1,dp(a,220)));
        }
        space(box,10);
        EditText caption=input(a,"اكتب تعليقًا…",false);box.addView(caption);
        AlertDialog d=SecureDialog.builder(a).setTitle("معاينة الستوري").setView(box).setPositiveButton("نشر",null).setNegativeButton("إلغاء",null).show();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.setOnDismissListener(x->{if(preview[0]!=null)preview[0].release();});
        d.getButton(-1).setOnClickListener(v->{
            String note=caption.getText().toString().trim();v.setEnabled(false);
            Api.job(()->a.publishStory(music?"♫  "+(note.isEmpty()?"أغنية اليوم":note):note,music?"":data,music?data:""),err->{
                if(a.isDestroyed())return;
                if(err!=null){v.setEnabled(true);toast(a,err);return;}
                d.dismiss();a.tab=1;a.render();
            });
        });
    }
    static void list(MainActivity a){
        tile(a);space(a.body,22);
        List<JSONObject> items=EventStore.get(a).list(a,null,"story");
        LinkedHashMap<String,List<JSONObject>> groups=new LinkedHashMap<>();
        for(JSONObject s:items){
            String id=s.optString("from");
            if(!groups.containsKey(id))groups.put(id,new ArrayList<>());
            groups.get(id).add(s);
        }
        if(groups.isEmpty()){a.empty("story","ما في ستوري حاليًا","اللحظات اللي بتنشرها بتظهر هون إلكم إنتوا الاثنين.");return;}
        for(String id:groups.keySet()){
            boolean mine=id.equals(Prefs.phone(a));
            JSONObject peer=EventStore.contact(a,id);
            List<JSONObject> group=groups.get(id);JSONObject last=group.get(group.size()-1);
            String name=mine?"الستوري تبعتي":peer.optString("name","يويو");
            LinearLayout card=col(a);Rose.glass(card,false,30);pad(card,12,12,12,12);
            LinearLayout top=row(a);top.addView(Rose.portrait(a,mine?Prefs.avatar(a):peer.optString("avatar"),56));
            LinearLayout info=col(a);pad(info,9,0,9,0);
            info.addView(bold(a,name,17,C_TEXT));
            String when=android.text.format.DateUtils.getRelativeTimeSpanString(last.optLong("ts"),ServerTime.now(),60000).toString();
            info.addView(text(a,when,13,C_MUTED));top.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            top.addView(icon(a,"play",C_ACCENT,34,null));card.addView(top);space(card,9);
            FrameLayout thumb=new FrameLayout(a);Rose.glass(thumb,true,24);thumb.setClipToOutline(true);
            if(mine)content(a,thumb,last,20);else{
                TextView view=bold(a,"اضغط للمشاهدة",18,Color.WHITE);view.setGravity(Gravity.CENTER);thumb.addView(view);
            }
            card.addView(thumb,new LinearLayout.LayoutParams(-1,dp(a,136)));
            TextView detail=text(a,group.size()+"  •  "+(mine?(last.optString("status").equals("read")?"تمت المشاهدة":"لم تُشاهد بعد"):"عرض الستوري"),13,C_MUTED);
            pad(detail,8,10,8,2);card.addView(detail);
            card.setOnClickListener(v->new Viewer(a,group,name,mine).open());a.body.addView(card);space(a.body,16);
        }
    }
    static void content(MainActivity a,FrameLayout stage,JSONObject s,int size){
        if(!s.optString("data").isEmpty()){
            ImageView im=new ImageView(a);Avatar.into(im,s.optString("data"));im.setScaleType(size>20?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP);stage.addView(im);
            if(size>20&&!s.optString("text").isEmpty()){
                TextView cap=bold(a,s.optString("text"),17,Color.WHITE);cap.setGravity(Gravity.CENTER);
                cap.setBackgroundColor(0x8a331221);pad(cap,12,10,12,10);
                stage.addView(cap,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
            }
        }else{
            TextView words=bold(a,s.optString("text"),size,Color.WHITE);words.setGravity(Gravity.CENTER);
            pad(words,20,14,20,14);
            if(size<=20){words.setMaxLines(3);words.setEllipsize(android.text.TextUtils.TruncateAt.END);stage.addView(words);}
            else {ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.addView(words);stage.addView(scroll);}
        }
    }
    static final class Viewer {
        final MainActivity host;final List<JSONObject> items;final String title;final boolean own;
        final Handler handler=new Handler(Looper.getMainLooper());final Dialog dialog;
        android.media.MediaPlayer song;
        void stopSong(){if(song!=null){song.release();song=null;}}
        int index;boolean paused;long elapsed,last;
        Viewer(MainActivity a,List<JSONObject> data,String name,boolean mine){
            host=a;items=data;title=name;own=mine;
            dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        boolean deleting;
        void confirmDelete(JSONObject item){
            if(!own||deleting)return;
            boolean wasPaused=paused;
            paused=true;
            AlertDialog confirm=SecureDialog.builder(host)
                .setTitle("حذف الستوري؟")
                .setMessage("رح تنحذف من لحظاتنا عندكم الاثنين بعد المزامنة.")
                .setNegativeButton("إلغاء",null)
                .setPositiveButton("حذف",(d,w)->{
                    deleting=true;
                    Api.job(()->StoryRemoval.delete(host,item),error->{
                        deleting=false;
                        if(host.isDestroyed()||host.isFinishing())return;
                        if(error!=null){paused=wasPaused;toast(host,"ما انحذفت الستوري، تأكد من الاتصال وحاول مرة ثانية");return;}
                        dialog.dismiss();toast(host,"انحذفت الستوري");
                    });
                }).create();
            confirm.setOnDismissListener(d->{if(!deleting)paused=wasPaused;});
            confirm.show();
        }
        void protectHost(){
            if(host.peerViewer!=this)return;
            host.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

            host.peerViewer=null;
        }
        void open(){
            if(!Gate.open||host.peerViewer!=null)return;
            dialog.setOnDismissListener(d->{
                protectHost();stopSong();handler.removeCallbacksAndMessages(null);
                if(!host.isDestroyed())host.renderContent();
            });
            show();
            if(index>=items.size())return;
            dialog.show();
            if(!own)host.peerViewer=this;
        }
        void reply(JSONObject item,String text){
            if(text.trim().isEmpty())return;
            try{
                ThreadKit.queue(host,Api.base(host,item.getString("from"),"chat")
                    .put("text",text.trim()).put("replyId",item.getString("id"))
                    .put("replyFrom",item.getString("from")).put("reply","لحظاتنا · "+Quote.of(item).text));
                toast(host,"تمت الإضافة للمحادثة");dialog.dismiss();
            }catch(Exception e){toast(host,"تعذر الإرسال");}
        }
        void show(){
            stopSong();
            handler.removeCallbacksAndMessages(null);
            while(index<items.size()&&items.get(index).optLong("expires")<=ServerTime.now())index++;
            if(index>=items.size()){dialog.dismiss();return;}
            JSONObject item=items.get(index);
            LinearLayout root=col(host);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);pad(root,12,26,12,14);
            root.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x600e0814,0x000e0814}));
            LinearLayout bars=row(host);root.addView(bars);space(root,14);
            ProgressBar current=null;
            for(int j=0;j<items.size();j++){
                ProgressBar b=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);b.setMax(1000);b.setProgress(j<index?1000:0);
                b.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(host,6),1);params.setMargins(3,0,3,0);bars.addView(b,params);
                if(j==index)current=b;
            }
            LinearLayout header=row(host);
            if(own){
                TextView remove=bold(host,"حذف",16,Color.WHITE);
                Rose.glass(remove,true,22);remove.setGravity(Gravity.CENTER);
                remove.setOnClickListener(v->confirmDelete(item));
                header.addView(remove,new LinearLayout.LayoutParams(dp(host,76),dp(host,46)));
            }
            if(own)root.addView(header);
            FrameLayout stage=new FrameLayout(host);content(host,stage,item,25);FrameLayout full=new FrameLayout(host);full.addView(stage);
            if(stage.getChildAt(0) instanceof ImageView){
                ImageView image=(ImageView)stage.getChildAt(0);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setOnClickListener(v->image.setScaleType(image.getScaleType()==ImageView.ScaleType.CENTER_CROP?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP));
            }

            full.addView(root,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
            LinearLayout actions=row(host);Rose.glass(actions,false,30);pad(actions,8,4,8,4);
            FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);int gap=dp(host,14);ap.setMargins(gap,0,gap,gap);full.addView(actions,ap);
            if(!own){
                EditText comment=input(host,"اكتب تعليقًا…",false);comment.setBackground(null);comment.setSingleLine(true);
                comment.setOnClickListener(v->paused=true);comment.setOnFocusChangeListener((v,f)->paused=f);
                TextView heart=bold(host,"💗",25,C_TEXT);pad(heart,9,6,9,6);heart.setOnClickListener(v->reply(item,"❤️"));
                actions.addView(heart);actions.addView(comment,new LinearLayout.LayoutParams(0,dp(host,48),1));
                actions.addView(icon(host,"send",C_TEXT,48,()->reply(item,comment.getText().toString())));
            }else actions.addView(bold(host,"لحظاتي",18,C_TEXT));
            full.setFocusableInTouchMode(true);full.requestFocus();
            stage.setOnTouchListener(null);
            View target=stage.getChildAt(0);
            target.setOnTouchListener(new View.OnTouchListener(){
                long down;float startX,startY;
                public boolean onTouch(View v,MotionEvent e){
                    if(e.getActionMasked()==0){down=SystemClock.uptimeMillis();startX=e.getRawX();startY=e.getRawY();paused=true;}
                    if(e.getActionMasked()==1||e.getActionMasked()==3){
                        paused=false;
                        float dy=e.getRawY()-startY;
                        if(e.getActionMasked()==MotionEvent.ACTION_UP&&dy>dp(host,94)&&dy>Math.abs(e.getRawX()-startX)*1.5f&&!v.canScrollVertically(-1)){
                            dialog.dismiss();return true;
                        }
                        if(e.getActionMasked()==1&&SystemClock.uptimeMillis()-down<300){
                            if(e.getX()<v.getWidth()*.35){index++;show();}
                            else if(e.getX()>v.getWidth()*.65){index=Math.max(0,index-1);show();}
                            else v.performClick();
                        }
                    }
                    return !(v instanceof ScrollView);
                }
            });
            dialog.setContentView(full);
            if(!own&&!item.optString("status").equals("read"))Api.job(()->Api.request(host,"/rest/v1/yoyo_native_events?id=eq."+item.getString("id"),"PATCH",new JSONObject().put("seen",true).put("delivered",true),true),e->{});
            if(!item.optString("music").isEmpty()&&RealtimeService.activeCall.isEmpty()){
                try{song=StoryAudio.prepare(host,item.getString("music"));song.start();}catch(Exception ex){toast(host,"تعذر تشغيل الأغنية");}
            }
            final ProgressBar bar=current;long duration=song!=null?Math.max(1000,song.getDuration()):Math.max(7000,item.optString("text").length()*100L);
            last=SystemClock.uptimeMillis();elapsed=0;paused=false;
            handler.post(new Runnable(){long nextCheck;public void run(){
                if(!dialog.isShowing())return;
                long now=SystemClock.uptimeMillis();
                if(!Gate.open){dialog.dismiss();return;}
                if(now>=nextCheck){
                    nextCheck=now+1000;
                    if(!EventStore.get(host).exists(item.optString("id"))){dialog.dismiss();return;}
                }
                boolean play=!deleting&&!paused&&dialog.getWindow().getDecorView().hasWindowFocus()&&Gate.open;
                if(song!=null){
                    if(!play&&song.isPlaying())song.pause();
                    else if(play&&!song.isPlaying()&&elapsed+150<duration)song.start();
                }
                if(play)elapsed+=now-last;
                last=now;
                if(elapsed>=duration||item.optLong("expires")<=ServerTime.now()){index++;show();return;}
                bar.setProgress((int)(elapsed*1000/duration));handler.postDelayed(this,50);
            }});
        }
    }
}
