package com.ara.musestudio;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import androidx.webkit.*;
import org.json.*;
import java.util.*;

final class BackgroundSlots {
    private final Context context;
    private final Map<String,WebView> views=new HashMap<>();
    private final Map<String,Long> retries=new HashMap<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    BackgroundSlots(Context c){context=c.getApplicationContext();}
    private static boolean museUrl(String s){try{Uri u=Uri.parse(s);return "https".equals(u.getScheme())&&"muse.ai".equals(u.getHost())&&u.getPort()==-1;}catch(Exception e){return false;}}
    void sync(JSONArray profiles,Map<String,String> urls){
        if(!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)){clear();return;}
        Set<String> wanted=new LinkedHashSet<>();
        for(int i=0;i<profiles.length()&&wanted.size()<9;i++){
            JSONObject a=profiles.optJSONObject(i);if(a==null||!a.optBoolean("keepSlot"))continue;
            String id=a.optString("id"),profile=a.optString("webProfile","muse_"+id);
            if(InvitationRunner.using(id)||id.isEmpty()||!profile.matches("muse_[A-Za-z0-9_]{1,100}"))continue;
            Profile p=ProfileStore.getInstance().getProfile(profile);if(p==null)continue;
            String cookie=p.getCookieManager().getCookie("https://muse.ai");if(cookie==null||cookie.isEmpty())continue;
            wanted.add(id);if(!views.containsKey(id)&&SystemClock.elapsedRealtime()>=retries.getOrDefault(id,0L))try{open(id,profile,urls.get(id));}catch(RuntimeException e){retries.put(id,SystemClock.elapsedRealtime()+60000);}
        }
        for(String id:new ArrayList<>(views.keySet()))if(!wanted.contains(id))remove(id);
        for(Map.Entry<String,WebView> entry:new ArrayList<>(views.entrySet())){
            String id=entry.getKey();WebView w=entry.getValue();
            if(!museUrl(w.getUrl()))continue;
            w.evaluateJavascript("document.readyState==='complete'||document.readyState==='interactive'",result->{
                if(views.get(id)==w&&"true".equals(result))context.getSharedPreferences("background_slots",Context.MODE_PRIVATE).edit().putLong(id,System.currentTimeMillis()).apply();
            });
        }
    }
    private void open(String id,String profile,String url){
        WebView w=new WebView(context);try{
            WebViewCompat.setProfile(w,profile);
            WebSettings settings=w.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setMediaPlaybackRequiresUserGesture(true);
            w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT,false);
            w.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){return request.isForMainFrame()&&!museUrl(request.getUrl().toString());}
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(views.get(id)==v){retries.put(id,SystemClock.elapsedRealtime()+60000);remove(id);}return true;}
            });
            views.put(id,w);w.onResume();w.resumeTimers();w.loadUrl(museUrl(url)?url:"https://muse.ai");
        }catch(RuntimeException e){views.remove(id);w.destroy();throw e;}
    }
    void remove(String id){WebView w=views.remove(id);if(w!=null)try{MuseSession.flushView(w);w.onPause();w.stopLoading();w.destroy();}catch(Exception ignored){}}
    void clear(){for(String id:new ArrayList<>(views.keySet()))remove(id);retries.clear();}
}

