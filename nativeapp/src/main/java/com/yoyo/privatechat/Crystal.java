package com.yoyo.privatechat;

import android.graphics.*;
import android.graphics.drawable.Drawable;

final class Crystal extends Drawable {
    final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF frame=new RectF(),inner=new RectF();
    final Paint bevel=new Paint(Paint.ANTI_ALIAS_FLAG),shine=new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean pressed;
    long gleamAt=-1000;
    final Paint gleam=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Matrix move=new Matrix();
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] states){
        boolean down=false;
        for(int s:states)if(s==android.R.attr.state_pressed)down=true;
        if(pressed==down)return false;
        pressed=down;
        if(down)gleamAt=android.os.SystemClock.uptimeMillis();invalidateSelf();return true;
    }
    final float radius,width;
    final boolean deep;
    Crystal(float r,float stroke,boolean dark){
        radius=r;width=stroke;deep=dark;
        rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(width);
    }
    @Override protected void onBoundsChange(Rect rect){
        frame.set(rect);frame.inset(width*.5f,width*.5f);
        if(rect.isEmpty())return;
        gleam.setStyle(Paint.Style.STROKE);
        gleam.setStrokeWidth(width*2);
        gleam.setShader(new LinearGradient(0,0,rect.width()*.42f,0,new int[]{0x00ffffff,0xffffffff,0x00ffffff},null,Shader.TileMode.CLAMP));
        inner.set(frame);inner.inset(width*2.1f,width*2.1f);
        bevel.setStyle(Paint.Style.STROKE);bevel.setStrokeWidth(width*1.65f);
        bevel.setShader(new LinearGradient(0,0,0,rect.height(),
          new int[]{0xcaffffff,0x40ffffff,0x11ffffff,0x38794184,0xbaffffff},
          new float[]{0,.13f,.63f,.9f,1},Shader.TileMode.CLAMP));
        shine.setShader(new RadialGradient(rect.width()*.24f,width,Math.max(width,Math.min(rect.width()*.33f,rect.height()*.62f)),0x85ffffff,0x00ffffff,Shader.TileMode.CLAMP));
        fill.setShader(new LinearGradient(0,0,0,rect.height(),
           deep?new int[]{0xffc79ce0,0xff976bb8,0xff774897,0xff663580,0xffba8ad5}
               :new int[]{0xdeffffff,0x93fffaff,0x6ffff6fd,0x86f2e2fa,0xcafffaff},
           new float[]{0,.12f,.48f,.91f,1},Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(0,0,rect.width(),rect.height(),
          new int[]{0xffffffff,0x55ffffff,0xffffffff,0x6ed0b7ef,0xfaffffff,0x77fff5ef,0xffffffff},
          new float[]{0,.19f,.3f,.56f,.79f,.92f,1},Shader.TileMode.CLAMP));
    }
    @Override public void draw(Canvas canvas){
        canvas.drawRoundRect(frame,radius,radius,fill);
        if(!inner.isEmpty()){
            float r=Math.max(0,radius-width*2.1f);
            canvas.drawRoundRect(inner,r,r,bevel);
            if(!deep)canvas.drawRoundRect(frame,radius,radius,shine);
            if(pressed)canvas.drawRoundRect(inner,r,r,rim);
        }
        canvas.drawRoundRect(frame,radius,radius,rim);
        float progress=(android.os.SystemClock.uptimeMillis()-gleamAt)/350f;
        if(progress>=0&&progress<1&&!inner.isEmpty()){
            move.setTranslate(frame.width()*(1.45f*progress-.44f),0);
            gleam.getShader().setLocalMatrix(move);
            float r=Math.max(0,radius-width*2.1f);
            canvas.drawRoundRect(inner,r,r,gleam);
            invalidateSelf();
        }
    }
    @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);outline.setAlpha(.6f);}
    @Override public void setAlpha(int value){fill.setAlpha(value);rim.setAlpha(value);bevel.setAlpha(value);shine.setAlpha(value);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){fill.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
