package com.yoyo.privatechat;
import android.app.Activity;
import android.graphics.*;
import android.view.*;
import static java.lang.Math.*;
final class Bloom extends View {
 final Paint p=new Paint(3);
 final Bitmap hearts;
 float t;
 Bloom(Activity a){
  super(a);setBackgroundResource(R.drawable.garden);
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=4;
  hearts=BitmapFactory.decodeResource(getResources(),R.drawable.rose_logo,opt);
  setClickable(true);
 }
 static void show(Activity a){
  if(!RealtimeService.activeCall.isEmpty())return;
  Bloom v=new Bloom(a);
  a.addContentView(v,new ViewGroup.LayoutParams(-1,-1));
  android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofFloat(0,3.35f);
  anim.setDuration(3350);anim.setInterpolator(null);
  anim.addUpdateListener(x->{v.t=(float)x.getAnimatedValue();v.setAlpha(1-ease((v.t-2.85)*2));v.invalidate();});
  anim.addListener(new android.animation.AnimatorListenerAdapter(){public void onAnimationEnd(android.animation.Animator x){if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);}});
  v.setOnClickListener(w->anim.end());anim.start();
 }
 static float ease(double t){t=min(1,max(0,t));return (float)(t*t*(3-2*t));}
 void pair(Canvas c,double x,double y,double r,double angle){
  c.save();c.translate((float)x,(float)y);c.rotate((float)angle);
  float d=(float)r;c.drawBitmap(hearts,null,new RectF(-d,-d,d,d),p);c.restore();
 }
 protected void onDraw(Canvas c){
  float scale=min(getWidth()/720f,getHeight()/1200f);
  c.translate(getWidth()/2f,getHeight()*.43f);c.scale(scale,scale);
  p.setAlpha(255);
  for(int i=0;i<24;i++){
   double a=i*PI/12,u=ease((t-.46*((i*7)%24)/24)/1.03);
   pair(c,285*pow(sin(a),3)+(1-u)*120*sin(i+u*5),-900*(1-u)-u*17*(13*cos(a)-5*cos(2*a)-2*cos(3*a)-cos(4*a)),20+6*sin(i),90*(1-u)*sin(i));
  }
  double k=ease((t-.33)/1.15);
  pair(c,100*sin(6*k)*(1-k),-900*(1-k)+22*sin(5*PI*k),160+12*exp(-pow((t-1.68)/.1,2))+7*exp(-pow((t-1.92)/.1,2)),18*sin(6*k)*(1-k));
  float f=ease((t-1.55)/.35);
  p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("serif",Typeface.ITALIC));p.setTextSize(86);
  p.setColor(0xff602958);p.setAlpha((int)(255*f));c.drawText("I love you",0,413-24*f,p);
 }
}
