package com.yoyo.privatechat;
import android.app.AlertDialog;
import android.content.Context;
import android.view.WindowManager;
final class SecureDialog {
 static AlertDialog.Builder builder(Context c){
  return new AlertDialog.Builder(c){
   @Override public AlertDialog create(){
    AlertDialog dialog=super.create();
    dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    return dialog;
   }
  };
 }
}
