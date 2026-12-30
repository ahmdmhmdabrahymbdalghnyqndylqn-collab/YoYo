package com.yoyo.privatechat;

import android.content.*;
import android.media.*;
import android.os.*;
import android.speech.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.json.JSONObject;

/** Decode locally. No upload or network recognition fallback. */
final class VoiceText implements RecognitionListener {
 static final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
 final ChatActivity activity;
 SpeechRecognizer recognizer;
 ParcelFileDescriptor pipe;
 VoiceText(ChatActivity a){activity=a;}
 void begin(JSONObject message){
    if(Build.VERSION.SDK_INT<33||!SpeechRecognizer.isOnDeviceRecognitionAvailable(activity)){
        Ui.toast(activity,"يلزم أندرويد ١٣ ومحرك تعرّف محلي يدعم العربية");return;
    }
    if(recognizer!=null)return;
    activity.stopVoice();
    try{
        recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(activity);
        recognizer.setRecognitionListener(this);
        ParcelFileDescriptor[] fds=ParcelFileDescriptor.createPipe();
        pipe=fds[0];
        Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
         .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ar")
         .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
         .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,pipe)
         .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1)
         .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,16000)
         .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
        try{recognizer.startListening(intent);}catch(Exception e){fds[1].close();throw e;}
        Ui.toast(activity,"جارٍ تحويل الصوت على الجهاز");
        SpeechRecognizer current=recognizer;
        Api.submit(worker,()->{
            try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(fds[1])){
                decode(android.util.Base64.decode(message.getString("data"),0),out);
            }
        },error->{if(error!=null&&current==recognizer)onError(-1);});
        activity.h.postDelayed(()->{if(current==recognizer)onError(-1);},65000);
    }catch(Exception e){onError(-1);}
 }
 static void decode(byte[] bytes,OutputStream output)throws Exception{
    MediaExtractor ex=new MediaExtractor();
    MediaCodec decoder=null;
    try{
        ex.setDataSource(new MediaDataSource(){
            public long getSize(){return bytes.length;}
            public void close(){}
            public int readAt(long pos,byte[] buf,int off,int len){
                if(pos<0||pos>=bytes.length)return -1;
                int n=Math.min(bytes.length-(int)pos,len);
                System.arraycopy(bytes,(int)pos,buf,off,n);return n;
            }
        });
        ex.selectTrack(0);MediaFormat fmt=ex.getTrackFormat(0);
        decoder=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
        decoder.configure(fmt,null,null,0);decoder.start();
        MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),phase=0,channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
        boolean eof=false;
        long until=SystemClock.elapsedRealtime()+60000;
        while(SystemClock.elapsedRealtime()<until){
            int idx=eof?-1:decoder.dequeueInputBuffer(10000);
            if(idx>=0){
                int n=ex.readSampleData(decoder.getInputBuffer(idx),0);
                eof=n<0;decoder.queueInputBuffer(idx,0,Math.max(0,n),eof?0:ex.getSampleTime(),eof?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                if(!eof)ex.advance();
            }
            int k=decoder.dequeueOutputBuffer(info,10000);
            if(k==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                rate=decoder.getOutputFormat().getInteger(MediaFormat.KEY_SAMPLE_RATE);
                channels=decoder.getOutputFormat().getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            }
            if(k<0)continue;
            ByteBuffer pcm=decoder.getOutputBuffer(k).order(ByteOrder.LITTLE_ENDIAN);
            ByteArrayOutputStream block=new ByteArrayOutputStream();
            while(pcm.remaining()>=channels*2){
                short sample=pcm.getShort();
                pcm.position(pcm.position()+2*(channels-1));phase+=16000;
                while(phase>=rate){block.write(sample);block.write(sample>>8);phase-=rate;}
            }
            block.writeTo(output);decoder.releaseOutputBuffer(k,false);
            if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
        }
    }finally{ex.release();if(decoder!=null)decoder.release();}
 }
 void close(){
    if(recognizer!=null){recognizer.destroy();recognizer=null;}
    if(pipe!=null)try{pipe.close();}catch(IOException ignored){}
 }
 public void onResults(Bundle b){
    ArrayList<String> results=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
    if(results==null||results.isEmpty()){onError(-1);return;}
    close();
    if(!activity.isFinishing()&&Gate.open)SecureDialog.builder(activity).setTitle("نص التسجيل").setMessage(results.get(0)).setPositiveButton("إغلاق",null).show();
 }
 public void onError(int e){close();Ui.toast(activity,"تعذّر التفريغ، تحقق من توفر العربية في محرك الجهاز");}
 public void onReadyForSpeech(Bundle b){} public void onBeginningOfSpeech(){}
 public void onRmsChanged(float r){} public void onBufferReceived(byte[] b){}
 public void onEndOfSpeech(){} public void onPartialResults(Bundle b){} public void onEvent(int i,Bundle b){}
}
