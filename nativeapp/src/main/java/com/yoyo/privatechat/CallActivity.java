package com.yoyo.privatechat;
import android.content.Intent;
import android.os.Bundle;
import android.os.Build;
import android.view.WindowManager;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.OnBackPressedCallback;

public class CallActivity extends AppCompatActivity {
    CallSession call;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true);}else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){if(call!=null)call.minimize();}
        });
        call=RealtimeService.session;
        if(call!=null&&!call.ended){
            call.attach(this);
            handleAnswer(getIntent());
        }else if(state!=null){finish();}
        else {call=new CallSession(this);call.start();}
    }
    void handleAnswer(Intent i){
        if(i.getBooleanExtra("answer",false)&&call.callId.equals(i.getStringExtra("callId")))call.accept();
    }
    @Override protected void onResume(){
        super.onResume();
        if(call!=null&&!call.ended&&!call.accepted&&"incoming".equals(call.mode))
            RealtimeService.acknowledge(this,call.phone,call.callId);
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);
        if(call!=null&&!call.ended)handleAnswer(i);
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
        super.onRequestPermissionsResult(r,p,g);
        if(call!=null&&!call.ended&&call.screen==this)call.onRequestPermissionsResult(r,p,g);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==491&&result==RESULT_OK&&data!=null&&call!=null&&!call.ended&&call.video!=null)call.video.share(data);
    }
    @Override protected void onStop(){
        if(call!=null&&call.screen==this&&call.video!=null&&!call.video.closed&&!call.video.paused)call.video.toggle();
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(call!=null)call.detach(this);
        super.onDestroy();
    }
}
