import { createClient } from "npm:@supabase/supabase-js@2.57.4";
const url=Deno.env.get("SUPABASE_URL")!;
const opts={auth:{persistSession:false,autoRefreshToken:false}};
const db=createClient(url,Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,opts);
const reply=(value:unknown,status=200)=>Response.json(value,{status,headers:{"Cache-Control":"no-store"}});
const deny=()=>reply({error:"تعذر التحقق من الجهاز المسجل"},403);
const bytes=(s:string)=>Uint8Array.from(atob(s),c=>c.charCodeAt(0));
const uuid=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
Deno.serve(async req=>{
 if(req.method!=="POST")return deny();
 try{
  const text=await req.text();
  if(text.length>1500)return deny();
  const {id,nonce,ts,signature,clock}=JSON.parse(text);
  if(clock===true)return reply({ts:Date.now()});
  if(!uuid.test(id)||!uuid.test(nonce)||!Number.isSafeInteger(ts)||Math.abs(Date.now()-ts)>60000||typeof signature!=="string")return deny();
  const {data:p}=await db.from("yoyo_native_profiles").select("id,username,public_key").eq("id",id).single();
  if(!p)return deny();
  const key=await crypto.subtle.importKey("spki",bytes(p.public_key),{name:"RSASSA-PKCS1-v1_5",hash:"SHA-256"},false,["verify"]);
  const data=new TextEncoder().encode("rose-device-login-v1:"+id+":"+ts+":"+nonce);
  if(!await crypto.subtle.verify("RSASSA-PKCS1-v1_5",key,bytes(signature),data))return deny();
  const {error}=await db.from("rose_login_nonces").insert({nonce});
  if(error)return deny();
  await db.from("rose_login_nonces").delete().lt("used_at",new Date(Date.now()-300000).toISOString());
  const user=await db.auth.admin.getUserById(id);
  const email=user.data.user?.email;
  if(!email||email!==p.username+"@yoyo-native.invalid"||user.data.user?.app_metadata.yoyo_native!==true)return deny();
  const link=await db.auth.admin.generateLink({type:"magiclink",email});
  if(link.data.user?.id!==id||!link.data.properties?.hashed_token)return deny();
  const client=createClient(url,Deno.env.get("SUPABASE_ANON_KEY")!,opts);
  const auth=await client.auth.verifyOtp({type:"email",token_hash:link.data.properties.hashed_token});
  if(auth.data.user?.id!==id||!auth.data.session)return deny();
  const current=await db.from("yoyo_native_profiles").select("public_key").eq("id",id).single();
  if(current.data?.public_key!==p.public_key){await client.auth.signOut({scope:"local"});return deny();}
  return reply({session:auth.data.session});
 }catch{return deny();}
});
