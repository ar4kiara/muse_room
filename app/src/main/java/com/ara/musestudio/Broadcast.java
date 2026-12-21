package com.ara.musestudio;

import android.content.*;
import org.json.*;
import java.util.*;

final class Broadcast {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("broadcast_v1",0);}
    static boolean active(Context c){return prefs(c).getBoolean("active",false);}
    static JSONObject status(Context c)throws JSONException{
        SharedPreferences p=prefs(c);
        return new JSONObject().put("active",active(c)).put("occupied",InvitationRunner.active(c)&&!active(c))
            .put("paused",p.getBoolean("paused",false)).put("stop",p.getBoolean("stop",false))
            .put("due",p.getLong("due",0)).put("items",new JSONArray(p.getString("items","[]")))
            .put("history",new JSONArray(p.getString("history","[]")));
    }
    static JSONObject act(Context c,JSONObject j)throws Exception{
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor edit=p.edit();
        String op=j.getString("op");
        if(op.equals("castStatus"))return status(c);
        if(op.equals("castStart")||op.equals("castRetry")){
            if(InvitationRunner.active(c))throw new IllegalStateException();
            boolean retry=op.equals("castRetry");
            String text=retry?p.getString("text",""):j.getString("text").trim();
            long now=System.currentTimeMillis(),due=retry?now:Math.max(now,j.optLong("due"));
            if(text.isEmpty()||text.length()>4000||due-now>86400000)throw new IllegalArgumentException();
            JSONObject previous=status(c);
            JSONArray ids=new JSONArray(),items=new JSONArray(),old=previous.getJSONArray("items");
            if(retry){
                for(int i=0;i<old.length();i++){
                    JSONObject r=old.getJSONObject(i);
                    if("failed".equals(r.getString("status")))ids.put(r.getString("profile"));
                }
            }else ids=j.getJSONArray("ids");
            if(ids.length()<1||ids.length()>31)throw new IllegalArgumentException();
            JSONArray profiles=new JSONArray(c.getSharedPreferences("MainActivity",0).getString("profiles","[]"));
            Set<String> seen=new HashSet<>();
            for(int i=0;i<ids.length();i++){
                String id=ids.getString(i);
                for(int k=0;k<profiles.length();k++){
                    JSONObject a=profiles.getJSONObject(k);
                    if(!id.equals(a.getString("id")))continue;
                    String slot=QuotaSync.profile(a);
                    if(slot.isEmpty()||!seen.add(slot))throw new IllegalArgumentException();
                    items.put(new JSONObject().put("profile",id).put("name",a.optString("label",id))
                        .put("slot",slot).put("status","queued"));
                }
            }
            if(items.length()!=ids.length())throw new IllegalArgumentException();
            if(old.length()>0){
                JSONArray history=new JSONArray().put(new JSONObject().put("at",previous.getLong("due")).put("items",old));
                JSONArray older=previous.getJSONArray("history");
                for(int i=0;i<Math.min(older.length(),9);i++)history.put(older.get(i));
                edit.putString("history",history.toString());
            }
            edit.putString("text",text).putLong("due",due).putString("items",items.toString())
                .putBoolean("paused",false).putBoolean("stop",false).putBoolean("active",true);
        }else if(op.equals("castClear")&&!active(c))edit.clear();
        else if(active(c)&&op.equals("castStop"))edit.putBoolean("stop",true).putBoolean("paused",false);
        else if(active(c)&&(op.equals("castPause")||op.equals("castResume")))edit.putBoolean("paused",op.equals("castPause"));
        else throw new IllegalStateException();
        if(!edit.commit())throw new java.io.IOException();
        return status(c);
    }
}
