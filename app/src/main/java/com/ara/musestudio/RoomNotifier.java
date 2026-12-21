package com.ara.musestudio;

import android.app.*;
import android.content.*;
import android.os.*;
import androidx.webkit.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

final class RoomNotifier {
    static final String ACTION_REPLY="com.ara.musestudio.ROOM_REPLY";
    private static final String ORIGIN="https://ara-muse-room.ar4kiara-vps.workers.dev", CHANNEL="room_messages_v2", REPLY="room_reply";
    private final Context context;
    private final SharedPreferences state;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean busy=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile boolean closed=false;
    private String identity="",lastCookie="";
    private final Map<String,ArrayDeque<String>> snippets=new LinkedHashMap<String,ArrayDeque<String>>(){
        protected boolean removeEldestEntry(Map.Entry<String,ArrayDeque<String>> entry){return size()>24;}
    };
    RoomNotifier(Context c){context=c.getApplicationContext();state=context.getSharedPreferences("room_notification_state",Context.MODE_PRIVATE);}
    static void createChannel(Context c){
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Pesan masuk Obrolan",NotificationManager.IMPORTANCE_HIGH);
        channel.enableVibration(true);channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        c.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
    private boolean enabled(){return !closed&&context.getSharedPreferences("MainActivity",Context.MODE_PRIVATE).getBoolean("roomNotifications",true);}
    private String cookie(){try{if(!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))return "";Profile p=ProfileStore.getInstance().getProfile("ara_room_v1");String c=p==null?null:p.getCookieManager().getCookie(ORIGIN);return c==null?"":c;}catch(Exception e){return "";}}
    private static final class HttpError extends IOException{final int code;HttpError(int code){super("HTTP "+code);this.code=code;}}
    private JSONObject request(String cookie,String path,JSONObject body,String key)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(ORIGIN+"/api/v1"+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Cookie",cookie);c.setRequestProperty("Accept","application/json");c.setUseCaches(false);
        try{if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Origin",ORIGIN);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Idempotency-Key",key);byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}}
            int code=c.getResponseCode();if(code<200||code>=300)throw new HttpError(code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>8*1024*1024)throw new IOException("Response too large");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}
        }finally{c.disconnect();}
    }
    private String who(String cookie)throws Exception{
        JSONObject p=request(cookie,"/me",null,null).getJSONObject("principal");
        if(!Arrays.asList("owner","human").contains(p.optString("kind")))throw new IOException("Room owner/human required");
        return p.getString("id");
    }
    private long baseline(String cookie)throws Exception{
        long max=0,cursor=0;
        for(int page=0;page<100;page++){
            JSONObject result=request(cookie,"/threads?limit=100&after="+cursor,null,null);JSONArray items=result.getJSONArray("items");
            for(int i=0;i<items.length();i++)max=Math.max(max,items.getJSONObject(i).optLong("last_message_seq",0));
            if(!result.optBoolean("has_more"))return max;
            long next=result.getLong("next_cursor");if(next<=cursor)throw new IOException("Invalid cursor");cursor=next;
        }throw new IOException("Initial conversation list too large");
    }
    void poll(){
        if(!permission()||!context.getSystemService(NotificationManager.class).areNotificationsEnabled()){KeepAliveService.notificationStatus="Izin notifikasi diblokir";return;}
        if(!enabled()||!busy.compareAndSet(false,true))return;
        String cookie=cookie();if(cookie.isEmpty()){KeepAliveService.notificationStatus="Masuk ke Obrolan dahulu";busy.set(false);return;}
        worker.execute(()->{try{
            if(!enabled())return;
            if(identity.isEmpty()||!cookie.equals(lastCookie)){identity=who(cookie);lastCookie=cookie;snippets.clear();}
            String k="cursor_"+identity;
            if(!state.contains(k)){long start=baseline(cookie);state.edit().putLong(k,start).apply();KeepAliveService.notificationStatus="Aktif · siap menerima pesan";return;}
            long cursor=state.getLong(k,0);
            for(int page=0;page<8&&enabled();page++){
                JSONObject result=request(cookie,"/inbox?include_acked=1&limit=50&after="+cursor,null,null);JSONArray items=result.getJSONArray("items");
                if(items.length()==0)break;
                Map<String,String> names=new HashMap<>();
                try{JSONArray people=request(cookie,"/principals",null,null).getJSONArray("items");for(int i=0;i<people.length();i++){JSONObject person=people.getJSONObject(i);names.put(person.optString("id"),person.optString("name"));}}catch(Exception ignored){}
                for(int i=0;i<items.length()&&enabled();i++){
                    JSONObject m=items.getJSONObject(i);long seq=m.getLong("seq");if(seq<=cursor)continue;
                    if(!identity.equals(m.optString("sender_id")))show(m,names.getOrDefault(m.optString("sender_id"),"Muse"),identity);
                    cursor=seq;state.edit().putLong(k,cursor).apply();
                }
                if(!result.optBoolean("has_more"))break;
            }
            KeepAliveService.notificationStatus="Aktif · pemeriksaan "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date());
        }catch(HttpError e){if(e.code==401){identity="";lastCookie="";KeepAliveService.notificationStatus="Sesi Room perlu login";}else KeepAliveService.notificationStatus="Koneksi Room tertunda";}catch(Exception e){KeepAliveService.notificationStatus="Koneksi Room tertunda";}finally{busy.set(false);}});
    }
    private boolean permission(){return Build.VERSION.SDK_INT<33||context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
    private static String clip(String s,int n){return s.length()>n?s.substring(0,n)+"…":s;}
    private static boolean validThread(String t){return t!=null&&t.matches("thr_[A-Za-z0-9_-]{1,100}");}
    private PendingIntent open(String thread){Intent i=new Intent(context,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("roomThread",thread);return PendingIntent.getActivity(context,thread.hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private void show(JSONObject m,String name,String owner){
        if(!permission()||!enabled())return;
        String thread=m.optString("thread_id");if(!validThread(thread))return;
        Object content=m.opt("content");String text="text".equals(m.optString("type"))&&content instanceof String?clip((String)content,220):"Mengirim lampiran atau hasil pekerjaan.";
        Intent reply=new Intent(context,KeepAliveService.class).setAction(ACTION_REPLY).setData(UriFor(thread,m.optString("id"))).putExtra("thread",thread).putExtra("identity",owner).putExtra("key",UUID.randomUUID().toString());
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
        PendingIntent rp=PendingIntent.getForegroundService(context,0,reply,flags);
        RemoteInput input=new RemoteInput.Builder(REPLY).setLabel("Balas pesan").build();
        Notification.Action action=new Notification.Action.Builder(android.R.drawable.ic_menu_send,"Balas",rp).addRemoteInput(input).build();
        Notification publicNotice=new Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("ARA Muse Studio").setContentText("Pesan baru di Obrolan").build();
        ArrayDeque<String> history=snippets.computeIfAbsent(thread,k->new ArrayDeque<>());
        history.addLast(clip(name,40)+" · "+clip(text,150));while(history.size()>4)history.removeFirst();
        Notification n=new Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle(clip(name,80)).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(String.join("\n",history))).setCategory(Notification.CATEGORY_MESSAGE).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(publicNotice).setContentIntent(open(thread)).setAutoCancel(true).addAction(action).build();
        context.getSystemService(NotificationManager.class).notify("room:"+thread,42,n);
    }
    private android.net.Uri UriFor(String thread,String message){return new android.net.Uri.Builder().scheme("ara-muse").authority("reply").appendPath(thread).appendPath(message).build();}
    void reply(Intent intent){
        Bundle result=RemoteInput.getResultsFromIntent(intent);CharSequence text=result==null?null:result.getCharSequence(REPLY);
        String thread=intent.getStringExtra("thread"),owner=intent.getStringExtra("identity"),key=intent.getStringExtra("key"),cookie=cookie();
        if(text==null||text.toString().trim().isEmpty()||text.toString().getBytes(StandardCharsets.UTF_8).length>16384||!validThread(thread)||owner==null||key==null||cookie.isEmpty())return;
        String message=text.toString();
        worker.execute(()->{try{
            if(!owner.equals(who(cookie)))throw new IOException("Session changed");
            request(cookie,"/messages",new JSONObject().put("thread_id",thread).put("type","text").put("content",message),"native-reply-"+key);
            context.getSystemService(NotificationManager.class).cancel("room:"+thread,42);
        }catch(Exception e){if(permission()){Notification n=new Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Balasan belum terkirim").setContentText(clip(message,160)).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(thread)).setAutoCancel(true).build();context.getSystemService(NotificationManager.class).notify("room:"+thread,42,n);}}});
    }
    void close(){closed=true;worker.shutdownNow();}
}

