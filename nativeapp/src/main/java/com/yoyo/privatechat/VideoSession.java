package com.yoyo.privatechat;
import android.view.*;
import android.widget.*;
import org.webrtc.*;

final class VideoSession {
    final CallSession host;
    final FrameLayout stage;
    final SurfaceViewRenderer remote, preview;
    EglBase egl;
    CameraVideoCapturer camera;
    SurfaceTextureHelper helper;
    VideoSource source;
    VideoTrack local, other;
    boolean paused,closed;
    VideoSession(CallSession a){
        host=a;stage=new FrameLayout(a);
        remote=new SurfaceViewRenderer(a);preview=new SurfaceViewRenderer(a);
        stage.addView(remote,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(preview,new FrameLayout.LayoutParams(Ui.dp(a,84),Ui.dp(a,110),Gravity.END|Gravity.TOP));
        preview.setZOrderMediaOverlay(true);preview.setMirror(true);
        remote.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT);
        stage.setVisibility(View.GONE);
    }
    PeerConnectionFactory.Builder configure(PeerConnectionFactory.Builder b){
        egl=EglBase.create();
        remote.init(egl.getEglBaseContext(),null);
        preview.init(egl.getEglBaseContext(),null);
        stage.setVisibility(View.VISIBLE);
        return b.setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()));
    }
    void attach(PeerConnectionFactory factory,PeerConnection pc)throws Exception{
        devices=Camera2Enumerator.isSupported(host)?new Camera2Enumerator(host):new Camera1Enumerator(true);
        for(String id:devices.getDeviceNames()){
            if(devices.isFrontFacing(id)&&frontId==null)frontId=id;
            if(devices.isBackFacing(id)&&backId==null)backId=id;
        }
        if(frontId==null)frontId=backId;
        source=factory.createVideoSource(false);
        helper=SurfaceTextureHelper.create("RoseCamera",egl.getEglBaseContext());

        local=factory.createVideoTrack("rose_video",source);local.addSink(preview);
        pc.addTrack(local,java.util.Collections.singletonList("yoyo-audio"));
        full();startCamera(frontId);
    }
    void receive(VideoTrack track){
        if(closed)return;
        other=track;track.addSink(remote);
    }
    CameraEnumerator devices;
    String frontId,backId,current;
    boolean opening,front=true;
    int generation;
    // Each capture owns a generation. Late callbacks from a retired device
    // must never change the mirror, enable video or stop a newer camera.
    void mirrors(){
        preview.setMirror(!large&&front&&share==null);
        remote.setMirror(large&&front);
    }
    void failed(int token){
        if(closed||token!=generation)return;
        pauseCamera();
        Ui.toast(host,"تعذّر تشغيل الكاميرا. اضغط زر الفيديو للمحاولة مرة أخرى");
    }
    void startCamera(String id){
        if(closed||share!=null||camera!=null)return;
        final int token=++generation;
        opening=true;paused=false;
        try{
            if(id==null)throw new IllegalStateException();
            current=id;front=devices.isFrontFacing(id);mirrors();
            camera=devices.createCapturer(id,new CameraVideoCapturer.CameraEventsHandler(){
                public void onCameraError(String reason){host.runOnUiThread(()->failed(token));}
                public void onCameraDisconnected(){onCameraError("");}
                public void onCameraFreezed(String reason){onCameraError(reason);}
                public void onCameraOpening(String name){}
                public void onCameraClosed(){}
                public void onFirstFrameAvailable(){
                    host.runOnUiThread(()->{
                        if(closed||token!=generation)return;
                        opening=false;host.status.setText("الكاميرا تعمل");
                    });
                }
            });
            camera.initialize(helper,host,source.getCapturerObserver());
            local.setEnabled(true);
            camera.startCapture(1280,720,24);
            host.h.postDelayed(()->{if(opening&&token==generation)failed(token);},8500);
        }catch(Exception e){failed(token);}
    }
    void releaseCamera(){
        ++generation;opening=false;
        CameraVideoCapturer old=camera;camera=null;
        if(old==null)return;
        try{old.stopCapture();}catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(RuntimeException ignored){}
        try{old.dispose();}catch(RuntimeException ignored){}
    }
    void pauseCamera(){
        if(large)swap();
        paused=true;local.setEnabled(false);
        releaseCamera();preview.clearImage();
        host.status.setText("الكاميرا متوقفة");
    }
    void flip(){
        if(closed||paused||opening||share!=null||camera==null)return;
        String next=front?backId:frontId;
        if(next==null||next.equals(current)){Ui.toast(host,"لا توجد كاميرا أخرى");return;}
        releaseCamera();startCamera(next);
    }
    void toggle(){
        if(closed||local==null||share!=null)return;
        if(paused)startCamera(current==null?frontId:current);
        else pauseCamera();
    }
    ScreenCapturerAndroid share;
    SurfaceTextureHelper shareHelper;
    boolean large;
    LinearLayout dock;
    TextView shareButton;
    void request(){
        if(share!=null){stopShare();return;}
        if(host.screen==null)return;
        android.media.projection.MediaProjectionManager m=host.getSystemService(android.media.projection.MediaProjectionManager.class);
        host.screen.startActivityForResult(m.createScreenCaptureIntent(),491);
    }
    void share(android.content.Intent data){
        if(closed||share!=null||host.screen==null||RealtimeService.live==null)return;
        try{
            RealtimeService.live.projection(true);
            if(large)swap();if(!paused)toggle();
            if(closed)return;
            shareHelper=SurfaceTextureHelper.create("Display",egl.getEglBaseContext());
            final SurfaceTextureHelper owner=shareHelper;
            share=new ScreenCapturerAndroid(data,new android.media.projection.MediaProjection.Callback(){
                public void onStop(){host.runOnUiThread(()->{if(shareHelper==owner)stopShare();});}
            });
            share.initialize(shareHelper,host,source.getCapturerObserver());
            share.startCapture(720,1280,15);
            local.setEnabled(true);preview.setMirror(false);shareButton.setText("إيقاف المشاركة");
        }catch(Exception e){stopShare();Ui.toast(host,"تعذّرت مشاركة الشاشة");}
    }
    void stopShare(){
        ScreenCapturerAndroid old=share;share=null;
        if(old!=null){
            local.setEnabled(false);
            try{old.stopCapture();old.dispose();}catch(Exception ignored){}
            preview.clearImage();mirrors();
        }
        if(shareHelper!=null){shareHelper.dispose();shareHelper=null;}
        if(shareButton!=null)shareButton.setText("مشاركة الشاشة");
        if(RealtimeService.live!=null)try{RealtimeService.live.projection(false);}catch(Exception ignored){}
    }
    void swap(){
        if(other==null||closed||share!=null||paused)return;
        local.removeSink(large?remote:preview);other.removeSink(large?preview:remote);
        large=!large;
        mirrors();
        local.addSink(large?remote:preview);other.addSink(large?preview:remote);
    }
    void full(){
        if(host.screen==null)return;
        FrameLayout.LayoutParams pip=new FrameLayout.LayoutParams(Ui.dp(host,102),Ui.dp(host,144),Gravity.TOP|Gravity.RIGHT);
        pip.setMargins(0,Ui.dp(host,22),Ui.dp(host,14),0);preview.setLayoutParams(pip);
        remote.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL);
        dock=Ui.col(host);Rose.glass(dock,false,30);Ui.pad(dock,6,5,6,6);
        LinearLayout line=Ui.row(host);line.setGravity(Gravity.CENTER);
        shareButton=Ui.bold(host,"مشاركة الشاشة",14,Ui.C_TEXT);shareButton.setGravity(Gravity.CENTER);
        shareButton.setOnClickListener(v->request());Ui.pad(shareButton,4,10,4,10);dock.addView(shareButton);
        dock.addView(line);
        for(String k:new String[]{"mic","video","refresh","speaker","bluetooth","phone"}){
            Ui.Icon b=Ui.icon(host,k,k.equals("phone")?android.graphics.Color.WHITE:Ui.C_TEXT,46,()->{
                switch(k){
                 case "mic":host.muted=!host.muted;host.localAudio.setEnabled(!host.muted);Ui.toast(host,host.muted?"تم الكتم":"الميكروفون يعمل");break;
                 case "video":if(share!=null)stopShare();else if(!opening)toggle();break;
                 case "refresh":flip();break;
                 case "speaker":host.sound.toggle();break;
                 case "bluetooth":host.bluetooth();break;
                 default:host.hangup(true);
                }
            });
            b.setContentDescription(k);Ui.round(b,k.equals("phone")?0xffe42b49:Ui.C_SOFT,30);
            if(k.equals("phone"))b.setRotation(135);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,Ui.dp(host,48),1);lp.setMargins(4,0,4,0);line.addView(b,lp);
        }
        FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);int gap=Ui.dp(host,12);bp.setMargins(gap,0,gap,gap);stage.addView(dock,bp);
        TextView mini=Ui.bold(host,"  ⌄  تصغير  ",16,Ui.C_TEXT);Rose.glass(mini,false,22);mini.setGravity(Gravity.CENTER);mini.setOnClickListener(v->host.minimize());
        stage.addView(mini,new FrameLayout.LayoutParams(-2,Ui.dp(host,48),Gravity.TOP|Gravity.LEFT));
        for(View target:new View[]{preview,remote}){
            GestureDetector detector=new GestureDetector(host,new GestureDetector.SimpleOnGestureListener(){
                public boolean onDown(MotionEvent e){return true;}
                public boolean onDoubleTap(MotionEvent e){swap();return true;}
                public boolean onSingleTapConfirmed(MotionEvent e){dock.setVisibility(dock.isShown()?View.GONE:View.VISIBLE);return true;}
                public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
                    if(target==preview){
                        preview.setX(Math.max(0,Math.min(stage.getWidth()-preview.getWidth(),preview.getX()-dx)));
                        preview.setY(Math.max(0,Math.min(stage.getHeight()-preview.getHeight(),preview.getY()-dy)));
                    }
                    return true;
                }
            });
            target.setOnTouchListener((v,e)->detector.onTouchEvent(e));
        }
        ((ViewGroup)stage.getParent()).removeView(stage);
        ((ViewGroup)host.timer.getParent()).removeView(host.timer);
        Ui.round(host.timer,0x80000000,15);host.timer.setTextColor(android.graphics.Color.WHITE);Ui.pad(host.timer,12,5,12,5);
        stage.addView(host.timer,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        stage.setLayoutParams(new FrameLayout.LayoutParams(-1,-1));
        FrameLayout window=new FrameLayout(host.screen);
        window.addView(stage,new FrameLayout.LayoutParams(-1,-1));
        stage.setVisibility(View.VISIBLE);
        host.content=window;Ui.page(host.screen,window);
        window.requestLayout();
    }
    void close(){
        if(closed)return;
        closed=true;if(share!=null)stopShare();
        if(other!=null)other.removeSink(large?preview:remote);
        if(local!=null)local.removeSink(large?remote:preview);
        releaseCamera();
        if(local!=null)local.dispose();
        if(source!=null)source.dispose();
        if(helper!=null)helper.dispose();
        if(egl!=null){preview.release();remote.release();egl.release();}
    }
}
