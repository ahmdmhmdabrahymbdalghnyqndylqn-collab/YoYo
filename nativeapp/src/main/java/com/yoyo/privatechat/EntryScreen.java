package com.yoyo.privatechat;
import android.app.AlertDialog;import android.os.Build;import android.text.InputType;import android.text.method.PasswordTransformationMethod;import android.view.*;import android.view.inputmethod.*;import android.widget.*;
final class EntryScreen {
 final MainActivity a; EditText mobile,name,password; TextView error,go,nameErrorLabel,passwordErrorLabel; boolean busy=false;String invitation=BuildConfig.OWNER_ENROLLMENT;
 EntryScreen(MainActivity activity){a=activity;}
 void show(){
  ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);LinearLayout p=Ui.col(a);Ui.pad(p,28,24,28,24);scroll.addView(p);Ui.space(p,4);
  LinearLayout mark=Ui.row(a);mark.setGravity(Gravity.CENTER);ImageView logoImage=new ImageView(a);logoImage.setImageResource(R.drawable.rose_logo);Ui.round(logoImage,Ui.C_SOFT,48);logoImage.setClipToOutline(true);mark.addView(logoImage,new LinearLayout.LayoutParams(Ui.dp(a,80),Ui.dp(a,80)));p.addView(mark);
  TextView logo=Ui.bold(a,"يويو",34,Ui.C_TEXT);logo.setGravity(Gravity.CENTER);p.addView(logo);
  TextView tagline=Ui.text(a,"مسافة أقرب. حكاية إلنا.",16,Ui.C_MUTED);tagline.setGravity(Gravity.CENTER);p.addView(tagline);Ui.space(p,16);
  p.addView(Ui.bold(a,"أهلاً فيك",30,Ui.C_TEXT));p.addView(Ui.text(a,"سجّل مرة واحدة، وبعدها افتح بالرمز.",17,Ui.C_MUTED));Ui.space(p,16);
  p.addView(Ui.bold(a,"الاسم",16,Ui.C_TEXT));Ui.space(p,7);name=Ui.input(a,"اسمك الظاهر",false);name.setId(View.generateViewId());name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);name.setTypeface(Ui.text(a,"",16,Ui.C_TEXT).getTypeface());name.setImeOptions(EditorInfo.IME_ACTION_NEXT);name.setText(Prefs.get(a,"login_name"));p.addView(name,new LinearLayout.LayoutParams(-1,Ui.dp(a,56)));
  nameErrorLabel=fieldError(p);
  p.addView(Ui.text(a,"رقم الهاتف مع مفتاح الدولة",16,Ui.C_MUTED));Ui.space(p,7);
  mobile=Ui.input(a,"+962…",false);mobile.setInputType(3);mobile.setLayoutDirection(0);mobile.setTextDirection(View.TEXT_DIRECTION_LTR);p.addView(mobile);Ui.space(p,16);p.addView(Ui.bold(a,"رمز الفتح",16,Ui.C_TEXT));Ui.space(p,7);password=Ui.input(a,"٥ أرقام",true);password.setInputType(18);password.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);password.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(5)});password.setId(View.generateViewId());password.setImeOptions(EditorInfo.IME_ACTION_DONE);p.addView(password,new LinearLayout.LayoutParams(-1,Ui.dp(a,56)));
  passwordErrorLabel=fieldError(p);
  if(Build.VERSION.SDK_INT>=26){name.setAutofillHints(View.AUTOFILL_HINT_USERNAME);password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);}
  CheckBox eye=new CheckBox(a);eye.setText("إظهار الرمز");eye.setTextColor(Ui.C_MUTED);eye.setOnCheckedChangeListener((v,show)->{int at=password.getSelectionStart();password.setTransformationMethod(show?null:PasswordTransformationMethod.getInstance());password.setSelection(Math.max(0,at));});p.addView(eye);Ui.space(p,8);
  error=Ui.text(a,"",14,Ui.C_ACCENT);error.setVisibility(View.GONE);p.addView(error);Ui.space(p,8);
  go=Ui.button(a,"دخول",this::submit);p.addView(go,new LinearLayout.LayoutParams(-1,Ui.dp(a,56)));password.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_DONE){submit();return true;}return false;});Ui.space(p,18);
  TextView help=Ui.text(a,"احتفظ برمز التفعيل الخاص في مكان آمن. ستحتاجه لاسترجاع حسابك.",13,Ui.C_MUTED);help.setGravity(Gravity.CENTER);p.addView(help);Ui.page(a,scroll);
 }
 TextView fieldError(LinearLayout p){TextView t=Ui.text(a,"",14,Ui.C_ACCENT);t.setVisibility(View.GONE);t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);p.addView(t);return t;}
 void showFieldError(TextView label,EditText field,String message){label.setText(message);label.setVisibility(View.VISIBLE);field.requestFocus();}
 static String nameError(String s){int n=s.trim().length();if(n<2)return "اكتب اسمك من حرفين على الأقل";if(n>60)return "الاسم طويل؛ الحد 60 حرفًا";return null;}
 static String passwordError(String s){if(s.length()<8)return "كلمة المرور قصيرة؛ اكتب 8 أحرف أو أرقام على الأقل";if(s.length()>128)return "كلمة المرور طويلة؛ الحد 128 حرفًا";return null;}
 void submit(){submit(false);}
 void submit(boolean recover){if(busy)return;nameErrorLabel.setVisibility(View.GONE);passwordErrorLabel.setVisibility(View.GONE);error.setVisibility(View.GONE);String ne=nameError(name.getText().toString()),pe=password.getText().toString().matches("[0-9]{5}")?null:"أدخل خمسة أرقام";if(ne!=null){showFieldError(nameErrorLabel,name,ne);return;}if(pe!=null){showFieldError(passwordErrorLabel,password,pe);return;}
  String number=mobile.getText().toString().replace(" ","").replace("-","");
  if(!number.matches("[+][1-9][0-9]{7,14}")){mobile.setError("أدخل رقمك الدولي بدءًا من +");return;}
  if(invitation.isEmpty()){askInvite("أدخل رمز التفعيل الخاص بك. لا تشاركه مع أحد.");return;}
  busy=true;go.setEnabled(false);go.setText("لحظة، عم ندخّلك…");final String n=name.getText().toString(),p=password.getText().toString();
  try{Gate.save(a,p);}catch(Exception ex){busy=false;go.setEnabled(true);Ui.toast(a,"تعذر حماية الرمز على جهازك");return;}Api.entry(a,n,number,invitation,recover,(field,message)->{if(a.isFinishing()||a.isDestroyed())return;busy=false;go.setEnabled(true);go.setText("دخول");if(message!=null&&!"recovery".equals(field))invitation="";if(message==null){((InputMethodManager)a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(password.getWindowToken(),0);Prefs.put(a,"mobile",number);Gate.open=true;a.enter();return;}
   if("recovery".equals(field)){askRecovery();}else if("name".equals(field)){showFieldError(nameErrorLabel,name,message);}else if("password".equals(field)){showFieldError(passwordErrorLabel,password,message);}else if("invite".equals(field)&&BuildConfig.OWNER_ENROLLMENT.isEmpty())askInvite(message);else{error.setText("invite".equals(field)?"نسخة المالك تم تفعيلها مسبقًا. استخدم اسم حسابك وكلمة مروره على جهازك الأصلي.":message);error.setVisibility(View.VISIBLE);}
  });
 }
 void askRecovery(){new AlertDialog.Builder(a).setTitle("استرجاع حسابك")
  .setMessage("تم التحقق من التفعيل. هل تريد استخدام حسابك على هذا التثبيت؟\n\nسيبقى اسمك وصورتك وصلاحياتك كما هي. تتوقف الجلسات السابقة عن التجدد. الرسائل القديمة المشفّرة لا يمكن استرجاعها بدون مفتاح التثبيت القديم. قد يحتاج الشخص الآخر لتأكيد تغيير جهازك.\n\nإذا كان حسابك يعمل على جهاز آخر، لا تسترجعه إلا إذا أردت نقله إلى هنا.")
  .setPositiveButton("استرجاع حسابي",(d,w)->submit(true)).setNegativeButton("إلغاء",null).show();}
 void askInvite(String message){EditText code=Ui.input(a,"الصق الرمز أو رسالة الدعوة كاملة",false);code.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);code.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);code.setText(invitation);LinearLayout box=Ui.col(a);Ui.pad(box,24,6,24,8);box.addView(Ui.text(a,message,15,Ui.C_MUTED));Ui.space(box,12);box.addView(code,new LinearLayout.LayoutParams(-1,Ui.dp(a,56)));AlertDialog d=new AlertDialog.Builder(a).setTitle("تفعيل الحساب — مرة واحدة").setView(box).setPositiveButton("تفعيل ودخول",null).setNegativeButton("رجوع",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String s=Invitation.extract(code.getText().toString());if(s.isEmpty()){code.setError("هذا ليس رمز دعوة. الصق الرمز المؤلف من 12 حرفًا ورقمًا أو رسالة الدعوة كاملة");return;}invitation=s;d.dismiss();submit();}));d.show();}
}
