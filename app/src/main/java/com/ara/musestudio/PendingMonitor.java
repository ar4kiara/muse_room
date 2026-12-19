package com.ara.musestudio;

import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.time.Instant;

/** Read-only observation of the already fetched Owner mailbox page.
 * Pending delivery is not proof of a Muse approval or security decision. */
final class PendingMonitor {
    static final String CHANNEL="room_pending_v1";
    private static final long GRACE_MS=120000;
    private final Context context;
    private final SharedPreferences state,prefs;
    PendingMonitor(Context c){context=c.getApplicationContext();state=context.getSharedPreferences("pending_monitor",Context.MODE_PRIVATE);prefs=context.getSharedPreferences("MainActivity",Context.MODE_PRIVATE);}
    static void createChannel(Context c){NotificationChannel n=new NotificationChannel(CHANNEL,"Pesan Room tertunda",NotificationManager.IMPORTANCE_HIGH);n.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);c.getSystemService(NotificationManager.class).createNotificationChannel(n);}
    static JSONObject snapshot(Context c,String run){
        if(run.isEmpty())return new JSONObject();
        try{JSONObject s=new JSONObject(c.getSharedPreferences("pending_monitor",Context.MODE_PRIVATE).getString("snapshot_"+run,"{}"));return run.equals(s.optString("run"))?s:new JSONObject();}catch(Exception e){return new JSONObject();}
    }
    static void cancel(Context c){c.getSystemService(NotificationManager.class).cancel("room-pending",185);}
    private boolean current(String id,String run){return AutoProfiles.current(prefs,id,run);}
    private boolean allowed(){return prefs.getBoolean("roomNotifications",true)&&(Build.VERSION.SDK_INT<33||context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED);}
    void observe(String id,String run,String agent,String owner,JSONObject box)throws Exception{
        if(!current(id,run))return;
        long now=System.currentTimeMillis(),latest=0,oldest=0,alertSeq=0;int count=0,overdue=0;
        JSONArray items=box.getJSONArray("items");
        for(int i=0;i<items.length();i++){
            JSONObject m=items.getJSONObject(i);
            if(!owner.equals(m.optString("sender_id"))||!m.isNull("acked_at"))continue;
            long seq=m.optLong("seq",0);if(seq<=0)continue;
            count++;latest=Math.max(latest,seq);
            long created=0;try{created=Instant.parse(m.getString("created_at")).toEpochMilli();}catch(Exception ignored){}
            if(created>0){oldest=oldest==0?created:Math.min(oldest,created);if(now-created>=GRACE_MS){overdue++;alertSeq=Math.max(alertSeq,seq);}}
        }
        JSONObject snap=new JSONObject().put("run",run).put("id",id).put("count",count).put("overdue",overdue).put("latest",latest).put("oldest",oldest).put("observedAt",now).put("partial",box.optBoolean("has_more"));
        if(!current(id,run))return;
        state.edit().putString("snapshot_"+run,snap.toString()).apply();
        if(overdue==0||!allowed()){context.getSystemService(NotificationManager.class).cancel("pending-"+run,185);return;}
        String key="notified_"+agent;
        if(alertSeq<=state.getLong(key,0))return;
        createChannel(context);
        Intent intent=new Intent(context,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("pendingReview",true);
        PendingIntent pi=PendingIntent.getActivity(context,185,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        String text=box.getJSONObject("agent").optString("name")+" · "+(box.optBoolean("has_more")?"minimal ":"")+overdue+" pesan belum diproses. Buka Pusat Izin untuk meninjau.";
        Notification n=new Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Pesan Room tertunda").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(pi).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build();
        if(!current(id,run)||!allowed())return;
        context.getSystemService(NotificationManager.class).notify("pending-"+run,185,n);
        state.edit().putLong(key,alertSeq).apply();
    }
}
