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
        CameraEnumerator e=Camera2Enumerator.isSupported(host)?new Camera2Enumerator(host):new Camera1Enumerator(true);
        for(String id:e.getDeviceNames())if(e.isFrontFacing(id)){camera=e.createCapturer(id,null);if(camera!=null)break;}
        if(camera==null)throw new Exception("الكاميرا الأمامية غير متوفرة");
        source=factory.createVideoSource(false);
        helper=SurfaceTextureHelper.create("RoseCamera",egl.getEglBaseContext());
        camera.initialize(helper,host,source.getCapturerObserver());
        local=factory.createVideoTrack("rose_video",source);local.addSink(preview);
        pc.addTrack(local,java.util.Collections.singletonList("yoyo-audio"));
        camera.startCapture(1280,720,24);full();
    }
    void receive(VideoTrack track){
        if(closed)return;
        other=track;track.addSink(remote);
    }
    void flip(){
        if(camera!=null&&!paused)camera.switchCamera(new CameraVideoCapturer.CameraSwitchHandler(){
            public void onCameraSwitchDone(boolean front){host.runOnUiThread(()->preview.setMirror(front));}
            public void onCameraSwitchError(String message){host.runOnUiThread(()->Ui.toast(host,"تعذر تبديل الكاميرا"));}
        });
    }
    void toggle(){
        if(local==null||share!=null)return;
        try{
            paused=!paused;
            local.setEnabled(!paused);
            if(paused){if(large)swap();camera.stopCapture();preview.clearImage();}
            else camera.startCapture(1280,720,24);
            host.status.setText(paused?"الكاميرا متوقفة":"الكاميرا تعمل");
        }catch(Exception ex){host.hangup(true);}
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
            share=new ScreenCapturerAndroid(data,new android.media.projection.MediaProjection.Callback(){
                public void onStop(){host.runOnUiThread(()->stopShare());}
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
            preview.clearImage();preview.setMirror(true);
        }
        if(shareHelper!=null){shareHelper.dispose();shareHelper=null;}
        if(shareButton!=null)shareButton.setText("مشاركة الشاشة");
        if(RealtimeService.live!=null)try{RealtimeService.live.projection(false);}catch(Exception ignored){}
    }
    void swap(){
        if(other==null||closed||share!=null)return;
        local.removeSink(large?remote:preview);other.removeSink(large?preview:remote);
        large=!large;
        remote.setMirror(large);preview.setMirror(!large);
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
                 case "video":if(share!=null)stopShare();toggle();break;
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
        if(camera!=null){try{camera.stopCapture();}catch(Exception ignored){}camera.dispose();}
        if(local!=null)local.dispose();
        if(source!=null)source.dispose();
        if(helper!=null)helper.dispose();
        if(egl!=null){preview.release();remote.release();egl.release();}
    }
}
