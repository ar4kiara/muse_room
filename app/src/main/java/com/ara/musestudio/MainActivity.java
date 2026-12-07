package com.ara.musestudio;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.*;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String ROOM = "https://ara-muse-room.ar4kiara-vps.workers.dev";
    private static final String HOME = "https://appassets.androidplatform.net";
    private static final String MUSE = "https://muse.ai";
    private static final int BG=0xff101b22, ACCENT=0xff70e2bc, FG=0xffeaf4f4;
    private LinearLayout root, bar;
    private FrameLayout host;
    private WebView home, room, muse;
    private String screen="home", selectedTab="accounts", activeId=null, returnScreen="home";
    private JSONArray accounts=new JSONArray();
    private boolean isolated, bridge;
    private ValueCallback<Uri[]> fileCallback;
    private final int PICK=43;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try {accounts=new JSONArray(getPreferences(MODE_PRIVATE).getString("profiles","[]"));}catch(JSONException ignored){}
        isolated=WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);
        bridge=WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),0,dp(8),0);bar.setBackgroundColor(BG);
        host=new FrameLayout(this);root.addView(bar,new LinearLayout.LayoutParams(-1,dp(39)));root.addView(host,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        home=createHome();home.setBackgroundColor(0xfffaf4df);showHome("accounts");
    }
    private int dp(float d){return (int)(d*getResources().getDisplayMetrics().density+.5f);}
    private void save(){getPreferences(MODE_PRIVATE).edit().putString("profiles",accounts.toString()).apply();}
    private JSONObject find(String id){for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&id.equals(a.optString("id")))return a;}return null;}
    private JSONObject byAgent(String name){JSONObject result=null;for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&!name.isEmpty()&&name.equalsIgnoreCase(a.optString("agent"))){if(result!=null)return null;result=a;}}return result;}
    private void notifyUser(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private WebView createBase(String profile){
        WebView w=new WebView(this);
        if(profile!=null){if(!isolated){w.destroy();throw new IllegalStateException("WebView tidak mendukung profil terpisah");}Profile p=ProfileStore.getInstance().getOrCreateProfile(profile);WebViewCompat.setProfile(w,profile);p.getCookieManager().setAcceptCookie(true);p.getCookieManager().setAcceptThirdPartyCookies(w,true);}
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);s.setMediaPlaybackRequiresUserGesture(true);
        w.setBackgroundColor(BG);w.setWebChromeClient(new WebChromeClient(){@Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> cb,FileChooserParams params){if(fileCallback!=null)fileCallback.onReceiveValue(null);fileCallback=cb;try{startActivityForResult(params.createIntent(),PICK);return true;}catch(Exception e){fileCallback=null;return false;}}});
        return w;
    }
    private WebView createHome(){
        WebView w=createBase(null);
        WebViewAssetLoader loader=new WebViewAssetLoader.Builder().addPathHandler("/assets/",new WebViewAssetLoader.AssetsPathHandler(this)).build();
        if(bridge)WebViewCompat.addWebMessageListener(w,"AraNative",Collections.singleton(HOME),(v,msg,origin,main,reply)->{if(main&&HOME.equals(origin.toString()))handleHome(msg.getData());});
        w.setWebViewClient(new WebViewClient(){@Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){return loader.shouldInterceptRequest(req.getUrl());}@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !HOME.equals(origin(req.getUrl()));}@Override public void onPageFinished(WebView v,String url){if(url.startsWith(HOME+"/assets/"))renderHome();}});
        w.loadUrl(HOME+"/assets/dashboard.html");return w;
    }
    private String origin(Uri u){return u.getScheme()+"://"+u.getEncodedAuthority();}
    private boolean secureWebUrl(Uri u){return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null;}
    private void flushProfile(String profile){if(!isolated||profile==null)return;try{Profile p=ProfileStore.getInstance().getProfile(profile);if(p!=null)p.getCookieManager().flush();}catch(Exception ignored){}}
    private void external(Uri u){if("https".equalsIgnoreCase(u.getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(Exception e){notifyUser("Tidak dapat membuka link");}}
    private WebView createRemote(boolean isRoom,String profile){
        WebView w=createBase(profile);
        if(isRoom&&bridge)WebViewCompat.addWebMessageListener(w,"AraRoom",Collections.singleton(ROOM),(v,msg,origin,main,reply)->{if(!main||!ROOM.equals(origin.toString())||!"room".equals(screen))return;try{JSONObject j=new JSONObject(msg.getData());if("open".equals(j.optString("action"))){JSONObject a=byAgent(j.optString("agent"));if(a!=null)openMuse(a);else notifyUser("Akun belum dipetakan. Atur di tab Akun.");}}catch(Exception ignored){}});
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){Uri u=req.getUrl();// Muse authentication may traverse other HTTPS origins. Keep it in the same isolated WebView.
                if(!isRoom){if(secureWebUrl(u))return false;if(req.isForMainFrame())notifyUser("Tautan bukan HTTPS tidak dibuka otomatis.");return true;}
                // Room's native bridge remains restricted to the Room origin.
                if(ROOM.equals(origin(u)))return false;if(req.isForMainFrame()&&req.hasGesture())external(u);return true;}
            @Override public void onPageFinished(WebView v,String url){if(isRoom&&ROOM.equals(origin(Uri.parse(url)))){v.evaluateJavascript(asset("room-ui.js"),null);}if(!isRoom)flushProfile(profile);}
        });return w;
    }
    private String asset(String name){try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return out.toString("UTF-8");}catch(Exception e){return "";}}
    private void attach(WebView w){if(w.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)w.getParent()).removeView(w);host.removeAllViews();host.addView(w,new FrameLayout.LayoutParams(-1,-1));w.onResume();}
    private TextView button(String s,Runnable r){TextView t=new TextView(this);t.setText(s);t.setTextColor(ACCENT);t.setTextSize(11);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),0,dp(8),0);t.setOnClickListener(v->r.run());return t;}
    private void header(String title,String back,Runnable go,boolean roomActions){getWindow().setStatusBarColor(roomActions?0xfffaf4df:BG);getWindow().setNavigationBarColor(roomActions?0xfffaf4df:BG);getWindow().getDecorView().setSystemUiVisibility(roomActions?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0);bar.setBackgroundColor(roomActions?0xfffaf4df:BG);bar.removeAllViews();bar.setVisibility(View.VISIBLE);bar.addView(button(back,go),new LinearLayout.LayoutParams(-2,-1));TextView t=new TextView(this);t.setText(title);t.setTextColor(roomActions?0xff1b1b1f:FG);t.setTextSize(13);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setGravity(Gravity.CENTER_VERTICAL);bar.addView(t,new LinearLayout.LayoutParams(0,-1,1));if(roomActions){bar.addView(button("Buka akun",this::chooseProfile),new LinearLayout.LayoutParams(-2,-1));for(int i=0;i<bar.getChildCount();i++){View v=bar.getChildAt(i);if(v instanceof TextView)((TextView)v).setTextColor(i==1?0xff1b1b1f:0xff1f5e52);}}}
    private void pauseCurrent(){if("room".equals(screen)&&room!=null){room.onPause();flushProfile("ara_room_v1");}if("muse".equals(screen)&&muse!=null){muse.onPause();flushProfile("muse_"+activeId);}}
    private void showHome(String tab){getWindow().setStatusBarColor(0xfffaf4df);getWindow().setNavigationBarColor(0xfffaf4df);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);pauseCurrent();screen="home";selectedTab=tab;bar.setVisibility(View.GONE);attach(home);renderHome();}
    private void renderHome(){if(home==null)return;try{JSONObject data=new JSONObject();data.put("accounts",accounts);data.put("isolated",isolated);data.put("bridge",bridge);data.put("tab",selectedTab);home.evaluateJavascript("window.renderNative && window.renderNative("+data.toString()+")",null);}catch(Exception ignored){}}
    private void showRoom(){if(!isolated){notifyUser("Update Android System WebView agar profil sesi terpisah tersedia.");return;}pauseCurrent();screen="room";if(room==null){room=createRemote(true,"ara_room_v1");room.setBackgroundColor(0xfffaf4df);room.loadUrl(ROOM);}header("ARA Obrolan","‹ Akun",()->showHome("accounts"),true);attach(room);}
    private void chooseProfile(){if(accounts.length()==0){notifyUser("Tambahkan profil di Hub terlebih dahulu.");return;}String[] names=new String[accounts.length()];for(int i=0;i<names.length;i++){JSONObject a=accounts.optJSONObject(i);names[i]=a.optString("label")+" · "+a.optString("agent","belum dipetakan");}new AlertDialog.Builder(this).setTitle("Buka akun Muse").setItems(names,(d,n)->openMuse(accounts.optJSONObject(n))).show();}
    private void openMuse(JSONObject a){if(a==null)return;if(!isolated){notifyUser("Isolasi multi profil tidak tersedia. Update Android System WebView.");return;}pauseCurrent();returnScreen="room".equals(screen)?"room":"home";String id=a.optString("id");if(muse==null||!id.equals(activeId)){if(muse!=null){flushProfile("muse_"+activeId);host.removeView(muse);muse.destroy();}muse=createRemote(false,"muse_"+id);muse.loadUrl(MUSE);activeId=id;}try{a.put("lastOpened",System.currentTimeMillis());save();}catch(Exception ignored){}screen="muse";header(a.optString("label"),"‹ Kembali",this::returnFromMuse,false);bar.addView(button("Muat ulang",()->muse.reload()),new LinearLayout.LayoutParams(-2,-1));attach(muse);}
    private void returnFromMuse(){if("room".equals(returnScreen))showRoom();else showHome(selectedTab);}
    private void handleHome(String text){try{JSONObject j=new JSONObject(text);String action=j.optString("action");String id=j.optString("id");JSONObject a=find(id);switch(action){case "room":showRoom();break;case "tab":selectedTab=j.optString("tab","accounts");break;case "open":if(a!=null)openMuse(a);break;case "save":{String label=j.optString("label").trim(),agent=j.optString("agent").trim();if(label.isEmpty()||label.length()>60||agent.length()>80){notifyUser("Nama profil tidak valid");break;}JSONObject collision=byAgent(agent);if(collision!=null&&!id.equals(collision.optString("id"))){notifyUser("Agent sudah dipetakan ke profil lain");break;}if(a==null){a=new JSONObject();a.put("id",UUID.randomUUID().toString().replace("-",""));accounts.put(a);}a.put("label",label);a.put("agent",agent);save();renderHome();break;}case "delete":if(a!=null){final JSONObject target=a;new AlertDialog.Builder(this).setTitle("Hapus profil lokal?").setMessage("Sesi login profil ini akan dihapus dari aplikasi. Akun Muse dan riwayat Room tidak dihapus.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,k)->deleteProfile(target)).show();}break;}}catch(Exception e){notifyUser("Aksi tidak valid");}}
    private void deleteProfile(JSONObject a){String id=a.optString("id");try{if(id.equals(activeId)&&muse!=null){muse.destroy();muse=null;activeId=null;}if(isolated)ProfileStore.getInstance().deleteProfile("muse_"+id);JSONArray next=new JSONArray();for(int i=0;i<accounts.length();i++)if(!id.equals(accounts.optJSONObject(i).optString("id")))next.put(accounts.optJSONObject(i));accounts=next;save();renderHome();}catch(Exception e){notifyUser("Profil masih aktif atau tidak dapat dihapus. Tutup aplikasi lalu coba lagi.");}}
    @Override protected void onActivityResult(int r,int c,Intent data){super.onActivityResult(r,c,data);if(r==PICK&&fileCallback!=null){fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(c,data));fileCallback=null;}}
    @Override public void onBackPressed(){if("muse".equals(screen)){if(muse!=null&&muse.canGoBack()){muse.goBack();return;}returnFromMuse();return;}if("room".equals(screen)){showHome("accounts");return;}super.onBackPressed();}
    @Override protected void onPause(){super.onPause();pauseCurrent();if(isolated){try{if(room!=null)ProfileStore.getInstance().getProfile("ara_room_v1").getCookieManager().flush();if(muse!=null&&activeId!=null)ProfileStore.getInstance().getProfile("muse_"+activeId).getCookieManager().flush();}catch(Exception ignored){}}}
    @Override protected void onResume(){super.onResume();if("room".equals(screen)&&room!=null)room.onResume();if("muse".equals(screen)&&muse!=null)muse.onResume();}
    @Override protected void onDestroy(){host.removeAllViews();if(home!=null)home.destroy();if(room!=null)room.destroy();if(muse!=null)muse.destroy();super.onDestroy();}
}
