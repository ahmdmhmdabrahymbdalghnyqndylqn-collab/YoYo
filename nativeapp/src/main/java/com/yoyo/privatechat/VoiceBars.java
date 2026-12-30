package com.yoyo.privatechat;
import android.content.Context;
import android.graphics.*;
import android.view.View;

final class VoiceBars extends View {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int[] levels={2,4,6,11,7,5,3,4,6,10,15,9,6,3,4,5,10,13,8,4,2,3,5,7,5,9,6,4,3,2};
    VoiceBars(Context c,int color){
        super(c);
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }
    @Override protected void onDraw(Canvas canvas){
        float step=getWidth()/(float)levels.length,mid=getHeight()/2f;
        paint.setStrokeWidth(step*.56f);
        if(getTag()!=null)postInvalidateDelayed(45);
        for(int i=0;i<levels.length;i++){
            float amp=1;
            if(getTag()!=null)amp=.65f+.35f*(float)Math.sin(android.os.SystemClock.uptimeMillis()/145.0+i*.47);
            float x=(i+.5f)*step,h=mid*levels[i]/18f*amp;
            canvas.drawLine(x,mid-h,x,mid+h,paint);
        }
    }
}
