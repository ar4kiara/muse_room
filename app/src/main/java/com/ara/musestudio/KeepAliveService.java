package com.ara.musestudio;
import android.app.*;
import android.content.*;
import android.os.IBinder;

public final class KeepAliveService extends Service {
    static volatile boolean running=false;
    private static final String CHANNEL="keep_slots";
    @Override public void onCreate(){super.onCreate();NotificationManager manager=getSystemService(NotificationManager.class);manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Always Active",NotificationManager.IMPORTANCE_LOW));}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        Intent open=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Intent stop=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("stopKeepAlive",true);
        PendingIntent openPI=PendingIntent.getActivity(this,81,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPI=PendingIntent.getActivity(this,82,stop,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("ARA Muse Studio · Always Active").setContentText("Slot browser terpilih dijaga selama aplikasi hidup.").setContentIntent(openPI).setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Matikan",stopPI).build();
        try{startForeground(821,n);running=true;}catch(RuntimeException e){running=false;stopSelf();}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){running=false;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
