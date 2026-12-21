package com.ara.musestudio;
import android.webkit.WebView;
import androidx.webkit.*;

final class MuseSession {
    private MuseSession(){}
    static void flush(String profile){
        if(profile==null||profile.isEmpty())return;
        try{
            Profile p=ProfileStore.getInstance().getProfile(profile);
            if(p!=null)p.getCookieManager().flush();
        }catch(RuntimeException ignored){}
    }
    static void flushView(WebView w){
        try{WebViewCompat.getProfile(w).getCookieManager().flush();}catch(RuntimeException ignored){}
    }
}
