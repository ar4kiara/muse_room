package com.ara.musestudio;

import android.content.*;
import android.app.NotificationManager;
import org.json.*;
import java.util.*;

final class AutoProfiles {
    static SharedPreferences settings(Context c){return c.getSharedPreferences("MainActivity",0);}
    static String run(SharedPreferences prefs,String id){
        if(id.isEmpty())return "";
        if(id.equals(prefs.getString("wakePilotId","")))return prefs.getString("wakePilotRun","");
        return prefs.getString("autoRun_"+id,"");
    }
    static boolean current(SharedPreferences p,String id,String token){
        return !token.isEmpty()&&token.equals(run(p,id));
    }
    static boolean any(Context c){
        for(String k:settings(c).getAll().keySet())if(k.startsWith("autoRun_"))return true;
        return false;
    }
    static void enable(Context c,JSONObject a){
        String id=a.optString("id");
        String token=UUID.randomUUID().toString();
        c.getSharedPreferences("wake_pilot",0).edit().putLong("since_"+token,System.currentTimeMillis()).apply();
        settings(c).edit().putString("autoRun_"+id,token)
            .putString("autoAgent_"+id,a.optString("agentId")).putString("autoProfile_"+id,QuotaSync.profile(a)).apply();
    }
    static void remove(Context c,String id){
        SharedPreferences p=settings(c);
        String run=run(p,id);
        SharedPreferences.Editor edit=p.edit().remove("autoRun_"+id).remove("autoAgent_"+id).remove("autoProfile_"+id);
        if(id.equals(p.getString("wakePilotId","")))edit.remove("wakePilotId").remove("wakePilotRun");
        edit.apply();
        if(!run.isEmpty()){
            c.getSystemService(NotificationManager.class).cancel("pending-"+run,185);
            c.getSharedPreferences("pending_monitor",0).edit().remove("snapshot_"+run).apply();
            c.getSharedPreferences("wake_pilot",0).edit().remove("since_"+run).remove("live_"+run).remove("status_"+run).remove("cursor_"+run).remove("browser_denied_"+run).apply();
        }
    }
    static void decorate(Context c,JSONObject data,JSONArray rows)throws JSONException{
        SharedPreferences p=settings(c),state=c.getSharedPreferences("wake_pilot",0);
        int n=0;
        for(int i=0;i<rows.length();i++){
            JSONObject a=rows.getJSONObject(i);
            String token=run(p,a.optString("id"));
            if(token.isEmpty())continue;
            n++;
            a.put("autoEnabled",true).put("autoStatus",state.getString("live_"+token,"Menunggu pemeriksaan"))
                .put("pending",PendingMonitor.snapshot(c,token));
        }
        data.put("autoCount",n);
    }
}

