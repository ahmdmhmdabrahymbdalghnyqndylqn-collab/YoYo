package com.yoyo.privatechat;
import android.Manifest;import android.content.*;import android.graphics.Color;import android.media.*;import android.os.*;import android.view.*;import android.widget.*;import androidx.activity.result.*;import androidx.activity.result.contract.*;import androidx.appcompat.app.AppCompatActivity;import androidx.core.app.*;import androidx.core.content.ContextCompat;import org.json.*;import java.util.*;import java.io.*;
public class ChatActivity extends AppCompatActivity{
 String phone,name;volatile Quote quoted;LinearLayout replyView;String lastRender="";LinearLayout messages;ScrollView scroll;EditText input;TextView recordInfo;Ui.Icon mic;MediaRecorder recorder;MediaPlayer player;File voice;long recordAt;Handler h=new Handler(Looper.getMainLooper());boolean busy=false;
 final VoiceText transcript=new VoiceText(this);ThreadKit kit;boolean choosing;
 String saving;
 final ActivityResultLauncher<String> export=registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"),uri->{
    String bytes=saving;saving=null;if(uri!=null&&bytes!=null)Api.local(()->{
      try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(android.util.Base64.decode(bytes,0));}
    },e->Ui.toast(this,e==null?"تم الحفظ":"تعذّر الحفظ"));
 });
 final ActivityResultLauncher<String[]> pick=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(choosing&&!((android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked())Gate.open=true;choosing=false;if(uri!=null)Api.local(()->{
 String mime=getContentResolver().getType(uri);
 if(mime!=null&&!mime.startsWith("image/")){
    String label="ملف";
    try(android.database.Cursor c=getContentResolver().query(uri,new String[]{"_display_name"},null,null,null)){if(c!=null&&c.moveToFirst())label=c.getString(0);}
    try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
      byte[] buf=new byte[8192];int count;
      while((count=in.read(buf))!=-1){out.write(buf,0,count);if(out.size()>330000)throw new IOException("الحد للملف 330 كيلوبايت");}
      sendNow(label,"file",android.util.Base64.encodeToString(out.toByteArray(),2),0);
    }
    return;
 }
 String data=Photo.encode(this,uri);if(data.isEmpty())throw new Exception("تعذر فتح الصورة");sendNow("","image",data,0);},e->{if(e!=null)Ui.toast(this,e);refresh();});});
 final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){refresh();}};
 public void onCreate(Bundle b){super.onCreate(b);phone=getIntent().getStringExtra("phone");name=getIntent().getStringExtra("name");if(phone==null||!Prefs.hasProfile(this)){finish();return;}build();}
 void build(){kit=new ThreadKit(this);LinearLayout root=Ui.col(this);
 FrameLayout header=new FrameLayout(this);
 LinearLayout center=Ui.row(this);center.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);center.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
 Ui.pad(center,115,9,54,9);
 ImageView av=new ImageView(this);Avatar.into(av,EventStore.contact(this,phone).optString("avatar"));
 Ui.round(av,Ui.C_SOFT,40);av.setClipToOutline(true);
 FrameLayout ring=new FrameLayout(this);
 ring.addView(av,new FrameLayout.LayoutParams(Ui.dp(this,46),Ui.dp(this,46),Gravity.CENTER));
 ring.addView(new PearlRing(this),new FrameLayout.LayoutParams(-1,-1));
 center.addView(ring,new LinearLayout.LayoutParams(Ui.dp(this,52),Ui.dp(this,52)));
 String registered=EventStore.contact(this,phone).optString("name","");
 if(!registered.trim().isEmpty())name=registered;
 TextView title=Ui.bold(this,name==null||name.trim().isEmpty()?"يويو":name,21,Ui.C_TEXT);
 title.setGravity(Gravity.CENTER);title.setMaxLines(1);title.setMaxWidth(Ui.dp(this,225));title.setEllipsize(android.text.TextUtils.TruncateAt.END);
 center.addView(title,new LinearLayout.LayoutParams(-2,-2));header.addView(center,new FrameLayout.LayoutParams(-1,-2));
 LinearLayout calls=Ui.row(this);Ui.round(calls,Ui.C_SOFT,28);
 for(boolean camera:new boolean[]{false,true})calls.addView(Ui.icon(this,camera?"video":"phone",Ui.C_ACCENT,48,()->{if(!LiveCall.bring(this))startActivity(new Intent(this,CallActivity.class).putExtra("mode","outgoing").putExtra("video",camera).putExtra("phone",phone).putExtra("name",name));}));
 FrameLayout.LayoutParams left=new FrameLayout.LayoutParams(-2,-2,Gravity.LEFT);left.setMargins(Ui.dp(this,10),Ui.dp(this,11),0,0);header.addView(calls,left);
 Ui.Icon back=Ui.icon(this,"back",Ui.C_TEXT,48,this::finish);Ui.round(back,Ui.C_SOFT,25);
 FrameLayout.LayoutParams right=new FrameLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48),Gravity.RIGHT);right.setMargins(0,Ui.dp(this,11),Ui.dp(this,12),0);header.addView(back,right);
 Rose.glass(header,false,36);root.addView(header);
 center.setOnClickListener(v->kit.tools());title.setOnClickListener(v->kit.tools());title.setContentDescription("خيارات المحادثة");title.setText(title.getText()+"  ⋮");
 root.addView(kit.pin);
 presenceLabel=Ui.bold(this,"يسجّل الآن…",14,Ui.C_ACCENT);presenceLabel.setGravity(Gravity.CENTER);root.addView(presenceLabel);clearPresence=this::presenceUpdate;
 
 scroll=new ScrollView(this);scroll.setFillViewport(true);messages=Ui.col(this);messages.setGravity(Gravity.BOTTOM);Ui.pad(messages,16,10,16,12);scroll.addView(messages);FrameLayout stage=new FrameLayout(this);stage.addView(scroll);stage.addView(kit.jump,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT));root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
 scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{if(!scroll.canScrollVertically(1))kit.reset();});scroll.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
 scroll.setFocusable(false);
 scroll.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or0,ob)->{if(input!=null&&input.hasFocus()&&ob-ot>b-t)bottom();});
 replyView=Ui.col(this);Ui.pad(replyView,14,3,14,4);replyView.setVisibility(View.GONE);root.addView(replyView);
 recordInfo=Ui.text(this,"",14,Ui.C_ACCENT);recordInfo.setGravity(Gravity.CENTER);recordInfo.setVisibility(View.GONE);root.addView(recordInfo);LinearLayout composer=Ui.row(this);Ui.pad(composer,6,6,6,6);composer.addView(Ui.icon(this,"plus",Ui.C_ACCENT,42,()->{choosing=Gate.open;try{pick.launch(new String[]{"image/*","application/pdf","text/plain"});}catch(ActivityNotFoundException ex){choosing=false;Ui.toast(this,"تعذّر فتح المعرض");}}));input=Ui.input(this,"اكتب رسالة",false);Rose.glass(input,false,24);Ui.pad(input,12,5,12,5);input.setSingleLine(false);input.setMaxLines(4);input.setMinHeight(Ui.dp(this,46));input.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
 input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);composer.addView(input,new LinearLayout.LayoutParams(0,-2,1));composer.addView(Ui.icon(this,"camera",Ui.C_TEXT,42,()->{choosing=Gate.open;try{pick.launch(new String[]{"image/*"});}catch(Exception e){choosing=false;}}));
 mic=Ui.icon(this,"mic",Color.WHITE,48,this::record);mic.setOnTouchListener(new HoldToTalk(this));recordInfo.setOnClickListener(v->stopRecord(false));Rose.glass(mic,true,28);composer.addView(mic);Ui.Icon send=Ui.icon(this,"send",Ui.C_TEXT,48,()->{String txt=input.getText().toString().trim();if(txt.isEmpty()||busy)return;if(txt.length()>8000){Ui.toast(this,"الرسالة طويلة جدًا");return;}busy=true;input.setText("");Api.local(()->sendNow(txt,"","",0),e->{busy=false;if(e!=null){Ui.toast(this,e);if(input.length()==0){input.setText(txt);input.setSelection(txt.length());}}refresh();});});send.color=Color.WHITE;Rose.glass(send,true,28);composer.addView(send);send.setVisibility(View.GONE);
 input.addTextChangedListener(new android.text.TextWatcher(){
 public void beforeTextChanged(CharSequence c,int start,int count,int after){}
 public void onTextChanged(CharSequence c,int start,int before,int count){}
 public void afterTextChanged(android.text.Editable c){boolean typing=c.toString().trim().length()>0;
 send.setVisibility(typing?View.VISIBLE:View.GONE);mic.setVisibility(typing?View.GONE:View.VISIBLE);}
 });Ui.round(composer,Ui.C_SOFT,32);LinearLayout.LayoutParams bottom=new LinearLayout.LayoutParams(-1,-2);
 bottom.setMargins(Ui.dp(this,10),Ui.dp(this,5),Ui.dp(this,10),Ui.dp(this,12));root.addView(composer,bottom);Ui.page(this,root);refresh();}
 void bottom(){scroll.post(()->scroll.scrollTo(0,Math.max(0,messages.getHeight()-scroll.getHeight())));}
 void clearQuote(){quoted=null;replyView.removeAllViews();replyView.setVisibility(View.GONE);}
 void sendNow(String text,String media,String data,int duration)throws Exception{
    Quote q=quoted;
    JSONObject payload=Api.base(this,phone,"chat").put("text",text).put("media",media).put("data",data).put("duration",duration);
    if(q!=null)payload.put("reply",q.text).put("replyId",q.id).put("replyFrom",q.from);
    ThreadKit.queue(this,payload);
    h.post(()->{if(q==quoted)clearQuote();bottom();});
 }
 final java.util.Map<String,String> lastReactions=new java.util.HashMap<>();
 void refresh(){
    if(messages==null||isDestroyed())return;presenceUpdate();
    boolean follow=messages.getChildCount()==0||!scroll.canScrollVertically(1);
    List<JSONObject>list=kit.list();kit.update(list,follow);
    StringBuilder stateKey=new StringBuilder(playing).append(speed).append(Gate.open).append(player!=null&&prepared&&player.isPlaying());
    for(JSONObject m:list)stateKey.append(m.optString("id")).append(m.optString("status")).append(m.optBoolean("unavailable")).append(m.optString("text")).append(m.optString("myEmoji")).append(m.optString("peerEmoji")).append(m.optString("reply"));
    String key=stateKey.toString();
    if(lastRender.equals(key))return;
    int priorCount=messages.getChildCount();lastRender=key;messages.removeAllViews();
    ArrayList<String>unread=new ArrayList<>();String lastDay="";
 java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("dd MMMM yyyy",new Locale("ar"));
 String today=fmt.format(new Date());
 for(JSONObject m:list){
 String day=fmt.format(new Date(m.optLong("ts")));
 if(!lastDay.equals(day)){
 TextView divider=Ui.bold(this,day.equals(today)?"اليوم":day,13,Ui.C_TEXT);
 Ui.round(divider,Ui.C_SOFT,18);Ui.pad(divider,15,4,15,4);
 LinearLayout.LayoutParams dateParams=new LinearLayout.LayoutParams(-2,-2);dateParams.gravity=Gravity.CENTER_HORIZONTAL;
 dateParams.setMargins(0,Ui.dp(this,12),0,Ui.dp(this,12));messages.addView(divider,dateParams);lastDay=day;
 }
 boolean mine=Prefs.phone(this).equals(m.optString("from"));LinearLayout outer=Ui.col(this);outer.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);Ui.pad(outer,0,4,0,4);outer.setTag(m.optString("id"));LinearLayout bubble=new Quote.Swipe(this,m);bubble.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);Rose.glass(bubble,false,24);if(mine)bubble.getBackground().setColorFilter(0x85c791ef,android.graphics.PorterDuff.Mode.SRC_ATOP);Ui.pad(bubble,15,8,15,5);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);if(!m.optString("reply").isEmpty())bp.width=Ui.dp(this,Math.min(305,getResources().getConfiguration().screenWidthDp-62));
 bp.gravity=mine?Gravity.RIGHT:Gravity.LEFT;outer.addView(bubble,bp);outer.setOnLongClickListener(v->{kit.menu(m);return true;});int col=Ui.C_TEXT;if(!m.optString("reply").isEmpty()){Quote q=new Quote(m.optString("replyId"),m.optString("replyFrom"),m.optString("reply"));bubble.addView(q.card(this,false,mine),new LinearLayout.LayoutParams(-1,-2));Ui.space(bubble,6);}if(m.optString("media").equals("image")){Ui.pad(bubble,6,6,6,8);Photo.show(this,bubble,m.optString("data"));}else if(m.optString("media").equals("voice")){voiceBubble(bubble,m,mine,col);}else{TextView t=Ui.text(this,m.optString("text"),17,col);t.setMaxWidth(Ui.dp(this,255));if(m.optString("media").equals("file")){
 t.setText("↓  "+m.optString("text"));t.setOnClickListener(v->{saving=m.optString("data");export.launch(m.optString("text").replace("/","_"));});
 }else android.text.util.Linkify.addLinks(t,android.text.util.Linkify.WEB_URLS);t.setLinkTextColor(Ui.C_ACCENT);t.setOnLongClickListener(v->{Quote.choose(this,m);return true;});bubble.addView(t);}String reactions=m.optString("myEmoji")+m.optString("peerEmoji");
 TextView more=Ui.bold(this,reactions+"  ⋯",13,Ui.C_ACCENT);Ui.pad(more,8,1,8,1);more.setOnClickListener(v->kit.menu(m));
 String priorReaction=lastReactions.put(m.optString("id"),reactions);
 if(!reactions.isEmpty()&&priorReaction!=null&&!priorReaction.equals(reactions)){
    more.setScaleX(.65f);more.setScaleY(.65f);
    more.animate().scaleX(1).scaleY(1).setDuration(390).setInterpolator(new android.view.animation.OvershootInterpolator(3)).start();
 }
 LinearLayout foot=Ui.row(this);foot.setGravity(Gravity.CENTER_VERTICAL);foot.addView(more);bubble.addView(foot);
 String state=m.optString("status"),status=m.optBoolean("unavailable")?"":mine?state.equals("queued")?" ◷":(state.equals("read")?" · ✓✓ شوهدت":state.equals("delivered")?" · ✓✓":" · ✓"):"";foot.addView(Ui.text(this,new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date(m.optLong("ts")))+status+(m.optBoolean("edited")?" · معدّلة":""),10,Ui.C_MUTED));messages.addView(outer);if(!mine&&Gate.open){ThreadKit.note(this,m.optString("id"),"read");}if(!mine&&!m.optBoolean("unavailable")&&!m.optString("status").equals("read"))unread.add(m.optString("id"));}if(follow){
    bottom();
    if(priorCount>0&&messages.getChildCount()>priorCount){
        View last=messages.getChildAt(messages.getChildCount()-1);
        last.setTranslationY(Ui.dp(this,14));last.setAlpha(.35f);
        last.animate().translationY(0).alpha(1).setDuration(260).setInterpolator(new android.view.animation.OvershootInterpolator(.8f)).start();
    }
 }if(Gate.open&&!unread.isEmpty())Api.job(()->{for(String id:unread)Api.request(this,"/rest/v1/yoyo_native_events?id=eq."+id,"PATCH",new JSONObject().put("delivered",true).put("seen",true),true);},e->{});}
 void record(){if(!RealtimeService.activeCall.isEmpty()){Ui.toast(this,"أنهِ المكالمة قبل التسجيل");return;}if(player!=null){stopVoice();refresh();}if(recorder!=null){stopRecord(true);return;}if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=0){ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.RECORD_AUDIO},8);return;}try{AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);am.setMode(AudioManager.MODE_NORMAL);if(Build.VERSION.SDK_INT>=31)am.clearCommunicationDevice();else am.setSpeakerphoneOn(false);voice=File.createTempFile("voice-",".m4a",getCacheDir());recorder=new MediaRecorder();recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(48000);recorder.setAudioSamplingRate(44100);recorder.setOutputFile(voice.getAbsolutePath());recorder.prepare();recorder.start();recordAt=SystemClock.elapsedRealtime();recordInfo.setVisibility(View.VISIBLE);h.post(recordTick);presence(true);mic.kind="send";mic.invalidate();mic.setAlpha(1f);}catch(Exception e){stopRecord(false);Ui.toast(this,"تعذر تشغيل الميكروفون");}}
 final Runnable recordTick=new Runnable(){public void run(){if(recorder==null)return;long sec=(SystemClock.elapsedRealtime()-recordAt)/1000;if(SystemClock.elapsedRealtime()-lastPresence>4000)presence(true);recordInfo.setText("● "+sec+" ث  ·  "+(locked?"اضغط السهم للإرسال":"ارفع للتثبيت")+"   × إلغاء");if(sec>=45)stopRecord(true);else h.postDelayed(this,1000);}};
 void stopRecord(boolean send){h.removeCallbacks(recordTick);if(recorder==null)return;long elapsed=SystemClock.elapsedRealtime()-recordAt;int seconds=(int)((elapsed+999)/1000);boolean requested=send;locked=false;try{recorder.stop();}catch(Exception e){send=false;}recorder.release();recorder=null;presence(false);mic.kind="mic";mic.invalidate();mic.setAlpha(1f);recordInfo.setVisibility(View.GONE);File f=voice;if(requested&&(!send||elapsed<350))Ui.toast(this,"استمر بالضغط لتسجيل رسالة صوتية");if(send&&elapsed>=350)Api.local(()->{byte[] b;try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);b=out.toByteArray();}if(b.length>340000)throw new Exception("الفويس كبير؛ جرّب تسجيلًا أقصر");sendNow("","voice",android.util.Base64.encodeToString(b,2),seconds);f.delete();},e->{if(e!=null)Ui.toast(this,e);refresh();});else if(f!=null)f.delete();}
 boolean locked;
 long lastPresence;
 void presence(boolean on){
   lastPresence=SystemClock.elapsedRealtime();
   Api.job(()->Api.send(this,Api.base(this,phone,"call_ringing").put("recording",on)),e->{});
 }
 Runnable clearPresence;
 TextView presenceLabel;
 void presenceUpdate(){
  if(presenceLabel==null)return;
  h.removeCallbacks(clearPresence);
  long until=Prefs.sp(this).getLong("recording"+phone,0);
  boolean live=until>System.currentTimeMillis();
  presenceLabel.setVisibility(live?View.VISIBLE:View.GONE);
  if(live)h.postDelayed(clearPresence,until-System.currentTimeMillis()+1);
 }
 float speed=1f;
 View speedButton(int col){
    TextView b=Ui.bold(this,speed+"×",14,col);
    b.setGravity(Gravity.CENTER);b.setMinWidth(Ui.dp(this,54));b.setMinHeight(Ui.dp(this,48));
    b.setOnClickListener(v->{
        speed=speed==1f?1.5f:speed==1.5f?2f:1f;
        b.setText(speed+"×");
        try{if(player!=null&&player.isPlaying())player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));}
        catch(Exception ex){Ui.toast(this,"تعذر تغيير السرعة");}
    });
    return b;
 }
 String playing="";
 boolean prepared;
 AudioFocusRequest focus;
 final AudioManager.OnAudioFocusChangeListener audioFocus=change->{
    if(change<0&&player!=null&&prepared&&player.isPlaying()){player.pause();refresh();}
 };
 void voiceBubble(LinearLayout bubble,JSONObject message,boolean mine,int ink){
    JSONObject peer=EventStore.contact(this,message.optString("from"));
    String sender=mine?Prefs.name(this):peer.optString("name",name);
    String avatar=mine?Prefs.avatar(this):peer.optString("avatar");
    LinearLayout row=Ui.row(this);
    Ui.pad(bubble,10,5,10,3);
    row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    boolean running=player!=null&&message.optString("id").equals(playing)&&(!prepared||player.isPlaying());
    Ui.Icon toggle=Ui.icon(this,running?"pause":"play",ink,46,()->play(message));
    toggle.setContentDescription((running?"إيقاف مؤقت":"تشغيل رسالة صوتية")+" · "+sender);
    Rose.glass(toggle,false,28);toggle.getBackground().setColorFilter(0x89c689e7,android.graphics.PorterDuff.Mode.SRC_ATOP);row.addView(toggle);
    int width=Math.max(42,Math.min(152,getResources().getConfiguration().screenWidthDp-233));
    VoiceBars bars=new VoiceBars(this,0xff9561ad);if(running)bars.setTag(playing);bars.setOnClickListener(v->play(message));
    row.addView(bars,new LinearLayout.LayoutParams(Ui.dp(this,width),Ui.dp(this,38)));
    TextView speedKey=(TextView)speedButton(ink);if(speed==1f)speedKey.setText(String.format(Locale.US,"%d:%02d",message.optInt("duration")/60,message.optInt("duration")%60));row.addView(speedKey);row.addView(Rose.portrait(this,avatar,44));bubble.addView(row);
 }
 void stopVoice(){
    if(player!=null){player.release();player=null;}
    playing="";prepared=false;
    AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);
    if(Build.VERSION.SDK_INT>=26){if(focus!=null)audio.abandonAudioFocusRequest(focus);focus=null;}
    else audio.abandonAudioFocus(audioFocus);
 }
 void resumeVoice(){
    try{
       AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);
       int result;
       if(Build.VERSION.SDK_INT>=26){
          if(focus==null)focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
             .setAudioAttributes(voiceAttributes()).setOnAudioFocusChangeListener(audioFocus).build();
          result=audio.requestAudioFocus(focus);
       }else result=audio.requestAudioFocus(audioFocus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
       if(result!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)throw new IOException();
       player.start();
       if(speed!=1f)player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
    }catch(Exception e){stopVoice();Ui.toast(this,"تعذر تشغيل الصوت");}
    refresh();
 }
 AudioAttributes voiceAttributes(){
    return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
 }
 void play(JSONObject m){
    if(recorder!=null){Ui.toast(this,"أنهِ التسجيل أولاً");return;}
    try{
       if(player!=null&&playing.equals(m.getString("id"))){
           if(!prepared){stopVoice();refresh();return;}
           if(player.isPlaying()){player.pause();refresh();}else resumeVoice();
           return;
       }
       stopVoice();
       byte[] bytes=android.util.Base64.decode(m.getString("data"),0);
       if(bytes.length==0)throw new IOException();
       playing=m.getString("id");player=new MediaPlayer();player.setAudioAttributes(voiceAttributes());
       player.setDataSource(new MediaDataSource(){
          public int readAt(long pos,byte[] out,int offset,int count){
              if(pos<0||pos>=bytes.length)return -1;
              int size=Math.min(count,bytes.length-(int)pos);
              System.arraycopy(bytes,(int)pos,out,offset,size);return size;
          }
          public long getSize(){return bytes.length;}
          public void close(){}
       });
       player.setOnPreparedListener(p->{if(player==p){prepared=true;resumeVoice();}});
       player.setOnCompletionListener(p->{if(player==p){stopVoice();refresh();}});
       player.setOnErrorListener((p,w,x)->{if(player==p){stopVoice();refresh();Ui.toast(this,"تعذر تشغيل الصوت");}return true;});
       player.prepareAsync();refresh();
    }catch(Exception e){stopVoice();refresh();Ui.toast(this,"تعذر تشغيل الرسالة الصوتية");}
 }
 final Runnable syncTick=new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;Api.job(()->{Api.syncPendingIncoming(ChatActivity.this,true);Api.syncOwnStatuses(ChatActivity.this);},e->{if(e!=null)Api.job(()->Api.report(ChatActivity.this,"chat_poll",new Exception(e),""),x->{});refresh();if(!isFinishing()&&!isDestroyed())h.postDelayed(syncTick,3000);});}};
 public void onRequestPermissionsResult(int r,String[]p,int[]g){super.onRequestPermissionsResult(r,p,g);if(r==8)Ui.toast(this,g.length>0&&g[0]==0?"اضغط مطولًا لتسجيل صوتك":"اسمح بالميكروفون من إعدادات التطبيق");}protected void onResume(){super.onResume();RealtimeService.openChat=phone;RealtimeService.start(this);ContextCompat.registerReceiver(this,receiver,new IntentFilter(RealtimeService.ACTION_EVENT),ContextCompat.RECEIVER_NOT_EXPORTED);h.removeCallbacks(syncTick);Api.job(()->{Api.syncPendingIncoming(this,true);Api.syncOwnStatuses(this);},e->{if(e!=null)Api.job(()->Api.report(this,"chat_resume",new Exception(e),""),x->{});refresh();h.postDelayed(syncTick,3000);});}protected void onPause(){transcript.close();stopVoice();RealtimeService.openChat="";h.removeCallbacks(syncTick);unregisterReceiver(receiver);stopRecord(false);super.onPause();}protected void onDestroy(){h.removeCallbacksAndMessages(null);if(player!=null)player.release();super.onDestroy();}
}
