package com.yoyo.privatechat;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.security.keystore.*;
import java.security.*;
import javax.crypto.*;
import android.content.*;
import android.graphics.Color;

final class Gate implements Application.ActivityLifecycleCallbacks {
    static final String ALIAS="rose-pin-v1";
    static volatile boolean open;
    static volatile int active;
    static String proof(String pin) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator g=KeyGenerator.getInstance("HmacSHA256","AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN).build());
            g.generateKey();
        }
        Mac m=Mac.getInstance("HmacSHA256");
        m.init(ks.getKey(ALIAS,null));
        return android.util.Base64.encodeToString(m.doFinal(pin.getBytes("UTF-8")),2);
    }
    static void save(Context c,String pin)throws Exception{
        if(!Prefs.sp(c).edit().putString("proof",proof(pin)).remove("attempts").remove("until").commit())
            throw new Exception();
    }
    static void show(Activity a,boolean change){show(a,change,null);}
    static void show(Activity a,boolean change,Runnable after){
        Dialog d=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
        d.setCancelable(false);d.getWindow().getDecorView().setTag(change);
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout p=Ui.col(a);p.setGravity(Gravity.CENTER);
        p.setBackgroundResource(R.drawable.garden);Ui.pad(p,26,12,26,12);
        ImageView img=new ImageView(a);img.setImageResource(R.drawable.rose_logo);
        Ui.round(img,Ui.C_SOFT,45);img.setClipToOutline(true);
        p.addView(img,new LinearLayout.LayoutParams(Ui.dp(a,84),Ui.dp(a,84)));Ui.space(p,18);
        TextView title=Ui.bold(a,change?"الرمز الحالي":"أدخل رمز الفتح",23,Ui.C_TEXT);
        title.setGravity(Gravity.CENTER);p.addView(title);
        TextView dots=Ui.bold(a,"○  ○  ○  ○  ○",24,Ui.C_ACCENT);dots.setGravity(Gravity.CENTER);p.addView(dots);
        TextView note=Ui.text(a,"",15,Ui.C_ACCENT);note.setGravity(Gravity.CENTER);p.addView(note);
        StringBuilder digits=new StringBuilder();
        String[] first={null};int[] step={0};
        for(String row:new String[]{"123","456","789"," 0⌫"}){
            LinearLayout r=Ui.row(a);r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);r.setGravity(Gravity.CENTER);
            p.addView(r);
            for(char k:row.toCharArray()){
                TextView b=Ui.bold(a,String.valueOf(k),23,Ui.C_TEXT);b.setGravity(Gravity.CENTER);
                Ui.round(b,Ui.C_SOFT,32);if(k==' ')b.setVisibility(View.INVISIBLE);
                int z=Ui.dp(a,a.getResources().getConfiguration().screenHeightDp<650?49:60),gap=Ui.dp(a,6);
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(z,z);params.setMargins(gap,gap,gap,gap);r.addView(b,params);
                b.setOnClickListener(v->{
                    SharedPreferences prefs=Prefs.sp(a);
                    long left=prefs.getLong("until",0)-System.currentTimeMillis();
                    if(left>0){note.setText("حاول بعد "+(left/1000+1)+" ثانية");return;}
                    if(k=='⌫'){if(digits.length()>0)digits.deleteCharAt(digits.length()-1);}
                    else digits.append(k);
                    if(digits.length()==5){
                        String entered=digits.toString();digits.setLength(0);
                        try{
                            if(step[0]==0){
                                if(!MessageDigest.isEqual(proof(entered).getBytes("UTF-8"),Prefs.get(a,"proof").getBytes("UTF-8"))){
                                    int failures=prefs.getInt("attempts",0)+1;
                                    prefs.edit().putInt("attempts",failures).putLong("until",failures<5?0:System.currentTimeMillis()+30000L*(1L<<Math.min(7,failures-5))).commit();
                                    note.setText("رمز غير صحيح");
                                }else{
                                    prefs.edit().remove("attempts").remove("until").apply();open=true;
                                    if(!change){ d.dismiss();if(after!=null)after.run();a.getWindow().getDecorView().post(()->{if(!a.isFinishing()&&open)Bloom.show(a);});return;}
                                    note.setText("");title.setText("رمز جديد");step[0]=1;
                                }
                            }else if(step[0]==1){first[0]=entered;step[0]=2;title.setText("تأكيد الرمز");}
                            else if(entered.equals(first[0])){save(a,entered);d.dismiss();Ui.toast(a,"تم تغيير الرمز");}
                            else {note.setText("الرمزان مختلفان");step[0]=1;title.setText("رمز جديد");}
                        }catch(Exception e){note.setText("تعذر الوصول لمفتاح الجهاز");}
                    }
                    StringBuilder s=new StringBuilder();for(int i=0;i<5;i++)s.append(i<digits.length()?"●  ":"○  ");dots.setText(s);
                });
            }
        }
        TextView exit=Ui.text(a,change||after!=null?"إلغاء":"إغلاق",17,Ui.C_ACCENT);Ui.pad(exit,20,15,20,15);exit.setGravity(Gravity.CENTER);p.addView(exit);
        exit.setOnClickListener(v->{if(change||after!=null)d.dismiss();else a.finishAffinity();});
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.addView(p);d.setContentView(scroll);d.show();
        a.getWindow().getDecorView().setTag(R.id.gate,d);
        d.setOnDismissListener(x->a.getWindow().getDecorView().setTag(R.id.gate,null));
    }
    public void onActivityCreated(Activity a,Bundle b){a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    public void onActivityStarted(Activity a){active++;}
    public void onActivityResumed(Activity a){
        if(!open && Prefs.hasProfile(a) && (a instanceof MainActivity||a instanceof ChatActivity)){
            Dialog prior=(Dialog)a.getWindow().getDecorView().getTag(R.id.gate);
            if(prior==null||!prior.isShowing())show(a,false);
        }
    }
    public void onActivityStopped(Activity a){if(--active<=0)open=false;
        Dialog prior=(Dialog)a.getWindow().getDecorView().getTag(R.id.gate);
        if(prior!=null&&Boolean.TRUE.equals(prior.getWindow().getDecorView().getTag()))prior.dismiss();}
    public void onActivityPaused(Activity a){}
    public void onActivityDestroyed(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
