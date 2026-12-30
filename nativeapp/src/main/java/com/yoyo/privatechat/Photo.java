package com.yoyo.privatechat;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import androidx.exifinterface.media.ExifInterface;
import java.io.*;

final class Photo {
    static String encode(Context c,Uri uri)throws IOException{
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=c.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,options);}
        int edge=Math.max(options.outWidth,options.outHeight);
        options.inSampleSize=1;
        while(edge/options.inSampleSize>2400)options.inSampleSize*=2;
        options.inJustDecodeBounds=false;
        Bitmap b;
        try(InputStream in=c.getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,options);}
        if(b==null)throw new IOException("تعذّر فتح الصورة");
        Matrix matrix=new Matrix();
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            ExifInterface exif=new ExifInterface(in);
            if(exif.isFlipped())matrix.postScale(-1,1);
            matrix.postRotate(exif.getRotationDegrees());
        }catch(IOException ignored){}
        float scale=Math.min(1f,1600f/Math.max(b.getWidth(),b.getHeight()));
        matrix.postScale(scale,scale);b=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),matrix,true);
        for(int pass=0;pass<5;pass++){
            for(int quality:new int[]{91,84,76}){
                ByteArrayOutputStream buffer=new ByteArrayOutputStream();
                if(b.compress(Bitmap.CompressFormat.JPEG,quality,buffer)&&buffer.size()<=335000)
                    return Base64.encodeToString(buffer.toByteArray(),Base64.NO_WRAP);
            }
            b=Bitmap.createScaledBitmap(b,Math.max(1,b.getWidth()*4/5),Math.max(1,b.getHeight()*4/5),true);
        }
        throw new IOException("حجم الصورة كبير جدًا");
    }
    static void show(Activity a,LinearLayout bubble,String data){
        byte[] bytes=Base64.decode(data,0);
        BitmapFactory.Options spec=new BitmapFactory.Options();spec.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,spec);
        if(spec.outWidth<1||spec.outHeight<1)return;
        float ratio=spec.outWidth/(float)spec.outHeight;
        int width=Ui.dp(a,Math.min(285,a.getResources().getConfiguration().screenWidthDp-96));
        int height=Math.max(1,Math.min(Ui.dp(a,375),Math.round(width/ratio)));
        width=Math.max(1,Math.round(height*ratio));
        spec.inSampleSize=Math.max(1,spec.outWidth/width);spec.inJustDecodeBounds=false;
        ImageView image=new ImageView(a);
        image.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length,spec));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Ui.round(image,Ui.C_SOFT,19);image.setClipToOutline(true);image.setContentDescription("عرض الصورة كاملة");
        bubble.addView(image,new LinearLayout.LayoutParams(width,height));Ui.space(bubble,5);
        image.setOnClickListener(v->{
            Dialog dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar_Fullscreen);
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            FrameLayout canvas=new FrameLayout(a);canvas.setBackgroundColor(0xff170b14);
            ImageView full=new ImageView(a);full.setScaleType(ImageView.ScaleType.FIT_CENTER);
            full.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length));canvas.addView(full);
            full.setOnClickListener(w->dialog.dismiss());
            Ui.Icon close=Ui.icon(a,"back",Color.WHITE,48,dialog::dismiss);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Ui.dp(a,52),Ui.dp(a,52),Gravity.TOP|Gravity.RIGHT);
            lp.setMargins(0,Ui.dp(a,35),Ui.dp(a,14),0);Rose.glass(close,true,26);canvas.addView(close,lp);
            dialog.setContentView(canvas);dialog.show();
        });
    }
}
