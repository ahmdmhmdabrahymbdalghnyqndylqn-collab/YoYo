package com.yoyo.privatechat;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import static com.yoyo.privatechat.Ui.*;

final class PearlDock extends LinearLayout {
    private final MainActivity host;
    private float position, stretch;
    private ValueAnimator motion;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final RectF oval=new RectF();
    PearlDock(MainActivity a,String[] names,String[] symbols,ScrollView scroll,TextView heading){
        super(a);host=a;setWillNotDraw(false);setClipChildren(false);setClipToPadding(false);
        setLayoutDirection(LAYOUT_DIRECTION_RTL);position=a.tab;
        pad(this,6,0,6,0);
        for(int i=0;i<4;i++){
            final int index=i;
            LinearLayout cell=col(a);cell.setGravity(Gravity.CENTER);
            cell.addView(icon(a,symbols[i],C_ACCENT,32,null));
            TextView label=bold(a,names[i],12,C_TEXT);label.setGravity(Gravity.CENTER);label.setMaxLines(1);
            cell.addView(label);cell.setContentDescription(names[i]);cell.setSelected(i==a.tab);
            cell.setOnClickListener(v->{
                if(index==a.tab){scroll.smoothScrollTo(0,0);return;}
                a.tab=index;heading.setText(names[index]);scroll.scrollTo(0,0);
                for(int j=0;j<4;j++)getChildAt(j).setSelected(j==index);
                a.renderContent();
                if(motion!=null)motion.cancel();
                float start=position;
                motion=ValueAnimator.ofFloat(0,1);motion.setDuration(440);
                OvershootInterpolator ease=new OvershootInterpolator(1.1f);
                motion.setInterpolator(new android.view.animation.LinearInterpolator());
                motion.addUpdateListener(anim->{
                    float f=(Float)anim.getAnimatedValue();
                    position=start+(index-start)*ease.getInterpolation(f);
                    stretch=(float)Math.sin(Math.PI*f);
                    invalidate();
                });motion.start();
            });
            addView(cell,new LayoutParams(0,dp(a,78),1));
        }
    }
    @Override protected void onDraw(Canvas c){
        float unit=getResources().getDisplayMetrics().density,w=getWidth()/unit,h=getHeight()/unit;
        if(w<120)return;
        c.save();c.scale(unit,unit);
        float step=(w-12)/4f,x=w-6-(position+.5f)*step;
        float r=Math.min(34,step*.44f),radius=Math.min(r+stretch*15,Math.min(x-2,w-x-2));
        path.reset();path.moveTo(30,12);path.lineTo(Math.max(25,x-radius-10),12);
        path.cubicTo(x-radius*.68f,12,x-radius*.7f,34,x,34);
        path.cubicTo(x+radius*.7f,34,x+radius*.68f,12,Math.min(w-25,x+radius+10),12);
        path.lineTo(w-30,12);path.quadTo(w,12,w,h*.56f);path.quadTo(w,h-1,w-31,h-1);
        path.lineTo(31,h-1);path.quadTo(0,h-1,0,h*.56f);path.quadTo(0,12,30,12);path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0,10,w*.22f,h,new int[]{0xd7ffffff,0x8afffafd,0x7effedf5,0xbffbfcff},null,Shader.TileMode.CLAMP));
        c.drawPath(path,paint);paint.setShader(null);paint.setColor(0xeaffffff);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.25f);c.drawPath(path,paint);
        oval.set(x-radius,1,x+radius,68-stretch*7);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x-7,15,54,new int[]{0xffffffff,0xfffdf6f5,0xeee4ddeb,0xffefbbcf,0xfffffbfc},null,Shader.TileMode.CLAMP));
        c.drawOval(oval,paint);paint.setShader(null);paint.setStyle(Paint.Style.STROKE);paint.setColor(Color.WHITE);c.drawOval(oval,paint);
        paint.setStrokeWidth(2.4f);paint.setStrokeCap(Paint.Cap.ROUND);c.drawArc(oval,227,54,false,paint);
        for(int j=0;j<4;j++){
            float amount=Math.max(0,1-Math.abs(j-position));
            getChildAt(j).setTranslationY(unit*(5-11*amount));
        }
        c.restore();
    }
}
