package com.yoyo.privatechat;
import android.Manifest;import android.app.*;import android.content.*;import android.graphics.*;import android.net.Uri;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.*;import androidx.activity.result.*;import androidx.activity.result.contract.*;import androidx.appcompat.app.AppCompatActivity;import androidx.core.app.*;import androidx.core.content.ContextCompat;import org.json.*;import java.util.*;
public class MainActivity extends AppCompatActivity{
 LinearLayout body,root;int tab=0;boolean registering=false;String pick="avatar";TextView connection;
 Moments.Viewer peerViewer;
 boolean picking;
 void chooseFile(String type){
    pick=type;picking=Gate.open;
    try{picker.launch(new String[]{type.equals("music")?"audio/*":"image/*"});}
    catch(ActivityNotFoundException e){picking=false;Ui.toast(this,"تعذّر فتح الملفات");}
 }
 final ActivityResultLauncher<String[]> picker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{
    if(picking&&!((KeyguardManager)getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked())Gate.open=true;
    picking=false;if(uri==null)return;
    String purpose=pick;
    String[] data={""};
    Api.job(()->{
       data[0]=purpose.equals("music")?StoryAudio.clip(this,uri):purpose.equals("avatar")?Avatar.fromUri(this,uri):Photo.encode(this,uri);
       if(data[0].isEmpty())throw new Exception("تعذّر فتح الملف");
       if(purpose.equals("avatar"))Api.profile(this,Prefs.name(this),data[0]);
    },err->{
       if(isFinishing()||isDestroyed())return;
       if(err!=null){Ui.toast(this,err);return;}
       if(purpose.equals("avatar"))render();
       else if(Gate.open)Moments.confirm(this,purpose,data[0]);
       else Ui.toast(this,"افتح التطبيق واختر الملف من جديد");
    });
 });
 @Override protected void onSaveInstanceState(Bundle b){b.putString("pick",pick);b.putInt("tab",tab);super.onSaveInstanceState(b);}
 final BroadcastReceiver events=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(body!=null&&tab<3)renderContent();}};
 public void onCreate(Bundle b){super.onCreate(b);UpdateManager.check(this);if(b!=null){tab=b.getInt("tab");pick=b.getString("pick","avatar");}if(Prefs.hasProfile(this))enter();else welcome();}
 void field(LinearLayout p,View e){p.addView(e,new LinearLayout.LayoutParams(-1,Ui.dp(this,56)));Ui.space(p,12);}
 void welcome(){
    body=null;tab=0;Gate.open=false;
    if(Prefs.phone(this).isEmpty()||Prefs.get(this,"proof").isEmpty()){new EntryScreen(this).show();return;}
    LinearLayout page=Ui.col(this);page.setGravity(Gravity.CENTER);Ui.pad(page,32,0,32,0);
    page.addView(Rose.portrait(this,"",114));Ui.space(page,22);
    page.addView(Rose.center(this,"أهلًا بعودتك",26));Ui.space(page,20);
    TextView login=Ui.button(this,"الدخول برمز الفتح",null);
    login.setOnClickListener(v->Gate.show(this,false,()->{
       login.setEnabled(false);login.setText("جارٍ الدخول…");
       Api.job(()->Api.returnToAccount(this),err->{
          if(isFinishing()||isDestroyed())return;
          login.setEnabled(true);login.setText("الدخول برمز الفتح");
          if(err!=null){Gate.open=false;Ui.toast(this,err);return;}
          enter();
          if(!Gate.open&&hasWindowFocus())Gate.show(this,false);
       });
    }));
    page.addView(login);Ui.page(this,page);
 }

 void enter(){if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=0)ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.POST_NOTIFICATIONS},10);RealtimeService.start(this);render();Api.job(()->{Api.sync(this,false);},e->{if(e!=null){Api.job(()->Api.report(this,"main_sync",new Exception(e),""),x->{});Ui.toast(this,e);}else renderContent();});}
 void render(){Rose.shell(this);}
 void renderContent(){if(body==null)return;body.removeAllViews();connection.setText(RealtimeService.connected?"● متصل":"○ جاري الاتصال…");LiveCall.banner(this,body);recoveryNotices();
 if(tab==0&&!androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled())
     setting("تنبيهات يويو متوقفة","اضغط للسماح بإشعارات الرسائل والمكالمات",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));
 if(tab==0)chats();else if(tab==1)stories();else if(tab==2)calls();else settings();}
 void recoveryNotices(){for(java.util.Map.Entry<String,?> e:Prefs.sp(this).getAll().entrySet())if(e.getKey().startsWith("pending_key_")&&e.getValue() instanceof String&&!((String)e.getValue()).isEmpty())try{
  JSONObject p=new JSONObject((String)e.getValue());setting("مراجعة تغيير الجهاز",p.optString("name")+" استرجع الحساب أو غيّر الجهاز",()->SecureDialog.builder(this).setTitle("تأكيد تغيير جهاز "+p.optString("name"))
   .setMessage("تأكد من الشخص الآخر، بمكالمة أو وسيلة تعرفها، أنه استرجع حسابه فعلًا. بعد موافقتك تُستأنف الرسائل والمكالمات بالمفتاح الجديد. إذا لم يغيّر جهازه، لا توافق.")
   .setPositiveButton("تأكدت، متابعة",(d,w)->Api.job(()->{Api.acceptContactKey(this,p);Api.sync(this,false);},err->{if(err!=null)Ui.toast(this,err);renderContent();})).setNegativeButton("لاحقًا",null).show());
 }catch(Exception ignored){}}
 void section(String title,String sub){body.addView(Ui.bold(this,title,29,Ui.C_TEXT));body.addView(Ui.text(this,sub,14,Ui.C_MUTED));Ui.space(body,22);}
 void empty(String icon,String title,String sub){LinearLayout e=Ui.col(this);e.setGravity(Gravity.CENTER);Ui.pad(e,25,32,25,32);e.addView(Ui.icon(this,icon,Ui.C_ACCENT,68,null));Ui.space(e,12);TextView t=Ui.bold(this,title,21,Ui.C_TEXT);t.setGravity(Gravity.CENTER);e.addView(t);TextView s=Ui.text(this,sub,15,Ui.C_MUTED);s.setGravity(Gravity.CENTER);Ui.space(e,8);e.addView(s);body.addView(e);}
 void contactRow(JSONObject c,String sub,String icon,Runnable action){LinearLayout row=Ui.row(this);Ui.pad(row,14,16,14,16);Rose.glass(row,false,26);ImageView av=new ImageView(this);Ui.round(av,Ui.C_SOFT,23);av.setClipToOutline(true);Avatar.into(av,c.optString("avatar"));row.addView(av,new LinearLayout.LayoutParams(Ui.dp(this,55),Ui.dp(this,55)));LinearLayout tx=Ui.col(this);Ui.pad(tx,12,0,12,0);tx.addView(Ui.bold(this,c.optString("name","YOYO"),18,Ui.C_TEXT));TextView small=Ui.text(this,sub,14,Ui.C_MUTED);small.setMaxLines(1);small.setEllipsize(android.text.TextUtils.TruncateAt.END);tx.addView(small);row.addView(tx,new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.icon(this,icon,Ui.C_ACCENT,36,null));row.setOnClickListener(v->action.run());body.addView(row);Ui.space(body,12);}
 void chats(){
    JSONArray peers=EventStore.contacts(this);
    if(peers.length()==0){
        empty("chat","بانتظار الشخص الثاني","بعد تسجيله، رح تلاقي محادثتكم هون.");
        body.addView(Ui.button(this,"تحديث",()->Api.job(()->Api.contacts(this),e->{if(e!=null)Ui.toast(this,e);renderContent();})));
    }
    for(int i=0;i<peers.length();i++)Rose.person(this,peers.optJSONObject(i),false);
    TextView line=Rose.center(this,"بينك وبيني",19);body.addView(line);Ui.space(body,6);
    TextView message=Ui.text(this,"حتى بأيامنا العادية، بحب أسمع تفاصيل يومك.",15,Ui.C_MUTED);
    message.setGravity(Gravity.CENTER);body.addView(message);
 }
 void stories(){Moments.list(this);}
 void publishStory(String text,String im)throws Exception{publishStory(text,im,"");}
 void publishStory(String text,String im,String music)throws Exception{if(text.trim().isEmpty()&&im.isEmpty()&&music.isEmpty())throw new Exception("اكتب نصًا أو اختر صورة");if(text.length()>1000)throw new Exception("النص طويل؛ اختصره إلى 1000 حرف");Api.contacts(this);JSONArray a=EventStore.contacts(this);if(a.length()==0)throw new Exception("بمجرد انضمام الشخص الثاني، بتقدر تشاركه ستوري");String sid=UUID.randomUUID().toString();for(int i=0;i<a.length();i++)Api.send(this,Api.base(this,a.getJSONObject(i).getString("id"),"story").put("text",text).put("data",im).put("music",music).put("storyId",sid));}
 void call(JSONObject c){if(LiveCall.bring(this))return;startActivity(new Intent(this,CallActivity.class).putExtra("mode","outgoing").putExtra("phone",c.optString("id")).putExtra("name",c.optString("name")));}
 void calls(){JSONArray a=EventStore.contacts(this);for(int i=0;i<a.length();i++)Rose.person(this,a.optJSONObject(i),true);if(a.length()==0)empty("phone","ناقصنا الصوت الثاني","رح تقدر تتصل بمجرد انضمام الحساب الثاني.");Ui.space(body,10);body.addView(Ui.bold(this,"سجل المكالمات",18,Ui.C_TEXT));List<JSONObject>logs=EventStore.get(this).list(this,null,"call_log");Collections.reverse(logs);for(JSONObject o:logs){JSONObject c=EventStore.contact(this,o.optString("to"));contactRow(c,o.optString("text")+" · "+new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.getDefault()).format(new Date(o.optLong("ts"))),"phone",()->call(c));}if(logs.isEmpty()){Ui.space(body,15);body.addView(Ui.text(this,"مكالماتكم رح تظهر هون.",15,Ui.C_MUTED));}}
 void setting(String label,String sub,Runnable action){LinearLayout r=Ui.col(this);Ui.pad(r,16,17,16,17);Rose.glass(r,false,24);r.addView(Ui.bold(this,label,17,Ui.C_TEXT));if(!sub.isEmpty())r.addView(Ui.text(this,sub,13,Ui.C_MUTED));r.setOnClickListener(v->action.run());body.addView(r);Ui.space(body,10);}
 void settings(){JSONObject me=new JSONObject();try{me.put("name",Prefs.name(this)).put("avatar",Prefs.avatar(this));}catch(Exception e){}contactRow(me,Prefs.get(this,"mobile"),"settings",()->{EditText t=Ui.input(this,"اسمك",false);t.setText(Prefs.name(this));SecureDialog.builder(this).setTitle("اسمك الظاهر").setView(t).setPositiveButton("حفظ",(d,w)->Api.job(()->{String n=t.getText().toString().trim();if(n.isEmpty()||n.length()>60)throw new Exception("اكتب اسمًا من 1 إلى 60 حرفًا");Api.profile(this,n,Prefs.avatar(this));},e->{if(e!=null)Ui.toast(this,e);render();})).setNegativeButton("إلغاء",null).show();});setting("الصورة الشخصية","إضافة صورة أو إزالتها",()->SecureDialog.builder(this).setItems(new String[]{"اختيار صورة","إزالة الصورة"},(d,n)->{if(n==0){chooseFile("avatar");}else Api.job(()->Api.profile(this,Prefs.name(this),""),e->{if(e!=null)Ui.toast(this,e);render();});}).show());if(Build.VERSION.SDK_INT>=26)setting("رنين المكالمات","تحقق من صوت المكالمات وظهورها على الشاشة",()->startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID,"yoyo_calls_pearl")));setting("الإشعارات والرنين","الصوت والاهتزاز وظهور الرسائل",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));setting("العمل بالخلفية","إعدادات البطارية على هاتفك",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()))));if(Build.VERSION.SDK_INT>=34)setting("شاشة المكالمة الواردة","السماح بعرض الاتصال على الشاشة",()->startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName()))));setting("تغيير رمز الفتح",Prefs.get(this,"mobile"),()->Gate.show(this,true));setting("خصوصية المكالمات",Prefs.get(this,"hide").equals("1")?"هوية المتصل مخفية":"إخفاء المتصل على شاشة القفل",()->{Prefs.put(this,"hide",Prefs.get(this,"hide").equals("1")?"0":"1");renderContent();});setting("قفل الآن","",()->{Gate.open=false;Gate.show(this,false);});setting("عن يويو","نسخة أولى للتجربة · Android",()->SecureDialog.builder(this).setTitle("YOYO · "+BuildConfig.VERSION_NAME).setMessage("شات وصور وفويس وستوري ومكالمات صوت وفيديو.\n\nالاتصال بالخلفية يعتمد على استمرار إشعار يويو وإعدادات البطارية. بعض الشبكات تحتاج TURN وهي غير مربوطة بعد.\n\nبعد حذف التطبيق يمكن استرجاع الحساب برقم الهاتف ورمز التفعيل؛ الرسائل القديمة تحتاج مفتاحها القديم. نسخة "+BuildConfig.VERSION_NAME+" — YOYO الجديد مع تحديثات تلقائية محسّنة.").setPositiveButton("تمام",null).show());setting("تسجيل الخروج","",()->SecureDialog.builder(this).setTitle("تسجيل الخروج؟").setMessage("ستتوقف الإشعارات حتى تدخل مجددًا.").setPositiveButton("خروج",(d,w)->{stopService(new Intent(this,RealtimeService.class));Api.job(()->Api.request(this,"/auth/v1/logout?scope=local","POST",new JSONObject(),true),e->{if(e!=null){RealtimeService.start(this);Ui.toast(this,"تعذر تسجيل الخروج. تحقق من الاتصال.");return;}
    Prefs.sp(this).edit().remove("token").remove("refresh").remove("expires").commit();
    ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancelAll();welcome();});}).setNegativeButton("إلغاء",null).show());Ui.space(body,22);TextView foot=Ui.bold(this,"YOYO  ♥  إلكم وبس",15,Ui.C_MUTED);foot.setGravity(Gravity.CENTER);body.addView(foot);}
 void invitePerson(){String saved=Prefs.get(this,"last_invitation");if(!saved.isEmpty()){showInvitation(saved);return;}createInvitation();}
 void createInvitation(){SecureDialog.builder(this).setTitle("إنشاء دعوة").setMessage("الرمز للشخص التالي ويُستخدم مرة واحدة. إنشاء رمز جديد يلغي الرمز السابق غير المستخدم.").setPositiveButton("إنشاء دعوة",(dialog,which)->{
  final JSONObject[] result={null};Api.job(()->result[0]=new JSONObject(Api.request(this,"/functions/v1/yoyo-native-invite","POST",new JSONObject(),true)),err->{
   if(isFinishing()||isDestroyed())return;if(err!=null){Ui.toast(this,err);return;}
   String code=Invitation.extract(result[0].optString("invite"));if(code.isEmpty()){Ui.toast(this,"لم يصل رمز صالح. حاول إنشاء الدعوة مجددًا.");return;}Prefs.put(this,"last_invitation",code);showInvitation(code);
  });}).setNegativeButton("إلغاء",null).show();}
 void showInvitation(String code){
  LinearLayout box=Ui.col(this);Ui.pad(box,24,12,24,16);box.addView(Ui.text(this,"رمز الدعوة — يُدخل مرة واحدة",16,Ui.C_MUTED));
  TextView value=Ui.bold(this,code,28,Ui.C_ACCENT);value.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);value.setGravity(Gravity.CENTER);value.setTextIsSelectable(true);Ui.pad(value,8,18,8,18);box.addView(value);
  TextView copy=Ui.button(this,"نسخ الرمز فقط",()->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("رمز الدعوة",code));Ui.toast(this,"تم نسخ الرمز فقط؛ أرسله للشخص الثاني");});box.addView(copy,new LinearLayout.LayoutParams(-1,Ui.dp(this,54)));Ui.space(box,12);
  TextView share=Ui.button(this,"مشاركة الرابط والرمز",()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,Invitation.message(code)),"مشاركة الدعوة")));box.addView(share,new LinearLayout.LayoutParams(-1,Ui.dp(this,54)));Ui.space(box,12);
  box.addView(Ui.text(this,"إذا استخدم الشخص السابق هذا الرمز، أنشئ دعوة جديدة للشخص التالي.",13,Ui.C_MUTED));
  SecureDialog.builder(this).setTitle("دعوتك جاهزة").setView(box).setPositiveButton("إغلاق",null).setNeutralButton("إنشاء رمز جديد",(d,w)->createInvitation()).show();
 }

 protected void onResume(){super.onResume();if(body!=null)renderContent();ContextCompat.registerReceiver(this,events,new IntentFilter(RealtimeService.ACTION_EVENT),ContextCompat.RECEIVER_NOT_EXPORTED);if(Prefs.hasProfile(this)){RealtimeService.start(this);Api.job(()->{Api.sync(this,false);},e->{if(e!=null)Api.job(()->Api.report(this,"main_resume",new Exception(e),""),x->{});else renderContent();});}}protected void onPause(){if(peerViewer!=null){Moments.Viewer v=peerViewer;v.protectHost();v.dialog.dismiss();}unregisterReceiver(events);super.onPause();}
}
