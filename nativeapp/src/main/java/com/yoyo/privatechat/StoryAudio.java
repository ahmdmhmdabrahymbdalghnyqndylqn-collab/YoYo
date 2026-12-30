package com.yoyo.privatechat;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.util.Base64;
import java.io.*;
import java.nio.ByteBuffer;
import org.json.JSONObject;

final class StoryAudio {
    static String clip(Context c,Uri uri)throws Exception{
        MediaExtractor demux=new MediaExtractor();
        try{
            demux.setDataSource(c,uri,null);
            for(int i=0;i<demux.getTrackCount();i++){
                MediaFormat format=demux.getTrackFormat(i);
                String type=format.getString(MediaFormat.KEY_MIME);
                boolean aac="audio/mp4a-latm".equals(type);
                if(!aac&&!"audio/mpeg".equals(type))continue;
                demux.selectTrack(i);
                int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                int[] rates={96000,88200,64000,48000,44100,32000,24000,22050,16000,12000,11025,8000,7350};
                int idx=0;while(idx<rates.length&&rates[idx]!=rate)idx++;
                if(aac&&(idx==rates.length||channels>2))break;
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                ByteBuffer data=ByteBuffer.allocate(65536);
                long start=demux.getSampleTime();
                while(demux.getSampleTime()>=0&&demux.getSampleTime()-start<15000000L){
                    data.clear();int count=demux.readSampleData(data,0);
                    if(count<=0||out.size()+count+7>320000)break;
                    if(aac){
                        int size=count+7;
                        out.write(new byte[]{(byte)255,(byte)241,(byte)(64|(idx<<2)|(channels>>2)),
                            (byte)(((channels&3)<<6)|(size>>11)),(byte)(size>>3),(byte)(((size&7)<<5)|31),(byte)252});
                    }
                    byte[] packet=new byte[count];data.position(0);data.get(packet);out.write(packet);
                    if(!demux.advance())break;
                }
                if(out.size()>0)return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
            }
            throw new IOException();
        }catch(Exception e){throw new IOException("اختر مقطع MP3 أو M4A غير محمي");}
        finally{demux.release();}
    }
    static MediaPlayer prepare(Context c,String encoded)throws Exception{
        byte[] bytes=Base64.decode(encoded,Base64.DEFAULT);
        MediaPlayer player=new MediaPlayer();
        try{
            player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(new MediaDataSource(){
                public long getSize(){return bytes.length;}
                public int readAt(long pos,byte[] dest,int offset,int count){
                    if(pos<0||pos>=bytes.length)return -1;
                    int n=Math.min(bytes.length-(int)pos,count);System.arraycopy(bytes,(int)pos,dest,offset,n);return n;
                }
                public void close(){}
            });
            player.prepare();return player;
        }catch(Exception e){player.release();throw e;}
    }
}
