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
    private Dialog roomAttachmentDialog;
    private final java.util.concurrent.ExecutorService attachmentIo=java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean roomTransferBusy=false;
    private RoomAttachmentFiles.Result pendingRoomSave;
    private static final int SAVE_ROOM_ATTACHMENT=47;
    private final LinkedHashMap<String,WebView> warm=new LinkedHashMap<>(8,.75f,true);
    private final HashMap<WebView,WebView> popups=new HashMap<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService io=java.util.concurrent.Executors.newSingleThreadExecutor();
    private JSONObject telemetry=new JSONObject();
    private String mappingTarget="";
    private ProgressBar progress;
    private LinearLayout floating;
    private boolean expanded=false, resumed=false;
    private long sessionStarted=0;
    private String pendingShortcut="";
    private String language="id";
    private static final int MAX_WARM=3, MAX_PINNED=9;
    private boolean keepEnabled=false, keepScreen=false, roomNotifications=true;
    private String resumeMuseId=null;
    private final HashMap<String,String> resumeUrls=new HashMap<>();
    private final LinkedHashSet<String> pinned=new LinkedHashSet<>();
    private final HashMap<String,Long> lastRecovery=new HashMap<>();
    private boolean retained(WebView v){if(!keepEnabled)return false;for(Map.Entry<String,WebView> e:warm.entrySet())if(e.getValue()==v)return pinned.contains(e.getKey());return false;}
    private int warmLimit(){return keepEnabled?Math.max(MAX_WARM,pinned.size()+1):MAX_WARM;}
    private static final String MUSE_ORIGIN="https://muse.ai";
    private final Runnable tick=new Runnable(){public void run(){if(!resumed)return;startQuotas(false);collectLocal();if("home".equals(screen)&&("monitor".equals(selectedTab)||"sessions".equals(selectedTab)||"approval".equals(selectedTab)||"settings".equals(selectedTab)))renderHome();ui.postDelayed(this,10000);}};
    private String screen="home", selectedTab="accounts", activeId=null, returnScreen="home";
    private JSONArray accounts=new JSONArray();
    private boolean isolated, bridge;
    private ValueCallback<Uri[]> fileCallback;
    private WebView fileOwner;
    private boolean fileMultiple;
    private final Map<String,String> assetCache=new HashMap<>();
    private final Set<WebView> blankRetried=Collections.newSetFromMap(new WeakHashMap<WebView,Boolean>());
    private final Map<WebView,Integer> blankGeneration=new WeakHashMap<>();
    private final int PICK=43;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try {accounts=new JSONArray(getPreferences(MODE_PRIVATE).getString("profiles","[]"));}catch(JSONException ignored){}
        language=getPreferences(MODE_PRIVATE).getString("language","id");
        keepEnabled=getPreferences(MODE_PRIVATE).getBoolean("keepEnabled",false);keepScreen=getPreferences(MODE_PRIVATE).getBoolean("keepScreen",false);roomNotifications=getPreferences(MODE_PRIVATE).getBoolean("roomNotifications",true);
        for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&a.optBoolean("keepSlot")&&pinned.size()<MAX_PINNED)pinned.add(a.optString("id"));}
        isolated=WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);
        bridge=WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);cleanupRetiredProfiles();
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),0,dp(8),0);bar.setBackgroundColor(BG);
        host=new FrameLayout(this);root.addView(bar,new LinearLayout.LayoutParams(-1,dp(39)));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setVisibility(View.GONE);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(2)));
        root.addView(host,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        createChannels();
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44);
        try{android.view.Display d=getWindowManager().getDefaultDisplay();android.view.Display.Mode current=d.getMode();android.view.Display.Mode best=current;for(android.view.Display.Mode m:d.getSupportedModes())if(m.getPhysicalWidth()==current.getPhysicalWidth()&&m.getPhysicalHeight()==current.getPhysicalHeight()&&m.getRefreshRate()>best.getRefreshRate())best=m;WindowManager.LayoutParams lp=getWindow().getAttributes();lp.preferredDisplayModeId=best.getModeId();getWindow().setAttributes(lp);}catch(Exception ignored){}
        collectLocal();
        home=createHome();home.setBackgroundColor(0xfffaf4df);showHome("chat");handleIntent(getIntent());
    }
    private int dp(float d){return (int)(d*getResources().getDisplayMetrics().density+.5f);}
    private String profileName(String id){JSONObject a=find(id);return a==null?"muse_"+id:a.optString("webProfile","muse_"+id);}
    private String ownerOf(String profile){for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&profile.equals(profileName(a.optString("id"))))return a.optString("id");}return "";}
    private void save(){getPreferences(MODE_PRIVATE).edit().putString("profiles",accounts.toString()).apply();}
    private JSONObject find(String id){for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&id.equals(a.optString("id")))return a;}return null;}
    private JSONObject byAgent(String name){JSONObject result=null;for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&!name.isEmpty()&&(name.equals(a.optString("agentId"))||name.equalsIgnoreCase(a.optString("agent")))){if(result!=null)return null;result=a;}}return result;}
    private String displayAlias(JSONObject a){
        String label=a.optString("label");
        String[] keys={"eye","scout","watch","spot","scanner","detect","inspect","check","patrol"};
        String[] titles={"Ketua","Peneliti","Analis","Desainer","Data","Pengembang","Penguji","Pemeriksa","Perilis"};
        for(String value:new String[]{label,a.optString("agent")}){
            String first=value.trim().toLowerCase(Locale.ROOT).replaceFirst("^ra[-_ ]*","").split(" ",2)[0];
            if(!value.trim().toLowerCase(Locale.ROOT).startsWith("ra"))continue;
            for(int n=0;n<keys.length;n++)if(keys[n].equals(first))return titles[n];
        }
        return label;
    }
    private void notifyUser(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private WebView createBase(String profile){
        WebView w=new WebView(this);
        if(profile!=null){if(!isolated){w.destroy();throw new IllegalStateException("WebView tidak mendukung profil terpisah");}Profile p=ProfileStore.getInstance().getOrCreateProfile(profile);WebViewCompat.setProfile(w,profile);p.getCookieManager().setAcceptCookie(true);p.getCookieManager().setAcceptThirdPartyCookies(w,true);}
        WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(profile!=null&&!profile.equals("ara_room_v1"));s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMediaPlaybackRequiresUserGesture(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        w.setBackgroundColor(BG);w.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int n){if(v==muse||v==room||popups.containsValue(v)){progress.setProgress(n);progress.setVisibility(n>0&&n<100?View.VISIBLE:View.GONE);}}
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> cb,FileChooserParams params){
                if(view==home){if(!"home".equals(screen)||!(HOME+"/assets/dashboard.html").equals(view.getUrl()))return false;}else if(profile==null||(view!=muse&&view!=room&&!popups.containsValue(view)))return false;
                finishFileChoice(null);
                try{
                    Intent picker=params.createIntent();
                    fileMultiple=params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE;
                    if(fileMultiple)picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
                    fileCallback=cb;fileOwner=view;
                    startActivityForResult(picker,PICK);return true;
                }catch(Exception e){finishFileChoice(null);notifyUser("Pemilih file tidak tersedia.");return true;}
            }
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,Message result){if(profile==null||profile.equals("ara_room_v1")||!gesture||v!=muse||popups.containsKey(v))return false;WebView child=createBase(profile);child.getSettings().setSupportMultipleWindows(false);child.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){return !secureWebUrl(req.getUrl());}
                @Override public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail d){closePopup(v);return true;}
            });popups.put(v,child);attach(child);((WebView.WebViewTransport)result.obj).setWebView(child);result.sendToTarget();return true;}
            @Override public void onCloseWindow(WebView v){for(Map.Entry<WebView,WebView> e:new ArrayList<>(popups.entrySet()))if(e.getValue()==v){closePopup(e.getKey());break;}}
        });
        if(profile!=null)w.setDownloadListener((url,ua,disposition,mime,len)->{
            if("ara_room_v1".equals(profile)&&isRoomAttachment(Uri.parse(url)))roomAttachmentAction(Uri.parse(url),false);
            else download(profile,url,ua,disposition,mime);
        });
        return w;
    }
    private WebView createHome(){
        WebView w=createBase(null);
        WebViewAssetLoader loader=new WebViewAssetLoader.Builder().addPathHandler("/assets/",new WebViewAssetLoader.AssetsPathHandler(this)).build();
        if(bridge)WebViewCompat.addWebMessageListener(w,"AraNative",Collections.singleton(HOME),(v,msg,origin,main,reply)->{if(main&&HOME.equals(origin.toString()))handleHome(msg.getData());});
        w.setWebViewClient(new WebViewClient(){@Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){return loader.shouldInterceptRequest(req.getUrl());}@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !HOME.equals(origin(req.getUrl()));}@Override public void onPageFinished(WebView v,String url){if(url.startsWith(HOME+"/assets/"))renderHome();}});
        w.loadUrl(HOME+"/assets/dashboard.html");return w;
    }
    private void closePopup(WebView owner){WebView child=popups.remove(owner);if(child!=null)destroyView(child);if(owner==muse&&"muse".equals(screen)){attach(owner);showFloating();}}
    private String origin(Uri u){return u.getScheme()+"://"+u.getEncodedAuthority();}
    private boolean secureWebUrl(Uri u){return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null;}
    private void flushProfile(String profile){if(!isolated||profile==null)return;try{Profile p=ProfileStore.getInstance().getProfile(profile);if(p!=null)p.getCookieManager().flush();}catch(Exception ignored){}}
    private void external(Uri u){if("https".equalsIgnoreCase(u.getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(Exception e){notifyUser("Tidak dapat membuka link");}}
    // Only canonical private Room attachments may open in this in-app viewer.
    private boolean isRoomAttachment(Uri u){return u!=null&&ROOM.equals(origin(u))&&u.getEncodedPath()!=null&&u.getEncodedPath().matches("/api/v1/attachments/att_[0-9a-f]{32}");}
    private boolean roomAttachmentPage(String url){return url!=null&&isRoomAttachment(Uri.parse(url));}
    private void closeRoomAttachment(){Dialog d=roomAttachmentDialog;if(d!=null)d.dismiss();}
    private void openRoomAttachment(Uri u){
        if(roomAttachmentDialog!=null||isFinishing()||isDestroyed()||!"room".equals(screen)||!isRoomAttachment(u)||u.getEncodedQuery()!=null)return;
        // Reuse only the isolated Room profile so the private image can authenticate.
        // The original Room WebView stays intact, including its active chat and scroll.
        final Dialog dialog=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        final WebView preview=createBase("ara_room_v1");
        preview.setBackgroundColor(0xff101b22);
        preview.getSettings().setJavaScriptEnabled(false);
        preview.getSettings().setDomStorageEnabled(false);
        preview.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !u.equals(req.getUrl());}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){ui.post(()->{dialog.dismiss();notifyUser("Lampiran gagal ditampilkan. Coba buka kembali.");});return true;}
            @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame())notifyUser("Lampiran gagal dimuat. Kembali lalu coba lagi.");}
        });
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(BG);
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER_VERTICAL);controls.setPadding(dp(8),0,dp(8),0);
        attachmentIcon(controls,"back","Kembali ke Room",dialog::dismiss);
        TextView title=new TextView(this);title.setText("Lampiran");title.setTextColor(FG);title.setTextSize(15);title.setGravity(Gravity.CENTER_VERTICAL);title.setSingleLine(true);
        controls.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        attachmentIcon(controls,"download","Unduh",()->roomAttachmentAction(u,false));
        attachmentIcon(controls,"share","Bagikan",()->roomAttachmentAction(u,true));
        layout.addView(controls,new LinearLayout.LayoutParams(-1,dp(48)));
        layout.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(layout);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d->{if(roomAttachmentDialog==dialog)roomAttachmentDialog=null;destroyView(preview);});
        roomAttachmentDialog=dialog;
        try{dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,-1);preview.loadUrl(u.toString());}
        catch(Exception e){if(dialog.isShowing())dialog.dismiss();else{roomAttachmentDialog=null;destroyView(preview);}notifyUser("Lampiran tidak dapat dibuka.");}
    }
    private void roomHeader(String url){boolean attachment=roomAttachmentPage(url);header(attachment?"Lampiran":"ARA Obrolan",attachment?"‹ Room":"‹ Akun",this::backFromRoom,!attachment);if(attachment){Uri u=Uri.parse(url);attachmentIcon(bar,"download","Unduh",()->roomAttachmentAction(u,false));attachmentIcon(bar,"share","Bagikan",()->roomAttachmentAction(u,true));}}
    private void backFromRoom(){
        if(roomAttachmentDialog!=null){closeRoomAttachment();return;}
        // Fallback for WebView versions that navigate a target=_blank into the main document.
        if(room!=null&&roomAttachmentPage(room.getUrl())){
            WebBackForwardList history=room.copyBackForwardList();int current=history.getCurrentIndex();
            for(int i=current-1;i>=0;i--){String url=history.getItemAtIndex(i).getUrl();if(url!=null&&ROOM.equals(origin(Uri.parse(url)))&&!roomAttachmentPage(url)){room.goBackOrForward(i-current);return;}}
            room.loadUrl(ROOM);return;
        }
        showHome("accounts");
    }
    private WebView createRemote(boolean isRoom,String profile){
        WebView w=createBase(profile);
        if(isRoom){w.setBackgroundColor(0xfffaf4df);if(WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING))WebSettingsCompat.setAlgorithmicDarkeningAllowed(w.getSettings(),false);}
        if(!isRoom&&bridge)WebViewCompat.addWebMessageListener(w,"AraMuse",Collections.singleton(MUSE_ORIGIN),(v,msg,src,main,reply)->{
            if(!main||!MUSE_ORIGIN.equals(src.toString())||!MUSE_ORIGIN.equals(origin(Uri.parse(v.getUrl()==null?"":v.getUrl()))))return;
            String owner=ownerOf(profile);if(!owner.isEmpty()&&warm.get(owner)==v)acceptTelemetry(owner,msg.getData());
        });
        if(!isRoom&&bridge&&WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)){
            try{WebViewCompat.addDocumentStartJavaScript(w,asset("muse-observer.js"),Collections.singleton(MUSE_ORIGIN));}catch(Exception ignored){}
        }
        if(isRoom&&bridge)WebViewCompat.addWebMessageListener(w,"AraRoom",Collections.singleton(ROOM),(v,msg,origin,main,reply)->{if(!main||!ROOM.equals(origin.toString()))return;try{JSONObject j=new JSONObject(msg.getData());if("directory".equals(j.optString("action"))&&!mappingTarget.isEmpty()&&"home".equals(screen)){showMappingDirectory(j.optJSONArray("items")==null?new JSONArray():j.optJSONArray("items"));return;}if(!"room".equals(screen)||v!=room)return;if("attachmentDownload".equals(j.optString("action"))||"attachmentShare".equals(j.optString("action"))){roomAttachmentAction(Uri.parse(j.optString("url")),"attachmentShare".equals(j.optString("action")));return;}if("open".equals(j.optString("action"))){JSONObject a=byAgent(j.optString("agentId",j.optString("agent")));if(a==null)a=byAgent(j.optString("agent"));if(a!=null)openMuse(a);else notifyUser("Akun belum dipetakan. Atur di tab Akun.");}}catch(Exception ignored){}});
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){Uri u=req.getUrl();// Muse authentication may traverse other HTTPS origins. Keep it in the same isolated WebView.
                if(!isRoom){if(secureWebUrl(u))return false;if(req.isForMainFrame())notifyUser("Tautan bukan HTTPS tidak dibuka otomatis.");return true;}
                // Room's native bridge remains restricted to the Room origin.
                if(ROOM.equals(origin(u))){if(req.isForMainFrame()&&v==room&&"room".equals(screen)&&isRoomAttachment(u)&&u.getEncodedQuery()==null){openRoomAttachment(u);return true;}return false;}if(req.isForMainFrame()&&req.hasGesture())external(u);return true;}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){blankGeneration.put(v,blankGeneration.getOrDefault(v,0)+1);if(isRoom&&v==room&&"room".equals(screen))roomHeader(url);}
            @Override public void onPageFinished(WebView v,String url){if(isRoom&&ROOM.equals(origin(Uri.parse(url)))){if(v==room&&"room".equals(screen))roomHeader(url);if(!roomAttachmentPage(url))applyRoomTheme(v);}if(!isRoom){flushProfile(profile);if(MUSE_ORIGIN.equals(origin(Uri.parse(url)))){v.evaluateJavascript(asset("muse-observer.js"),null);if(v==muse)scheduleBlankCheck(v);if(v==muse&&!pendingShortcut.isEmpty()){String shortcut=pendingShortcut;pendingShortcut="";v.postDelayed(()->{if(v==muse&&"muse".equals(screen))webAction(shortcut);},900);}}}}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){ui.post(()->recoverRenderer(v,isRoom,profile));return true;}
            @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame()&&(v==muse||v==room))notifyUser("Halaman gagal dimuat. Gunakan Muat ulang.");}
        });return w;
    }
    private String asset(String name){String cached=assetCache.get(name);if(cached!=null)return cached;try(InputStream in=getAssets().open(name);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);String value=out.toString("UTF-8");assetCache.put(name,value);return value;}catch(Exception e){return "";}}
    // Auto recovery only for a truly empty, foreground, query-free Muse homepage.
    // Never refresh an authentication form, a chat route, or a page with input/loading UI.
    private boolean safeBlankPage(WebView v){
        if(!resumed||v!=muse||!"muse".equals(screen)||popups.containsKey(v)||fileCallback!=null||blankRetried.contains(v)||v.getProgress()<100)return false;
        String url=v.getUrl();return MUSE.equals(url)||(MUSE+"/").equals(url);
    }
    private void scheduleBlankCheck(WebView v){
        if(!safeBlankPage(v))return;
        final int gen=blankGeneration.getOrDefault(v,0);
        ui.postDelayed(()->probeBlank(v,gen,false),7000);
    }
    private static final String BLANK_PROBE="(()=>{if(document.readyState!=='complete'||!document.body)return false;const b=document.body;return (b.innerText||'').trim().length===0&&!b.querySelector('input,textarea,button,form,[contenteditable],iframe,canvas,video,img,svg,[role=progressbar],[aria-busy=true]');})()";
    private void probeBlank(WebView v,int gen,boolean second){
        if(!safeBlankPage(v)||blankGeneration.getOrDefault(v,0)!=gen)return;
        v.evaluateJavascript(BLANK_PROBE,result->{
            if(!safeBlankPage(v)||blankGeneration.getOrDefault(v,0)!=gen||!"true".equals(result))return;
            if(!second){ui.postDelayed(()->probeBlank(v,gen,true),2500);return;}
            blankRetried.add(v);notifyUser("Halaman Muse kosong. Muat ulang sekali.");v.reload();
        });
    }
    private void attach(WebView w){
        for(int i=host.getChildCount()-1;i>=0;i--){View child=host.getChildAt(i);if(child!=w&&(!(child instanceof WebView)||!retained((WebView)child)))host.removeViewAt(i);}
        floating=null;if(w.getParent()!=host){if(w.getParent() instanceof ViewGroup)((ViewGroup)w.getParent()).removeView(w);host.addView(w,new FrameLayout.LayoutParams(-1,-1));}w.bringToFront();w.onResume();w.resumeTimers();w.post(()->{w.requestLayout();w.invalidate();});progress.setVisibility(View.GONE);
    }
    private void park(WebView w){
        if(w==null||!retained(w))return;
        if(w.getParent()!=host){if(w.getParent() instanceof ViewGroup)((ViewGroup)w.getParent()).removeView(w);host.addView(w,0,new FrameLayout.LayoutParams(-1,-1));}
        w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT,false);w.onResume();w.resumeTimers();
    }
    private WebView ensureWarm(String id){
        WebView w=warm.get(id);if(w!=null)return w;
        while(warm.size()>=warmLimit()){
            String victim=null;for(String key:warm.keySet())if(!key.equals(activeId)&&!(keepEnabled&&pinned.contains(key))){victim=key;break;}
            if(victim==null)return null;closeWarm(victim);
        }
        w=createRemote(false,profileName(id));warm.put(id,w);String url=resumeUrls.remove(id);w.loadUrl(url==null?MUSE:url);return w;
    }
    private void saveKeep(){getPreferences(MODE_PRIVATE).edit().putBoolean("keepEnabled",keepEnabled).putBoolean("keepScreen",keepScreen).apply();save();}
    private boolean wakePilotEnabled(){return !getPreferences(MODE_PRIVATE).getString("wakePilotId","").isEmpty();}
    private boolean wakeSetupBusy=false;
    private void toggleAutoProfile(JSONObject row){
        String id=row.optString("id"),agent=row.optString("agentId");
        if(!AutoProfiles.run(getPreferences(MODE_PRIVATE),id).isEmpty()){
            AutoProfiles.remove(this,id);syncService();renderHome();return;
        }
        if(!agent.matches("agt_[A-Za-z0-9_-]{1,100}")||!hasCookies(id)||byAgent(agent)!=row){
            notifyUser("Hubungkan agent Room yang unik dan login Muse terlebih dahulu.");return;
        }
        new AlertDialog.Builder(this).setTitle("Aktifkan Auto Pilot?")
            .setMessage(row.optString("label")+" → "+row.optString("agent")+"\\nPastikan profil dan agent sesuai. Setelah pemeriksaan awal, pesan baru pemilik yang belum diproses bisa membangunkan VM. Tidak mengirim chat atau menyetujui izin.")
            .setNegativeButton("Batal",null).setPositiveButton("Aktifkan",(d,n)->{
                if(find(id)!=row||!agent.equals(row.optString("agentId"))||!hasCookies(id))return;
                AutoProfiles.enable(this,row);syncService();renderHome();
            }).show();
    }
    private void toggleWakePilot(JSONObject ignored){
        if(wakePilotEnabled()){
            AutoProfiles.remove(this,getPreferences(MODE_PRIVATE).getString("wakePilotId",""));
            KeepAliveService.wakeStatus="Nonaktif";PendingMonitor.cancel(this);syncService();renderHome();return;
        }
        if(wakeSetupBusy)return;
        if(!isolated){notifyUser("Perangkat belum mendukung profil WebView terisolasi.");return;}
        final ArrayList<String> labels=new ArrayList<>(),ids=new ArrayList<>();
        int suggested=-1;
        for(int i=0;i<accounts.length();i++){
            JSONObject a=accounts.optJSONObject(i);if(a==null)continue;
            String id=a.optString("id");if(!hasCookies(id))continue;
            if("raeye".equalsIgnoreCase(a.optString("agent"))||a.optString("label").toLowerCase(Locale.ROOT).replace("-","").replace(" ","").startsWith("raeye"))suggested=ids.size();
            ids.add(id);labels.add(a.optString("label")+"\n"+(a.optString("agent").isEmpty()?"Belum terhubung ke Room":"Room: "+a.optString("agent")));
        }
        if(ids.isEmpty()){new AlertDialog.Builder(this).setTitle("Auto Wake belum dapat diaktifkan").setMessage("Tidak ada profil Muse dengan sesi tersimpan. Buka profil Muse yang sesuai dahulu. Profil dan login yang sudah ada tidak dihapus.").setPositiveButton("OK",null).show();return;}
        final int[] selected={suggested>=0?suggested:0};
        new AlertDialog.Builder(this).setTitle("Auto Wake · Pilih profil Muse")
            .setSingleChoiceItems(labels.toArray(new String[0]),selected[0],(d,n)->selected[0]=n)
            .setNegativeButton("Batal",null).setPositiveButton("Lanjut",(d,n)->loadWakeAgent(ids.get(selected[0]))).show();
    }
    private void loadWakeAgent(String localId){
        if(wakeSetupBusy||wakePilotEnabled())return;
        JSONObject a=find(localId);if(a==null||!hasCookies(localId)){notifyUser("Profil Muse tidak tersedia.");return;}
        String cookie=WakePilot.cookies("ara_room_v1",ROOM);
        if(cookie.isEmpty()){wakeSetupError("Sesi Room belum ditemukan di profil Obrolan. Buka Obrolan yang sudah ada; login kembali hanya jika sesi memang berakhir.");return;}
        wakeSetupBusy=true;KeepAliveService.wakeStatus="Mengambil agent dari Room…";renderHome();
        io.submit(()->{
            JSONArray result=null;String error=null;
            try{result=WakePilot.activePilotAgents(cookie);}catch(Exception e){error=e.getMessage();}
            final JSONArray items=result;final String failure=error;
            ui.post(()->{
                wakeSetupBusy=false;if(isDestroyed()||isFinishing())return;
                if(wakePilotEnabled())return;
                if(failure!=null){wakeSetupError(failure);return;}
                if(!cookie.equals(WakePilot.cookies("ara_room_v1",ROOM))){wakeSetupError("Sesi Room berubah. Coba Aktifkan Auto Wake lagi.");return;}
                if(!"home".equals(screen)){KeepAliveService.wakeStatus="Nonaktif · buka Sesi untuk melanjutkan";renderHome();return;}
                if(items==null||items.length()==0){wakeSetupError("Agent raeye aktif tidak ditemukan di Room ini. Tidak ada agent baru yang dibuat.");return;}
                final ArrayList<String> names=new ArrayList<>(),agentIds=new ArrayList<>();
                for(int i=0;i<items.length();i++){JSONObject agent=items.optJSONObject(i);if(agent==null)continue;names.add(agent.optString("name"));agentIds.add(agent.optString("id"));}
                if(names.isEmpty()){wakeSetupError("Agent raeye tidak tersedia.");return;}
                KeepAliveService.wakeStatus="Nonaktif · pilih agent Room";renderHome();
                final int[] selected={0};
                new AlertDialog.Builder(this).setTitle("Auto Wake · Pilih agent Room")
                    .setSingleChoiceItems(names.toArray(new String[0]),0,(d,n)->selected[0]=n)
                    .setNegativeButton("Batal",null).setPositiveButton("Lanjut",(d,n)->confirmWakeMapping(localId,agentIds.get(selected[0]),names.get(selected[0]))).show();
            });
        });
    }
    private void wakeSetupError(String message){
        KeepAliveService.wakeStatus="Nonaktif · "+message;renderHome();
        new AlertDialog.Builder(this).setTitle("Auto Wake").setMessage(message).setPositiveButton("OK",null).show();
    }
    private void confirmWakeMapping(String localId,String agentId,String name){
        JSONObject a=find(localId);
        if(a==null||!hasCookies(localId)||!"raeye".equalsIgnoreCase(name)||!agentId.matches("agt_[A-Za-z0-9_-]{1,100}")){wakeSetupError("Profil atau agent tidak valid.");return;}
        for(int i=0;i<accounts.length();i++){
            JSONObject other=accounts.optJSONObject(i);if(other==null||localId.equals(other.optString("id")))continue;
            if(agentId.equals(other.optString("agentId"))||name.equalsIgnoreCase(other.optString("agent"))){wakeSetupError("Agent raeye sudah terhubung ke profil "+other.optString("label")+". Pilih profil tersebut agar sesi tidak tertukar.");return;}
        }
        String old=a.optString("agent");
        String change=old.isEmpty()||old.equalsIgnoreCase(name)?"":"\nPemetaan lokal sebelumnya ("+old+") akan diganti.";
        new AlertDialog.Builder(this).setTitle("Aktifkan Auto Wake?")
            .setMessage("Profil Muse: "+a.optString("label")+"\nAgent Room: "+name+change+"\n\nPastikan keduanya merupakan akun yang sama. Sesi login dan riwayat Room tetap utuh. Pilot hanya membangunkan VM untuk pesan Owner yang baru dan belum diproses, tanpa prompt tambahan.")
            .setNegativeButton("Batal",null).setPositiveButton("Aktifkan",(d,n)->{
                if(!AutoProfiles.run(getPreferences(MODE_PRIVATE),localId).isEmpty()||wakePilotEnabled()||find(localId)!=a||!hasCookies(localId)){wakeSetupError("Profil berubah. Coba kembali.");return;}
                String oldName=a.optString("agent"),oldId=a.optString("agentId");
                try{
                    a.put("agent",name);a.put("agentId",agentId);
                    boolean saved=getPreferences(MODE_PRIVATE).edit().putString("profiles",accounts.toString()).putString("wakePilotId",localId).putString("wakePilotRun",UUID.randomUUID().toString()).commit();
                    if(!saved){a.put("agent",oldName);a.put("agentId",oldId);wakeSetupError("Pengaturan tidak berhasil disimpan.");return;}
                    KeepAliveService.wakeStatus="Memeriksa sesi Room dan raeye…";syncService();renderHome();
                }catch(JSONException e){wakeSetupError("Pemetaan tidak berhasil disimpan.");}
            }).show();
    }
    private void syncService(){
        if(InvitationRunner.active(this)||ProjectRunner.any(this)||enabled("quotaBackground")||AutoProfiles.any(this)||roomNotifications||wakePilotEnabled()||(keepEnabled&&!pinned.isEmpty())){try{startForegroundService(new Intent(this,KeepAliveService.class));}catch(Exception e){notifyUser("Layanan background belum dapat dimulai.");}}else stopService(new Intent(this,KeepAliveService.class));
    }
    private void applyKeep(){
        syncService();
        if(keepEnabled&&isolated&&!pinned.isEmpty()){
            for(String id:new ArrayList<>(pinned)){if(find(id)==null)continue;WebView w=ensureWarm(id);park(w);}
        }
        if(keepEnabled&&keepScreen)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        renderHome();
    }
    private void trimWarm(){while(warm.size()>warmLimit()){String victim=null;for(String id:warm.keySet())if(!id.equals(activeId)&&!(keepEnabled&&pinned.contains(id))){victim=id;break;}if(victim==null)break;closeWarm(victim);}}
    private void stopKeep(){
        keepEnabled=false;saveKeep();syncService();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        for(String id:new ArrayList<>(warm.keySet())){WebView w=warm.get(id);if(w!=muse||!"muse".equals(screen)){w.onPause();if(w.getParent()==host)host.removeView(w);}w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);}
        trimWarm();renderHome();
    }
    private void toggleKeepSlot(JSONObject a){
        if(a==null)return;String id=a.optString("id");boolean add=!pinned.contains(id);
        if(add&&pinned.size()>=MAX_PINNED){notifyUser("Maksimal 9 slot pilihan.");return;}
        if(add)pinned.add(id);else pinned.remove(id);
        try{a.put("keepSlot",add);}catch(JSONException ignored){}saveKeep();
        if(!add){WebView w=warm.get(id);if(w!=null){w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND,true);if(w!=muse||!"muse".equals(screen)){w.onPause();if(w.getParent()==host)host.removeView(w);}}}
        if(keepEnabled&&pinned.isEmpty())stopKeep();else if(keepEnabled){trimWarm();applyKeep();}else renderHome();
    }
    private TextView button(String s,Runnable r){TextView t=new TextView(this);t.setText(s);t.setTextColor(ACCENT);t.setTextSize(11);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),0,dp(8),0);t.setOnClickListener(v->r.run());return t;}
    private void header(String title,String back,Runnable go,boolean roomActions){getWindow().setStatusBarColor(roomActions?0xfffaf4df:BG);getWindow().setNavigationBarColor(roomActions?0xfffaf4df:BG);getWindow().getDecorView().setSystemUiVisibility(roomActions?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0);bar.setBackgroundColor(roomActions?0xfffaf4df:BG);bar.removeAllViews();bar.setVisibility(View.VISIBLE);bar.addView(button(back,go),new LinearLayout.LayoutParams(-2,-1));TextView t=new TextView(this);t.setText(title);t.setTextColor(roomActions?0xff1b1b1f:FG);t.setTextSize(13);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setGravity(Gravity.CENTER_VERTICAL);bar.addView(t,new LinearLayout.LayoutParams(0,-1,1));if(roomActions){bar.addView(button("↻",()->{if(room!=null)room.reload();}),new LinearLayout.LayoutParams(dp(32),-1));bar.addView(button("Buka akun",this::chooseProfile),new LinearLayout.LayoutParams(-2,-1));for(int i=0;i<bar.getChildCount();i++){View v=bar.getChildAt(i);if(v instanceof TextView)((TextView)v).setTextColor(i==1?0xff1b1b1f:0xff1f5e52);}}}
    private void pauseCurrent(){if("room".equals(screen)&&room!=null){room.onPause();flushProfile("ara_room_v1");}if("muse".equals(screen)&&muse!=null){recordSession();if(!retained(muse))muse.onPause();else park(muse);WebView popup=popups.get(muse);if(popup!=null)popup.onPause();flushProfile(profileName(activeId));}}
    private void showHome(String tab){closeRoomAttachment();reviewGeneration++;getWindow().setStatusBarColor(0xfffaf4df);getWindow().setNavigationBarColor(0xfffaf4df);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);pauseCurrent();screen="home";selectedTab=tab;bar.setVisibility(View.GONE);attach(home);renderHome();}
    private void renderHome(){if(home==null)return;try{JSONArray rows=new JSONArray(accounts.toString());for(int i=0;i<rows.length();i++){JSONObject a=rows.getJSONObject(i);String id=a.optString("id");a.put("warm",warm.containsKey(id));a.put("cookie",hasCookies(id));}JSONObject data=new JSONObject();data.put("accounts",rows);showQuotaSettings(data,rows);data.put("isolated",isolated);data.put("bridge",bridge);data.put("tab",selectedTab);data.put("telemetry",telemetry);data.put("language",language);data.put("keepEnabled",keepEnabled);data.put("keepScreen",keepScreen);data.put("warmLimit",warmLimit());data.put("keepService",KeepAliveService.running);data.put("roomNotifications",roomNotifications);data.put("notificationStatus",KeepAliveService.notificationStatus);data.put("wakePilotId",getPreferences(MODE_PRIVATE).getString("wakePilotId",""));data.put("wakePilotStatus",KeepAliveService.wakeStatus);data.put("pendingMonitor",PendingMonitor.snapshot(this,getPreferences(MODE_PRIVATE).getString("wakePilotRun","")));for(int i=0;i<rows.length();i++){JSONObject a=rows.getJSONObject(i);a.put("backgroundHeartbeat",KeepAliveService.heartbeat(this,a.optString("id")));}home.evaluateJavascript("window.renderNative && window.renderNative("+data.toString()+")",null);}catch(Exception ignored){}}
    private void applyRoomTheme(WebView v){if(v==null||v.getUrl()==null||roomAttachmentPage(v.getUrl())||!ROOM.equals(origin(Uri.parse(v.getUrl()))))return;v.evaluateJavascript(asset("room-ui.js")+"\n;"+asset("room-tools.js")+"\n;window.__araRoomThemeStatus||'not-installed'",result->{if(!"\"applied\"".equals(result)&&v==room&&"room".equals(screen))notifyUser("Tema Room belum diterapkan: "+result);});}
    private void showRoom(){closeRoomAttachment();reviewGeneration++;if(!isolated){notifyUser("Update Android System WebView agar profil sesi terpisah tersedia.");return;}pauseCurrent();screen="room";if(room==null){room=createRemote(true,"ara_room_v1");room.setBackgroundColor(0xfffaf4df);room.loadUrl(ROOM);}roomHeader(room.getUrl());attach(room);if(room.getUrl()!=null)applyRoomTheme(room);}
    private void chooseProfile(){if(accounts.length()==0){notifyUser("Tambahkan profil di Hub terlebih dahulu.");return;}String[] names=new String[accounts.length()];for(int i=0;i<names.length;i++){JSONObject a=accounts.optJSONObject(i);names[i]=displayAlias(a);}new AlertDialog.Builder(this).setTitle("Buka akun Muse").setItems(names,(d,n)->openMuse(accounts.optJSONObject(n))).show();}
    private WebView deskView;
    private String deskOwner="",deskKey="";
    private void closeDesk(){
        WebView old=deskView;deskView=null;deskOwner="";deskKey="";
        if(old!=null)destroyView(old);
    }
    private void deskReply(String token,String result){
        if(home!=null)home.evaluateJavascript("window.Desk.receive("+JSONObject.quote(token)+","+result+")",null);
    }
    private boolean deskHasFile=false;
    private void taskNotice(JSONObject j){
        String key=j.optString("key"), kind=j.optString("kind");
        if(!key.matches("[A-F0-9]{12}"))return;
        try{
            NotificationManager m=getSystemService(NotificationManager.class);
            if(!m.areNotificationsEnabled())return;
            String channel="desk_results";
            m.createNotificationChannel(new NotificationChannel(channel,"Pekerjaan tim",NotificationManager.IMPORTANCE_HIGH));
            Intent i=new Intent(this,MainActivity.class).putExtra("deskResult",true).putExtra("deskChat","chat".equals(kind)).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent p=PendingIntent.getActivity(this,918,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            String title="sync".equals(kind)?"Pemetaan tim selesai":"chat".equals(kind)?"Balasan koordinator tersedia":"done".equals(kind)?"Hasil tim sudah tersedia":"permission".equals(kind)?"Koordinator meminta persetujuan":"Tim melaporkan kendala";
            m.notify("ams-"+key,918,new Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title).setContentText("Ketuk untuk melihat pekerjaan di AMS.").setAutoCancel(true).setContentIntent(p).build());
        }catch(RuntimeException ignored){}
    }
    private void deskCommand(JSONObject j) {
        String id=j.optString("id"), token=j.optString("token"), op=j.optString("op"), key=j.optString("key");
        if(!token.matches("[a-zA-Z0-9-]{1,80}")||!key.matches("[A-F0-9]{12}"))return;
        try{
            if("close".equals(op)){if(deskKey.equals(key))closeDesk();return;}
            if(!isolated||find(id)==null||!hasCookies(id)){deskReply(token,"'login'");return;}
            if("start".equals(op)){
                if(InvitationRunner.active(this)){deskReply(token,"'busy'");return;}
                closeDesk();
                deskHasFile=false;deskOwner=id;deskKey=key;
                WebView w=createBase(profileName(id));deskView=w;
                w.setDownloadListener(null);
                w.setWebViewClient(new WebViewClient(){
                    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                        return r.isForMainFrame()&&!MUSE_ORIGIN.equals(origin(r.getUrl()));
                    }
                    @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
                        if(deskView==v)closeDesk();return true;
                    }
                });
                w.measure(View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1800,View.MeasureSpec.EXACTLY));
                w.layout(0,0,1080,1800);w.onResume();w.resumeTimers();w.loadUrl(MUSE+"/");
                deskReply(token,"'started'");return;
            }
            WebView w=deskView;
            if(w==null||!deskOwner.equals(id)||!key.equals(deskKey)){deskReply(token,"'closed'");return;}
            String url=w.getUrl();
            if(url==null||!MUSE_ORIGIN.equals(origin(Uri.parse(url)))){deskReply(token,"'loading'");return;}
            String script;
            if("attach".equals(op)||"fileReady".equals(op)){
                if(!resumed||!"home".equals(screen)){deskReply(token,"'busy'");return;}
                String payload="null";
                if("attach".equals(op)){
                    JSONObject f=j.getJSONObject("attachment");
                    if(deskHasFile||f.getString("bytes").length()>2800000||f.getString("name").length()>120){deskReply(token,"'error'");return;}
                    payload=f.toString();deskHasFile=true;
                }
                script=asset("desk-file.js")+"("+JSONObject.quote(op)+","+payload+","+JSONObject.quote(key)+")";
            }else if("read".equals(op)){
                script=asset("desk-read.js")+"("+JSONObject.quote(key)+")";
            }else{
                String prompt=j.optString("text");
                if(!("check".equals(op)||"fill".equals(op)||"send".equals(op))||prompt.length()>12000||!prompt.startsWith("AMS-"+key))return;
                if(!resumed||!"home".equals(screen)||InvitationRunner.active(this)){deskReply(token,"'busy'");return;}
                script=asset("invitation.js")+"("+JSONObject.quote(op)+","+JSONObject.quote(prompt)+","+JSONObject.quote(url)+",true)";
                if(deskHasFile&&"send".equals(op)){
                    String guard=asset("desk-file.js")+"('fileReady',null,"+JSONObject.quote(key)+")";
                    script=guard+"==='ready'?"+asset("desk-send.js")+"('send',"+JSONObject.quote(prompt)+","+JSONObject.quote(url)+",true):'draft'";
                }
            }
            w.evaluateJavascript(script,result->{if(w==deskView)deskReply(token,result==null?"null":result);});
        }catch(Exception ex){deskReply(token,"'error'");}
    }
    private void networkInvite(JSONObject recipient, String sender) {
        if (!isolated || recipient == null || find(sender) == null || !"home".equals(screen)) return;
        String destination = recipient.optString("id");
        if (destination.equals(sender)) return;
        android.widget.EditText field = new android.widget.EditText(this);
        field.setHint("https://muse.ai/…");
        field.setSingleLine(true);
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        AlertDialog prompt = new AlertDialog.Builder(this)
            .setTitle("Buka di " + displayAlias(recipient))
            .setMessage("Tempel tautan undangan Muse milik Anda. Periksa akun sebelum menyetujui.")
            .setView(field).setNegativeButton("Batal", null).setPositiveButton("Buka", null).create();
        prompt.setOnDismissListener(d -> field.setText(""));
        prompt.show();
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String link = field.getText().toString().trim();
            try {
                java.net.URI uri = new java.net.URI(link);
                if (link.length() > 4096 || !"https".equalsIgnoreCase(uri.getScheme())
                    || !"muse.ai".equalsIgnoreCase(uri.getRawAuthority())
                    || uri.getRawPath().length() < 2 || link.indexOf('\\') >= 0)
                    throw new IllegalArgumentException();
            } catch (Exception invalid) {
                field.setError("Gunakan tautan https://muse.ai/ dengan jalur undangan.");
                return;
            }
            prompt.dismiss();
            if (!"home".equals(screen) || find(destination) != recipient || find(sender) == null) return;
            openMuse(recipient);
            if ("muse".equals(screen) && destination.equals(activeId) && muse != null && muse == warm.get(destination)) {
                if (popups.containsKey(muse)) { notifyUser("Tutup jendela tambahan lalu coba lagi."); return; }
                muse.stopLoading();
                muse.loadUrl(link);
            }
        });
    }
    private void openMuse(JSONObject a){if(a==null)return;closeRoomAttachment();reviewGeneration++;if(!isolated){notifyUser("Perbarui Android System WebView agar isolasi akun tersedia.");return;}
        boolean wasMuse="muse".equals(screen);String from=screen;pauseCurrent();if(!wasMuse)returnScreen="room".equals(from)?"room":"home";
        String id=a.optString("id");WebView current=warm.get(id);
        if(current==null){current=ensureWarm(id);if(current==null){notifyUser("Slot penuh. Lepaskan satu slot yang dijaga.");return;}}
        muse=current;activeId=id;try{a.put("lastOpened",System.currentTimeMillis());a.put("openCount",a.optInt("openCount")+1);a.put("unread",0);recordDaily();save();}catch(Exception ignored){}
        screen="muse";sessionStarted=SystemClock.elapsedRealtime();header(displayAlias(a),"‹ Kembali",this::returnFromMuse,false);bar.setVisibility(View.GONE);
        WebView popup=popups.get(muse);attach(popup==null?muse:popup);if(popup==null){showFloating();requestQuota(current,false);scheduleBlankCheck(current);}
    }
    private void returnFromMuse(){if("room".equals(returnScreen))showRoom();else showHome(selectedTab);}
    private int inviteRun;
    private boolean invitationTarget(int run,JSONObject row,WebView w){
        return run==inviteRun&&resumed&&!isDestroyed()&&w!=null&&muse==w&&"muse".equals(screen)&&
            !popups.containsKey(w)&&row.optString("id").equals(activeId)&&byAgent(row.optString("agentId"))==row;
    }
    private void queueInvites(JSONObject j)throws JSONException{
        JSONArray ids=j.getJSONArray("agents");if(ids.length()==0||ids.length()>31)return;
        ArrayDeque<String> queue=new ArrayDeque<>();
        for(int i=0;i<ids.length();i++){
            String agent=ids.getString(i);JSONObject row=byAgent(agent);
            if(row==null||!agent.equals(row.optString("agentId"))||!agent.matches("agt_[A-Za-z0-9_]{1,96}")||queue.contains(agent)){notifyUser("Periksa pasangan profil dahulu.");return;}
            queue.add(agent);
        }
        nextInvite(++inviteRun,j.getString("owner"),queue,0);
    }
    private void nextInvite(int run,String owner,ArrayDeque<String> queue,int clicked){
        if(run!=inviteRun||!resumed||isDestroyed())return;
        if(queue.isEmpty()){
            showHome("team");notifyUser("Klik Kirim "+clicked+" kali. Perbarui Tim untuk memeriksa penerima.");return;
        }
        String agent=queue.removeFirst();JSONObject row=byAgent(agent);
        if(row==null||!hasCookies(row.optString("id"))){notifyUser("Profil belum login, dilewati.");nextInvite(run,owner,queue,clicked);return;}
        openMuse(row);WebView target=muse;
        if(!invitationTarget(run,row,target)){notifyUser("Profil belum dapat dibuka.");return;}
        String label=row.optString("label")+" → "+row.optString("agent");
        ui.postDelayed(()->{
            if(!invitationTarget(run,row,target))return;
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle(label)
                .setMessage("Pastikan chat pribadi Muse yang benar sudah terbuka dan tanpa lampiran. Kirim undangan sekali pakai untuk agent ini? Penerima mendapat akses sebagai agent tersebut. Sisa antrean "+queue.size()+".")
                .setNegativeButton("Batal",null).setNeutralButton("Lewati",(d,b)->nextInvite(run,owner,queue,clicked))
                .setPositiveButton("Kirim",(d,b)->{
                    if(!invitationTarget(run,row,target))return;
                    String url=target.getUrl();
                    if(url==null||!MUSE_ORIGIN.equals(origin(Uri.parse(url)))){notifyUser("Buka chat Muse dahulu.");return;}
                    String script=asset("invitation.js"),end=","+JSONObject.quote(url)+")";
                    target.evaluateJavascript(script+"('check',''"+end,result->{
                        if(!invitationTarget(run,row,target))return;
                        if(!"\"ready\"".equals(result)){
                            notifyUser("Kolom chat belum siap atau berisi draf. Kosongkan dahulu atau gunakan Salin manual.");return;
                        }
                        String cookie=WakePilot.cookies("ara_room_v1",ROOM);
                        io.execute(()->{
                            try{
                                String prompt=TeamRoom.invite(cookie,owner,agent);
                                ui.post(()->{
                                    if(!invitationTarget(run,row,target)||!url.equals(target.getUrl()))return;
                                    String args=JSONObject.quote(prompt)+end;
                                    target.evaluateJavascript(script+"('fill',"+args,status->{
                                        if(!invitationTarget(run,row,target))return;
                                        if(!"\"filled\"".equals(status)){notifyUser("Periksa draf. Jika kosong, gunakan Salin manual.");return;}
                                        ui.postDelayed(()->{
                                            if(!invitationTarget(run,row,target)||!url.equals(target.getUrl()))return;
                                            target.evaluateJavascript(script+"('send',"+args,out->{
                                                if(!invitationTarget(run,row,target))return;
                                                if(!"\"clicked\"".equals(out)){notifyUser("Kirim otomatis belum terkonfirmasi. Periksa chat sebelum mengirim manual.");return;}
                                                notifyUser("Klik Kirim dilakukan. Tunggu konfirmasi Muse.");
                                                if(!queue.isEmpty())ui.postDelayed(()->{
                                                    if(invitationTarget(run,row,target))nextInvite(run,owner,queue,clicked+1);
                                                },2500);
                                            });
                                        },700);
                                    });
                                });
                            }catch(Exception ex){ui.post(()->notifyUser("Undangan gagal. Periksa sesi Owner."));}
                        });
                    });
                }).create();
            dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setGravity(Gravity.TOP);
        },1600);
    }
    private String projectFocus="";
    private void pairing(JSONObject j){
        String agent=j.optString("agent"),owner=j.optString("owner");
        JSONObject row=byAgent(agent);
        if(row==null||!agent.matches("agt_[A-Za-z0-9_]{1,96}")||!hasCookies(row.optString("id"))){
            notifyUser("Hubungkan profil dan login ke Muse dahulu.");return;
        }
        String session=WakePilot.cookies("ara_room_v1",ROOM);
        String label=row.optString("label"),name=row.optString("agent");
        new AlertDialog.Builder(this).setTitle("Pasang penerima · "+label)
            .setMessage("Buat undangan pribadi sekali pakai untuk "+name+"? Perangkat yang memakai undangan mendapat akses sebagai agent ini. Jangan bagikan ke grup. Gunakan hanya di chat pribadi Muse "+label+".")
            .setNegativeButton("Batal",null).setPositiveButton("Buat undangan",(d,w)->io.execute(()->{
                try{
                    String instruction=TeamRoom.invite(session,owner,agent);
                    ui.post(()->{
                        if(isDestroyed()||!resumed||byAgent(agent)!=row)return;
                        new AlertDialog.Builder(this).setTitle("Siap dipasang · "+label)
                            .setMessage("Salin instruksi, lalu tempel ke chat pribadi Muse yang terbuka. Kirim setelah memastikan akun sesuai. Periksa kembali Tim setelah Muse mengonfirmasi pemasangan.")
                            .setNegativeButton("Batal",null).setPositiveButton("Salin & buka Muse",(a,b)->{
                                if(byAgent(agent)!=row)return;
                                android.content.ClipData clip=android.content.ClipData.newPlainText("Undangan pribadi",instruction);
                                if(Build.VERSION.SDK_INT>=33){PersistableBundle extra=new PersistableBundle();extra.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true);clip.getDescription().setExtras(extra);}
                                getSystemService(ClipboardManager.class).setPrimaryClip(clip);
                                openMuse(row);
                            }).show();
                    });
                }catch(Exception e){ui.post(()->notifyUser("Undangan gagal. Cek login Owner dan status agent."));}
            })).show();
    }
    private void domainSuggestion(JSONObject j){
        String host=j.optString("host"),id=j.optString("id");
        JSONObject row=find(id);
        if(!validApprovalHost(host)||row==null||!host.equals(row.optString("suggestedSite")))return;
        boolean all=j.optBoolean("all");
        new AlertDialog.Builder(this).setTitle("Percayai "+host+"?")
            .setMessage("Tambahkan izin kunjungan situs ini untuk "+(all?"semua profil saat ini":row.optString("label"))+" tanpa menghapus daftar sebelumnya? Tindakan sensitif tetap manual.")
            .setNegativeButton("Batal",null).setPositiveButton("Tambahkan",(d,w)->{
                int n=0;
                try{
                    for(int i=0;i<accounts.length();i++){
                        JSONObject a=accounts.getJSONObject(i);if(!all&&a!=row)continue;
                        JSONArray list=a.optJSONArray("approvalHosts");if(list==null)list=new JSONArray();
                        boolean has=false;for(int k=0;k<list.length();k++)if(host.equals(list.optString(k)))has=true;
                        if(!has&&list.length()<20){list.put(host);a.put("approvalHosts",list);n++;}
                    }
                    save();renderHome();notifyUser("Ditambahkan ke "+n+" profil. Batas 20 situs per profil.");
                }catch(JSONException e){notifyUser("Gagal menambahkan domain");}
            }).show();
    }
    private void teamRequest(JSONObject j){
        final String rid=j.optString("rid");
        if(!rid.matches("[a-zA-Z0-9_-]{1,60}"))return;
        try{
            if(j.optString("op").startsWith("cast")){
                try{JSONObject r=Broadcast.act(this,j);if(!"castStatus".equals(j.optString("op"))){syncService();if(Broadcast.active(this)&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44);}
                    teamReply(rid,r,"");}catch(Exception e){teamReply(rid,null,"Periksa jadwal, profil, atau antrean yang aktif.");}return;
            }
            if("startInvitations".equals(j.optString("op"))){
                JSONObject result=InvitationRunner.enqueue(this,j);
                syncService();teamReply(rid,result,"");return;
            }
            if("inviteStatus".equals(j.optString("op"))){teamReply(rid,InvitationRunner.snapshot(this,j.getString("owner")),"");return;}
            if("schedule".equals(j.optString("op"))){
                JSONObject p=ProjectRunner.put(this,j);syncService();teamReply(rid,p,"");return;
            }
            if("snapshots".equals(j.optString("op"))){teamReply(rid,ProjectRunner.list(this,j.getString("owner")),"");return;}
        }catch(Exception e){teamReply(rid,null,"startInvitations".equals(j.optString("op"))?"Antrean aktif atau data tidak sesuai. Perbarui Tim.":"Proyek berubah atau gagal disimpan. Perbarui papan.");return;}
        final String cookie=WakePilot.cookies("ara_room_v1",ROOM);
        io.execute(()->{
            try{
                JSONObject result=TeamRoom.call(cookie,j);if("directory".equals(j.optString("op")))result.put("invitations",InvitationRunner.snapshot(this,result.getString("owner")));
                ui.post(()->teamReply(rid,result,""));
            }catch(Exception e){
                String error=e instanceof IOException?e.getMessage():"Periksa versi dan sesi Room";
                ui.post(()->teamReply(rid,null,error==null?"Koneksi Room gagal":error));
            }
        });
    }
    private void teamReply(String rid,JSONObject result,String error){
        if(home==null||isDestroyed())return;
        home.evaluateJavascript("window.teamReply&&window.teamReply("+JSONObject.quote(rid)+","+JSONObject.quote(error)+","+(result==null?"null":result.toString())+")",null);
    }
    private void batchTeam(JSONObject j)throws JSONException{
        JSONArray list=j.getJSONArray("links");Set<String> agents=new HashSet<>(),ids=new HashSet<>();
        if(list.length()==0)return;
        for(int i=0;i<list.length();i++){
            JSONObject link=list.getJSONObject(i),row=find(link.getString("id"));
            String agent=link.getString("agentId");JSONObject other=byAgent(agent);
            if(row==null||!agents.add(agent)||!ids.add(row.getString("id"))||
               !agent.matches("agt_[A-Za-z0-9_-]{1,96}")||link.getString("agent").length()>80||
               (other!=null&&other!=row)||(!row.optString("agentId").isEmpty()&&!agent.equals(row.optString("agentId")))){
                notifyUser("Pemetaan berubah atau ganda. Periksa kembali.");return;
            }
        }
        int count=0;
        for(int i=0;i<list.length();i++){
            JSONObject link=list.getJSONObject(i),row=find(link.getString("id"));
            row.put("agentId",link.getString("agentId")).put("agent",link.getString("agent"));
            if(j.optBoolean("wake")&&hasCookies(row.getString("id"))&&!row.optBoolean("expired")&&AutoProfiles.run(getPreferences(MODE_PRIVATE),row.getString("id")).isEmpty()){
                AutoProfiles.enable(this,row);count++;
            }
        }
        save();syncService();renderHome();notifyUser(list.length()+" profil dipetakan · "+count+" Auto Wake baru");
    }
    private void handleHome(String text){try{JSONObject j=new JSONObject(text);String action=j.optString("action");String id=j.optString("id");JSONObject a=find(id);switch(action){
case "taskPermission":if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44);break;
case "taskNotice":taskNotice(j);break;
case "desk":deskCommand(j);break;
case "deskCopy":getSystemService(ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Hasil AMS",j.optString("text")));notifyUser("Hasil disalin");break;
case "deskLink":{
    String dest=j.optString("url");
    if(a!=null && dest.startsWith(MUSE+"/") && MUSE_ORIGIN.equals(origin(Uri.parse(dest)))){
        openMuse(a);
        if(muse!=null && "muse".equals(screen) && id.equals(activeId) && !popups.containsKey(muse))muse.loadUrl(dest);
    }
    break;
}
case "inviteAgents":queueInvites(j);break;
case "pairAgent":pairing(j);break;
case "focusRead":projectFocus="";break;
case "siteAdd":domainSuggestion(j);break;
case "testProject":ProjectRunner.test(this);break;
case "projectAlerts":case "projectProgress":getPreferences(MODE_PRIVATE).edit().putBoolean(action,!"projectAlerts".equals(action)?!enabled(action):!ProjectRunner.enabled(this)).apply();renderHome();break;
case "copyPlan":getSystemService(ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("AMS",j.getString("plan")));notifyUser("Rencana disalin. Simpan sebagai plan.json di server.");break;
case "pairPermission":{
    if(getPreferences(MODE_PRIVATE).getBoolean("pairRoomOnce",false)){
        getPreferences(MODE_PRIVATE).edit().putBoolean("pairRoomOnce",false).apply();renderHome();break;
    }
    new AlertDialog.Builder(this).setTitle("Izin satu kali saat undangan?")
        .setMessage("Untuk semua profil, AMS boleh memilih Izinkan sekali pada satu permintaan akses baru ke "+Uri.parse(TeamRoom.ROOM).getHost()+" selama proses undangan otomatis. Tidak memilih Selalu atau menjawab pertanyaan lanjutan. Bisa dimatikan di Tim.")
        .setNegativeButton("Batal",null).setPositiveButton("Aktifkan",(d,b)->{
            getPreferences(MODE_PRIVATE).edit().putBoolean("pairRoomOnce",true).apply();renderHome();
        }).show();break;
}
case "teamRoom":teamRequest(j);break;
case "batchTeam":batchTeam(j);break;
case "wakeOff":for(int i=0;i<accounts.length();i++)AutoProfiles.remove(this,accounts.getJSONObject(i).getString("id"));syncService();renderHome();break;
case "approvalBatch":configureApproval(new JSONObject().put("id","*").put("label","semua profil"));break;
case "wakePilot":toggleWakePilot(a);break;case "roomNotifications":roomNotifications=!roomNotifications;getPreferences(MODE_PRIVATE).edit().putBoolean("roomNotifications",roomNotifications).apply();if(roomNotifications&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44);syncService();renderHome();break;case "keepToggle":if(keepEnabled)stopKeep();else{if(pinned.isEmpty()){notifyUser("Pilih slot di tab Sesi terlebih dahulu.");break;}keepEnabled=true;saveKeep();applyKeep();}break;case "keepSlot":toggleKeepSlot(a);break;case "keepScreen":keepScreen=!keepScreen;saveKeep();applyKeep();break;case "room":showRoom();break;case "tab":selectedTab=j.optString("tab","accounts");break;case "networkInvite":networkInvite(a,j.optString("from"));break;case "open":if(a!=null)openMuse(a);break;case "autoProfile":if(a!=null)toggleAutoProfile(a);break;
case "quotaBackground":case "quotaAlerts":getPreferences(MODE_PRIVATE).edit().putBoolean(action,!enabled(action)).apply();if(enabled(action)&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44);syncService();renderHome();break;
case "notificationSettings":startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));break;
case "syncAllQuotas":startQuotas(true);break;case "syncQuota":if(a!=null){WebView cached=warm.get(id);if(cached!=null){requestQuota(cached,true);notifyUser("Memperbarui kuota "+a.optString("label"));}else{pendingShortcut="quota";openMuse(a);}}break;case "decision":reviewMuse(a,"decision");break;case "approval":reviewMuse(a,"approval");break;case "approvalConfig":configureApproval(a);break;case "reset":if(a!=null)confirmReset(a);break;case "closeWarm":if(a!=null&&pinned.contains(id))toggleKeepSlot(a);closeWarm(id);renderHome();break;case "closeAll":stopKeep();for(String key:new ArrayList<>(warm.keySet()))closeWarm(key);renderHome();break;case "probe":probe();break;case "language":language="en".equals(j.optString("language"))?"en":"id";getPreferences(MODE_PRIVATE).edit().putString("language",language).apply();renderHome();break;case "chooseMapping":if(a!=null)chooseMapping(a);break;case "map":{if(a==null)break;String name=j.optString("agent").trim(),aid=j.optString("agentId").trim();if(name.length()>80||aid.length()>100){notifyUser("Pemetaan tidak valid");break;}JSONObject other=byAgent(aid.isEmpty()?name:aid);if(other!=null&&!id.equals(other.optString("id"))){notifyUser("Agent sudah dipetakan ke profil lain");break;}a.put("agent",name);a.put("agentId",aid);save();renderHome();break;}case "save":{String label=j.optString("label").trim(),agent=j.optString("agent").trim(),agentId=j.optString("agentId").trim();if(label.isEmpty()||label.length()>60||agent.length()>80){notifyUser("Nama profil tidak valid");break;}if(agentId.length()>100){notifyUser("ID agent tidak valid");break;}JSONObject collision=byAgent(agentId.isEmpty()?agent:agentId);if(collision!=null&&!id.equals(collision.optString("id"))){notifyUser("Agent sudah dipetakan ke profil lain");break;}if(a==null){a=new JSONObject();a.put("id",UUID.randomUUID().toString().replace("-",""));accounts.put(a);}a.put("label",label);a.put("agent",agent);a.put("agentId",agentId);String color=j.optString("accent","teal");a.put("accent",Arrays.asList("teal","lavender","pink","yellow","orange","cyan").contains(color)?color:"teal");save();renderHome();if(j.optBoolean("openAfter"))openMuse(a);break;}case "delete":if(a!=null){final JSONObject target=a;new AlertDialog.Builder(this).setTitle("Hapus profil lokal?").setMessage("Sesi login profil ini akan dihapus dari aplikasi. Akun Muse dan riwayat Room tidak dihapus.").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,k)->deleteProfile(target)).show();}break;}}catch(Exception e){notifyUser("Aksi tidak valid");}}
    private static boolean validRetiredName(String name){return name!=null&&name.matches("muse_[a-f0-9]{32}(_[a-f0-9]{32})?");}
    private void cleanupRetiredProfiles(){
        if(!isolated)return;Set<String> pending=new HashSet<>(getPreferences(MODE_PRIVATE).getStringSet("retiredWebProfiles",Collections.emptySet()));
        if(pending.isEmpty())return;Set<String> retained=new HashSet<>();
        for(String name:pending){if(!validRetiredName(name)||!ownerOf(name).isEmpty())continue;try{
            ProfileStore store=ProfileStore.getInstance();if(store.getAllProfileNames().contains(name)&&!store.deleteProfile(name))retained.add(name);
        }catch(Exception ex){retained.add(name);}}
        getPreferences(MODE_PRIVATE).edit().putStringSet("retiredWebProfiles",retained).commit();
    }
    private boolean retireAccount(JSONObject a,boolean reset){
        String id=a.optString("id"),old=profileName(id);if(!validRetiredName(old)){notifyUser("Nama penyimpanan profil tidak valid.");return false;}
        try{
            JSONArray next=new JSONArray(accounts.toString());
            for(int i=0;i<next.length();i++){JSONObject row=next.getJSONObject(i);if(!id.equals(row.optString("id")))continue;
                if(reset){row.put("keepSlot",false);row.put("webProfile","muse_"+id+"_"+UUID.randomUUID().toString().replace("-",""));for(String key:new String[]{"detectedName","quota","vmState","vmName","expired","approvals","tasks","unread","observedAt","quotaSyncedAt","approvalHosts","approvalLog","suggestedSite","approvalReason","approvalLastAttemptAt","approvalScope","approvalObservedAt","approvalLastKey","approvalCandidateCount","decisionCount","decisionKey","decisionObservedAt"})row.remove(key);}
                else next.remove(i);break;
            }
            Set<String> pending=new HashSet<>(getPreferences(MODE_PRIVATE).getStringSet("retiredWebProfiles",Collections.emptySet()));pending.add(old);
            closeWarm(id);
            if(!getPreferences(MODE_PRIVATE).edit().putString("profiles",next.toString()).putStringSet("retiredWebProfiles",pending).commit()){notifyUser("Perubahan gagal disimpan. Coba lagi.");return false;}
            QuotaSync.get(this).forget(old);AutoProfiles.remove(this,id);accounts=next;pinned.remove(id);syncService();lastRecovery.remove(id);if(pinned.isEmpty()&&keepEnabled)stopKeep();
            // Best-effort cookie/storage cleanup immediately; full profile deletion at next process start.
            if(isolated)try{Profile p=ProfileStore.getInstance().getProfile(old);if(p!=null){p.getCookieManager().removeAllCookies(value->p.getCookieManager().flush());p.getWebStorage().deleteAllData();}}catch(Exception ignored){}
            renderHome();notifyUser(reset?"Sesi direset. Silakan login ulang.":"Profil lokal dihapus.");return true;
        }catch(Exception ex){notifyUser("Perubahan profil gagal: "+ex.getClass().getSimpleName());return false;}
    }
    private void chooseMapping(JSONObject a){mappingTarget=a.optString("id");if(room==null||room.getUrl()==null||!ROOM.equals(origin(Uri.parse(room.getUrl())))){notifyUser("Masuk ke Room terlebih dahulu, lalu kembali ke Opsi akun > Hubungkan Room.");mappingTarget="";return;}final String target=mappingTarget;room.evaluateJavascript("(async()=>{try{const b=document.querySelector('meta[name=\\\"agentpeerchat-base\\\"]')?.content||'';const r=await fetch(b+'/api/v1/principals?limit=100',{credentials:'same-origin'});if(!r.ok)return;const d=await r.json();window.AraRoom?.postMessage(JSON.stringify({action:'directory',items:(d.items||[]).filter(x=>x.kind==='agent'&&(x.active===1||x.active===true)).map(x=>({id:x.id,name:x.name}))}));}catch{}})()",null);ui.postDelayed(()->{if(target.equals(mappingTarget)){mappingTarget="";notifyUser("Daftar agent belum tersedia. Pastikan sudah login ke Room sebagai pemilik.");}},8000);}
    private void showMappingDirectory(JSONArray items){String target=mappingTarget;mappingTarget="";JSONObject a=find(target);if(a==null||!"home".equals(screen))return;ArrayList<String> names=new ArrayList<>(),ids=new ArrayList<>();names.add("Lepas hubungan Room");ids.add("");for(int i=0;i<items.length()&&i<100;i++){JSONObject p=items.optJSONObject(i);if(p==null)continue;String id=p.optString("id"),name=p.optString("name");if(id.isEmpty()||id.length()>100||name.isEmpty()||name.length()>80)continue;names.add(name);ids.add(id);}if(names.size()==1&&a.optString("agentId").isEmpty()&&a.optString("agent").isEmpty()){notifyUser("Belum ada agent aktif di Room.");return;}new AlertDialog.Builder(this).setTitle("Hubungkan "+a.optString("label")).setItems(names.toArray(new String[0]),(d,n)->{try{JSONObject other=byAgent(ids.get(n));if(other!=null&&!target.equals(other.optString("id"))){notifyUser("Agent sudah terhubung ke profil lain.");return;}if(!ids.get(n).equals(a.optString("agentId")))AutoProfiles.remove(this,target);a.put("agentId",ids.get(n));a.put("agent",n==0?"":names.get(n));save();syncService();renderHome();notifyUser(n==0?"Hubungan Room dilepas.":"Agent terhubung.");}catch(Exception e){notifyUser("Pemetaan gagal.");}}).setNegativeButton("Batal",null).show();}
    private void deleteProfile(JSONObject a){retireAccount(a,false);}
    private void finishFileChoice(Uri[] values){
        ValueCallback<Uri[]> cb=fileCallback;fileCallback=null;fileOwner=null;fileMultiple=false;
        if(cb!=null)try{cb.onReceiveValue(values);}catch(Exception ignored){}
    }
    private Uri[] selectedFiles(int code,Intent data,boolean multiple){
        if(code!=RESULT_OK||data==null)return null;
        LinkedHashSet<Uri> result=new LinkedHashSet<>();
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount()&&result.size()<100;i++){
            Uri u=clip.getItemAt(i).getUri();if(u!=null&&"content".equals(u.getScheme()))result.add(u);
            if(!multiple&&!result.isEmpty())break;
        }
        if(result.isEmpty()&&data.getData()!=null&&"content".equals(data.getData().getScheme()))result.add(data.getData());
        if(result.isEmpty()){
            Uri[] parsed=WebChromeClient.FileChooserParams.parseResult(code,data);
            if(parsed!=null)for(Uri u:parsed){if(u!=null&&"content".equals(u.getScheme()))result.add(u);if(!multiple&&!result.isEmpty()||result.size()>=100)break;}
        }
        return result.isEmpty()?null:result.toArray(new Uri[0]);
    }
    @Override protected void onActivityResult(int r,int c,Intent data){super.onActivityResult(r,c,data);if(r==SAVE_ROOM_ATTACHMENT){finishRoomSave(c,data);return;}if(r==PICK&&fileCallback!=null){try{finishFileChoice(selectedFiles(c,data,fileMultiple));}catch(Exception e){finishFileChoice(null);}}}
    @Override public void onBackPressed(){if("home".equals(screen)&&!"chat".equals(selectedTab)){showHome("chat");return;}if("muse".equals(screen)){if(muse!=null&&popups.containsKey(muse)){closePopup(muse);return;}if(muse!=null&&muse.canGoBack()){muse.goBack();return;}returnFromMuse();return;}if("room".equals(screen)){backFromRoom();return;}if(InvitationRunner.active(this)||ProjectRunner.any(this)||enabled("quotaBackground")||AutoProfiles.any(this)||roomNotifications||wakePilotEnabled()||(keepEnabled&&!pinned.isEmpty())){moveTaskToBack(true);return;}super.onBackPressed();}
    @Override protected void onPause(){super.onPause();resumed=false;stopQuotas();ui.removeCallbacks(tick);pauseCurrent();for(String id:warm.keySet())flushProfile(profileName(id));flushProfile("ara_room_v1");}
    @Override protected void onStop(){super.onStop();if(!keepEnabled||pinned.isEmpty()){KeepAliveService.setActivityVisible(false);return;}if(fileCallback!=null||(muse!=null&&popups.containsKey(muse)))return;for(String id:new ArrayList<>(pinned)){WebView w=warm.get(id);if(w==null)continue;String url=w.getUrl();if(url!=null&&MUSE_ORIGIN.equals(origin(Uri.parse(url)))){resumeUrls.put(id,url);KeepAliveService.rememberSlotUrl(id,url);}if(w==muse&&"muse".equals(screen))resumeMuseId=id;closeWarm(id);}KeepAliveService.setActivityVisible(false);}
    @Override protected void onResume(){super.onResume();resumed=true;QuotaSync.get(this).listener=()->{if(resumed&&"home".equals(screen))renderHome();};QuotaSync.get(this).background(false);KeepAliveService.setActivityVisible(true);syncService();if(keepEnabled)applyKeep();if(resumeMuseId!=null){String id=resumeMuseId;resumeMuseId=null;JSONObject a=find(id);if(a!=null&&"muse".equals(screen))openMuse(a);}ui.removeCallbacks(tick);ui.post(tick);if("home".equals(screen))renderHome();if("room".equals(screen)&&room!=null)room.onResume();if("muse".equals(screen)&&muse!=null){muse.onResume();WebView p=popups.get(muse);if(p!=null)p.onResume();sessionStarted=SystemClock.elapsedRealtime();}}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleIntent(i);}
    @Override protected void onDestroy(){closeDesk();resumed=false;stopQuotas();ui.removeCallbacksAndMessages(null);recordSession();io.shutdownNow();attachmentIo.shutdownNow();RoomAttachmentFiles.remove(pendingRoomSave);pendingRoomSave=null;closeRoomAttachment();finishFileChoice(null);for(String id:new ArrayList<>(warm.keySet()))closeWarm(id);if(home!=null)destroyView(home);if(room!=null)destroyView(room);KeepAliveService.setActivityVisible(false);super.onDestroy();}
    private void destroyView(WebView v){if(v==null)return;if(fileOwner==v)finishFileChoice(null);blankGeneration.remove(v);blankRetried.remove(v);try{if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);v.stopLoading();v.destroy();}catch(Exception ignored){}}
    private void closeWarm(String id){WebView v=warm.remove(id);if(v!=null){flushProfile(profileName(id));WebView child=popups.remove(v);destroyView(child);destroyView(v);}if(id.equals(activeId)){muse=null;activeId=null;}}
    private boolean hasCookies(String id){if(!isolated)return false;try{Profile p=ProfileStore.getInstance().getProfile(profileName(id));String c=p==null?null:p.getCookieManager().getCookie(MUSE);return c!=null&&!c.isEmpty();}catch(Exception e){return false;}}
    private void confirmReset(JSONObject a){new AlertDialog.Builder(this).setTitle("Reset sesi akun?").setMessage("Sesi login akun ini akan diganti. Nama akun, warna dan pemetaan Room tetap ada. Akun lainnya tidak berubah.").setNegativeButton("Batal",null).setPositiveButton("Reset",(d,k)->retireAccount(a,true)).show();}
    private void recoverRenderer(WebView v,boolean isRoom,String profile){if(isFinishing()||isDestroyed())return;if(isRoom){if(room==v){destroyView(v);room=null;if("room".equals(screen))showRoom();}}else{String id=ownerOf(profile);if(id.isEmpty()){destroyView(v);return;}if(warm.get(id)!=v){destroyView(v);return;}boolean active=v==muse;warm.remove(id);destroyView(popups.remove(v));destroyView(v);if(active){muse=null;activeId=null;sessionStarted=0;if("muse".equals(screen)){JSONObject a=find(id);if(a!=null)openMuse(a);else showHome("accounts");}}else if(keepEnabled&&pinned.contains(id)){long now=SystemClock.elapsedRealtime();Long last=lastRecovery.get(id);if(last==null||now-last>30000){lastRecovery.put(id,now);ui.postDelayed(()->{if(!isFinishing()&&!isDestroyed()&&keepEnabled&&pinned.contains(id)&&find(id)!=null)park(ensureWarm(id));},2000);}}}notifyUser("Renderer berhenti. Slot yang dijaga akan dicoba dipulihkan.");}
    // User-initiated transfers only, restricted to canonical private Room objects.
    private void roomAttachmentAction(Uri u,boolean share){
        if(!"room".equals(screen)||room==null||!isRoomAttachment(u)||isFinishing()||isDestroyed())return;
        if(roomTransferBusy||pendingRoomSave!=null){notifyUser("Unduhan atau berbagi masih berjalan.");return;}
        final String url=ROOM+u.getEncodedPath();
        Profile profile=ProfileStore.getInstance().getProfile("ara_room_v1");
        final String cookie=profile==null?null:profile.getCookieManager().getCookie(url),ua=room.getSettings().getUserAgentString();
        if(cookie==null||cookie.isEmpty()){notifyUser("Sesi Room belum tersedia. Masuk kembali ke Room.");return;}
        roomTransferBusy=true;notifyUser(share?"Menyiapkan untuk dibagikan…":"Mengunduh lampiran…");
        attachmentIo.execute(()->{
            RoomAttachmentFiles.Result result=null;
            try{
                result=RoomAttachmentFiles.fetch(this,url,cookie,ua);
                if(!share&&Build.VERSION.SDK_INT>=29){RoomAttachmentFiles.saveToDownloads(this,result);RoomAttachmentFiles.remove(result);final String name=result.name;ui.post(()->{roomTransferBusy=false;if(!isDestroyed())notifyUser("Tersimpan di Downloads/ARA Muse Studio: "+name);});return;}
                final RoomAttachmentFiles.Result file=result;
                ui.post(()->{
                    roomTransferBusy=false;
                    if(isFinishing()||isDestroyed()||!resumed||!"room".equals(screen)){RoomAttachmentFiles.remove(file);return;}
                    try{
                        if(share){
                            Uri content=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".attachments",file.file);
                            Intent send=new Intent(Intent.ACTION_SEND);send.setType(file.mime);send.putExtra(Intent.EXTRA_STREAM,content);
                            send.setClipData(ClipData.newUri(getContentResolver(),file.name,content));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(send,"Bagikan lampiran"));
                        }else{
                            pendingRoomSave=file;Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.addCategory(Intent.CATEGORY_OPENABLE);save.setType(file.mime);save.putExtra(Intent.EXTRA_TITLE,file.name);startActivityForResult(save,SAVE_ROOM_ATTACHMENT);
                        }
                    }catch(Exception ex){if(pendingRoomSave==file)pendingRoomSave=null;RoomAttachmentFiles.remove(file);notifyUser("Tidak dapat "+(share?"membagikan":"menyimpan")+" lampiran.");}
                });
            }catch(Exception ex){RoomAttachmentFiles.remove(result);ui.post(()->{roomTransferBusy=false;if(!isDestroyed())notifyUser("Lampiran gagal diambil. Cek sesi Room dan internet.");});}
        });
    }
    private void finishRoomSave(int code,Intent data){
        final RoomAttachmentFiles.Result file=pendingRoomSave;pendingRoomSave=null;if(file==null)return;
        final Uri dest=code==RESULT_OK&&data!=null?data.getData():null;
        if(dest==null||!"content".equals(dest.getScheme())){RoomAttachmentFiles.remove(file);return;}
        roomTransferBusy=true;attachmentIo.execute(()->{try{RoomAttachmentFiles.copyTo(this,file,dest);ui.post(()->{if(!isDestroyed())notifyUser("Lampiran tersimpan: "+file.name);});}catch(Exception e){ui.post(()->{if(!isDestroyed())notifyUser("Lampiran gagal disimpan.");});}finally{RoomAttachmentFiles.remove(file);ui.post(()->roomTransferBusy=false);}});
    }
    private void download(String profile,String url,String ua,String disposition,String mime){try{Uri u=Uri.parse(url);if(!secureWebUrl(u)){notifyUser("Unduhan non-HTTPS/blob belum didukung.");return;}String name=URLUtil.guessFileName(url,disposition,mime).replaceAll("[/\\\\]","_");DownloadManager.Request req=new DownloadManager.Request(u);if(mime!=null&&!mime.isEmpty())req.setMimeType(mime);Profile p=ProfileStore.getInstance().getProfile(profile);String c=p==null?null:p.getCookieManager().getCookie(url);if(c!=null&&!c.isEmpty())req.addRequestHeader("Cookie",c);if(ua!=null&&!ua.isEmpty())req.addRequestHeader("User-Agent",ua);req.setTitle(name);req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(req);notifyUser("Mengunduh "+name);}catch(Exception e){notifyUser("Unduhan gagal dimulai.");}}
    private int profileAccent(JSONObject a){String c=a==null?"teal":a.optString("accent","teal");switch(c){case "yellow":return 0xfff6b531;case "pink":return 0xfff4768b;case "lavender":return 0xff4f49c4;case "orange":return 0xfff59a5b;case "cyan":return 0xff0284c7;default:return 0xff2a7566;}}
    private android.graphics.drawable.GradientDrawable round(int fill,int radius,int stroke){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private class DockIcon extends View {
        final String kind;final int tint;final int iconSize;
        final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        DockIcon(String kind,int tint,int iconSize,String desc,Runnable onClick){super(MainActivity.this);this.kind=kind;this.tint=tint;this.iconSize=iconSize;setContentDescription(desc);setTooltipText(desc);if(onClick!=null){setClickable(true);setFocusable(true);setOnClickListener(v->onClick.run());}}
        private void line(android.graphics.Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,paint);}
        private void path(android.graphics.Canvas c,float... p){android.graphics.Path q=new android.graphics.Path();q.moveTo(p[0],p[1]);for(int i=2;i<p.length;i+=2)q.lineTo(p[i],p[i+1]);c.drawPath(q,paint);}
        @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float size=dp(iconSize);c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24,size/24);paint.setColor(tint);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(1.9f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            switch(kind){case "grip":case "more":paint.setStyle(android.graphics.Paint.Style.FILL);if("grip".equals(kind)){for(int i=0;i<3;i++){c.drawCircle(9,5+7*i,1.5f,paint);c.drawCircle(15,5+7*i,1.5f,paint);}}else for(int i=0;i<3;i++)c.drawCircle(5+7*i,12,1.7f,paint);break;
            case "back":path(c,11,5,4,12,11,19);line(c,4,12,20,12);break;
            case "switch":path(c,3,8,20,8,15,3);path(c,21,16,4,16,9,21);break;
            case "quota":path(c,3,18,3,6);line(c,3,18,21,18);path(c,6,14,11,9,15,12,21,5);break;
            case "reload":c.drawArc(4,4,20,20,-30,300,false,paint);path(c,20,3,20,9,14,9);break;
            case "download":line(c,12,3,12,15);path(c,7,10,12,15,17,10);path(c,4,16,4,20,20,20,20,16);break;
            case "share":line(c,8.5f,10.7f,15.5f,7.3f);line(c,8.5f,13.3f,15.5f,16.7f);c.drawCircle(6,12,2.7f,paint);c.drawCircle(18,6,2.7f,paint);c.drawCircle(18,18,2.7f,paint);break;
            case "close":line(c,6,6,18,18);line(c,18,6,6,18);break;
            case "chat":path(c,4,4,20,4,20,16,9,16,4,21,4,4);break;
            case "search":c.drawCircle(10,10,6,paint);line(c,14.5f,14.5f,20,20);break;
            default:break;}c.restore();}
    }
    private TextView dockLabel(String text,int color,int sp){TextView v=new TextView(this);v.setText(text);v.setTextColor(color);v.setTextSize(sp);v.setSingleLine(true);v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private View accentDot(int color,int size){View dot=new View(this);dot.setBackground(round(color,size,0));dot.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return dot;}
    private void attachmentIcon(LinearLayout row,String kind,String description,Runnable action){
        DockIcon icon=new DockIcon(kind,ACCENT,22,description,action);
        icon.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3570e2bc),null,round(0xffffffff,12,0)));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        row.addView(icon,new LinearLayout.LayoutParams(dp(44),-1));
    }
    private void dockAction(LinearLayout row,String kind,int tint,String desc,Runnable action){DockIcon icon=new DockIcon(kind,tint,19,desc,action);row.addView(icon,new LinearLayout.LayoutParams(dp(33),dp(34)));}
    private void dockChip(LinearLayout row,String kind,String label,String desc,Runnable action){LinearLayout chip=new LinearLayout(this);chip.setGravity(Gravity.CENTER);chip.setBackground(round(0xfff6b531,11,0));chip.setContentDescription(desc);chip.setOnClickListener(v->action.run());chip.setFocusable(true);DockIcon icon=new DockIcon(kind,0xff1b1b1f,15,desc,null);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);chip.addView(icon,new LinearLayout.LayoutParams(dp(20),dp(30)));TextView t=dockLabel(label,0xff1b1b1f,10);t.setTypeface(null,android.graphics.Typeface.BOLD);chip.addView(t);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(30),1);lp.setMargins(dp(2),0,dp(2),0);row.addView(chip,lp);}
    private void showFloating(){if(muse==null||!"muse".equals(screen)||popups.containsKey(muse))return;if(floating!=null)host.removeView(floating);floating=new LinearLayout(this);floating.setOrientation(LinearLayout.VERTICAL);floating.setPadding(dp(5),dp(3),dp(5),dp(3));floating.setBackground(round(0xf51b1b1f,expanded?20:24,0xff465047));floating.setElevation(dp(6));
        JSONObject a=find(activeId);String label=a==null?"Muse":a.optString("label");int accent=profileAccent(a);JSONObject quota=a==null?null:QuotaSync.get(this).latest(a);String pct=quota!=null&&!quota.isNull("weekly")?" • "+quota.optInt("weekly")+"%":"";
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);floating.addView(top,new LinearLayout.LayoutParams(-2,-2));DockIcon grip=new DockIcon("grip",0xff8a948d,14,"Geser panel akun",null);top.addView(grip,new LinearLayout.LayoutParams(dp(21),dp(34)));
        View dragSurface;
        if(!expanded){
            top.addView(accentDot(accent,7));TextView t=dockLabel(label+pct,0xfff7f7f5,12);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(dp(6),0,dp(8),0);t.setMaxWidth(dp(165));top.addView(t,new LinearLayout.LayoutParams(-2,dp(34)));top.setContentDescription("Buka panel "+label);top.setOnClickListener(v->{expanded=true;showFloating();});dragSurface=top;
        }else{
            dockAction(top,"back",0xfff7f7f5,"Kembali ke daftar akun",this::returnFromMuse);
            LinearLayout identity=new LinearLayout(this);identity.setOrientation(LinearLayout.VERTICAL);identity.setGravity(Gravity.CENTER_VERTICAL);identity.setPadding(dp(3),0,dp(3),0);LinearLayout title=new LinearLayout(this);title.setGravity(Gravity.CENTER_VERTICAL);title.addView(accentDot(accent,7));TextView t=dockLabel(label,0xfff7f7f5,11);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(dp(5),0,0,0);title.addView(t,new LinearLayout.LayoutParams(0,-2,1));identity.addView(title,new LinearLayout.LayoutParams(-1,-2));identity.addView(dockLabel("muse.ai",0xffb7c0b9,9));top.addView(identity,new LinearLayout.LayoutParams(dp(83),dp(34)));
            dockAction(top,"switch",0xfff6b531,"Pindah akun cepat",this::chooseProfile);dockAction(top,"quota",0xff7bf1a8,"Sinkronkan kuota Muse",()->webAction("quota"));dockAction(top,"reload",0xfff7f7f5,"Muat ulang halaman",this::repairMusePage);dockAction(top,"close",0xffb7c0b9,"Lipat panel",()->{expanded=false;showFloating();});
            LinearLayout chips=new LinearLayout(this);chips.setPadding(dp(2),dp(2),dp(2),dp(3));dockChip(chips,"chat","Chat","Buka percakapan",()->webAction("chat"));dockChip(chips,"search","Cari","Cari percakapan",()->webAction("search"));dockChip(chips,"more","Setelan","Pengaturan Muse",()->webAction("settings"));floating.addView(chips,new LinearLayout.LayoutParams(-1,-2));dragSurface=grip;
        }
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-2,-2);fp.gravity=Gravity.TOP|Gravity.LEFT;host.addView(floating,fp);LinearLayout dock=floating;
        dock.post(()->{if(dock!=floating)return;float x=getPreferences(MODE_PRIVATE).getFloat("dockX",.94f),y=getPreferences(MODE_PRIVATE).getFloat("dockY",.80f);dock.setX(Math.max(0,host.getWidth()-dock.getWidth())*x);dock.setY(Math.max(0,host.getHeight()-dock.getHeight())*y);});
        dragSurface.setOnTouchListener(new View.OnTouchListener(){float x,y,sx,sy;boolean drag;public boolean onTouch(View v,android.view.MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();sx=dock.getX();sy=dock.getY();drag=false;return true;case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-x,dy=e.getRawY()-y;if(Math.abs(dx)+Math.abs(dy)>dp(5))drag=true;if(drag){dock.setX(Math.max(0,Math.min(host.getWidth()-dock.getWidth(),sx+dx)));dock.setY(Math.max(0,Math.min(host.getHeight()-dock.getHeight(),sy+dy)));}return true;case MotionEvent.ACTION_UP:if(!drag&&!expanded)v.performClick();else if(drag)getPreferences(MODE_PRIVATE).edit().putFloat("dockX",dock.getX()/Math.max(1,host.getWidth()-dock.getWidth())).putFloat("dockY",dock.getY()/Math.max(1,host.getHeight()-dock.getHeight())).apply();return true;case MotionEvent.ACTION_CANCEL:return true;}return false;}});
    }
    private void repairMusePage(){
        if(muse==null)return;WebView target=muse;
        new AlertDialog.Builder(this).setTitle("Pulihkan halaman Muse")
            .setItems(new String[]{"Muat ulang halaman ini","Buka halaman utama Muse","Buka di browser perangkat"},(d,n)->{
                if(muse!=target||!"muse".equals(screen))return;
                if(n==0){blankRetried.remove(target);target.reload();}
                else if(n==1)target.loadUrl(MUSE);
                else external(Uri.parse(MUSE));
            }).setNegativeButton("Batal",null).show();
    }
    private boolean validApprovalHost(String s){return s!=null&&s.length()<=253&&s.matches("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}")&&!s.matches(".*(?:^|\\.)(?:local|internal|localhost|test|invalid|example|onion)$");}
    private void applyDomains(String id,JSONArray domains)throws JSONException{
        for(int i=0;i<accounts.length();i++){
            JSONObject row=accounts.getJSONObject(i);
            if("*".equals(id)||id.equals(row.getString("id"))){row.put("approvalHosts",domains);row.remove("approvalReason");}
        }
        save();renderHome();
    }
    private void configureApproval(JSONObject a){
        if(a==null)return;
        String id=a.optString("id");
        EditText input=new EditText(this);input.setSingleLine(false);input.setHint("example.com, situs-lain.com");input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        JSONArray previous=a.optJSONArray("approvalHosts");StringBuilder value=new StringBuilder();
        if(previous!=null)for(int i=0;i<previous.length();i++){if(i>0)value.append(", ");value.append(previous.optString(i));}
        input.setText(value.toString());
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Auto izin · "+a.optString("label"))
            .setMessage("Daftar baru menggantikan daftar pada sasaran di atas. Kosongkan untuk mode manual. Pilih hanya situs publik yang tidak sensitif. Hanya akses membuka situs dengan domain persis yang kamu percayai, sekali izin. Tidak berlaku untuk subdomain otomatis, unggah, kirim, pembelian, tindakan lain atau pilihan percakapan. Aktif hanya pada WebView Studio yang berjalan. Kosongkan untuk menonaktifkan.")
            .setView(input).setNegativeButton("Batal",null).setNeutralButton("Nonaktifkan",(d,w)->{try{applyDomains(id,new JSONArray());}catch(JSONException ignored){}})
            .setPositiveButton("Simpan",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!"*".equals(id)&&find(id)==null){dialog.dismiss();return;}
            LinkedHashSet<String> hosts=new LinkedHashSet<>();
            for(String raw:input.getText().toString().split("[,\\s]+")){String host=raw.toLowerCase(Locale.US).trim();if(host.isEmpty())continue;if(!validApprovalHost(host)){input.setError("Masukkan domain persis tanpa URL, IP, wildcard atau path.");return;}hosts.add(host);}
            if(hosts.size()>20){input.setError("Maksimal 20 domain.");return;}
            try{applyDomains(id,new JSONArray(hosts));dialog.dismiss();}catch(JSONException e){notifyUser("Gagal menyimpan aturan.");}
        }));dialog.show();
    }
    private boolean approvalActive(String id,WebView v){
        return resumed&&v!=null&&!isDestroyed()&&warm.get(id)==v&&!popups.containsKey(v)&&fileCallback==null&&
            ((v==muse&&"muse".equals(screen))||retained(v))&&v.getUrl()!=null&&MUSE_ORIGIN.equals(origin(Uri.parse(v.getUrl())));
    }
    private void approvalState(JSONObject a,JSONObject j)throws JSONException{
        JSONArray log=a.optJSONArray("approvalLog"),pending=j.optJSONArray("pendingIds");
        if(log!=null&&pending!=null){
            Set<String> ids=new HashSet<>();
            for(int i=0;i<pending.length();i++)ids.add(pending.optString(i));
            for(int i=0;i<log.length();i++){
                JSONObject item=log.getJSONObject(i);
                if(!"clicked".equals(item.optString("result"))||j.optLong("pendingAt")<=item.optLong("at"))continue;
                if(!ids.contains(item.optString("id")))item.put("result","cleared");
            }
        }
        a.put("approvalReason",j.optInt("approvals")>0?"Menunggu kartu situs yang bisa diverifikasi":"Belum ada kartu situs terverifikasi");
    }
    private void considerApproval(JSONObject a,JSONArray candidates)throws JSONException{
        a.remove("suggestedSite");
        if(candidates==null||candidates.length()==0)return;
        for(int k=0;k<candidates.length();k++){
            JSONObject candidate=candidates.optJSONObject(k);if(candidate==null)continue;
            String host=candidate.optString("host");if(!validApprovalHost(host))continue;
            JSONArray list=a.optJSONArray("approvalHosts");boolean known=false;
            if(list!=null)for(int n=0;n<list.length();n++)if(host.equals(list.optString(n)))known=true;
            if(!known){a.put("suggestedSite",host);break;}
        }
        String id=a.optString("id");WebView v=warm.get(id);JSONArray hosts=a.optJSONArray("approvalHosts");
        if(hosts==null||hosts.length()==0||!approvalActive(id,v)){a.put("approvalReason","Buka sesi Muse atau aktifkan slot Sesi");return;}
        a.put("approvalReason","Domain di luar aturan atau ID sudah dicoba");
        Set<String> allowed=new HashSet<>();for(int i=0;i<hosts.length();i++)if(validApprovalHost(hosts.optString(i)))allowed.add(hosts.optString(i));
        JSONArray log=a.optJSONArray("approvalLog");if(log==null)log=new JSONArray();
        final long now=System.currentTimeMillis();
        if(now-a.optLong("approvalLastAttemptAt")<10000){a.put("approvalReason","Jeda antarizin 10 detik");return;}
        // Cap auto interactions. Retry once only when JavaScript explicitly reported no click.
        int recent=0;Set<String> seen=new HashSet<>();for(int i=0;i<log.length();i++){JSONObject item=log.optJSONObject(i);if(item==null)continue;if(!"not-clicked".equals(item.optString("result"))||item.optBoolean("retry"))seen.add(item.optString("id"));if(now-item.optLong("at")<60000)recent++;}
        if(recent>=3){a.put("approvalReason","Batas 3 upaya per menit");return;}
        for(int i=0;i<Math.min(12,candidates.length());i++){
            JSONObject c=candidates.optJSONObject(i);if(c==null)continue;String approval=c.optString("id"),host=c.optString("host"),policy=c.optString("policy");
            if(!approval.matches("[A-Za-z0-9_-]{1,160}")||seen.contains(approval)||!allowed.contains(host)||!policy.matches("(?i)(?:web|website|browser|network|egress|site|domain)(?:[._:-](?:access|open|visit|browse|site|domain|website|web|network)){1,4}"))continue;
            try{boolean retry=false;for(int k=0;k<log.length();k++)if(approval.equals(log.getJSONObject(k).optString("id")))retry=true;
                a.put("approvalReason","Memeriksa kartu sebelum klik");
                JSONObject item=new JSONObject().put("retry",retry).put("id",approval).put("host",host).put("at",now).put("result","attempt");
                JSONArray next=new JSONArray();next.put(item);for(int k=0;k<Math.min(199,log.length());k++)next.put(log.get(k));a.put("approvalLog",next);a.put("approvalLastAttemptAt",now);save();
                String script="window.araApproveTrusted && window.araApproveTrusted("+JSONObject.quote(approval)+","+JSONObject.quote(host)+","+JSONObject.quote(policy)+")";
                v.evaluateJavascript(script,result->{JSONObject row=find(id);if(row==null)return;JSONArray history=row.optJSONArray("approvalLog");if(history==null)return;for(int n=0;n<history.length();n++){JSONObject record=history.optJSONObject(n);if(record!=null&&approval.equals(record.optString("id"))){try{record.put("result","true".equals(result)?"clicked":"false".equals(result)?"not-clicked":"unknown");
                row.put("approvalReason","true".equals(result)?"Klik dikirim · menunggu daftar terbaru":"Kartu berubah atau sesi terputus");save();if(resumed&&"home".equals(screen))renderHome();}catch(JSONException ignored){}break;}}});
            }catch(Exception ignored){}return;
        }
    }
    private int reviewGeneration=0;
    private void reviewMuse(JSONObject a,String action){
        if(a==null)return;
        String id=a.optString("id");openMuse(a);
        if(!id.equals(activeId)||muse==null||!"muse".equals(screen))return;
        int gen=++reviewGeneration;WebView target=muse;ui.postDelayed(()->reviewRetry(id,target,action,gen,0),400);
    }
    private void reviewRetry(String id,WebView v,String action,int gen,int attempt){
        if(gen!=reviewGeneration||!resumed||v!=muse||!id.equals(activeId)||!"muse".equals(screen)||popups.containsKey(v))return;
        if(attempt>=12){notifyUser("decision".equals(action)?"Kartu keputusan belum terlihat di percakapan ini. Buka chat terkait di Muse.":"Panel izin belum dapat ditemukan. Buka menu persetujuan Muse secara manual.");return;}
        Runnable next=()->ui.postDelayed(()->reviewRetry(id,v,action,gen,attempt+1),1200);
        String url=v.getUrl();if(url==null||!MUSE_ORIGIN.equals(origin(Uri.parse(url)))||v.getProgress()<80){next.run();return;}
        v.evaluateJavascript("window.araMuseAction && window.araMuseAction("+JSONObject.quote(action)+")",result->{if(!"true".equals(result))next.run();});
    }
    private void startQuotas(boolean manual){QuotaSync.get(this).startQuotas(manual);}
    private void stopQuotas(){
        QuotaSync q=QuotaSync.get(this);q.listener=null;
        q.background(!getSystemService(PowerManager.class).isPowerSaveMode()&&getPreferences(MODE_PRIVATE).getBoolean("quotaBackground",false)&&KeepAliveService.running);
    }
    private boolean enabled(String key){return getPreferences(MODE_PRIVATE).getBoolean(key,false);}
    private void showQuotaSettings(JSONObject data,JSONArray rows)throws JSONException{
        QuotaSync.get(this).decorate(data,rows);
        data.put("quotaBackground",enabled("quotaBackground")).put("quotaAlerts",enabled("quotaAlerts"));
        data.put("pairRoomOnce",getPreferences(MODE_PRIVATE).getBoolean("pairRoomOnce",false));data.put("nativeProjects",true).put("projectFocus",projectFocus).put("projectAlerts",ProjectRunner.enabled(this)).put("projectProgress",enabled("projectProgress"));
        data.put("permission",getSystemService(NotificationManager.class).areNotificationsEnabled());
        data.put("batterySaver",getSystemService(PowerManager.class).isPowerSaveMode());
        AutoProfiles.decorate(this,data,rows);
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_RUNNING_LOW){
            for(String id:new ArrayList<>(warm.keySet()))
                if(!id.equals(activeId)&&!(keepEnabled&&pinned.contains(id))&&!popups.containsKey(warm.get(id))&&warm.get(id)!=fileOwner)closeWarm(id);
        }
    }
    private void requestQuota(WebView v,boolean manual){if(v==null)return;String url=v.getUrl();if(url==null||!MUSE_ORIGIN.equals(origin(Uri.parse(url))))return;v.evaluateJavascript("window.araRefreshQuota && (window.araRefreshQuota("+manual+"),true)",null);}
    private void webAction(String action){if(muse==null)return;String url=muse.getUrl();if(url==null||!MUSE_ORIGIN.equals(origin(Uri.parse(url)))){notifyUser("Buka Muse dan selesaikan login terlebih dahulu.");return;}String script="window.araMuseAction && window.araMuseAction("+JSONObject.quote(action)+")";muse.evaluateJavascript(script,res->{if(!"true".equals(res)&&!"approval".equals(action))notifyUser("Pintasan belum tersedia di halaman ini.");});}
    private void createChannels(){NotificationManager n=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);n.createNotificationChannel(new NotificationChannel("messages","Pesan Muse",NotificationManager.IMPORTANCE_DEFAULT));n.createNotificationChannel(new NotificationChannel("approvals","Persetujuan Muse",NotificationManager.IMPORTANCE_HIGH));n.createNotificationChannel(new NotificationChannel("decisions","Keputusan Muse",NotificationManager.IMPORTANCE_HIGH));PendingMonitor.createChannel(this);}
    private void alertAccount(JSONObject a,String channel,String text){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;try{String id=a.optString("id");Intent i=new Intent(this,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("accountId",id).putExtra("approval","approvals".equals(channel)).putExtra("decision","decisions".equals(channel));PendingIntent pi=PendingIntent.getActivity(this,(id+channel).hashCode(),i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification n=new Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(displayAlias(a)).setContentText(text).setContentIntent(pi).setAutoCancel(true).build();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify((id+channel).hashCode(),n);}catch(Exception ignored){}}
    private void handleIntent(Intent i){if(i==null)return;if(i.getBooleanExtra("deskResult",false)){i.removeExtra("deskResult");showHome(i.getBooleanExtra("deskChat",false)?"chat":"jobs");return;}
        if(i.getBooleanExtra("castReport",false)){i.removeExtra("castReport");showHome("broadcast");return;}
        if(i.getBooleanExtra("inviteReport",false)){i.removeExtra("inviteReport");projectFocus="invites";showHome("team");return;}String project=i.getStringExtra("projectId");
        if(project!=null&&project.matches("[a-z0-9]{18}")){projectFocus=project;i.removeExtra("projectId");showHome("team");return;}if(i.getBooleanExtra("quotaReview",false)){i.removeExtra("quotaReview");showHome("accounts");return;}if(i.getBooleanExtra("pendingReview",false)){i.removeExtra("pendingReview");showHome("approval");return;}String thread=i.getStringExtra("roomThread");if(thread!=null&&thread.matches("thr_[A-Za-z0-9_-]{1,100}")){i.removeExtra("roomThread");showRoom();if(room!=null)room.loadUrl(ROOM+"/#thread="+thread);return;}if(i.getBooleanExtra("stopKeepAlive",false)){i.removeExtra("stopKeepAlive");stopKeep();}String id=i.getStringExtra("accountId");if(id!=null){JSONObject a=find(id);i.removeExtra("accountId");if(a!=null){if(i.getBooleanExtra("decision",false))reviewMuse(a,"decision");else if(i.getBooleanExtra("approval",false))reviewMuse(a,"approval");else openMuse(a);}}}
    private void acceptTelemetry(String id,String raw){if(raw==null||raw.length()>15000)return;JSONObject a=find(id);if(a==null||!warm.containsKey(id))return;try{JSONObject j=new JSONObject(raw);String type=j.optString("type");if("quotaStatus".equals(type)){String status=j.optString("status");notifyUser("ok".equals(status)?"Kuota "+a.optString("label")+" tersinkron.":"busy".equals(status)?"Sinkronisasi kuota sedang berjalan.":"page".equals(status)?"Data halaman saja · server belum terkonfirmasi":"Pembaruan belum berhasil. Data terakhir tetap disimpan.");return;}if("message".equals(type)){if(!resumed||!"muse".equals(screen)||!id.equals(activeId)){a.put("unread",a.optInt("unread")+1);alertAccount(a,"messages","Pesan baru terdeteksi di Muse");}}else if("snapshot".equals(type)){if(j.has("name"))a.put("detectedName",j.optString("name").substring(0,Math.min(100,j.optString("name").length())));if(j.has("quota")||j.has("sessionAt"))QuotaSync.get(this).accept(a,j,false);if(j.has("vmState"))a.put("vmState",j.optString("vmState"));if(j.has("vmName"))a.put("vmName",j.optString("vmName"));if(j.has("tasks"))a.put("tasks",j.getJSONArray("tasks"));if(j.has("decisionCount")){int count=Math.max(0,Math.min(50,j.optInt("decisionCount")));String key=j.optString("decisionKey","");if(key.length()<=40){if(count>0&&!key.equals(a.optString("decisionKey"))){alertAccount(a,"decisions","Kartu keputusan terlihat di Muse · tinjau secara manual");}a.put("decisionCount",count);a.put("decisionKey",key);a.put("decisionObservedAt",System.currentTimeMillis());}}if(j.optBoolean("approvalUnknown")){a.remove("approvals");a.remove("approvalObservedAt");a.remove("approvalScope");}if(j.has("approvals")){int count=Math.max(0,j.optInt("approvals"));String key=j.optString("approvalKey");boolean freshKey="loaded".equals(j.optString("approvalScope"))&&key.matches("[0-9a-f]{1,8}");if(count>0&&(freshKey?(!key.equals(a.optString("approvalLastKey"))&&count>=a.optInt("approvals")):count>a.optInt("approvals"))){
    JSONArray config=a.optJSONArray("approvalHosts");
    if(config==null||config.length()==0||j.optJSONArray("approvalCandidates")==null||j.optJSONArray("approvalCandidates").length()==0)alertAccount(a,"approvals",count+" persetujuan menunggu");
    else ui.postDelayed(()->{if(find(id)==a&&key.equals(a.optString("approvalLastKey"))&&a.optInt("approvals")>0)alertAccount(a,"approvals","Periksa izin yang belum selesai");},30000);
}if(freshKey)a.put("approvalLastKey",key);a.put("approvals",count);a.put("approvalObservedAt",System.currentTimeMillis());String scope=j.optString("approvalScope");a.put("approvalScope",Arrays.asList("loaded","panel","visible").contains(scope)?scope:"visible");}approvalState(a,j);JSONArray candidates=j.optJSONArray("approvalCandidates");if(candidates!=null)a.put("approvalCandidateCount",Math.min(12,candidates.length()));considerApproval(a,candidates);a.put("observedAt",System.currentTimeMillis());}else return;save();if("home".equals(screen)&&resumed)renderHome();}catch(Exception ignored){}}
    private void recordSession(){if(sessionStarted==0)return;JSONObject a=activeId==null?null:find(activeId);long seconds=Math.max(0,(SystemClock.elapsedRealtime()-sessionStarted)/1000);sessionStarted=0;if(a!=null)try{a.put("sessionSeconds",a.optLong("sessionSeconds")+seconds);save();}catch(Exception ignored){}}
    private void recordDaily(){try{String day=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());JSONObject o=new JSONObject(getPreferences(MODE_PRIVATE).getString("daily","{}"));o.put(day,o.optInt(day)+1);getPreferences(MODE_PRIVATE).edit().putString("daily",o.toString()).apply();}catch(Exception ignored){}}
    private void collectLocal(){try{Runtime rt=Runtime.getRuntime();ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);telemetry.put("heapUsed",(rt.totalMemory()-rt.freeMemory())/1048576);telemetry.put("heapMax",rt.maxMemory()/1048576);telemetry.put("ramUsed",(mi.totalMem-mi.availMem)/1048576);telemetry.put("ramTotal",mi.totalMem/1048576);telemetry.put("freeMb",getFilesDir().getUsableSpace()/1048576);telemetry.put("webview",WebView.getCurrentWebViewPackage()==null?"—":WebView.getCurrentWebViewPackage().versionName);telemetry.put("warm",warm.size());telemetry.put("updatedAt",System.currentTimeMillis());JSONObject daily=new JSONObject(getPreferences(MODE_PRIVATE).getString("daily","{}"));JSONArray days=new JSONArray();Calendar cal=Calendar.getInstance();cal.add(Calendar.DAY_OF_YEAR,-6);for(int i=0;i<7;i++){String day=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(cal.getTime());days.put(new JSONObject().put("day",day.substring(5)).put("count",daily.optInt(day)));cal.add(Calendar.DAY_OF_YEAR,1);}telemetry.put("daily",days);}catch(Exception ignored){}}
    private void probe(){try{telemetry.put("probe","Menguji…");renderHome();}catch(Exception ignored){}io.submit(()->{long start=SystemClock.elapsedRealtime();int code=0;long storage=0;java.net.HttpURLConnection c=null;try{c=(java.net.HttpURLConnection)new java.net.URL(MUSE).openConnection();c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestMethod("HEAD");c.setInstanceFollowRedirects(false);code=c.getResponseCode();}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}long ms=SystemClock.elapsedRealtime()-start;File[] dirs=new File(getApplicationInfo().dataDir).listFiles();if(dirs!=null)for(File f:dirs)if(f.getName().contains("webview"))storage+=dirBytes(f);final int result=code;final long size=storage;ui.post(()->{if(isDestroyed())return;try{telemetry.put("probe",result>0?"HTTP "+result:"Tidak terjangkau");telemetry.put("latency",result>0?ms:JSONObject.NULL);telemetry.put("storageMb",size/1048576);renderHome();}catch(Exception ignored){}});});}
    private long dirBytes(File f){if(!f.isDirectory())return f.length();long n=0;File[] a=f.listFiles();if(a!=null)for(File x:a)n+=dirBytes(x);return n;}
}

