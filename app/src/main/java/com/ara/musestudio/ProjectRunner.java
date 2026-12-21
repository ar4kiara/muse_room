package com.ara.musestudio;

import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import androidx.webkit.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;

final class ProjectRunner {
    private static final String HOME="https://appassets.androidplatform.net",CHANNEL="project_alerts_v1";
    private static SharedPreferences db(Context c){return c.getSharedPreferences("ams_projects",0);}
    private final Context app;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private WebView web;
    private String token="",key="",cookie="";
    private long began;
    private boolean closed=false;
    ProjectRunner(Context c){app=c;channel(c);}
    static void test(Context c){
        channel(c);
        NotificationManager mgr=c.getSystemService(NotificationManager.class);
        if(!mgr.areNotificationsEnabled()||mgr.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE){
            android.widget.Toast.makeText(c,"Aktifkan notifikasi hasil proyek di pengaturan Android",android.widget.Toast.LENGTH_LONG).show();
            c.startActivity(new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.getPackageName()).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,CHANNEL));
            return;
        }
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("AMS · Tes notifikasi").setContentText("Notifikasi proyek berhasil ditampilkan.").setAutoCancel(true).setTimeoutAfter(20000).build();
        mgr.notify(622,n);
    }
    private static void channel(Context c){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Hasil dan kendala proyek",NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);ch.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    static boolean any(Context c){return !db(c).getStringSet("active",Collections.emptySet()).isEmpty();}
    static boolean enabled(Context c){return c.getSharedPreferences("MainActivity",0).getBoolean("projectAlerts",true);}
    static JSONObject list(Context c,String owner)throws Exception{
        JSONArray out=new JSONArray();
        for(Map.Entry<String,?> e:db(c).getAll().entrySet())if(e.getKey().startsWith("p_")){
            JSONObject p=new JSONObject((String)e.getValue());
            if(owner.equals(p.optString("owner")))out.put(p);
        }
        return new JSONObject().put("projects",out).put("running",KeepAliveService.running);
    }
    static JSONObject put(Context c,JSONObject j)throws Exception{
        JSONObject p=j.getJSONObject("project");String id=p.getString("id");
        if(!id.matches("[a-z0-9]{18}")||!j.getString("owner").equals(p.getString("owner")))throw new IOException("Identitas proyek tidak sesuai");
        String k="p_"+id;JSONObject old=new JSONObject(db(c).getString(k,"{}"));
        if(old.length()>0&&(!old.optString("owner").equals(p.getString("owner"))||old.optLong("rev")!=p.optLong("rev")))throw new IOException("Proyek berubah. Perbarui papan dahulu.");
        p.put("rev",old.optLong("rev")+1).put("next",0).put("fault","").put("failures",0);
        persist(c,k,p);
        return p;
    }
    private static void persist(Context c,String k,JSONObject p)throws Exception{
        SharedPreferences d=db(c);
        Set<String> active=new HashSet<>(d.getStringSet("active",Collections.emptySet()));
        if(p.optBoolean("paused")||p.optLong("finished")>0)active.remove(k);else active.add(k);
        if(!d.edit().putString(k,p.toString()).putStringSet("active",active).commit())throw new IOException("Penyimpanan proyek gagal");
    }
    private void notifyProject(JSONObject p,String title,String text)throws Exception{
        if(!enabled(app))return;
        String id=p.getString("id");
        Intent open=new Intent(app,MainActivity.class).putExtra("projectId",id).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent action=PendingIntent.getActivity(app,id.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(app,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title+" · "+p.optString("title")).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(action).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(new Notification.Builder(app,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("AMS · Pembaruan proyek").build()).build();
        try{app.getSystemService(NotificationManager.class).notify("project:"+id,621,n);}catch(SecurityException ignored){}
    }
    private void report(JSONObject p)throws Exception{
        JSONArray tasks=p.getJSONArray("tasks");String signal="",title="",text="";
        int n=0;
        for(int i=0;i<tasks.length();i++){
            JSONObject t=tasks.getJSONObject(i);String s=t.optString("state");
            if("done".equals(s))n++;
            if("blocked".equals(s)){signal="block"+t.optString("key");title="Butuh keputusan";text=t.optString("name")+" · "+t.optString("output");break;}
            if(t.has("unmarked")){signal="manual"+t.optString("unmarkedId");title="Periksa balasan";text=t.optString("name")+" membalas tanpa penanda. Ketuk untuk meninjau.";break;}
            if("waiting".equals(s)&&System.currentTimeMillis()-t.optLong("sent")>1800000){signal="late"+t.optString("key");title="Belum ada jawaban";text="Cek penerima "+t.optString("name")+" atau alihkan tugas.";break;}
        }
        if(p.optLong("finished")>0){signal="done";title="Laporan akhir diterima";text=tasks.getJSONObject(tasks.length()-1).optString("output");}
        else if(p.optInt("failures")>=3){signal="network";title="Proyek tertunda";text=p.optString("fault")+" · Dicoba lagi otomatis.";}
        else if(signal.isEmpty()&&n>p.optInt("completed")&&app.getSharedPreferences("MainActivity",0).getBoolean("projectProgress",false)){
            signal="progress"+n;title="Hasil baru";text=n+" dari "+tasks.length()+" tugas selesai.";
        }
        p.put("completed",n);
        if(!signal.isEmpty()&&!signal.equals(p.optString("alert"))){
            notifyProject(p,title,text.substring(0,Math.min(650,text.length())));p.put("alert",signal);
        }
        if(signal.isEmpty()&&p.optInt("failures")==0)p.remove("alert");
    }
    private long revision;
    private boolean valid(){
        try{return !closed&&!token.isEmpty()&&new JSONObject(db(app).getString(key,"{}")).optLong("rev")==revision;}catch(Exception e){return false;}
    }
    void poll(){
        if(closed)return;
        if(!token.isEmpty()){
            if(!valid())reset();
            else if(SystemClock.elapsedRealtime()-began>120000)fail("Batas waktu tercapai");
            else return;
        }
        try{
            JSONObject target=null;long min=Long.MAX_VALUE;
            for(String k:db(app).getStringSet("active",Collections.emptySet())){
                JSONObject p=new JSONObject(db(app).getString(k,"{}"));
                long due=p.optLong("next");
                if(due<=System.currentTimeMillis()&&due<min&&!p.optBoolean("paused")&&!p.has("finished")){min=due;target=p;key=k;}
            }
            if(target==null)return;
            revision=target.optLong("rev");token=UUID.randomUUID().toString();began=SystemClock.elapsedRealtime();
            cookie=WakePilot.cookies("ara_room_v1",TeamRoom.ROOM);
            if(cookie.isEmpty()){fail("Masuk kembali sebagai Owner di Obrolan");return;}
            JSONObject quota=new JSONObject();
            JSONArray rows=new JSONArray(app.getSharedPreferences("MainActivity",0).getString("profiles","[]"));
            for(int i=0;i<rows.length();i++){
                JSONObject a=rows.getJSONObject(i);
                a.put("cookie",!WakePilot.cookies(QuotaSync.profile(a),"https://muse.ai").isEmpty());
            }
            QuotaSync.get(app).decorate(new JSONObject(),rows);
            for(int i=0;i<rows.length();i++){
                JSONObject a=rows.getJSONObject(i),q=a.optJSONObject("quota");
                if(q!=null&&a.optBoolean("verified")&&a.optString("failure").isEmpty()&&"server".equals(q.optString("source"))&&!q.isNull("weekly")&&System.currentTimeMillis()-q.optLong("syncedAt")<600000)
                    quota.put(a.optString("agentId"),100-q.getDouble("weekly"));
            }
            launch(target,quota);
        }catch(Exception e){fail("Tidak bisa memulai pemeriksaan");}
    }
    private void launch(JSONObject p,JSONObject q){
        String run=token;
        WebView w=new WebView(app);web=w;
        w.getSettings().setJavaScriptEnabled(true);w.getSettings().setAllowFileAccess(false);w.getSettings().setAllowContentAccess(false);
        WebViewAssetLoader loader=new WebViewAssetLoader.Builder().addPathHandler("/assets/",new WebViewAssetLoader.AssetsPathHandler(app)).build();
        WebViewCompat.addWebMessageListener(w,"ProjectBridge",Collections.singleton(HOME),(v,m,o,main,reply)->{
            if(main&&v==web&&HOME.equals(o.toString())&&run.equals(token))receive(m.getData());
        });
        w.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                WebResourceResponse a=loader.shouldInterceptRequest(r.getUrl());
                return a!=null?a:new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){if(v==web)fail("Mesin proyek terhenti");return true;}
            @Override public void onPageFinished(WebView v,String url){
                if(v!=web||!valid()||!run.equals(token)||!url.equals(HOME+"/assets/project-runner.html"))return;
                v.evaluateJavascript("if(window.projectReady){window.projectReady=false;window.runProject("+JSONObject.quote(run)+","+p+","+q+")}",null);
            }
        });
        w.loadUrl(HOME+"/assets/project-runner.html");
    }
    private void receive(String raw){
        if(!valid()){reset();return;}
        try{
            JSONObject j=new JSONObject(raw);if(!token.equals(j.getString("token")))return;
            JSONObject p=j.getJSONObject("project");
            if(!key.equals("p_"+p.getString("id")))throw new IOException();
            if("finish".equals(j.getString("op"))){finish(p,j.optString("error"));return;}
            if(!p.getString("owner").equals(j.getString("owner")))throw new IOException();
            p.put("rev",revision+1);
            persist(app,key,p);revision++;
            String run=token,session=cookie;int id=j.getInt("id");
            io.execute(()->{
                try{JSONObject result=TeamRoom.call(session,j);ui.post(()->reply(run,id,"",result));}
                catch(Exception e){ui.post(()->reply(run,id,e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Respons Room tidak sesuai",null));}
            });
        }catch(Exception e){fail("Gagal menyimpan langkah proyek");}
    }
    private void reply(String run,int id,String err,JSONObject result){
        if(!run.equals(token)||web==null)return;
        if(!valid()){reset();return;}
        web.evaluateJavascript("window.projectResponse("+id+","+JSONObject.quote(err)+","+result+")",null);
    }
    private void finish(JSONObject p,String err)throws Exception{
        long now=System.currentTimeMillis();int tries=err.isEmpty()?0:p.optInt("failures")+1;
        p.put("rev",revision+1).put("fault",err).put("failures",tries).put("checked",now).put("next",now+(tries<2?30000:tries<4?60000:180000));
        report(p);persist(app,key,p);reset();
        if(!closed){
            if(!any(app)&&app instanceof KeepAliveService)((KeepAliveService)app).projectsIdle();
            ui.postDelayed(this::poll,1000);
        }
    }
    private void fail(String why){
        try{if(valid()){finish(new JSONObject(db(app).getString(key,"{}")),why);return;}}catch(Exception ignored){}
        reset();
    }
    private void reset(){
        token="";cookie="";if(web!=null){WebView old=web;web=null;ui.post(old::destroy);}
    }
    void close(){closed=true;reset();io.shutdownNow();}
}
