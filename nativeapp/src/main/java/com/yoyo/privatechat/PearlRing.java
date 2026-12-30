package com.yoyo.privatechat;
import android.graphics.*;
import android.view.View;
import android.content.Context;

final class PearlRing extends View {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    PearlRing(Context context){super(context);setElevation(Ui.dp(context,3));}
    @Override protected void onSizeChanged(int w,int h,int oldWidth,int oldHeight){
        if(w>0)paint.setShader(new RadialGradient(-w*.009f,-w*.011f,w*.038f,
            new int[]{0xffffffff,0xfffff4e2,0xffce927b,0x44a34846},new float[]{0,.46f,.86f,1},Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(Canvas canvas){
        float center=getWidth()/2f;
        for(int i=0;i<48;i++){
            double angle=Math.PI*i/24;
            canvas.save();
            canvas.translate(center+(float)Math.cos(angle)*center*.92f,center+(float)Math.sin(angle)*center*.92f);
            canvas.drawCircle(0,0,center*.06f,paint);
            canvas.restore();
        }
    }
}
