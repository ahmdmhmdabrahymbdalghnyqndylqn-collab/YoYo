package com.yoyo.privatechat;
import android.Manifest;import android.app.NotificationManager;import android.content.*;import android.media.*;import android.os.*;import android.view.*;import android.widget.*;import android.graphics.Color;import androidx.appcompat.app.AppCompatActivity;import androidx.core.app.ActivityCompat;import androidx.core.content.ContextCompat;import org.json.*;import org.webrtc.*;import java.util.*;
final class CallSession extends ContextWrapper {
 CallActivity screen;
 View content;
 CallSession(CallActivity a){super(a.getApplicationContext());screen=a;}
 void runOnUiThread(Runnable task){h.post(()->{if(!ended)task.run();});}
 void finish(){if(screen!=null)screen.finish();}
 Intent getIntent(){return screen.getIntent();}
 void attach(CallActivity a){
    if(screen!=null&&screen!=a)screen.finish();
    screen=a;
    if(content.getParent() instanceof ViewGroup)((ViewGroup)content.getParent()).removeView(content);
    Ui.page(a,content);
 }
 void detach(CallActivity a){
    if(screen!=a)return;
    screen=null;
    if(content!=null&&content.getParent() instanceof ViewGroup)((ViewGroup)content.getParent()).removeView(content);
 }

 CallSound sound; VideoSession video; boolean privateRing; String mode,phone,name,callId,offerSdp;TextView status,timer;LinearLayout controls,answerRow;PeerConnectionFactory factory;PeerConnection pc;org.webrtc.AudioTrack localAudio;AudioSource src;AudioManager audio;Ringtone ring;MediaPlayer ringback;boolean accepted=false,remoteSet=false,muted=false,connected=false,ended=false,speakerRequested=false,peerRinging=false;long connectedAt;int oldMode;boolean oldSpeaker;AudioFocusRequest focusRequest;Handler h=new Handler(Looper.getMainLooper());List<IceCandidate>pending=new ArrayList<>();Set<String>processed=new HashSet<>();
 BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(callId!=null&&callId.equals(i.getStringExtra("endCall"))){hangup(true);return;}String text=i.getStringExtra("json");if(text!=null)handle(text);}};
 void start(){if("com.yoyo.RETURN_CALL".equals(getIntent().getAction())){ended=true;finish();return;}RealtimeService.start(this);mode=getIntent().getStringExtra("mode");phone=getIntent().getStringExtra("phone");name=getIntent().getStringExtra("name");callId=getIntent().getStringExtra("callId");offerSdp=getIntent().getStringExtra("sdp");if(phone==null||!Prefs.hasProfile(this)){ended=true;finish();return;}if(callId==null)callId=UUID.randomUUID().toString();if(!RealtimeService.activeCall.isEmpty()&&!RealtimeService.activeCall.equals(callId)){ended=true;Ui.toast(this,"عندك مكالمة شغالة");finish();return;}RealtimeService.session=this;RealtimeService.activeCall=callId;RealtimeService.activePeer=phone;RealtimeService.activeOutgoing="outgoing".equals(mode);audio=(AudioManager)getSystemService(AUDIO_SERVICE);oldMode=audio.getMode();oldSpeaker=audio.isSpeakerphoneOn();speakerRequested=oldSpeaker;privateRing=Prefs.get(this,"hide").equals("1")&&((android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked();
if(getIntent().getBooleanExtra("video",false)||(offerSdp!=null&&offerSdp.contains("m=video")))video=new VideoSession(this);
ContextCompat.registerReceiver(this,receiver,new IntentFilter(RealtimeService.ACTION_EVENT),ContextCompat.RECEIVER_NOT_EXPORTED);build();if("incoming".equals(mode)){if(ServerTime.now()-getIntent().getLongExtra("offeredAt",ServerTime.now())>65000){hangup(false);return;}((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(9001);
 if(!getIntent().getBooleanExtra("answer",false)&&audio.getRingerMode()==AudioManager.RINGER_MODE_NORMAL)try{ring=RingtoneManager.getRingtone(this,RealtimeService.melody(this));ring.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());if(Build.VERSION.SDK_INT>=28)ring.setLooping(true);ring.play();}catch(Exception ignored){
 try{ring=RingtoneManager.getRingtone(this,RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE));ring.play();}catch(Exception unavailable){}
 }if(getIntent().getBooleanExtra("answer",false))accept();}else accept();h.postDelayed(()->{if(!connected&&!ended&&!recovering){status.setText("ما تم الرد");hangup(true);}},65000);}
 
 void build(){LinearLayout root=Ui.col(this);root.setGravity(Gravity.CENTER_HORIZONTAL);Ui.pad(root,25,35,25,26);Ui.space(root,16);
 TextView brand=Ui.bold(this,video==null?"YOYO   •   مكالمة صوتية":"YOYO   •   مكالمة فيديو",14,Ui.C_ACCENT);
 brand.setGravity(Gravity.CENTER);Rose.glass(brand,false,22);Ui.pad(brand,16,9,16,9);
 LinearLayout head=Ui.row(this);head.setGravity(Gravity.CENTER);
 head.addView(brand,new LinearLayout.LayoutParams(-2,-2));
 TextView mini=Ui.bold(this,"  تصغير  ⌄",15,Ui.C_ACCENT);Ui.pad(mini,10,12,10,12);mini.setOnClickListener(v->minimize());head.addView(mini);
 root.addView(head);Ui.space(root,20);
 FrameLayout av=Rose.portrait(this,privateRing?"":EventStore.contact(this,phone).optString("avatar"),video==null?132:82);
 FrameLayout halo=new FrameLayout(this);int diameter=Ui.dp(this,video==null?178:108);
 Rose.glass(halo,false,110);
 halo.addView(av,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
 root.addView(halo,new LinearLayout.LayoutParams(diameter,diameter));
 Ui.space(root,10);
 TextView t=Ui.bold(this,privateRing||name==null?"يويو":name,30,Ui.C_TEXT);t.setGravity(Gravity.CENTER);root.addView(t);status=Ui.text(this,"incoming".equals(mode)?(video==null?"مكالمة صوتية واردة":"مكالمة فيديو واردة"):"جارٍ الاتصال…",17,Ui.C_MUTED);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setGravity(Gravity.CENTER);root.addView(status);timer=Ui.text(this,"",17,Ui.C_MUTED);root.addView(timer);
 if(video==null){VoiceBars wave=new VoiceBars(this,0xffa071c5);wave.setTag(true);root.addView(wave,new LinearLayout.LayoutParams(Ui.dp(this,165),Ui.dp(this,38)));}
 if(video!=null){
video.stage.addOnLayoutChangeListener((v,l,t0,r,b,ol,ot,or0,ob)->{if(b>t0){halo.setVisibility(View.GONE);brand.setVisibility(View.GONE);}});
Ui.pad(root,12,0,12,0);root.addView(video.stage,new LinearLayout.LayoutParams(-1,0,1));
LinearLayout v=Ui.row(this);control(v,"video","الكاميرا",video::toggle);control(v,"refresh","تبديل",video::flip);root.addView(v);
}else root.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));controls=Ui.row(this);controls.setGravity(Gravity.CENTER);control(controls,"mic","كتم",()->{muted=!muted;if(localAudio!=null)localAudio.setEnabled(!muted);Ui.toast(this,muted?"الميكروفون مكتوم":"الميكروفون شغال");});control(controls,"speaker","سبيكر",()->sound.toggle());control(controls,"bluetooth","بلوتوث",this::bluetooth);TextView output=Ui.bold(this,"اختيار مخرج الصوت",14,Ui.C_ACCENT);output.setGravity(Gravity.CENTER);Ui.pad(output,0,8,0,8);
 sound=new CallSound(this,output);output.setOnClickListener(v->{if(accepted)bluetooth();});root.addView(output);
 Ui.round(controls,Ui.C_SOFT,36);Ui.pad(controls,3,10,3,10);root.addView(controls);Ui.space(root,12);answerRow=Ui.row(this);answerRow.setGravity(Gravity.CENTER);TextView reject=Ui.button(this,"incoming".equals(mode)?"رفض":"إنهاء",()->hangup(true));Ui.round(reject,0xffc7284e,28);answerRow.addView(reject,new LinearLayout.LayoutParams(0,Ui.dp(this,58),1));if("incoming".equals(mode)){TextView yes=Ui.button(this,"رد",this::accept);Ui.round(yes,Color.rgb(53,130,101),20);LinearLayout.LayoutParams yp=new LinearLayout.LayoutParams(0,Ui.dp(this,58),1);yp.setMargins(Ui.dp(this,12),0,0,0);answerRow.addView(yes,yp);}root.addView(answerRow,new LinearLayout.LayoutParams(-1,-2));Ui.space(root,14);content=root;Ui.page(screen,root);}
 void control(LinearLayout row,String icon,String label,Runnable r){LinearLayout c=Ui.col(this);c.setGravity(Gravity.CENTER);Ui.Icon i=Ui.icon(this,icon,Ui.C_TEXT,58,null);Rose.orb(i);c.addView(i);Ui.space(c,7);c.addView(Ui.text(this,label,14,Ui.C_MUTED));c.setOnClickListener(v->{if(accepted||("outgoing".equals(mode)&&"الصوت".equals(label)))r.run();});row.addView(c,new LinearLayout.LayoutParams(0,-2,1));}
 void accept(){if(accepted||ended)return;if(video!=null&&ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=0){ActivityCompat.requestPermissions(screen,new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO},77);return;}if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=0){ActivityCompat.requestPermissions(screen,new String[]{Manifest.permission.RECORD_AUDIO},77);return;}accepted=true;if(ring!=null)ring.stop();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(9001);answerRow.removeAllViews();Ui.Icon end=Ui.icon(this,"phone",Color.WHITE,62,()->hangup(true));end.setRotation(135);end.setContentDescription("إنهاء المكالمة");Ui.round(end,0xffdf294b,34);answerRow.addView(end);status.setText("جارٍ توصيل الصوت…");startService(new Intent(this,RealtimeService.class).setAction("microphone"));startRtc();List<String>q=RealtimeService.signals.remove(callId);if(q!=null)for(String s:new ArrayList<>(q))handle(s);}
 void startRingback(){
   if("incoming".equals(mode)||ended||connected||ringback!=null)return;
   try{
      ringback=new MediaPlayer();
      ringback.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING).build());
      ringback.setDataSource(this,RealtimeService.melody(this));ringback.setLooping(true);
      ringback.setVolume(.38f,.38f);ringback.prepare();ringback.start();
   }catch(Exception e){stopRingback();}
 }
 void stopRingback(){if(ringback!=null){ringback.release();ringback=null;}}
 void startRtc(){try{AudioAttributes aa=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();if(Build.VERSION.SDK_INT>=26){focusRequest=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).setAudioAttributes(aa).build();audio.requestAudioFocus(focusRequest);}else audio.requestAudioFocus(null,AudioManager.STREAM_VOICE_CALL,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);audio.setMode(AudioManager.MODE_IN_COMMUNICATION);PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(getApplicationContext()).createInitializationOptions());PeerConnectionFactory.Builder fb=PeerConnectionFactory.builder();if(video!=null)video.configure(fb);factory=fb.createPeerConnectionFactory();MediaConstraints a=new MediaConstraints();a.optional.add(new MediaConstraints.KeyValuePair("googEchoCancellation","true"));a.optional.add(new MediaConstraints.KeyValuePair("googNoiseSuppression","true"));src=factory.createAudioSource(a);localAudio=factory.createAudioTrack("yoyo_audio",src);List<PeerConnection.IceServer>ice=new ArrayList<>();ice.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());ice.add(PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());ice.add(PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer());PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(ice);cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;cfg.continualGatheringPolicy=PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY;pc=factory.createPeerConnection(cfg,new PeerConnection.Observer(){public void onSignalingChange(PeerConnection.SignalingState s){}public void onIceConnectionChange(PeerConnection.IceConnectionState s){runOnUiThread(()->{if(s==PeerConnection.IceConnectionState.CONNECTED||s==PeerConnection.IceConnectionState.COMPLETED)onConnected();if(s==PeerConnection.IceConnectionState.FAILED||s==PeerConnection.IceConnectionState.DISCONNECTED)lostPath();});}public void onIceConnectionReceivingChange(boolean b){}public void onIceGatheringChange(PeerConnection.IceGatheringState s){}public void onIceCandidate(IceCandidate i){try{send("ice",new JSONObject().put("mid",i.sdpMid).put("mline",i.sdpMLineIndex).put("candidate",i.sdp));}catch(Exception ignored){}}public void onIceCandidatesRemoved(IceCandidate[]a){}public void onAddStream(MediaStream s){}public void onRemoveStream(MediaStream s){}public void onDataChannel(DataChannel d){}public void onRenegotiationNeeded(){}public void onAddTrack(RtpReceiver r,MediaStream[]m){try{if(r!=null&&r.track()!=null){r.track().setEnabled(true);if(video!=null&&r.track() instanceof VideoTrack){VideoTrack vt=(VideoTrack)r.track();runOnUiThread(()->video.receive(vt));}}}catch(Exception ignored){}}public void onConnectionChange(PeerConnection.PeerConnectionState s){if(s==PeerConnection.PeerConnectionState.CONNECTED)runOnUiThread(()->onConnected());
 if(s==PeerConnection.PeerConnectionState.DISCONNECTED||s==PeerConnection.PeerConnectionState.FAILED)runOnUiThread(()->lostPath());}});if(pc==null)throw new Exception("WebRTC");localAudio.setEnabled(true);pc.addTrack(localAudio,Collections.singletonList("yoyo-audio"));if(video!=null)video.attach(factory,pc);audio.setMode(AudioManager.MODE_IN_COMMUNICATION);applySpeakerPreference();if("incoming".equals(mode))acceptSdp(offerSdp);else pc.createOffer(new Obs(){public void onCreateSuccess(SessionDescription s){pc.setLocalDescription(new Obs(){public void onSetSuccess(){try{send("call_offer",new JSONObject().put("sdp",s.description));runOnUiThread(()->{if(!connected&&!peerRinging&&!remoteSet)status.setText("بانتظار وصول المكالمة…");});}catch(Exception ignored){}}},s);}},new MediaConstraints());}catch(Exception e){status.setText("تعذر تشغيل الصوت");}}
 void acceptSdp(String offer){pc.setRemoteDescription(new Obs(){public void onSetSuccess(){remoteSet=true;flush();pc.createAnswer(new Obs(){public void onCreateSuccess(SessionDescription s){pc.setLocalDescription(new Obs(){public void onSetSuccess(){try{send("call_answer",new JSONObject().put("sdp",s.description));}catch(Exception ignored){}}},s);}},new MediaConstraints());}},new SessionDescription(SessionDescription.Type.OFFER,offer));}
 void handle(String text){try{JSONObject p=new JSONObject(text);String type=p.optString("type");if(!phone.equals(p.optString("from"))||processed.contains(p.optString("id")))return;if(!callId.equals(p.optString("callId"))){if(type.equals("call_offer")&&"outgoing".equals(mode)&&!connected&&Prefs.phone(this).compareTo(phone)>0)switchToIncoming(p);return;}if(type.equals("call_hangup")){processed.add(p.optString("id"));stopRingback();hangup(false);return;}if(type.equals("call_offer")&&p.optBoolean("restart")&&accepted&&pc!=null&&"incoming".equals(mode)){
    processed.add(p.optString("id"));remoteSet=false;acceptSdp(p.getString("sdp"));return;
 }
 if(type.equals("call_ringing")&&p.optBoolean("retry")){processed.add(p.optString("id"));restartPath();return;}
 if(type.equals("call_ringing")){if(connected||remoteSet)return;processed.add(p.optString("id"));peerRinging=true;status.setText("وصلت المكالمة للطرف الثاني…");if(!connected)startRingback();return;}if(!accepted)return;processed.add(p.optString("id"));if(type.equals("ice")){IceCandidate i=new IceCandidate(p.optString("mid"),p.optInt("mline"),p.optString("candidate"));if(remoteSet)pc.addIceCandidate(i);else pending.add(i);}if(type.equals("call_answer")&&pc!=null&&pc.signalingState()==PeerConnection.SignalingState.HAVE_LOCAL_OFFER){stopRingback();if(!connected)status.setText("تم الرد — جارٍ توصيل الصوت…");pc.setRemoteDescription(new Obs(){public void onSetSuccess(){remoteSet=true;flush();runOnUiThread(()->{if(pc!=null&&pc.connectionState()==PeerConnection.PeerConnectionState.CONNECTED)onConnected();});}},new SessionDescription(SessionDescription.Type.ANSWER,p.getString("sdp")));}}catch(Exception ignored){}}

 void switchToIncoming(JSONObject p){if(video!=null||p.optString("sdp").contains("m=video")){hangup(true);return;}try{dropRtc();mode="incoming";callId=p.getString("callId");offerSdp=p.getString("sdp");accepted=false;remoteSet=false;connected=false;RealtimeService.session=this;RealtimeService.activeCall=callId;RealtimeService.activePeer=phone;RealtimeService.activeOutgoing=false;status.setText("جارٍ توصيل المكالمة…");accept();List<String>q=RealtimeService.signals.remove(callId);if(q!=null)for(String s:new ArrayList<>(q))handle(s);}catch(Exception e){status.setText("تعذر توصيل المكالمة");}}
 void dropRtc(){if(video!=null)video.close();try{if(pc!=null){pc.close();pc.dispose();pc=null;}if(localAudio!=null){localAudio.dispose();localAudio=null;}if(src!=null){src.dispose();src=null;}if(factory!=null){factory.dispose();factory=null;}}catch(Exception ignored){}pending.clear();processed.clear();remoteSet=false;}
 void flush(){for(IceCandidate i:pending)pc.addIceCandidate(i);pending.clear();}void send(String kind,JSONObject parts)throws Exception{JSONObject p=Api.base(this,phone,kind).put("callId",callId);Iterator<String>keys=parts.keys();while(keys.hasNext()){String k=keys.next();p.put(k,parts.get(k));}Api.submit(Api.callTx,()->Api.send(this,p),e->{if(e!=null&&!ended)status.setText("تعذر إرسال طلب الاتصال");});}
 boolean recovering;
 long lostAt;
 int attempts;
 final Runnable reconnect=new Runnable(){public void run(){
    if(!recovering||ended||pc==null)return;
    if(SystemClock.elapsedRealtime()-lostAt>90000){Ui.toast(CallSession.this,"تعذّر استعادة الاتصال");hangup(true);return;}
    if("outgoing".equals(mode))restartPath();
    else try{send("call_ringing",new JSONObject().put("retry",true));}catch(Exception ignored){}
    h.postDelayed(this,Math.min(24000,8000L*(++attempts)));
 }};
 void lostPath(){
    if(!accepted||ended||pc==null||recovering)return;
    recovering=true;lostAt=SystemClock.elapsedRealtime();attempts=0;
    status.setText("الاتصال ضعيف، نحاول إعادة الاتصال…");
    h.postDelayed(reconnect,3500);
 }
 long lastRestart;
 void restartPath(){
    if(ended||pc==null||!"outgoing".equals(mode)||(lastRestart!=0&&SystemClock.elapsedRealtime()-lastRestart<7000))return;
    lastRestart=SystemClock.elapsedRealtime();
    if(pc.signalingState()==PeerConnection.SignalingState.HAVE_LOCAL_OFFER){
        try{send("call_offer",new JSONObject().put("sdp",pc.getLocalDescription().description).put("restart",true));}catch(Exception ignored){}
        return;
    }
    if(pc.signalingState()!=PeerConnection.SignalingState.STABLE)return;
    MediaConstraints constraints=new MediaConstraints();
    constraints.mandatory.add(new MediaConstraints.KeyValuePair("IceRestart","true"));
    final PeerConnection peer=pc;
    peer.createOffer(new Obs(){public void onCreateSuccess(SessionDescription offer){
       if(ended||pc!=peer)return;
       peer.setLocalDescription(new Obs(){public void onSetSuccess(){
          if(ended||pc!=peer)return;
          try{send("call_offer",new JSONObject().put("sdp",offer.description).put("restart",true));}catch(Exception ignored){}
       }},offer);
    }},constraints);
 }
 void onConnected(){if(ended)return;recovering=false;h.removeCallbacks(reconnect);stopRingback();applySpeakerPreference();if(localAudio!=null)localAudio.setEnabled(!muted);if(!connected){connected=true;connectedAt=SystemClock.elapsedRealtime();h.post(tick);}status.setText("الصوت متصل ♥");}final Runnable tick=new Runnable(){public void run(){if(!connected||ended)return;if(sound!=null)sound.update();long sec=(SystemClock.elapsedRealtime()-connectedAt)/1000;timer.setText(String.format(Locale.US,"%02d:%02d",sec/60,sec%60));h.postDelayed(this,1000);}};
 void applySpeakerPreference(){if(sound!=null&&!ended)sound.begin();}
 void route(){if(sound!=null)sound.choose();}
 void bluetooth(){if(Build.VERSION.SDK_INT>=31){if(ContextCompat.checkSelfPermission(this,Manifest.permission.BLUETOOTH_CONNECT)!=0){ActivityCompat.requestPermissions(screen,new String[]{Manifest.permission.BLUETOOTH_CONNECT},78);return;}route();}else route();}
 void hangup(boolean notify){if(ended)return;ended=true;if(notify)try{send("call_hangup",new JSONObject());}catch(Exception ignored){}try{EventStore.get(this).save(this,Api.base(this,phone,"call_log").put("id",callId).put("text",connected?"مكالمة · "+((SystemClock.elapsedRealtime()-connectedAt)/1000)+" ثانية":"incoming".equals(mode)?"مكالمة واردة لم تكتمل":"مكالمة صادرة لم تكتمل"));}catch(Exception ignored){}cleanup();Api.changed(this);finish();}
 void cleanup(){
    if(RealtimeService.session==this)RealtimeService.session=null;
    try{unregisterReceiver(receiver);}catch(IllegalArgumentException ignored){}
    if(sound!=null)sound.stop();if(callId!=null)RealtimeService.cancelIncoming(this,callId);if(ring!=null)ring.stop();stopRingback();if(ringback!=null){try{ringback.release();}catch(Exception ignored){}ringback=null;}h.removeCallbacksAndMessages(null);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(9001);if(callId!=null&&callId.equals(RealtimeService.activeCall)){RealtimeService.activeCall="";RealtimeService.activePeer="";RealtimeService.activeOutgoing=false;try{startService(new Intent(this,RealtimeService.class).setAction("idle"));}catch(Exception ignored){}}if(video!=null)video.close();try{if(pc!=null){pc.close();pc.dispose();pc=null;}if(localAudio!=null){localAudio.dispose();localAudio=null;}if(src!=null){src.dispose();src=null;}if(factory!=null){factory.dispose();factory=null;}}catch(Exception ignored){}if(audio!=null){try{if(Build.VERSION.SDK_INT>=26&&focusRequest!=null)audio.abandonAudioFocusRequest(focusRequest);else audio.abandonAudioFocus(null);}catch(Exception ignored){}if(Build.VERSION.SDK_INT>=31)audio.clearCommunicationDevice();else{audio.stopBluetoothSco();audio.setBluetoothScoOn(false);}audio.setSpeakerphoneOn(oldSpeaker);audio.setMode(oldMode);}}
 public void onRequestPermissionsResult(int r,String[]p,int[]g){if(r==77){if(g.length>0&&g[0]==0&&(g.length==1||g[1]==0))accept();else hangup(true);}if(r==78){if(g.length>0&&g[0]==0)route();else Ui.toast(this,"اسمح بالاتصال بأجهزة البلوتوث من الإعدادات");}}void minimize(){
    if(!accepted&&!ended){Ui.toast(this,"ردّ أو ارفض المكالمة أولاً");return;}
    if(ended)return;
    if(video!=null&&!video.closed&&!video.paused)video.toggle();
    screen.startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP));
 }
 class Obs implements SdpObserver{public void onCreateSuccess(SessionDescription s){}public void onSetSuccess(){}public void onCreateFailure(String e){runOnUiThread(()->status.setText("تعذر تجهيز الاتصال"));}public void onSetFailure(String e){runOnUiThread(()->status.setText("تعذر تفاوض الاتصال"));}}
}
