package com.yoyo.privatechat;
import android.media.*;
import android.os.Build;
import android.widget.TextView;
import java.util.*;
import static android.media.AudioDeviceInfo.*;

final class CallSound {
    final CallSession host;
    final AudioManager audio;
    final TextView display;
    int wanted=TYPE_BUILTIN_EARPIECE;
    int selectedId=-1;
    boolean attached;
    CallSound(CallSession a,TextView label){host=a;audio=a.audio;display=label;}
    static boolean wireless(int type){
        return type==TYPE_BLUETOOTH_SCO||type==TYPE_BLE_HEADSET||type==TYPE_HEARING_AID||type==TYPE_BLE_SPEAKER;
    }
    static String label(int type){
        if(type==TYPE_BUILTIN_SPEAKER)return "السبيكر";
        if(type==TYPE_BUILTIN_EARPIECE)return "سماعة الهاتف";
        if(wireless(type))return "بلوتوث";
        return "سماعة خارجية";
    }
    final AudioDeviceCallback devices=new AudioDeviceCallback(){
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed){
            if(!attached||!wireless(wanted))return;
            for(AudioDeviceInfo d:removed)if(d.getId()==selectedId||(selectedId<0&&wireless(d.getType()))){
                select(TYPE_BUILTIN_EARPIECE,-1);return;
            }
        }
    };
    int current(){
        if(Build.VERSION.SDK_INT>=31){
            AudioDeviceInfo d=audio.getCommunicationDevice();
            if(d!=null)return d.getType();
        }
        return audio.isSpeakerphoneOn()?TYPE_BUILTIN_SPEAKER:audio.isBluetoothScoOn()?TYPE_BLUETOOTH_SCO:TYPE_BUILTIN_EARPIECE;
    }
    void update(){
        try{display.setText("الصوت  ·  "+label(current()));}catch(RuntimeException ignored){}
    }
    void begin(){
        if(!attached){
            attached=true;audio.registerAudioDeviceCallback(devices,host.h);
            int start=current();
            if(wireless(start)||start==TYPE_WIRED_HEADSET||start==TYPE_USB_HEADSET)wanted=start;
        }
        select(wanted,selectedId);
    }
    void toggle(){select(current()==TYPE_BUILTIN_SPEAKER?TYPE_BUILTIN_EARPIECE:TYPE_BUILTIN_SPEAKER,-1);}
    void select(int type,int id){
        if(host.ended)return;
        try{
            if(Build.VERSION.SDK_INT>=31){
                AudioDeviceInfo dest=null;
                for(AudioDeviceInfo d:audio.getAvailableCommunicationDevices()){
                    if(d.getType()==type&&(id<0||id==d.getId())){dest=d;break;}
                }
                if(dest==null||!audio.setCommunicationDevice(dest)){
                    if(type==TYPE_BUILTIN_EARPIECE)audio.clearCommunicationDevice();
                    Ui.toast(host,"مخرج الصوت غير متاح");update();return;
                }
                id=dest.getId();
            }else if(wireless(type)){
                audio.setSpeakerphoneOn(false);audio.startBluetoothSco();audio.setBluetoothScoOn(true);
            }else{
                audio.stopBluetoothSco();audio.setBluetoothScoOn(false);
                audio.setSpeakerphoneOn(type==TYPE_BUILTIN_SPEAKER);
            }
            selectedId=id;wanted=type;update();host.h.postDelayed(this::update,450);
        }catch(RuntimeException e){Ui.toast(host,"تعذّر تغيير مخرج الصوت");}
    }
    void choose(){
        List<String> names=new ArrayList<>();List<AudioDeviceInfo> options=new ArrayList<>();
        names.add("سماعة الهاتف");names.add("السبيكر");
        if(Build.VERSION.SDK_INT>=31){
            for(AudioDeviceInfo d:audio.getAvailableCommunicationDevices()){
                if(d.getType()==TYPE_BUILTIN_SPEAKER||d.getType()==TYPE_BUILTIN_EARPIECE)continue;
                options.add(d);names.add(label(d.getType())+" · "+d.getProductName());
            }
        }else names.add("سماعة بلوتوث");
        new android.app.AlertDialog.Builder(host.screen).setTitle("مخرج الصوت").setItems(names.toArray(new String[0]),(dialog,i)->{
            if(i<2)select(i==0?TYPE_BUILTIN_EARPIECE:TYPE_BUILTIN_SPEAKER,-1);
            else if(Build.VERSION.SDK_INT>=31){AudioDeviceInfo d=options.get(i-2);select(d.getType(),d.getId());}
            else select(TYPE_BLUETOOTH_SCO,-1);
        }).setNegativeButton("إغلاق",null).show();
    }
    void stop(){if(attached)audio.unregisterAudioDeviceCallback(devices);attached=false;}
}
