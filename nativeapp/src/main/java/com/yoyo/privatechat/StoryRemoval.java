package com.yoyo.privatechat;

import android.content.Context;
import org.json.*;
import java.util.*;

final class StoryRemoval {
    static void delete(Context c,JSONObject item)throws Exception{
        String owner=Prefs.phone(c);
        if(owner.isEmpty()||!owner.equals(item.getString("from"))||!"story".equals(item.getString("type")))
            throw new SecurityException("فقط صاحب الستوري يقدر يحذفها");
        String id=UUID.fromString(item.getString("id")).toString();
        String path="/rest/v1/yoyo_native_events?select=id&kind=eq.story&id=eq."+id+"&sender=eq."+owner;
        JSONArray result=new JSONArray(Api.request(c,path,"DELETE",null,true));
        if(result.length()==0&&new JSONArray(Api.request(c,path,"GET",null,true)).length()!=0)
            throw new Exception("تعذّر حذف الستوري");
        EventStore.get(c).removeStory(owner,id);
        Api.changed(c);
    }
    // Compare only IDs present before the request, so a concurrent new story survives.
    static void reconcile(Context c)throws Exception{
        String owner=Prefs.phone(c);
        if(owner.isEmpty())return;
        EventStore db=EventStore.get(c);
        List<String> ids=db.storyIds(owner);
        for(int i=0;i<ids.size();i+=30){
            List<String> batch=ids.subList(i,Math.min(ids.size(),i+30));
            String filter=android.text.TextUtils.join(",",batch);
            JSONArray rows=new JSONArray(Api.request(c,"/rest/v1/yoyo_native_events?select=id&kind=eq.story&id=in.("+filter+")&limit=30","GET",null,true));
            if(!owner.equals(Prefs.phone(c)))return;
            Set<String> missing=new HashSet<>(batch);
            for(int n=0;n<rows.length();n++)missing.remove(rows.getJSONObject(n).getString("id"));
            for(String id:missing)db.removeStory(owner,id);
            if(!missing.isEmpty())Api.changed(c);
        }
    }
}
