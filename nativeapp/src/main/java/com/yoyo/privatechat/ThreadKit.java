package com.yoyo.privatechat;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.*;
import static com.yoyo.privatechat.Ui.*;

final class ThreadKit {
 final ChatActivity a;
 final TextView pin,jump;
 int unseen;
 Set<String> known;
 String key(String k){return Prefs.phone(a)+a.phone+k;}
 String get(String k){return Prefs.get(a,key(k));}
 void put(String k,String s){Prefs.put(a,key(k),s);}
 ThreadKit(ChatActivity a){
  this.a=a;pin=bold(a,"",14,C_TEXT);jump=bold(a,"",15,C_TEXT);
  for(TextView t:new TextView[]{pin,jump}){Rose.glass(t,false,24);pad(t,14,10,14,10);t.setMaxLines(1);t.setVisibility(View.GONE);}
  jump.setOnClickListener(v->{a.bottom();reset();});
 }
 void reset(){unseen=0;jump.setVisibility(View.GONE);}
 void go(String id){View v=a.messages.findViewWithTag(id);if(v!=null)a.scroll.smoothScrollTo(0,Math.max(0,v.getTop()-40));}
 static final Set<String> running=Collections.synchronizedSet(new HashSet<>());
 static void queue(Context c,JSONObject m)throws Exception{
  m.put("status","queued");
  EventStore db=EventStore.get(c);
  db.save(c,m);
  if(!db.exists(m.getString("id")))throw new Exception("تعذّر حفظ الرسالة");
  Api.changed(c);
  Context app=c.getApplicationContext();
  Api.outgoing(()->upload(app,m),e->{});
 }
 static void upload(Context c,JSONObject m)throws Exception{
  String id=m.getString("id");
  if(!Prefs.phone(c).equals(m.optString("from"))||!running.add(id))return;
  try{
    JSONObject copy=new JSONObject(m.toString());
    copy.remove("status");
    Api.send(c,copy);
  }catch(Exception err){
    if(err instanceof java.io.IOException)return;
    JSONArray rows=new JSONArray(Api.request(c,"/rest/v1/yoyo_native_events?select=id&id=eq."+UUID.fromString(id),"GET",null,true));
    if(rows.length()>0)EventStore.get(c).updateStatus(c,id,false,false);
    else if(!(err instanceof java.net.SocketTimeoutException))toastLater(c,err);
  }finally{running.remove(id);}
 }
 static long last;
 static void toastLater(Context c,Exception err){
  if(System.currentTimeMillis()-last<60000)return;last=System.currentTimeMillis();
  new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(Gate.open)toast(c,"رسالة معلّقة، تأكد من الاتصال وحالة الحساب");});
 }
 static void retry(Context c)throws Exception{
  for(JSONObject m:EventStore.get(c).pending(c))upload(c,m);
 }
 void op(JSONObject target,String op,String value){
  try{queue(a,Api.base(a,a.phone,"chat").put("op",op).put("target",target.getString("id")).put("text",value));a.refresh();}
  catch(Exception e){toast(a,"تعذر حفظ التغيير");}
 }
 List<JSONObject> list(){
  List<JSONObject> all=EventStore.get(a).list(a,a.phone,"chat");
  Map<String,JSONObject> byId=new LinkedHashMap<>();
  for(JSONObject m:all)if(!m.has("op"))byId.put(m.optString("id"),m);
  for(JSONObject e:all)if(e.has("op"))try{
    JSONObject m=byId.get(e.optString("target"));if(m==null||m.optBoolean("deleted"))continue;
    String who=e.getString("from"),value=e.optString("text"),op=e.optString("op");
    if(op.equals("emoji"))m.put(who.equals(a.phone)?"peerEmoji":"myEmoji",value);
    if(!who.equals(m.optString("from")))continue;
    if(op.equals("edit")&&m.optString("media").isEmpty())m.put("text",value).put("edited",true);
    if(op.equals("delete"))m.put("deleted",true).put("text","تم حذف الرسالة").put("data","").put("media","").put("reply","").put("myEmoji","").put("peerEmoji","");
  }catch(Exception ignored){}
  for(JSONObject m:byId.values())try{
    JSONObject original=byId.get(m.optString("replyId"));
    if(original!=null&&!m.optBoolean("deleted"))m.put("reply",Quote.of(original).text);
  }catch(Exception ignored){}
  return new ArrayList<>(byId.values());
 }
 void update(List<JSONObject> list,boolean follow){
  Set<String> ids=new HashSet<>();
  pin.setVisibility(View.GONE);
  for(JSONObject m:list){
   String id=m.optString("id");ids.add(id);
   if(id.equals(get("pin"))&&!m.optBoolean("deleted")){
    pin.setVisibility(View.VISIBLE);pin.setText("📌  "+Quote.of(m).text);pin.setOnClickListener(v->go(id));
   }
   if(!follow&&known!=null&&!known.contains(id)&&a.phone.equals(m.optString("from")))unseen++;
  }
  known=ids;
  if(follow)reset();else if(unseen>0){jump.setText("↓  "+unseen);jump.setVisibility(View.VISIBLE);}
 }
 void copy(String s){
  ((ClipboardManager)a.getSystemService("clipboard")).setPrimaryClip(ClipData.newPlainText("YOYO",s));toast(a,"تم النسخ");
 }
 void menu(JSONObject m){
  String id=m.optString("id"),txt=m.optString("text");
  if(m.optBoolean("deleted"))return;
  Dialog d=new Dialog(a);d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout panel=col(a);panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);Rose.glass(panel,false,24);pad(panel,14,12,14,12);
  LinearLayout bar=row(a);panel.addView(bar);
  for(String s:new String[]{"❤️","😂","😍","🥹","😢","👍"}){
    TextView v=text(a,s,22,C_TEXT);pad(v,6,8,6,8);bar.addView(v);
    v.setOnClickListener(w->{d.dismiss();op(m,"emoji",s.equals(m.optString("myEmoji"))?"":s);});
  }
  Map<String,Runnable> options=new LinkedHashMap<>();
  options.put("رد",()->Quote.choose(a,m));
  if("voice".equals(m.optString("media")))options.put("تحويل الصوت إلى نص",()->a.transcript.begin(m));
  if(!txt.isEmpty())options.put("نسخ",()->copy(txt));
  java.util.regex.Matcher links=android.util.Patterns.WEB_URL.matcher(txt);
  if(links.find()){String link=links.group();options.put("نسخ الرابط",()->copy(link));}
  if(Prefs.phone(a).equals(m.optString("from"))){
    if(m.optString("media").isEmpty())options.put("تعديل",()->{
     EditText input=input(a,"الرسالة",false);input.setText(txt);
     SecureDialog.builder(a).setView(input).setPositiveButton("حفظ",(x,i)->{
      String value=input.getText().toString().trim();if(value.length()>0&&value.length()<=8000)op(m,"edit",value);
     }).show();
    });
    options.put("حذف لدى الجميع",()->SecureDialog.builder(a).setMessage("حذف الرسالة للطرفين؟").setPositiveButton("حذف",(x,i)->op(m,"delete","")).setNegativeButton("إلغاء",null).show());
  }
  options.put(id.equals(get("pin"))?"إلغاء التثبيت":"تثبيت",()->{put("pin",id.equals(get("pin"))?"":id);a.refresh();});
  options.put(get(id).isEmpty()?"☆ إضافة للمفضلة":"★ إزالة من المفضلة",()->put(id,get(id).isEmpty()?"1":""));
  options.put("التفاصيل",()->SecureDialog.builder(a).setMessage("الإرسال  "+date(m.optLong("ts"))+"\nالاستلام  "+date(time(a,id,"delivered"))+"\nالقراءة  "+date(time(a,id,"read"))).show());
  for(String s:options.keySet()){
   TextView v=bold(a,s,16,C_TEXT);pad(v,12,11,12,11);panel.addView(v);v.setOnClickListener(w->{d.dismiss();options.get(s).run();});
  }
  ScrollView sc=new ScrollView(a);sc.addView(panel);d.setContentView(sc);d.show();
 }
 static String date(long t){return t==0?"—":new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date(t));}
 static long time(Context c,String id,String k){return Prefs.sp(c).getLong(id+k,0);}
 static void note(Context c,String id,String k){if(time(c,id,k)==0)Prefs.sp(c).edit().putLong(id+k,ServerTime.now()).apply();}
 void tools(){
  SecureDialog.builder(a).setItems(new String[]{"بحث","المفضلة","معرض المحادثة","كتم الإشعارات"},(x,i)->{
   if(i==3){SecureDialog.builder(a).setItems(new String[]{"ساعة","٨ ساعات","يوم","دائمًا","إلغاء الكتم"},(d,n)->Prefs.sp(a).edit().putLong("mute"+a.phone,System.currentTimeMillis()+3600000L*new int[]{1,8,24,876000,0}[n]).apply()).show();return;}
   EditText q=input(a,"كلمة أو تاريخ  yyyy-MM-dd",false);
   SecureDialog.builder(a).setView(q).setItems(new String[]{"الكل","صور","فويس","روابط","نص","ملفات"},(y,n)->{
    List<String> labels=new ArrayList<>(),ids=new ArrayList<>();
    for(JSONObject m:list()){
     String id=m.optString("id"),media=m.optString("media"),text=m.optString("text");
     boolean link=android.util.Patterns.WEB_URL.matcher(text).find();
     if(m.optBoolean("deleted")||i==1&&get(id).isEmpty()||i==2&&!link&&media.isEmpty()||n==1&&!media.equals("image")||n==2&&!media.equals("voice")||n==3&&!link||n==4&&!media.isEmpty()||n==5&&!media.equals("file"))continue;
     String line=date(m.optLong("ts"))+"  "+Quote.of(m).text;
     if(line.contains(q.getText().toString().trim())){labels.add(line);ids.add(id);}
    }
    if(ids.isEmpty())toast(a,"ما في نتائج");else SecureDialog.builder(a).setItems(labels.toArray(new String[0]),(z,j)->go(ids.get(j))).show();
   }).show();
  }).show();
 }
}
