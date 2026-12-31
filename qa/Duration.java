package com.yoyo.privatechat;
import org.webrtc.*;
import org.json.JSONObject;
import android.util.Log;
import android.app.Activity;
import android.content.Intent;
import java.util.*;

final class Duration {
    static PeerConnection other;
    static CallSession host;
    static final List<IceCandidate> early=new ArrayList<>();
    static boolean ready;
    static boolean restarted;
    static void stress(VideoSession video,int step,int wait){
        if(video.closed||wait>90)throw new AssertionError("camera step "+step);
        if(video.opening){video.host.h.postDelayed(()->stress(video,step,wait+1),100);return;}
        if(video.paused||video.camera==null)throw new AssertionError("no camera at "+step);
        if(step==40){Log.i("Duration","PASS camera cycles 20");return;}
        if(step%2==0){
            String previous=video.current;video.flip();
            if(previous.equals(video.current))throw new AssertionError("flip failed");
        }else{
            video.toggle();
            if(!video.paused||video.camera!=null)throw new AssertionError("stop failed");
            video.toggle();
        }
        video.host.h.postDelayed(()->stress(video,step+1,wait),500);
    }
    static void ringTest(Activity a){
        Prefs.put(a,"refresh","simulation");Prefs.put(a,"id","self");Gate.open=true;
        android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
        h.postDelayed(()->{try{RealtimeService.incoming(a,new JSONObject().put("callId","probe").put("from","peer").put("sdp","m=audio").put("ts",ServerTime.now()));}catch(Exception e){throw new AssertionError(e);}},700);
        h.postDelayed(()->{CallSession s=RealtimeService.session;if(s!=null&&s.ring!=null&&s.ring.isPlaying()&&s.screen!=null){Log.i("Duration","PASS incoming playing");s.hangup(false);}else Log.e("Duration","Missing ringtone");},5400);
    }
    static void begin(Activity a){
        Prefs.put(a,"refresh","simulation");Prefs.put(a,"id","self");Gate.open=true;
        a.startActivity(new Intent(a,CallActivity.class).putExtra("mode","outgoing").putExtra("name","اختبار محلي").putExtra("phone","peer").putExtra("video",a.getIntent().getBooleanExtra("video",false)));
    }
    static void incoming(JSONObject data,String type){
        host.h.post(()->{
            try{
                data.put("type",type).put("from","peer").put("callId",host.callId).put("id",UUID.randomUUID().toString());
                host.handle(data.toString());
            }catch(Exception e){throw new AssertionError(e);}
        });
    }
    static class Observer implements SdpObserver{
        public void onCreateSuccess(SessionDescription s){}
        public void onSetSuccess(){}
        public void onSetFailure(String issue){Log.e("Duration",issue);}
        public void onCreateFailure(String issue){Log.e("Duration",issue);}
    }
    static void receive(CallSession a,String kind,JSONObject parts){
        host=a;a.h.post(()->{
        try{
            if(kind.equals("ice")){
                IceCandidate candidate=new IceCandidate(parts.optString("mid"),parts.optInt("mline"),parts.getString("candidate"));
                if(ready)other.addIceCandidate(candidate);else early.add(candidate);return;
            }
            if(!kind.equals("call_offer"))return;
            if(other==null){
                PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(Collections.emptyList());
                cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
                other=a.factory.createPeerConnection(cfg,new PeerConnection.Observer(){
                    public void onIceCandidate(IceCandidate i){
                        try{incoming(new JSONObject().put("mid",i.sdpMid).put("mline",i.sdpMLineIndex).put("candidate",i.sdp),"ice");}
                        catch(Exception e){throw new AssertionError(e);}
                    }
                    public void onIceConnectionChange(PeerConnection.IceConnectionState s){Log.i("Duration","peer "+s);}
                    public void onIceCandidatesRemoved(IceCandidate[] i){}
                    public void onIceGatheringChange(PeerConnection.IceGatheringState s){}
                    public void onIceConnectionReceivingChange(boolean b){}
                    public void onSignalingChange(PeerConnection.SignalingState s){}
                    public void onAddStream(MediaStream s){}
                    public void onRemoveStream(MediaStream s){}
                    public void onDataChannel(DataChannel dc){}
                    public void onRenegotiationNeeded(){}
                    public void onAddTrack(RtpReceiver r,MediaStream[] s){}
                });
                other.addTrack(a.factory.createAudioTrack("test_audio",a.src),Collections.singletonList("reply-audio"));
                if(a.video!=null){
                    a.h.postDelayed(()->stress(a.video,0,0),16000);
                    other.addTrack(a.video.local,Collections.singletonList("test-video"));
                    a.h.postDelayed(()->{if(a.video.other!=null)a.video.other.addSink(new VideoSink(){int frames;public void onFrame(VideoFrame frame){if(++frames==3)Log.i("Duration","PASS remote frames "+frame.getBuffer().getWidth());}});},4000);
                    a.h.postDelayed(()->{if(a.connected&&a.video.other!=null&&a.video.stage.isShown()&&a.video.stage.getHeight()>Ui.dp(a,350)&&a.video.dock.isShown()){a.video.swap();if(!a.video.large)throw new AssertionError();a.h.postDelayed(()->{a.video.swap();if(!a.video.large)Log.i("Duration","PASS video switch");},4200);}},10000);
                }
                a.h.postDelayed(()->{
                    if(a.connected&&!a.ended){a.lastRestart=0;a.restartPath();}
                },45000);
                if(a.video==null)a.h.postDelayed(()->a.screen.recreate(),15000);
                for(int at:new int[]{30000,80000,140000})a.h.postDelayed(()->{
                    android.os.PowerManager power=(android.os.PowerManager)a.getSystemService("power");
                    a.pc.getStats(stats->{
                        for(RTCStats stat:stats.getStatsMap().values())if(stat.getType().equals("inbound-rtp"))
                            Log.i("Duration","at "+at+" interactive "+power.isInteractive()+" received "+stat.getMembers().get("packetsReceived"));
                    });
                },at);
                a.h.postDelayed(()->{
                    if(!a.ended&&a.connected&&restarted&&a.pc.connectionState()==PeerConnection.PeerConnectionState.CONNECTED){
                        long seconds=(android.os.SystemClock.elapsedRealtime()-a.connectedAt)/1000;
                        if(seconds>180)Log.i("Duration","PASS connected after "+seconds+" seconds including ICE restart");
                    }
                    a.pc.getStats(stats->{
                        for(RTCStats stat:stats.getStatsMap().values())if(stat.getType().equals("inbound-rtp"))
                            Log.i("Duration","Inbound packets "+stat.getMembers().get("packetsReceived"));
                    });
                },200000);
            }
            ready=false;
            other.setRemoteDescription(new Observer(){
                public void onSetSuccess(){
                    a.h.post(()->{ready=true;for(IceCandidate ice:early)other.addIceCandidate(ice);early.clear();});
                    other.createAnswer(new Observer(){
                        public void onCreateSuccess(SessionDescription answer){
                            other.setLocalDescription(new Observer(){
                                public void onSetSuccess(){
                                    try{if(parts.optBoolean("restart"))restarted=true;
                                        incoming(new JSONObject().put("sdp",answer.description),"call_answer");}
                                    catch(Exception e){throw new AssertionError(e);}
                                }
                            },answer);
                        }
                    },new MediaConstraints());
                }
            },new SessionDescription(SessionDescription.Type.OFFER,parts.getString("sdp")));
        }catch(Exception e){throw new AssertionError(e);}
        });
    }
}
