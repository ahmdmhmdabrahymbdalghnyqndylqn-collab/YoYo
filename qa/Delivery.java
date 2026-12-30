package com.yoyo.privatechat;
import android.app.*;
import android.graphics.*;
import android.util.*;
import java.io.*;
import java.time.*;
import org.json.*;

final class Delivery {
    static boolean gone;
    static void story(MainActivity a){
        try{
            Gate.open=true;
            a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            EventStore db=EventStore.get(a);
            JSONObject peer=db.list(a,null,"story").get(0);
            try{StoryRemoval.delete(a,peer);throw new AssertionError("deleted peer story");}
            catch(SecurityException expected){}
            JSONObject mine=Api.base(a,"peer","story").put("text","أوّل وردة").put("expires",ServerTime.now()+600000);
            db.save(a,mine);
            Moments.Viewer own=new Moments.Viewer(a,java.util.Collections.singletonList(mine),"لحظاتي",true);
            own.open();
            a.getWindow().getDecorView().postDelayed(()->{
                try{
                    own.dialog.dismiss();
                    StoryRemoval.delete(a,mine);
                    if(db.exists(mine.getString("id"))||!db.exists(peer.getString("id")))throw new AssertionError("owner removal failed");
                    peer.put("status","read");
                    Moments.Viewer view=new Moments.Viewer(a,java.util.Collections.singletonList(peer),"نور",false);
                    view.open();
                    if((view.dialog.getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_SECURE)==0)throw new AssertionError("story not protected");
                    view.dialog.getWindow().getDecorView().postDelayed(()->{
                        try{
                            gone=true;StoryRemoval.reconcile(a);
                            if(db.exists(peer.optString("id"))||db.list(a,"peer","chat").isEmpty())throw new AssertionError("reconcile failed");
                            Log.i("RoseVoice","Owner removal, peer denial, protection and reconciliation passed");
                        }catch(Exception ex){throw new AssertionError(ex);}
                    },6000);
                }catch(Exception ex){throw new AssertionError(ex);}
            },5000);
        }catch(Exception e){throw new AssertionError(e);}
    }
    static Activity app;static int acknowledgements;
    static String offline(String method,String path,Object body){
        if(!gone&&path.contains("kind=eq.story&id=in.(")){
            JSONArray rows=new JSONArray();
            for(String id:EventStore.get(app).storyIds(Prefs.phone(app)))rows.put(new JSONObject(java.util.Collections.singletonMap("id",id)));
            return rows.toString();
        }
        if("PATCH".equals(method)&&path.contains("yoyo_native_events")&&((JSONObject)body).optBoolean("delivered"))acknowledgements++;
        if(path.contains("yoyo_native_profiles"))return Prefs.get(app,"contacts");
        return "[]";
    }
    static void exercise(Activity a)throws Exception{
        app=a;String alice=CryptoBox.publicKey();
        CryptoBox.ALIAS="qa-peer";
        String bob=CryptoBox.publicKey();
        if(bob.equals(alice))throw new AssertionError("key separation");
        Prefs.put(a,"contacts",new JSONArray().put(new JSONObject().put("id","peer").put("name","نور").put("public_key",bob)).toString());
        String date="2026-12-30T13:35:37.888899+00:00";
        if(!ServerTime.parse(date).equals(Instant.parse("2026-12-30T13:35:37.888899Z")))throw new AssertionError("date");
        if(ServerTime.parse("2026-12-30T15:35:37.888899+02:00").toEpochMilli()!=ServerTime.parse(date).toEpochMilli())throw new AssertionError("offset");
        Bitmap b=BitmapFactory.decodeResource(a.getResources(),R.drawable.garden);
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        Bitmap.createScaledBitmap(b,540,800,true).compress(Bitmap.CompressFormat.JPEG,89,buffer);
        String photo=Base64.encodeToString(buffer.toByteArray(),Base64.NO_WRAP);
        Gate.open=false;
        String[] events={"chat","chat","story","call_offer","ice","call_answer","call_hangup"};
        String now=Instant.now().toString().replace("Z","+00:00");
        for(int i=0;i<events.length;i++){
            Prefs.put(a,"id","peer");CryptoBox.ALIAS="qa-peer";
            String kind=events[i];
            JSONObject plain=Api.base(a,"self",kind).put("callId","sample").put("sdp","m=audio");
            if(i==0)plain.put("text","مساء الخير");
            if(i==1||i==2)plain.put("media","image").put("data",photo);
            String payload=CryptoBox.seal(a,plain,"self",alice);
            JSONObject record=new JSONObject().put("sender","peer").put("recipient","self").put("kind",kind).put("id",plain.get("id"))
              .put("created_at",i==0?date:now).put("expires_at",Instant.now().plusSeconds(3600).toString().replace("Z","+00:00")).put("payload",payload);
            Prefs.put(a,"id","self");CryptoBox.ALIAS="yoyo_device_v2";
            Api.ingest(a,record,true);
            if(i<3&&!EventStore.get(a).exists(plain.getString("id")))throw new AssertionError(kind);
            if(i==3&&!"sample".equals(RealtimeService.ringing))throw new AssertionError("call not presented");
            if(i==4||i==5){
                boolean chat=false,call=false;
                for(int attempt=0;attempt<30&&!(chat&&call);attempt++){
                android.os.SystemClock.sleep(40);
                for(android.service.notification.StatusBarNotification n:a.getSystemService(NotificationManager.class).getActiveNotifications()){
                    if(n.getId()==9001)call=true;
                    if(n.getId()=="peer".hashCode()&&"رسالة جديدة".equals(n.getNotification().extras.getString(Notification.EXTRA_TEXT)))chat=true;
                }
                }
                if(!chat||!call)throw new AssertionError("notification chat="+chat+" call="+call);
            }
        }
        if(acknowledgements!=3||EventStore.get(a).list(a,null,"story").size()!=1||!RealtimeService.ringing.isEmpty())throw new AssertionError("receipt");
        if(!photo.equals(EventStore.get(a).list(a,"peer","chat").get(1).optString("data")))throw new AssertionError("image");
        a.getSystemService(NotificationManager.class).cancelAll();
        Gate.open=true;
        Log.i("RoseVoice","Encrypted peer, dates, chat, image, story, receipts, call, ICE and notifications passed");
    }
}
