package com.yoyo.privatechat;
import android.view.*;
import android.widget.*;
import org.webrtc.*;

final class VideoSession {
    final CallActivity host;
    final FrameLayout stage;
    final SurfaceViewRenderer remote, preview;
    EglBase egl;
    CameraVideoCapturer camera;
    SurfaceTextureHelper helper;
    VideoSource source;
    VideoTrack local, other;
    boolean paused,closed;
    VideoSession(CallActivity a){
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
        camera.startCapture(1280,720,24);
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
        if(local==null)return;
        try{
            paused=!paused;
            local.setEnabled(!paused);
            if(paused){camera.stopCapture();preview.clearImage();}
            else camera.startCapture(1280,720,24);
            host.status.setText(paused?"الكاميرا متوقفة":"الكاميرا تعمل");
        }catch(Exception ex){host.hangup(true);}
    }
    void close(){
        if(closed)return;
        closed=true;
        if(other!=null)other.removeSink(remote);
        if(local!=null)local.removeSink(preview);
        if(camera!=null){try{camera.stopCapture();}catch(Exception ignored){}camera.dispose();}
        if(local!=null)local.dispose();
        if(source!=null)source.dispose();
        if(helper!=null)helper.dispose();
        if(egl!=null){preview.release();remote.release();egl.release();}
    }
}
