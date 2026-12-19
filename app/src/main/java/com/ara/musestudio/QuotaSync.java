package com.ara.musestudio;
import android.app.*;
import android.content.*;
import android.os.*;
import android.webkit.*;
import androidx.webkit.*;
import org.json.*;
import java.util.*;
import java.io.*;

/** UI-thread coordinator shared by the Activity and its foreground service. */
final class QuotaSync {
    private static final String MUSE_ORIGIN="https://muse.ai";
    // One temporary, profile-bound document at a time. No Room or warm slot.
    private final ArrayDeque<String> quotaQueue=new ArrayDeque<>();
    private WebView quotaView;
    private long quotaDue;
    private int quotaTotal,quotaOK;
    private boolean quotaRunning;
    private String quotaSummary="",quotaAction="";
    private final Runnable quotaTimeout=()->finishQuota(null);
    private final Runnable quotaStep=this::nextQuota;


    private static QuotaSync shared;
    static QuotaSync get(Context c){
        if(shared==null)shared=new QuotaSync(c.getApplicationContext());
        return shared;
    }
    private final Context context;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final SharedPreferences prefs,store;
    private String observer="",currentId="",currentProfile="";
    Runnable listener;
    private boolean background;

    private QuotaSync(Context c){
        context=c;
        prefs=c.getSharedPreferences("MainActivity",0);
        store=c.getSharedPreferences("quota_v4",0);
        try(InputStream in=c.getAssets().open("muse-observer.js");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
            observer=out.toString("UTF-8");
        }catch(IOException ignored){}
    }
    static String profile(JSONObject a){return a.optString("webProfile","muse_"+a.optString("id"));}
    private JSONArray rows(){try{return new JSONArray(prefs.getString("profiles","[]"));}catch(Exception e){return new JSONArray();}}
    private JSONObject find(String id){
        JSONArray all=rows();
        for(int i=0;i<all.length();i++){JSONObject a=all.optJSONObject(i);if(a!=null&&id.equals(a.optString("id")))return a;}
        return null;
    }
    private String profileName(String id){JSONObject a=find(id);return a==null?"":profile(a);}
    private boolean hasCookies(String id){return !WakePilot.cookies(profileName(id),MUSE_ORIGIN).isEmpty();}
    private JSONObject info(String key){try{return new JSONObject(store.getString(key,"{}"));}catch(Exception e){return new JSONObject();}}
    JSONObject latest(JSONObject row){
        JSONObject q=info(profile(row)).optJSONObject("quota");
        return q!=null?q:row.optJSONObject("quota");
    }
    void forget(String key){
        store.edit().remove(key).apply();
        if(key.equals(currentProfile)){currentId="";finishQuota(null);}
    }
    private void changed(){if(listener!=null)listener.run();}
    void decorate(JSONObject data,JSONArray rows)throws JSONException{
        data.put("quotaRunning",quotaRunning).put("quotaSummary",quotaSummary);
        for(int i=0;i<rows.length();i++){
            JSONObject a=rows.getJSONObject(i),x=info(profile(a));
            if(x.has("quota"))a.put("quota",x.getJSONObject("quota"));
            else if(a.has("quota"))a.getJSONObject("quota").put("source","legacy");
            a.put("history",x.optJSONArray("history")).put("failure",x.optString("failure")).put("attempt",x.optLong("attempt"));
            boolean fresh=System.currentTimeMillis()-x.optLong("verifiedAt")<600000;
            a.put("expired",x.optBoolean("expired",a.optBoolean("expired")));
            a.put("verified",fresh&&!a.optBoolean("expired")&&a.optBoolean("cookie"));
            a.put("vmState",a.optBoolean("verified")&&System.currentTimeMillis()-x.optLong("vmAt")<600000?x.optString("vmState"):"");
        }
    }
    void accept(JSONObject row,JSONObject result,boolean batch){
        try{
            String key=profile(row);
            JSONObject x=info(key),q=result.optJSONObject("quota");
            long now=System.currentTimeMillis();
            String status=result.optString("status");
            if(!batch&&q==null&&result.optLong("sessionAt")<=x.optLong("sessionAt"))return;
            boolean page=q!=null&&"page".equals(q.optString("source"));
            boolean good=q!=null&&(batch||"server".equals(q.optString("source")));
            long sessionAt=batch?now:result.optLong("sessionAt");
            if(sessionAt>x.optLong("sessionAt")&&(result.optBoolean("verified")||result.optBoolean("expired")||"401".equals(status))){
                boolean expired=result.optBoolean("expired")||"401".equals(status);
                x.put("expired",expired).put("sessionAt",sessionAt).put("verifiedAt",expired?0:sessionAt);
                if(expired)x.remove("vmState");
                else if(!result.optString("vmState").isEmpty())x.put("vmState",result.optString("vmState")).put("vmAt",sessionAt);
            }
            if(batch&&("403".equals(status)||"401".equals(status)))x.put("verifiedAt",0);
            if(batch||good)x.put("attempt",now).put("failure",good?"":reason(status));
            if(good){
                q.put("source","server").put("syncedAt",now);
                x.put("quota",q).put("expired",false).put("verifiedAt",now).put("sessionAt",now);
                if(!q.isNull("weekly")){
                    int used=q.getInt("weekly");
                    String date=java.time.LocalDate.now().toString();
                    JSONArray old=x.optJSONArray("history"),days=new JSONArray();
                    days.put(new JSONObject().put("date",date).put("used",used));
                    if(old!=null)for(int i=0;i<old.length()&&days.length()<30;i++){
                        JSONObject day=old.getJSONObject(i);
                        if(!date.equals(day.optString("date"))&&day.optString("date").compareTo(java.time.LocalDate.now().minusDays(29).toString())>=0)days.put(day);
                    }
                    x.put("history",days);
                    int left=100-used,level=left==0?3:left<=10?2:left<=20?1:0;
                    if(level<x.optInt("alarm"))x.put("alarm",level);
                    if(prefs.getBoolean("quotaAlerts",false)&&level>x.optInt("alarm")&&alarm(row,left))x.put("alarm",level);
                }
            }else if(page&&!x.has("quota")&&!row.has("quota"))x.put("quota",q);
            store.edit().putString(key,x.toString()).apply();
        }catch(Exception ignored){}
    }
    private String reason(String s){
        switch(s){
            case "401":return "Login ulang";
            case "403":return "Akses ditolak";
            case "429":return "Batas permintaan";
            case "network":return "Koneksi gagal";
            case "timeout":return "Waktu habis";
            default:return "Kuota belum tersedia";
        }
    }
    private boolean alarm(JSONObject a,int left){
        try{
            NotificationManager n=context.getSystemService(NotificationManager.class);
            n.createNotificationChannel(new NotificationChannel("quota","Batas kuota mingguan",NotificationManager.IMPORTANCE_DEFAULT));
            if(!n.areNotificationsEnabled()||n.getNotificationChannel("quota").getImportance()==0)return false;
            Intent i=new Intent(context,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("quotaReview",true);
            PendingIntent pi=PendingIntent.getActivity(context,96,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            n.notify("quota:"+a.optString("id"),96,new Notification.Builder(context,"quota").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentTitle(a.optString("label")).setContentText("Sisa kuota mingguan "+left+"%").setContentIntent(pi).setAutoCancel(true).build());
            return true;
        }catch(Exception e){return false;}
    }
    void background(boolean enabled){
        if(background&&!enabled)quotaDue=Math.min(quotaDue,SystemClock.elapsedRealtime()+300000L);
        background=enabled;
        if(listener==null&&!background)stopQuotas();
        if(background)startQuotas(false);
    }
    void startQuotas(boolean manual){
        if((listener==null&&!background)||quotaRunning||observer.isEmpty()||!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)||!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))return;
        long now=SystemClock.elapsedRealtime();
        if(!manual&&now<quotaDue)return;
        quotaDue=now+(listener==null?900000L:300000L);
        JSONArray all=rows();
        ArrayList<JSONObject> eligible=new ArrayList<>();
        for(int i=0;i<all.length();i++){
            JSONObject a=all.optJSONObject(i);if(a==null||!hasCookies(a.optString("id")))continue;
            JSONObject x=info(profile(a));
            if(!manual&&listener==null&&System.currentTimeMillis()-x.optLong("attempt")<900000){
                long remaining=900000-(System.currentTimeMillis()-x.optLong("attempt"));
                quotaDue=Math.min(quotaDue,now+Math.max(30000L,remaining));continue;
            }
            eligible.add(a);
        }
        eligible.sort(Comparator.comparingLong(a->info(profile(a)).optLong("attempt")));
        for(JSONObject a:eligible)quotaQueue.add(a.optString("id"));
        quotaTotal=quotaQueue.size();quotaOK=0;
        if(quotaTotal==0){
            if(listener!=null){quotaSummary="Belum ada sesi Muse";quotaDue=now+60000L;if(manual)changed();}
            return;
        }
        quotaRunning=true;
        quotaSummary="Memeriksa "+quotaTotal+" sesi…";
        changed();nextQuota();
    }
    private void nextQuota(){
        if((listener==null&&!background)||!quotaRunning)return;
        String id=quotaQueue.poll();
        if(id==null){
            quotaRunning=false;
            quotaSummary=quotaOK+"/"+quotaTotal+" sesi diperbarui";
            changed();
            return;
        }
        if(find(id)==null||!hasCookies(id)){ui.post(quotaStep);return;}
        String profile=profileName(id);
        try{
            currentId=id;currentProfile=profile;
            WebView w=new WebView(context);
            quotaView=w;
            WebViewCompat.setProfile(w,profile);
            w.getSettings().setAllowFileAccess(false);
            w.getSettings().setAllowContentAccess(false);
            w.getSettings().setJavaScriptEnabled(true);
            WebViewCompat.addWebMessageListener(w,"AraMuse",Collections.singleton(MUSE_ORIGIN),(v,msg,src,main,reply)->{
                if(!main||v!=quotaView||!MUSE_ORIGIN.equals(src.toString()))return;
                String raw=msg.getData();
                ui.post(()->{
                    if(v!=quotaView)return;
                    JSONObject row=find(id);
                    try{
                        if(row!=null&&profile.equals(profileName(id))&&raw!=null&&raw.length()<4096){
                            JSONObject result=new JSONObject(raw);
                            String key=result.optString("actionId");
                            if(key.matches("[0-9a-f]{40,42}"))quotaAction=key;
                            JSONObject q=result.optJSONObject("quota");
                            if(hasCookies(id)){
                                accept(row,result,true);
                                if(q!=null)quotaOK++;
                                currentId="";
                            }
                        }
                    }catch(Exception ignored){}
                    finishQuota(v);
                });
            });
            w.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
                @Override public void onPageFinished(WebView v,String url){
                    if(v==quotaView)v.evaluateJavascript("window.__araQuotaOnly=true;window.__araSessionCheck=true;window.__araAction="+JSONObject.quote(quotaAction)+";"+observer,null);
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                    if(v==quotaView)finishQuota(v);
                    return true;
                }
            });
            ui.postDelayed(quotaTimeout,45000);
            w.loadDataWithBaseURL(MUSE_ORIGIN+"/","<!doctype html><html><head><meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; connect-src 'self'\"></head><body></body></html>","text/html","UTF-8",null);
        }catch(Exception ignored){finishQuota(null);}
    }
    private void finishQuota(WebView source){
        if(source!=null&&quotaView!=source)return;
        ui.removeCallbacks(quotaTimeout);
        WebView old=quotaView;
        quotaView=null;
        if(!currentId.isEmpty()&&quotaRunning){
            JSONObject row=find(currentId);
            if(row!=null&&profile(row).equals(currentProfile)){
                try{accept(row,new JSONObject().put("status","timeout"),true);}catch(Exception ignored){}
            }
        }
        currentId="";currentProfile="";
        if(old!=null)try{old.stopLoading();old.destroy();}catch(Exception ignored){}
        if(quotaRunning)ui.postDelayed(quotaStep,listener==null?1400:350);
    }
    private void stopQuotas(){
        if(quotaRunning){quotaDue=0;quotaSummary="";}
        quotaRunning=false;
        quotaQueue.clear();
        ui.removeCallbacks(quotaStep);
        finishQuota(null);
    }

}
