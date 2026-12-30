import { createClient } from "npm:@supabase/supabase-js@2.57.4";
const base=Deno.env.get('SUPABASE_URL')!,options={auth:{persistSession:false,autoRefreshToken:false}};
const admin=createClient(base,Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!,options);
const out=(error:string,field='general',status=400,code='')=>Response.json({error,field,code},{status});
const hash=async(s:string)=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(s)))).map(x=>x.toString(16).padStart(2,'0')).join('');
const extractInvite=(v:unknown)=>{
  const raw=String(v||'').normalize('NFKC').trim().toUpperCase();
  const m=raw.match(/[A-HJ-NP-Z2-9]{12}/);
  return m?.[0]||'';
};
Deno.serve(async(req:Request)=>{
 if(req.method!=='POST')return out('الطلب غير مدعوم','general',405);
 try{
  const raw=await req.text();if(raw.length>4500)return out('الطلب أكبر من المسموح');
  const b=JSON.parse(raw),name=String(b.name||'').normalize('NFKC').trim().replace(/\s+/gu,' '),password=await hash('rose:'+String(b.phone||'')+':'+extractInvite(b.invite));
  if(name.length<2||name.length>60)return out('اكتب اسمك من حرفين إلى 60 حرفًا. العربي والمسافات مسموحة.','name');
  if(/[\p{Cc}\p{Cf}]/u.test(name))return out('الاسم يحتوي علامة غير ظاهرة. امسحه واكتبه من جديد.','name');
  if(password.length<8)return out('كلمة المرور قصيرة: اكتب 8 أحرف أو أرقام على الأقل.','password');
  if(password.length>128)return out('كلمة المرور طويلة جدًا؛ الحد 128 حرفًا.','password');
  const key=String(b.public_key||'');
  const recovering=b.recover===true;
  try{await crypto.subtle.importKey('spki',Uint8Array.from(atob(key),c=>c.charCodeAt(0)),{name:'RSA-OAEP',hash:'SHA-256'},false,['encrypt']);}catch{return out('تعذر تهيئة هذا الجهاز. أغلق التطبيق وافتحه مجددًا.');}
  const phone=String(b.phone||'').trim();
  if(!/^\+[1-9][0-9]{7,14}$/.test(phone)||!extractInvite(b.invite))return out("تحقق من الرقم الدولي ورمز التفعيل","general");
  const username='u_'+(await hash('rose:'+phone)).slice(0,20);
  let lookup=await admin.from('yoyo_native_profiles').select('*').eq('username',username).maybeSingle();
  if(lookup.error)return out('تعذر الاتصال. حاول مجددًا.','general',503);

  if(lookup.error)return out('تعذر الاتصال. حاول مجددًا.','general',503);
  const client=createClient(base,Deno.env.get('SUPABASE_ANON_KEY')!,options);let profile=lookup.data;
  if(!profile){
   if(recovering)return out('الحساب غير موجود بهذا الاسم. استخدم الاسم الذي سجلت به أول مرة.','name',404);
   const invite=extractInvite(b.invite);
   const bound=await admin.from('yoyo_native_profiles').select('id').eq('public_key',key).maybeSingle();
   if(bound.error)return out('تعذر الاتصال. حاول مجددًا.','general',503);
   if(bound.data)return out('هذا الجهاز لديه حساب. استخدم الاسم الذي سجلت به أول مرة وكلمة مروره.','name',409);
   if(!invite)return out('لأول دخول، الصق رمز الدعوة أو رسالة الدعوة كاملة كما وصلتك.','invite',403,'invite_required');
   const tokenHash=await hash(invite);
   const claim=await admin.from('yoyo_native_invites').update({claimed:true}).eq('token_hash',tokenHash).eq('claimed',false).select('slot').maybeSingle();
   if(claim.error)return out('تعذر تفعيل الحساب. حاول مجددًا.','general',503);
   if(!claim.data)return out('رمز الدعوة غير صحيح أو استُخدم. اطلب رمزًا جديدًا من صاحب التطبيق.','invite',403,'invite_invalid');
   const slot=claim.data.slot;
   const release=()=>admin.from('yoyo_native_invites').update({claimed:false}).eq('slot',slot).eq('token_hash',tokenHash);
   const created=await admin.auth.admin.createUser({email:username+'@yoyo-native.invalid',password,email_confirm:true,app_metadata:{yoyo_native:true}});
   if(created.error||!created.data.user){await release();return out('تعذر إنشاء الحساب. جرّب اسمًا مختلفًا أو حاول مجددًا.','name',409);}
   const inserted=await admin.from('yoyo_native_profiles').insert({id:created.data.user.id,slot,username,name,public_key:key}).select('*').single();
   if(inserted.error){await admin.auth.admin.deleteUser(created.data.user.id);await release();return out('تعذر حفظ الحساب. حاول مجددًا.','general',503);}
   profile=inserted.data;
  }
  const auth=await client.auth.signInWithPassword({email:profile.username+'@yoyo-native.invalid',password});
  if(auth.error||!auth.data.session){if(auth.error?.status===429)return out('محاولات كثيرة. انتظر قليلًا ثم حاول مجددًا.','general',429);return out('تحقق من رقم الهاتف ورمز التفعيل.','password',401);}
  if(profile.public_key!==key){
   if(!recovering){await client.auth.signOut({scope:"local"});return out('تم التحقق من كلمة المرور. هذا التثبيت يحتاج استرجاع الحساب.','recovery',409,'recovery_required');}
   const bound=await admin.from('yoyo_native_profiles').select('id').eq('public_key',key).neq('id',profile.id).maybeSingle();
   if(bound.error||bound.data){await client.auth.signOut({scope:"local"});return out('هذا التثبيت مرتبط بحساب آخر. استخدم جهاز حسابك.','general',409);}
   const revoked=await client.auth.signOut({scope:"others"});
   if(revoked.error){await client.auth.signOut({scope:"local"});return out('تعذر إنهاء الجلسات السابقة. حاول مجددًا.','general',503);}
   const changedAt=new Date().toISOString();
   const history=[...(profile.key_history||[]),{public_key:profile.public_key,retired_at:changedAt}];
   const updated=await admin.from('yoyo_native_profiles').update({public_key:key,key_history:history,key_changed_at:changedAt})
    .eq('id',auth.data.user.id).eq('public_key',profile.public_key).select('*').maybeSingle();
   if(updated.error||!updated.data){await client.auth.signOut({scope:"local"});return out('تعذر إكمال الاسترجاع. حاول الدخول مجددًا.','general',409);}
   profile=updated.data;
  }
  return Response.json({session:auth.data.session,profile});
 }catch{return out('تعذر الاتصال. حاول مجددًا.','general',503);}
});
