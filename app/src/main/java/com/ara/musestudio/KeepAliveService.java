package com.ara.musestudio;

import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.WebView;
import androidx.webkit.*;
import org.json.*;
import java.util.*;

public final class KeepAliveService extends Service {
    static volatile boolean running=false;
    static volatile String notificationStatus="Belum diperiksa";
    static volatile String wakeStatus="Nonaktif";
    private static final String CHANNEL="keep_slots";
    private static KeepAliveService instance;
    private static boolean activityVisible=true;
    private static final Map<String,String> slotUrls=new HashMap<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private RoomNotifier notifier;
    private BackgroundSlots slots;
    private WakePilot wakePilot;
    private ProjectRunner projects; private InvitationRunner invites;
    private final Runnable tick=new Runnable(){public void run(){
        if(!running)return;
        android.content.SharedPreferences prefs=getSharedPreferences("MainActivity",MODE_PRIVATE);
        boolean enabled=prefs.getBoolean("roomNotifications",true);
        if(enabled)notifier.poll();else notificationStatus="Nonaktif";
        if(wakePilot!=null)wakePilot.poll();
        if(projects!=null)projects.poll();if(invites!=null)invites.poll();
        if(!activityVisible)QuotaSync.get(KeepAliveService.this).background(prefs.getBoolean("quotaBackground",false)&&!getSystemService(android.os.PowerManager.class).isPowerSaveMode());
        syncSlots();
        ui.postDelayed(this,30000);
    }};
    static void setActivityVisible(boolean visible){activityVisible=visible;if(instance!=null)instance.syncSlots();}
    static void rememberSlotUrl(String id,String url){slotUrls.put(id,url);}
    static long heartbeat(Context c,String id){return c.getSharedPreferences("background_slots",MODE_PRIVATE).getLong(id,0);}
    void releaseSlot(String id){if(slots!=null)slots.remove(id);}
    private void syncSlots(){
        if(slots==null)return;
        android.content.SharedPreferences p=getSharedPreferences("MainActivity",MODE_PRIVATE);
        if(activityVisible||!p.getBoolean("keepEnabled",false)){slots.clear();return;}
        try{slots.sync(new JSONArray(p.getString("profiles","[]")),slotUrls);}catch(Exception ignored){}
    }
    @Override public void onCreate(){
        super.onCreate();instance=this;notifier=new RoomNotifier(this);slots=new BackgroundSlots(this);wakePilot=new WakePilot(this);projects=new ProjectRunner(this);invites=new InvitationRunner(this);
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Layanan ARA Muse",NotificationManager.IMPORTANCE_LOW));
        RoomNotifier.createChannel(this);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        Intent open=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Intent stop=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("stopKeepAlive",true);
        PendingIntent openPI=PendingIntent.getActivity(this,81,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPI=PendingIntent.getActivity(this,82,stop,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("ARA Muse Studio").setContentText(Broadcast.active(this)?"Antrean broadcast Muse":InvitationRunner.active(this)?"Memproses undangan Muse":ProjectRunner.any(this)?"Proyek aktif · Memeriksa jawaban Room":"Layanan notifikasi & sesi aktif").setContentIntent(openPI).setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Atur",openPI).build();
        try{startForeground(821,n);running=true;}catch(RuntimeException e){running=false;stopSelf();return START_NOT_STICKY;}
        if(intent!=null&&RoomNotifier.ACTION_REPLY.equals(intent.getAction()))notifier.reply(intent);
        ui.removeCallbacks(tick);ui.post(tick);
        return (InvitationRunner.active(this)||ProjectRunner.any(this))?START_STICKY:START_NOT_STICKY;
    }
    void projectsIdle(){if(InvitationRunner.active(this))return;
        SharedPreferences p=getSharedPreferences("MainActivity",MODE_PRIVATE);
        if(!p.getBoolean("roomNotifications",true)&&!p.getBoolean("keepEnabled",false)&&!p.getBoolean("quotaBackground",false)&&!AutoProfiles.any(this)&&p.getString("wakePilotId","").isEmpty()){stopSelf();return;}
        Intent open=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,81,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        startForeground(821,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("ARA Muse Studio").setContentText("Layanan notifikasi & sesi aktif").setContentIntent(pi).setOngoing(true).build());
    }
    @Override public void onDestroy(){running=false;QuotaSync.get(this).background(false);notificationStatus="Layanan berhenti";ui.removeCallbacksAndMessages(null);if(slots!=null)slots.clear();if(notifier!=null)notifier.close();if(wakePilot!=null)wakePilot.close();if(invites!=null)invites.close();if(projects!=null)projects.close();if(instance==this)instance=null;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}

