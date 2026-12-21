package com.ara.musestudio;

import android.content.Context;
import android.os.*;
import android.webkit.*;
import androidx.webkit.*;
import org.json.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** Ordinary same-origin browser session. No cookie copying into Muse requests,
 * no user-agent spoofing, no challenge handling, no retries after denial. */
final class WakeBrowser {
    private static final String PAGE="https://muse.ai/robots.txt";
    private final Context context;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean closed;
    private WebView view;
    private CompletableFuture<JSONObject> pending;
    private boolean started;
    private BooleanSupplier allowed;
    WakeBrowser(Context c){context=c.getApplicationContext();}
    private static JSONObject result(String stage,int code){try{return new JSONObject().put("stage",stage).put("http",code);}catch(Exception e){return new JSONObject();}}
    JSONObject run(String profile,BooleanSupplier permitted)throws Exception{
        if(closed||!permitted.getAsBoolean())return result("cancelled",0);
        CompletableFuture<JSONObject> future=new CompletableFuture<>();
        ui.post(()->open(profile,permitted,future));
        try{return future.get(55,TimeUnit.SECONDS);}
        finally{ui.post(()->{if(pending==future)finish(result("timeout",0));});}
    }
    private void open(String profile,BooleanSupplier permitted,CompletableFuture<JSONObject> future){
        if(closed||!permitted.getAsBoolean()||pending!=null){future.complete(result("cancelled",0));return;}
        pending=future;allowed=permitted;started=false;
        try{
            if(!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)){finish(result("profile",0));return;}
            WebView w=new WebView(context);view=w;WebViewCompat.setProfile(w,profile);
            WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
            s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            s.setJavaScriptCanOpenWindowsAutomatically(false);
            w.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                    if(r.isForMainFrame()&&!PAGE.equals(r.getUrl().toString())){if(v==view)finish(result("navigation",0));return true;}return false;
                }
                @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
                    if(v==view&&r.isForMainFrame())finish(result("page",response.getStatusCode()));
                }
                @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
                    if(v==view&&r.isForMainFrame())finish(result("page_error",0));
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(v==view)finish(result("renderer",0));return true;}
                @Override public void onPageFinished(WebView v,String url){
                    if(v!=view||started)return;
                    if(!PAGE.equals(url)||!PAGE.equals(v.getUrl())||!permitted.getAsBoolean()){finish(result("navigation",0));return;}
                    started=true;
                    v.evaluateJavascript(SCRIPT,null);
                    ui.postDelayed(()->check(v),500);
                }
            });
            w.onResume();w.loadUrl(PAGE);
            ui.postDelayed(()->{if(pending==future)finish(result("timeout",0));},50000);
        }catch(Exception e){finish(result("browser_setup",0));}
    }
    private void check(WebView w){
        if(view!=w||pending==null)return;
        if(closed||allowed==null||!allowed.getAsBoolean()||!PAGE.equals(w.getUrl())){finish(result("cancelled",0));return;}
        w.evaluateJavascript("window.__araWakeResult ? JSON.stringify(window.__araWakeResult) : null",raw->{
            if(view!=w||pending==null)return;
            if(raw!=null&&!"null".equals(raw)){
                try{
                    Object value=new JSONTokener(raw).nextValue();
                    if(value instanceof String){finish(new JSONObject((String)value));return;}
                }catch(Exception e){finish(result("response",0));return;}
            }
            ui.postDelayed(()->check(w),500);
        });
    }
    private void finish(JSONObject result){
        CompletableFuture<JSONObject> f=pending;pending=null;allowed=null;
        WebView w=view;view=null;
        if(w!=null)try{MuseSession.flushView(w);w.stopLoading();w.onPause();w.destroy();}catch(Exception ignored){}
        if(f!=null)f.complete(result);
    }
    void close(){closed=true;ui.post(()->finish(result("cancelled",0)));}
    private static final String SCRIPT =
        "(async()=>{const out=(stage,http=0,state='')=>{window.__araWakeResult={stage,http,state}};"+
        "window.__araWakeResult=null;let stage='session';try{"+
        "if(location.origin!=='https://muse.ai'||location.pathname!=='/robots.txt'){out('navigation');return;}"+
        "const s=await fetch('/api/session?vm_state=live',{headers:{'x-app-id':'hatch-web'},credentials:'same-origin',redirect:'error',cache:'no-store'});"+
        "if(!s.ok){out('session',s.status);return;}const d=await s.json();"+
        "const vm=d.vm_id||d.vmId;const state=String(d.vm_state||'NOT_REPORTED').toUpperCase();"+
        "const safe=/^[A-Z_]{1,32}$/.test(state)?state:'NOT_REPORTED';"+
        "if(state==='DISABLED'){out('disabled',0,safe);return;}"+
        "if(['RUNNING','LIVE','READY','ACTIVE'].includes(state)){out('running',0,safe);return;}"+
        "if(!vm||state==='NOT_REPORTED'){out('session_data',0,safe);return;}"+
        "stage='wake';const r=await fetch('/api/hatch/vm/wake',{method:'POST',credentials:'same-origin',redirect:'error',headers:{'Content-Type':'application/json'},body:JSON.stringify({vm_id:vm,retry_count:0})});"+
        "if(r.ok){try{await new Promise(done=>setTimeout(done,4500));const check=await fetch('/api/session?vm_state=live',{headers:{'x-app-id':'hatch-web'},credentials:'same-origin',redirect:'error',cache:'no-store',signal:AbortSignal.timeout(7000)});if(check.ok){const z=await check.json(),v=String(z.vm_state||'').toUpperCase();if((z.vm_id||z.vmId)===vm&&['LIVE','READY','RUNNING','ACTIVE'].includes(v)){out('verified',r.status,v);return;}}}catch{}}"+
        "out('wake',r.status,safe);}catch(e){out(stage+'_error');}})()";
}

