package com.yoyo.privatechat;
import android.app.*;import android.content.*;import android.content.pm.ServiceInfo;import android.media.*;import android.os.*;import androidx.core.app.NotificationCompat;import androidx.core.content.ContextCompat;import okhttp3.*;import org.json.*;import java.util.*;
public class RealtimeService extends Service{
 static CallSession session;
 public static final String ACTION_EVENT="com.yoyo.privatechat.EVENT",EXTRA_JSON="json";public static volatile boolean connected=false;public static volatile String openChat="",activeCall="",activePeer="";public static volatile boolean activeOutgoing=false;
 static volatile String ringing="";
 static android.net.Uri melody(Context c){return android.net.Uri.parse("android.resource://"+c.getPackageName()+"/raw/yoyo_ring");}
 static void cancelIncoming(Context c,String cid){
    confirmed.remove(cid);if(cid.equals(ringing)){ringing="";((NotificationManager)c.getSystemService(NOTIFICATION_SERVICE)).cancel(9001);}
    signals.remove(cid);
 }
 static final Set<String>offers=Collections.synchronizedSet(new HashSet<>());static final Map<String,List<String>>signals=new java.util.concurrent.ConcurrentHashMap<>();Handler h=new Handler(Looper.getMainLooper());WebSocket ws;boolean stopping=false;int ref=1,ticks=0;
 static RealtimeService live;
 void projection(boolean on){
   if(Build.VERSION.SDK_INT>=29){
     int mask=Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING:0;
     if(Build.VERSION.SDK_INT>=30)mask|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
     if(on)mask|=ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
     startForeground(10,notice("YOYO"),mask);
   }
 }
 public void onCreate(){super.onCreate();live=this;channels(this);Notification n=notice("جاري الاتصال…");if(Build.VERSION.SDK_INT>=29)startForeground(10,n,Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING:0);else startForeground(10,n);connect();h.post(signalLoop);h.postDelayed(pulse,25000);h.postDelayed(fallbackSync,2500);}
 Notification notice(String s){PendingIntent p=PendingIntent.getActivity(this,activeCall.isEmpty()?1:11,activeCall.isEmpty()?new Intent(this,MainActivity.class):LiveCall.intent(this),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);NotificationCompat.Builder builder=new NotificationCompat.Builder(this,"yoyo_connection_v2").setSmallIcon(R.drawable.ic_heart).setContentTitle("يويو").setContentText(activeCall.isEmpty()?s:"اضغط للعودة إلى المكالمة").setOngoing(true).setContentIntent(p).setSilent(true);
 if(!activeCall.isEmpty())builder.addAction(0,"إنهاء المكالمة",PendingIntent.getService(this,12,new Intent(this,RealtimeService.class).setAction("end").putExtra("id",activeCall),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
 return builder.build();}
 void state(boolean v){connected=v;Api.changed(this);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(10,notice(v?"جاهز لاستقبال رسائلك ومكالماتك":"الاتصال مقطوع — جارٍ إعادة المحاولة"));}
 void connect(){if(stopping||!Prefs.hasProfile(this))return;Api.job(()->{Api.refresh(this);Api.contacts(this);},e->{if(stopping)return;if(e!=null){state(false);h.postDelayed(this::connect,8000);return;}if(ws!=null)ws.cancel();ws=Api.HTTP.newWebSocket(new Request.Builder().url(Api.BASE.replace("https://","wss://")+"/realtime/v1/websocket?apikey="+Api.KEY+"&vsn=1.0.0").build(),new WebSocketListener(){public void onOpen(WebSocket s,Response r){try{JSONArray changes=new JSONArray().put(new JSONObject().put("event","*").put("schema","public").put("table","yoyo_native_events"));JSONObject config=new JSONObject().put("broadcast",new JSONObject().put("self",false)).put("presence",new JSONObject().put("key",Prefs.phone(RealtimeService.this))).put("postgres_changes",changes);send("realtime:yoyo-native","phx_join",new JSONObject().put("config",config).put("access_token",Prefs.get(RealtimeService.this,"token")));}catch(Exception ex){s.cancel();}}
 public void onMessage(WebSocket s,String text){if(s!=ws||stopping)return;try{JSONObject o=new JSONObject(text);String event=o.optString("event");if(event.equals("phx_reply")&&o.optString("topic").equals("realtime:yoyo-native")){if(o.getJSONObject("payload").optString("status").equals("ok")){if(connected)return;h.post(()->state(true));Api.job(()->Api.sync(RealtimeService.this,false),err->{});}else s.cancel();}if(event.equals("postgres_changes")){JSONObject record=o.getJSONObject("payload").getJSONObject("data").optJSONObject("record");if(record!=null)Api.submit(record.optString("kind").startsWith("call_")||record.optString("kind").equals("ice")?Api.callRx:Api.pool,()->Api.realtimeRecord(RealtimeService.this,record),err->{if(err!=null)Api.job(()->Api.sync(RealtimeService.this,false),x->{});});}}catch(Exception ignored){}}
 public void onFailure(WebSocket s,Throwable t,Response r){if(ws!=s)return;h.post(()->{state(false);if(!stopping)h.postDelayed(RealtimeService.this::connect,5000);});}public void onClosed(WebSocket s,int c,String r){onFailure(s,new Exception("closed"),null);}});});}
 synchronized void send(String topic,String event,JSONObject payload)throws Exception{if(ws!=null)ws.send(new JSONObject().put("topic",topic).put("event",event).put("payload",payload).put("ref",String.valueOf(ref++)).toString());}
 final Runnable pulse=new Runnable(){public void run(){if(stopping)return;try{send("phoenix","heartbeat",new JSONObject());}catch(Exception ignored){}if(++ticks%2==0)Api.job(()->{Api.refresh(RealtimeService.this);send("realtime:yoyo-native","access_token",new JSONObject().put("access_token",Prefs.get(RealtimeService.this,"token")));Api.sync(RealtimeService.this,false);},e->{});h.postDelayed(this,25000);}};
 final Runnable signalLoop=new Runnable(){
   public void run(){
     if(stopping||!Prefs.hasProfile(RealtimeService.this))return;
     Api.submit(Api.callRx,()->Api.syncSignals(RealtimeService.this),err->{
       if(!stopping)h.postDelayed(this,activeCall.isEmpty()?3000:1100);
     });
   }
 };
 int cycles;
 final Runnable fallbackSync=new Runnable(){
    public void run(){
      if(stopping||!Prefs.hasProfile(RealtimeService.this))return;
      Api.job(()->{
          Context c=RealtimeService.this;Api.outgoing(()->ThreadKit.retry(c),e->{});

          try{Api.syncPendingIncoming(c,true);}catch(Exception ex){Api.report(c,"inbox",ex,"");}
          if(++cycles%2==1){
              try{Api.pendingStories(c);}catch(Exception ex){Api.report(c,"stories",ex,"");}
              try{Api.syncOwnStatuses(c);}catch(Exception ex){Api.report(c,"statuses",ex,"");}
          }
      },err->{if(!stopping)h.postDelayed(this,activeCall.isEmpty()?3500:1300);});
    }
 };
 public static void channels(Context c){if(Build.VERSION.SDK_INT<26)return;NotificationManager n=(NotificationManager)c.getSystemService(NOTIFICATION_SERVICE);NotificationChannel service=new NotificationChannel("yoyo_connection_v2","اتصال يويو",NotificationManager.IMPORTANCE_LOW);service.setSound(null,null);n.createNotificationChannel(service);NotificationChannel message=new NotificationChannel("yoyo_messages_v4","الرسائل",NotificationManager.IMPORTANCE_HIGH);message.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);message.enableVibration(true);message.setVibrationPattern(new long[]{0,180,100,180});message.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());n.createNotificationChannel(message);NotificationChannel call=new NotificationChannel("yoyo_calls_pearl","المكالمات",NotificationManager.IMPORTANCE_HIGH);call.enableVibration(true);call.setSound(melody(c),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());n.createNotificationChannel(call);}
 public static void message(Context c,JSONObject p){if(p.has("op")||Prefs.sp(c).getLong("mute"+p.optString("from"),0)>System.currentTimeMillis())return;if(Gate.open&&openChat.equals(p.optString("from")))return;channels(c);String from=p.optString("from"),name=EventStore.contact(c,from).optString("name","YOYO");PendingIntent pi=PendingIntent.getActivity(c,from.hashCode(),new Intent(c,ChatActivity.class).putExtra("phone",from).putExtra("name",name),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification publicVersion=new NotificationCompat.Builder(c,"yoyo_messages_v4").setSmallIcon(R.drawable.ic_heart).setContentTitle("يويو").setContentText("رسالة جديدة").setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).build();Notification n=new NotificationCompat.Builder(c,"yoyo_messages_v4").setSmallIcon(R.drawable.ic_heart).setContentTitle("يويو").setContentText("رسالة جديدة").setContentIntent(pi).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion).setPriority(1).build();((NotificationManager)c.getSystemService(NOTIFICATION_SERVICE)).notify(from.hashCode(),n);}
 public static void incoming(Context c,JSONObject p){String call=p.optString("callId");if(ServerTime.now()-p.optLong("ts")>60000||!offers.add(call))return;if(!activeCall.isEmpty()){if(activeOutgoing&&activePeer.equals(p.optString("from"))&&Prefs.phone(c).compareTo(p.optString("from"))>0)return;Api.job(()->Api.send(c,Api.base(c,p.optString("from"),"call_hangup").put("callId",call)),e->{});return;}try{JSONObject log=Api.base(c,p.optString("from"),"call_log").put("id",call).put("text","مكالمة فائتة");EventStore.get(c).save(c,log);Api.changed(c);}catch(Exception ignored){}channels(c);String name=EventStore.contact(c,p.optString("from")).optString("name","YOYO");Intent i=new Intent(c,CallActivity.class).putExtra("mode","incoming").putExtra("phone",p.optString("from")).putExtra("name",name).putExtra("callId",call).putExtra("sdp",p.optString("sdp")).putExtra("offeredAt",p.optLong("ts")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);PendingIntent open=PendingIntent.getActivity(c,call.hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);PendingIntent yes=PendingIntent.getActivity(c,(call+"answer").hashCode(),new Intent(i).putExtra("answer",true),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);PendingIntent no=PendingIntent.getService(c,(call+"no").hashCode(),new Intent(c,RealtimeService.class).setAction("reject").putExtra("peer",p.optString("from")).putExtra("callId",call),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);ringing=call;Notification n=new NotificationCompat.Builder(c,"yoyo_calls_pearl").setSound(melody(c)).setSmallIcon(R.drawable.ic_heart).setContentTitle(Prefs.get(c,"hide").equals("1")?"يويو":name).setContentText(p.optString("sdp").contains("m=video")?"مكالمة فيديو واردة":"مكالمة صوتية واردة").setCategory(NotificationCompat.CATEGORY_CALL).setPriority(2).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setContentIntent(open).setFullScreenIntent(open,true).setOngoing(true).setTimeoutAfter(60000).addAction(0,"رد",yes).addAction(0,"رفض",no).build();n.flags|=Notification.FLAG_INSISTENT;
 Context app=c.getApplicationContext();
 Handler main=new Handler(Looper.getMainLooper());
 Runnable fallback=()->{
   if(!call.equals(ringing)||!activeCall.isEmpty())return;
   NotificationManager manager=(NotificationManager)app.getSystemService(NOTIFICATION_SERVICE);
   if(!androidx.core.app.NotificationManagerCompat.from(app).areNotificationsEnabled())return;
   if(Build.VERSION.SDK_INT>=26&&manager.getNotificationChannel("yoyo_calls_pearl").getImportance()==0)return;
   try{
     manager.notify(9001,n);
     main.postDelayed(()->{
        if(!call.equals(ringing))return;
        for(android.service.notification.StatusBarNotification item:manager.getActiveNotifications()){
            if(item.getId()==9001&&n.when==item.getNotification().when)acknowledge(app,p.optString("from"),call);
        }
     },350);
   }catch(SecurityException ignored){}
 };
 if(Gate.active>0&&Gate.open){
    try{c.startActivity(i);}catch(RuntimeException ignored){}
    main.postDelayed(fallback,700);
 }else fallback.run();
 main.postDelayed(()->{if(call.equals(ringing)&&!call.equals(activeCall))cancelIncoming(app,call);},60000);
 }
 static final Set<String> confirmed=Collections.synchronizedSet(new HashSet<>());
 static void acknowledge(Context c,String peer,String id){
   if(!confirmed.add(id))return;
   Context app=c.getApplicationContext();
   Api.submit(Api.callTx,()->{
     if(id.equals(ringing)||id.equals(activeCall))
        Api.send(app,Api.base(app,peer,"call_ringing").put("callId",id));
   },err->{if(err!=null)confirmed.remove(id);});
 }
 PowerManager.WakeLock callLock;
 void releaseLock(){
   if(callLock!=null&&callLock.isHeld())callLock.release();
   callLock=null;
 }
 public int onStartCommand(Intent i,int f,int start){
 if(i!=null&&"end".equals(i.getAction())&&session!=null&&activeCall.equals(i.getStringExtra("id")))session.hangup(true);
 if(Prefs.hasProfile(this)&&(!connected||ws==null))h.post(this::connect);if(i!=null&&"idle".equals(i.getAction())&&activeCall.isEmpty()){
    releaseLock();
    if(Build.VERSION.SDK_INT>=30)startForeground(10,notice("اتصال يويو"),Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING:0);
    state(connected);
 }
 if(i!=null&&"microphone".equals(i.getAction())&&!activeCall.isEmpty()){
    if(callLock==null)callLock=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"YOYO:activeCall");
    callLock.setReferenceCounted(false);callLock.acquire(6L*60*60*1000);
 }if(i!=null&&"reject".equals(i.getAction())){String peer=i.getStringExtra("peer"),id=i.getStringExtra("callId");cancelIncoming(this,id);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(9001);Api.job(()->Api.send(this,Api.base(this,peer,"call_hangup").put("callId",id)),e->{});}if(i!=null&&"microphone".equals(i.getAction())&&!activeCall.isEmpty()){
    Notification n=notice("مكالمة يويو");
    try{
        if(Build.VERSION.SDK_INT>=30)startForeground(10,n,(Build.VERSION.SDK_INT>=34?ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING:0)|ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(10,n);
    }catch(RuntimeException e){Ui.toast(this,"تعذر تشغيل الميكروفون بالخلفية، أبقِ التطبيق مفتوحًا");}
 }return START_STICKY;}
 public void onDestroy(){live=null;releaseLock();stopping=true;connected=false;h.removeCallbacksAndMessages(null);if(ws!=null)ws.cancel();super.onDestroy();}public IBinder onBind(Intent i){return null;}public static void start(Context c){try{ContextCompat.startForegroundService(c,new Intent(c,RealtimeService.class));}catch(Exception ignored){try{c.startService(new Intent(c,RealtimeService.class));}catch(Exception ignored2){}}}
}
