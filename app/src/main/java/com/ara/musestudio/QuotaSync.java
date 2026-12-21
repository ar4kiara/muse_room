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
    private int quotaTotal,quotaOK,quotaLogin,quotaPage;
    private boolean manualRun;
    private String currentError="timeout";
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
            for(String field:new String[]{"approval","decision"}){
                String at=field+"ObservedAt";
                if(x.optLong(at)>a.optLong(at)){
                    a.put(at,x.optLong(at));
                    if("approval".equals(field))a.put("approvals",x.optInt("approvals")).put("approvalScope",x.optString("approvalScope"));
                    else a.put("decisionCount",x.optInt("decisionCount"));
                }
            }
            a.put("syncing",quotaRunning&&currentId.equals(a.optString("id")));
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
            boolean good=q!=null&&!page&&"server".equals(q.optString("source"));
            if(batch){
                long stamp=System.currentTimeMillis();
                if(result.has("approvals"))x.put("approvals",result.optInt("approvals")).put("approvalScope",result.optString("approvalScope")).put("approvalObservedAt",stamp);
                if(result.has("decisionCount"))x.put("decisionCount",result.optInt("decisionCount")).put("decisionObservedAt",stamp);
            }
            long sessionAt=batch?now:result.optLong("sessionAt");
            if(sessionAt>x.optLong("sessionAt")&&(result.optBoolean("verified")||result.optBoolean("expired")||"401".equals(status))){
                boolean expired=result.optBoolean("expired")||"401".equals(status);
                x.put("expired",expired).put("sessionAt",sessionAt).put("verifiedAt",expired?0:sessionAt);
                if(expired)x.remove("vmState");
                else if(!result.optString("vmState").isEmpty())x.put("vmState",result.optString("vmState")).put("vmAt",sessionAt);
            }
            if(!batch&&result.optBoolean("verified")&&now-x.optLong("lastFlush")>30000){
                MuseSession.flush(key);x.put("lastFlush",now);
            }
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
            }else if(page&&(!x.has("quota")||!"server".equals(x.optJSONObject("quota").optString("source")))){
                if(!x.has("quota")||!q.isNull("weekly")||x.getJSONObject("quota").isNull("weekly"))x.put("quota",q);
            }
            store.edit().putString(key,x.toString()).apply();
        }catch(Exception ignored){}
    }
    private String reason(String s){
        switch(s){
            case "401":return "Login ulang";
            case "quota401":return "Akses kuota perlu diperiksa";
            case "403":return "Akses ditolak";
            case "429":return "Batas permintaan";
            case "network":return "Koneksi gagal";
            case "timeout":return "Waktu habis";
            case "page":return "Terbaca dari halaman";
            case "action":return "Pembaca kuota tidak ditemukan";
            case "format":return "Format respons belum dikenali";
            case "redirect":return "Halaman dialihkan";
            case "renderer":return "WebView terhenti";
            default:return s.matches("http[0-9]{3}")?"HTTP "+s.substring(4):"Pembaruan tertunda";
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
            if(!manual&&listener!=null&&x.optLong("verifiedAt")>0&&
                System.currentTimeMillis()-x.optLong("verifiedAt")<120000&&
                System.currentTimeMillis()-x.optLong("attempt")<120000&&x.optString("failure").isEmpty()){
                quotaDue=Math.min(quotaDue,now+120000L);continue;
            }
            if(!manual&&listener==null&&System.currentTimeMillis()-x.optLong("attempt")<900000){
                long remaining=900000-(System.currentTimeMillis()-x.optLong("attempt"));
                quotaDue=Math.min(quotaDue,now+Math.max(30000L,remaining));continue;
            }
            eligible.add(a);
        }
        eligible.sort(Comparator.comparingLong(a->info(profile(a)).optLong("attempt")));
        for(JSONObject a:eligible)quotaQueue.add(a.optString("id"));
        quotaTotal=quotaQueue.size();quotaOK=quotaLogin=quotaPage=0;manualRun=manual;
        if(quotaTotal==0){
            if(!manual&&listener!=null&&quotaDue==now+120000L){quotaSummary="Data sesi masih baru";changed();return;}
            if(listener!=null){quotaSummary="Belum ada sesi Muse";quotaDue=now+60000L;if(manual)changed();}
            return;
        }
        quotaRunning=true;
        quotaSummary="Memeriksa "+quotaTotal+" sesi…";
        changed();nextQuota();
    }
    boolean inspecting(String profile){return profile.equals(currentProfile);}
    private void nextQuota(){
        if((listener==null&&!background)||!quotaRunning)return;
        if(InvitationRunner.using(quotaQueue.peek())){ui.postDelayed(quotaStep,3000);return;}
        String id=quotaQueue.poll();
        if(id==null){
            quotaRunning=false;
            int failed=quotaTotal-quotaOK-quotaPage-quotaLogin;
            quotaSummary=quotaOK+" berhasil"+(quotaPage>0?" · "+quotaPage+" dari halaman":"")+(quotaLogin>0?" · "+quotaLogin+" login ulang":"")+(failed>0?" · "+failed+" gagal":"");
            changed();
            return;
        }
        if(find(id)==null||!hasCookies(id)){ui.post(quotaStep);return;}
        String profile=profileName(id);
        try{
            currentId=id;currentProfile=profile;currentError="timeout";
            quotaSummary="Memeriksa "+(quotaTotal-quotaQueue.size())+"/"+quotaTotal+" · "+find(id).optString("label");
            if(manualRun)changed();
            WebView w=new WebView(context);
            quotaView=w;
            WebViewCompat.setProfile(w,profile);
            w.getSettings().setAllowFileAccess(false);
            w.getSettings().setAllowContentAccess(false);
            w.getSettings().setJavaScriptEnabled(true);
            w.getSettings().setDomStorageEnabled(true);
            w.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            final String script="window.__araAction="+JSONObject.quote(quotaAction)+";"+observer;
            if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
                try{WebViewCompat.addDocumentStartJavaScript(w,script,Collections.singleton(MUSE_ORIGIN));}catch(RuntimeException ignored){}
            }
            WebViewCompat.addWebMessageListener(w,"AraQuota",Collections.singleton(MUSE_ORIGIN),(v,msg,src,main,reply)->{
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
                            if(hasCookies(id)||"401".equals(result.optString("status"))){
                                accept(row,result,true);
                                if("401".equals(result.optString("status")))quotaLogin++;
                                else if(q!=null&&"server".equals(q.optString("source")))quotaOK++;
                                else if(q!=null&&"page".equals(q.optString("source")))quotaPage++;
                                currentId="";
                            }
                        }
                    }catch(Exception ignored){}
                    finishQuota(v);
                });
            });
            w.setWebViewClient(new WebViewClient(){
                private boolean allowed(android.net.Uri u){
                    return "https".equals(u.getScheme())&&"muse.ai".equals(u.getEncodedAuthority());
                }
                private void fail(WebView v,String error){
                    ui.post(()->{if(v==quotaView){currentError=error;finishQuota(v);}});
                }
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                    if(allowed(r.getUrl()))return false;
                    if(r.isForMainFrame())fail(v,"redirect");
                    return true;
                }
                @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
                    if(r.isForMainFrame())fail(v,"http"+response.getStatusCode());
                }
                @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError error){
                    if(r.isForMainFrame())fail(v,"network");
                }
                @Override public void onPageFinished(WebView v,String url){
                    if(v==quotaView&&url!=null&&allowed(android.net.Uri.parse(url)))v.evaluateJavascript(script,null);
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                    if(v==quotaView){currentError="renderer";finishQuota(v);}
                    return true;
                }
            });
            ui.postDelayed(quotaTimeout,45000);
            w.onResume();w.loadUrl(MUSE_ORIGIN+"/");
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
                try{accept(row,new JSONObject().put("status",currentError),true);}catch(Exception ignored){}
            }
        }
        MuseSession.flush(currentProfile);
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

