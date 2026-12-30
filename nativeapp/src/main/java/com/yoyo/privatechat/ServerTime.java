package com.yoyo.privatechat;

import java.time.Instant;
import java.time.OffsetDateTime;
import android.os.SystemClock;

/** PostgREST sends offsets (+00:00), Realtime can send Z or +00. */
final class ServerTime {
    private static volatile long origin=Long.MIN_VALUE;
    static Instant parse(String text){
        String value=text.trim().replace(' ','T');
        if(value.endsWith("+00:00"))value=value.substring(0,value.length()-6)+"Z";
        else if(value.endsWith("+00"))value=value.substring(0,value.length()-3)+"Z";
        return value.endsWith("Z")?Instant.parse(value):OffsetDateTime.parse(value).toInstant();
    }
    static void observe(java.util.Date serverDate){
        if(serverDate!=null)origin=serverDate.getTime()+500-SystemClock.elapsedRealtime();
    }
    static long now(){
        long start=origin;
        return start==Long.MIN_VALUE?System.currentTimeMillis():start+SystemClock.elapsedRealtime();
    }
    static Instant instant(){return Instant.ofEpochMilli(now());}
}
