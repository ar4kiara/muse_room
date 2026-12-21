package com.ara.musestudio;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.webkit.*;
import androidx.webkit.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

/** Single writer on Android's main looper. Invitation prompts stay in memory. Broadcast text stays in private preferences. */
final class InvitationRunner {
    private static final String MUSE="https://muse.ai", CHANNEL="invitation_results";
    private static SharedPreferences db(Context c){return c.getSharedPreferences("invite_queue",0);}
    static boolean active(Context c){return Broadcast.active(c)||db(c).getBoolean("active",false);}
    static JSONObject snapshot(Context c,String owner)throws JSONException{
        SharedPreferences d=db(c);
        return new JSONObject().put("active",active(c)).put("items",owner.equals(d.getString("owner",""))?new JSONArray(d.getString("items","[]")):new JSONArray());
    }
    static JSONObject enqueue(Context c,JSONObject j)throws Exception{
        String owner=j.getString("owner");
        if(active(c))throw new IOException("Antrean masih berjalan");
        JSONArray rows=j.getJSONArray("items"),out=new JSONArray();
        Set<String> seen=new HashSet<>();
        if(owner.isEmpty()||rows.length()<1||rows.length()>31)throw new IOException("Periksa jumlah profil");
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);String a=r.getString("id");
            if(!a.matches("agt_[a-zA-Z0-9_-]{1,96}")||!seen.add(a))throw new IOException("Identitas ganda");
            JSONObject entry=new JSONObject().put("id",a).put("profile",r.getString("profile")).put("name",r.getString("name")).put("status","queued");
            entry.put("slot",slot(c,entry));out.put(entry);
        }
        if(!db(c).edit().putString("owner",owner).putString("items",out.toString()).putBoolean("active",true).commit())throw new IOException("Penyimpanan gagal");
        return snapshot(c,owner);
    }
    private static String slot(Context c,JSONObject row)throws JSONException{
        JSONArray profiles=new JSONArray(c.getSharedPreferences("MainActivity",0).getString("profiles","[]"));
        String match="";
        for(int i=0;i<profiles.length();i++){
            JSONObject a=profiles.getJSONObject(i);
            if(row.has("id")?!row.getString("id").equals(a.optString("agentId")):!row.getString("profile").equals(a.optString("id")))continue;
            if(!match.isEmpty()||!row.getString("profile").equals(a.optString("id")))return "";
            match=QuotaSync.profile(a);
        }
        return match;
    }
    private static volatile String activeId="";
    static boolean using(String id){return id!=null&&!id.isEmpty()&&id.equals(activeId);}
    private String observer;
    private static boolean connected(JSONObject row,JSONArray health){
        if(health==null)return false;
        for(int k=0;k<health.length();k++){
            JSONObject h=health.optJSONObject(k);
            if(h!=null&&row.optString("id").equals(h.optString("id"))&&
              (!h.isNull("last_checked_at")||!h.isNull("last_sent_at")||!h.isNull("last_ack_at")||
              (h.optJSONObject("notification")!=null&&"connected".equals(h.optJSONObject("notification").optString("state")))))return true;
        }
        return false;
    }
    private final KeepAliveService app;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private boolean busy,closed,cast;
    private SharedPreferences state(){return cast?Broadcast.prefs(app):db(app);}
    private long next;
    private JSONArray rows;
    private String owner,script;
    private Attempt attempt;
    InvitationRunner(KeepAliveService c){app=c;}
    private boolean save(){return state().edit().putString("items",rows.toString()).commit();}
    private static void mark(JSONObject r,String state,String why){
        try{r.put("status",state).put("reason",why);}catch(JSONException ignored){}
    }
    void poll(){
        if(closed||busy||!active(app)||SystemClock.elapsedRealtime()<next)return;
        activeId="";
        busy=true;
        try{
            cast=Broadcast.active(app);
            SharedPreferences p=state();
            boolean stop=cast&&p.getBoolean("stop",false);
            if(cast&&!stop&&(p.getBoolean("paused",false)||p.getLong("due",0)>System.currentTimeMillis())){busy=false;return;}
            owner=p.getString("owner","");
            rows=new JSONArray(p.getString("items","[]"));
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);
                if("sending".equals(r.optString("status")))mark(r,"failed","Proses terputus sebelum klik. Periksa draf.");
                if(cast&&"pending".equals(r.optString("status")))mark(r,"timeout","Proses terputus setelah persiapan klik. Cek obrolan.");
                if("queued".equals(r.optString("status"))){
                    if(stop){mark(r,"cancelled","Dibatalkan");continue;}
                    activeId=r.optString("profile");
                    if(QuotaSync.get(app).inspecting(r.optString("slot"))){busy=false;ui.postDelayed(this::poll,1200);return;}
                    app.releaseSlot(activeId);
                    attempt=new Attempt(r);attempt.start();return;
                }
            }
            verify();
        }catch(Exception e){if(attempt!=null)attempt.end("failed","WebView tidak siap");else busy=false;}
    }
    private void verify(){
        String session=cast?"":WakePilot.cookies("ara_room_v1",TeamRoom.ROOM);
        worker.execute(()->{
            JSONArray health=null;
            try{
                if(!cast){JSONObject d=TeamRoom.call(session,new JSONObject().put("op","directory"));
                if(owner.equals(d.optString("owner")))health=d.optJSONArray("health");}
            }catch(Exception ignored){}
            final JSONArray evidence=health;
            ui.post(()->{
                if(closed)return;
                int success=0,failed=0,unknown=0,waiting=0,cancelled=0;
                for(int i=0;i<rows.length();i++){
                    JSONObject r=rows.optJSONObject(i);
                    if("pending".equals(r.optString("status"))){
                        if(connected(r,evidence)){
                            mark(r,"success","Aktivitas penerima terdeteksi di Room");
                            if(r.has("attention"))app.getSystemService(NotificationManager.class).cancel(("invite-action-"+r.optString("profile")).hashCode());
                        }
                        if("pending".equals(r.optString("status"))&&System.currentTimeMillis()-r.optLong("at")>=600000)
                            mark(r,"timeout",r.optString("attention",evidence==null?"Room tidak dapat diperiksa":"Belum ada aktivitas setelah 10 menit. Periksa izin atau jawaban Muse."));
                    }
                    switch(r.optString("status")){
                        case "pending":waiting++;break;
                        case "success":success++;break;
                        case "failed":failed++;break;
                        case "cancelled":cancelled++;break;
                        default:unknown++;
                    }
                }
                busy=false;
                if(waiting>0){save();next=SystemClock.elapsedRealtime()+29000;ui.postDelayed(this::poll,30000);return;}
                SharedPreferences.Editor done=state().edit().putBoolean("active",false).putString("items",rows.toString());
                if(cast&&failed==0)done.remove("text");
                if(!done.commit())return;
                String body=success+(cast?" terlihat di chat · ":" berhasil · ")+failed+" gagal · "+unknown+" belum pasti"+(cancelled>0?" · "+cancelled+" batal":"");
                NotificationManager mgr=app.getSystemService(NotificationManager.class);
                mgr.createNotificationChannel(new NotificationChannel(CHANNEL,"Hasil undangan dan broadcast",NotificationManager.IMPORTANCE_HIGH));
                Intent i=new Intent(app,MainActivity.class).putExtra(cast?"castReport":"inviteReport",true).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                PendingIntent pi=PendingIntent.getActivity(app,cast?700:623,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                try{mgr.notify(cast?700:623,new Notification.Builder(app,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(cast?"Broadcast selesai":"Undangan selesai").setContentText(body).setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());}catch(SecurityException ignored){}
                if(!ProjectRunner.any(app))app.projectsIdle();
            });
        });
    }
    private final class Attempt {
        final JSONObject row;
        final String profile;
        WebView web;
        String url;
        boolean armed=false;
        String readyPath,loadIssue="";
        String prepared;
        boolean reloaded;
        long readySince;
        String path(String target){
            if(target==null||!target.startsWith(MUSE+"/"))return "";
            return Uri.parse(target).getEncodedPath();
        }
        final long started=SystemClock.elapsedRealtime();
        Attempt(JSONObject r){row=r;profile=r.optString("slot");}
        void start()throws Exception{
            mark(row,"sending","Memuat Muse");save();
            if(profile.isEmpty()||!profile.equals(slot(app,row))){end("failed","Pemetaan profil tidak cocok");return;}
            android.net.ConnectivityManager cm=app.getSystemService(android.net.ConnectivityManager.class);
            if(cm!=null&&cm.getActiveNetwork()==null){end("failed","Tidak ada jaringan aktif");return;}
            if(WakePilot.cookies(profile,MUSE).isEmpty()){end("failed","Login Muse diperlukan");return;}
            if(script==null)try(InputStream in=app.getAssets().open("invitation.js");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)bytes.write(buf,0,n);script=bytes.toString("UTF-8");
            }
            if(!cast&&observer==null)try(InputStream in=app.getAssets().open("muse-observer.js");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)bytes.write(buf,0,n);observer=bytes.toString("UTF-8");
            }
            web=new WebView(app);WebViewCompat.setProfile(web,profile);
            WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest q){return q.isForMainFrame()&&!MUSE.equals(q.getUrl().getScheme()+"://"+q.getUrl().getEncodedAuthority());}
                @Override public void onReceivedError(WebView v,WebResourceRequest q,WebResourceError e){
                    if(q.isForMainFrame())loadIssue="Koneksi ke Muse gagal ("+e.getErrorCode()+")";
                }
                @Override public void onReceivedHttpError(WebView v,WebResourceRequest q,WebResourceResponse r){
                    if(q.isForMainFrame())loadIssue="Muse merespons HTTP "+r.getStatusCode();
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){end("failed","WebView berhenti");return true;}
            });
            int exact=View.MeasureSpec.EXACTLY;
            web.measure(View.MeasureSpec.makeMeasureSpec(1080,exact),View.MeasureSpec.makeMeasureSpec(1920,exact));web.layout(0,0,1080,1920);
            web.onResume();web.resumeTimers();web.loadUrl(MUSE+"/");
            ui.postDelayed(()->probe(),1500);ui.postDelayed(()->end("failed","Waktu muat Muse habis"),120000);
        }
        void end(String status,String why){
            if(closed||attempt!=this)return;
            activeId="";MuseSession.flush(profile);
            attempt=null;busy=false;if(armed&&!cast)mark(row,"pending",row.optString("attention","Menunggu aktivitas Room · Periksa Muse jika perlu izin"));
            else if(armed&&!"success".equals(status))mark(row,"timeout","Klik belum terverifikasi. Cek chat sebelum mengulang.");
            else mark(row,status,why);
            try{row.put("ms",SystemClock.elapsedRealtime()-started);}catch(JSONException ignored){}
            save();
            if(web!=null){WebView old=web;web=null;ui.post(old::destroy);}
            ui.postDelayed(InvitationRunner.this::poll,500);
        }
        boolean valid(){
            if(closed||attempt!=this)return false;
            try{if(profile.equals(slot(app,row))&&url.equals(web.getUrl()))return true;}catch(Exception ignored){}
            end("failed","Sesi berpindah saat menyiapkan pesan");return false;
        }
        String js(String op,String text){return script+"("+JSONObject.quote(op)+","+JSONObject.quote(text)+","+JSONObject.quote(url)+",true)";}
        void waitForPage(String reason){
            long elapsed=SystemClock.elapsedRealtime()-started;
            if(elapsed>=60000){end("failed",loadIssue.isEmpty()?reason:loadIssue);return;}
            if(!reloaded&&elapsed>=22000&&prepared==null&&
                (path(web.getUrl()).isEmpty()||loadIssue.startsWith("Koneksi"))){
                reloaded=true;readyPath=null;loadIssue="";
                web.loadUrl(MUSE+"/");
            }
            ui.postDelayed(this::probe,1000);
        }
        void probe(){
            if(closed||attempt!=this)return;
            url=web.getUrl();
            String route=path(url);
            if(route.isEmpty()){
                readyPath=null;waitForPage("Muse belum terbuka. Periksa jaringan atau buka profil.");return;
            }
            if(!valid())return;
            web.evaluateJavascript(js("check",""),result->{
                if(closed||attempt!=this)return;
                if(!"\"ready\"".equals(result)){
                    readyPath=null;
                    if("\"occupied\"".equals(result)){end("failed","Ada draf. Periksa dan kosongkan draf undangan lama di Muse.");return;}
                    if("\"login\"".equals(result)&&SystemClock.elapsedRealtime()-started>=12000){
                        end("failed","Halaman login Muse terdeteksi. Masuk kembali di profil ini.");return;
                    }
                    waitForPage("\"changed\"".equals(result)?"Halaman berubah atau bukan chat pribadi. Buka chat pribadi di profil.":"Kolom chat Muse belum siap setelah 60 detik");
                    return;
                }
                loadIssue="";
                if(!route.equals(readyPath)){
                    readyPath=route;readySince=SystemClock.elapsedRealtime();
                    waitForPage("Chat Muse masih berpindah halaman");return;
                }
                if(SystemClock.elapsedRealtime()-readySince<900){waitForPage("Chat masih dimuat");return;}
                if(prepared!=null){fill();return;}
                String session=cast?"":WakePilot.cookies("ara_room_v1",TeamRoom.ROOM);
                worker.execute(()->{
                    try{
                        String prompt=cast?Broadcast.prefs(app).getString("text",""):TeamRoom.invite(session,owner,row.getString("id"));
                        ui.post(()->{if(!closed&&attempt==this){prepared=prompt;fill();}});
                    }catch(Exception e){ui.post(()->end("failed","Pembuatan undangan gagal. Periksa login Owner."));}
                });
            });
        }
        void fill(){
            String current=web.getUrl();
            if(!url.equals(current)){
                readyPath=null;waitForPage("Halaman berpindah sebelum pengisian");return;
            }
            if(!valid())return;
            web.evaluateJavascript(js("fill",prepared),x->{
                if(closed||attempt!=this)return;
                if("\"changed\"".equals(x)||"\"loading\"".equals(x)||"\"ambiguous\"".equals(x)){
                    readyPath=null;waitForPage("Kolom berubah sebelum pengisian");return;
                }
                if(!"\"filled\"".equals(x)){end("failed","Isian pesan tidak cocok. Periksa draf.");return;}
                ui.postDelayed(()->send(prepared,0),800);
            });
        }
        void confirmChat(String prompt,int n){
            if(closed||attempt!=this)return;
            url=web.getUrl();
            if(!valid())return;
            web.evaluateJavascript(js("verify",prompt),x->{
                if(closed||attempt!=this)return;
                if("\"seen\"".equals(x))end("success","Pesan keluar terlihat di chat");
                else if(n<7)ui.postDelayed(()->confirmChat(prompt,n+1),1800);
                else end("timeout","");
            });
        }
        String reviewScript(boolean before){
            boolean allow=!before&&!row.optBoolean("roomAllowed")&&
                app.getSharedPreferences("MainActivity",0).getBoolean("pairRoomOnce",false);
            return "(function(amsPairing){return "+observer.trim()+"\n})({before:"+before+
                ",allow:"+allow+",sent:"+row.optLong("at")+",host:"+JSONObject.quote(Uri.parse(TeamRoom.ROOM).getHost())+"})";
        }
        void review(int n){
            if(closed||attempt!=this)return;
            String here=web.getUrl();
            try{
                if(!profile.equals(slot(app,row))){end("pending","");return;}
            }catch(Exception e){end("pending","");return;}
            if(path(here).isEmpty()){end("pending","");return;}
            web.evaluateJavascript(reviewScript(false),value->{
                if(closed||attempt!=this)return;
                boolean permission="\"permission\"".equals(value);
                boolean decision="\"decision\"".equals(value);
                if("\"allowed\"".equals(value)){
                    try{row.put("roomAllowed",true);}catch(JSONException ignored){}
                    mark(row,"pending","Izin sekali diklik · Menunggu Muse");save();
                }else if((permission||decision)&&n>=2){
                    String reason=permission?"Perlu izin situs di Muse":"Muse menunggu jawaban sambungkan atau nanti";
                    try{row.put("attention",reason);}catch(JSONException ignored){}
                    notifyReview(reason,permission);
                    end("pending","");return;
                }
                if(n==4||n==12)checkRoom();
                if(n>=17){end("pending","");return;}
                ui.postDelayed(()->review(n+1),2500);
            });
        }
        boolean checkingRoom;
        void checkRoom(){
            if(checkingRoom)return;
            checkingRoom=true;
            String session=WakePilot.cookies("ara_room_v1",TeamRoom.ROOM),expectedOwner=owner;
            worker.execute(()->{
                JSONArray health=null;
                try{
                    JSONObject d=TeamRoom.call(session,new JSONObject().put("op","directory"));
                    if(expectedOwner.equals(d.optString("owner")))health=d.optJSONArray("health");
                }catch(Exception ignored){}
                JSONArray result=health;
                ui.post(()->{
                    checkingRoom=false;
                    if(!closed&&attempt==this&&connected(row,result)){
                        armed=false;end("success","Aktivitas penerima terdeteksi di Room");
                    }
                });
            });
        }
        void notifyReview(String reason,boolean permission){
            try{
                NotificationManager mgr=app.getSystemService(NotificationManager.class);
                mgr.createNotificationChannel(new NotificationChannel(CHANNEL,"Hasil undangan dan broadcast",NotificationManager.IMPORTANCE_HIGH));
                String id=row.optString("profile");
                int code=("invite-action-"+id).hashCode();
                Intent intent=new Intent(app,MainActivity.class).putExtra("accountId",id).putExtra("approval",permission)
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                PendingIntent pi=PendingIntent.getActivity(app,code,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                mgr.notify(code,new Notification.Builder(app,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(row.optString("name")+" · Periksa Muse").setContentText(reason)
                    .setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
            }catch(RuntimeException ignored){}
        }
        boolean baseline;
        void send(String prompt,int n){
            if(closed||attempt!=this)return;
            String current=web.getUrl();
            if(!path(url).isEmpty()&&path(url).equals(path(current)))url=current;
            if(!valid())return;
            if(!cast&&!baseline){
                baseline=true;web.evaluateJavascript(reviewScript(true),ignored->send(prompt,n));return;
            }
            try{row.put("at",System.currentTimeMillis());}catch(JSONException ignored){}
            mark(row,"pending","Memeriksa tombol Kirim");
            if(!save()){end("failed","Gagal menyimpan status");return;}
            armed=true;
            web.evaluateJavascript(js("send",prompt),x->{
                if(closed||attempt!=this)return;
                if("\"clicked\"".equals(x)||x==null||"null".equals(x)){if(cast)ui.postDelayed(()->confirmChat(prompt,0),1800);else{
                    mark(row,"pending","Memeriksa izin dan jawaban Muse");save();
                    ui.postDelayed(()->review(0),2000);
                }return;}
                armed=false;mark(row,"sending","Menunggu tombol Kirim");save();
                if(n<30&&("\"disabled\"".equals(x)||"\"missing\"".equals(x))){
                    ui.postDelayed(()->send(prompt,n+1),750);return;
                }
                end("failed","\"disabled\"".equals(x)?"Tombol Kirim masih nonaktif":"\"missing\"".equals(x)?"Tombol Kirim tidak dikenali setelah 23 detik. Cek draf di profil.":"Kolom atau isi draf berubah. Periksa Muse.");
            });
        }
    }
    void close(){activeId="";if(attempt!=null)MuseSession.flush(attempt.profile);closed=true;ui.removeCallbacksAndMessages(null);if(attempt!=null&&attempt.web!=null)attempt.web.destroy();worker.shutdownNow();}
}
