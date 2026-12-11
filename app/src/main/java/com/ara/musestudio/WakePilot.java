package com.ara.musestudio;

import android.content.*;
import androidx.webkit.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Single-account opt-in pilot. Existing cookies remain on-device, in memory only.
 * Observe Owner's unacked deliveries without ACK, then make at most one wake attempt
 * for each new observed sequence. Never sends a Muse chat turn or auto-approves. */
final class WakePilot {
    private static final String ROOM="https://ara-muse-room.ar4kiara-vps.workers.dev",MUSE="https://muse.ai";
    private final SharedPreferences prefs,state;
    private final WakeBrowser browser;
    private final PendingMonitor pendingMonitor;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    private volatile boolean closed=false;
    WakePilot(Context c){browser=new WakeBrowser(c);pendingMonitor=new PendingMonitor(c);prefs=c.getSharedPreferences("MainActivity",Context.MODE_PRIVATE);state=c.getSharedPreferences("wake_pilot",Context.MODE_PRIVATE);}
    private boolean current(String id,String run){return !closed&&id.equals(prefs.getString("wakePilotId",""))&&run.equals(prefs.getString("wakePilotRun",""));}
    static String cookies(String profile,String origin){
        try{if(!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))return "";Profile p=ProfileStore.getInstance().getProfile(profile);String s=p==null?null:p.getCookieManager().getCookie(origin);return s==null?"":s;}catch(Exception e){return "";}
    }
    private static final class HttpFailure extends IOException{final int code;HttpFailure(int code){super("HTTP "+code);this.code=code;}}
    private static JSONObject request(String origin,String path,String cookie,JSONObject body)throws Exception{
        if(!ROOM.equals(origin)&&!MUSE.equals(origin))throw new IOException("Unexpected origin");
        HttpURLConnection c=(HttpURLConnection)new URL(origin+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setUseCaches(false);
        c.setRequestProperty("Cookie",cookie);c.setRequestProperty("Accept","application/json");
        if(MUSE.equals(origin))c.setRequestProperty("x-app-id","hatch-web");
        try{
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Origin",origin);
                byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int status=c.getResponseCode();if(status<200||status>=300)throw new HttpFailure(status);
            // The wake response need not contain JSON. HTTP acceptance is not proof of boot.
            if(body!=null)return new JSONObject().put("http",status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("Response too large");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    /** Fetch the existing active Room agent without creating agents or requesting login credentials. */
    static JSONArray activePilotAgents(String cookie)throws Exception{
        try{
            JSONObject me=request(ROOM,"/api/v1/me",cookie,null).getJSONObject("principal");
            if(!"owner".equals(me.optString("kind")))throw new IOException("Sesi Obrolan bukan Owner. Gunakan sesi ARA ADMIN yang sudah ada.");
            JSONArray all=request(ROOM,"/api/v1/principals",cookie,null).getJSONArray("items"),matches=new JSONArray();
            for(int i=0;i<all.length();i++){
                JSONObject a=all.optJSONObject(i);if(a==null)continue;
                if("agent".equals(a.optString("kind"))&&"raeye".equalsIgnoreCase(a.optString("name"))&&(a.optInt("active",0)==1||a.optBoolean("active",false))&&a.optString("id").matches("agt_[A-Za-z0-9_-]{1,100}"))matches.put(new JSONObject().put("id",a.optString("id")).put("name",a.optString("name")));
            }
            return matches;
        }catch(HttpFailure e){throw new IOException(e.code==401?"Sesi Room berakhir (HTTP 401). Buka Obrolan untuk memperbaruinya.":"Room tidak dapat dibaca (HTTP "+e.code+"). Coba lagi.");}
        catch(IOException e){if(e.getMessage()!=null&&e.getMessage().startsWith("Sesi Obrolan"))throw e;throw new IOException("Koneksi ke Room gagal. Coba lagi.");}
        catch(JSONException e){throw new IOException("Data agent Room tidak dapat dibaca.");}
    }
    void poll(){
        String id=prefs.getString("wakePilotId",""),run=prefs.getString("wakePilotRun","");
        if(id.isEmpty()||run.isEmpty())return;
        if(closed||!busy.compareAndSet(false,true))return;
        try{
            JSONArray accounts=new JSONArray(prefs.getString("profiles","[]"));JSONObject found=null;
            for(int i=0;i<accounts.length();i++){JSONObject a=accounts.optJSONObject(i);if(a!=null&&id.equals(a.optString("id"))){found=a;break;}}
            if(found==null||!"raeye".equalsIgnoreCase(found.optString("agent"))){KeepAliveService.wakeStatus="Pemetaan raeye tidak tersedia";busy.set(false);return;}
            String agent=found.optString("agentId"),profile=found.optString("webProfile","muse_"+id);
            if(!agent.matches("agt_[A-Za-z0-9_-]{1,100}")||!profile.matches("muse_[A-Za-z0-9_]{1,100}")){KeepAliveService.wakeStatus="Pemetaan tidak valid";busy.set(false);return;}
            String rc=cookies("ara_room_v1",ROOM),mc=cookies(profile,MUSE);
            if(rc.isEmpty()||mc.isEmpty()){KeepAliveService.wakeStatus="Login Room dan raeye diperlukan";busy.set(false);return;}
            worker.execute(()->{try{
                if(!current(id,run))return;
                JSONObject owner=request(ROOM,"/api/v1/me",rc,null).getJSONObject("principal");
                if(!"owner".equals(owner.optString("kind"))){KeepAliveService.wakeStatus="Login Room sebagai Owner";return;}
                String ownerId=owner.getString("id");
                JSONObject box=request(ROOM,"/api/v1/agents/"+agent+"/mailbox?status=pending&limit=20",rc,null);
                JSONObject target=box.getJSONObject("agent");
                if(!"raeye".equalsIgnoreCase(target.optString("name"))||target.optInt("active",0)!=1){KeepAliveService.wakeStatus="Agent raeye tidak aktif atau tidak cocok";return;}
                long seq=0,created=0;JSONArray items=box.getJSONArray("items");
                for(int i=0;i<items.length();i++){
                    JSONObject m=items.getJSONObject(i);
                    if(!ownerId.equals(m.optString("sender_id"))||!m.isNull("acked_at"))continue;
                    long n=m.optLong("seq",0);if(n<=seq)continue;
                    seq=n;try{created=Instant.parse(m.getString("created_at")).toEpochMilli();}catch(Exception e){created=0;}
                }
                if(!current(id,run))return;
                try{pendingMonitor.observe(id,run,agent,ownerId,box);}catch(Exception ignored){}
                String k="cursor_"+run;
                if(!state.contains(k)){
                    state.edit().putLong(k,seq).commit();
                    KeepAliveService.wakeStatus="Siap · kirim pesan baru (baseline "+seq+")";return;
                }
                if(state.getBoolean("browser_denied_"+run,false)){KeepAliveService.wakeStatus=state.getString("status_"+run,"Wake browser ditolak · pilot dihentikan");return;}
                long last=state.getLong(k,0);
                if(seq<=last){KeepAliveService.wakeStatus=state.getString("status_"+run,"Siap · menunggu pesan baru");return;}
                if(created<=0||System.currentTimeMillis()-created<20000){KeepAliveService.wakeStatus="Memberi Hook kesempatan memproses #"+seq;return;}
                if(!current(id,run))return;
                final long messageSeq=seq;
                // Persist before any browser action: an ambiguous failure must not replay this message.
                if(!state.edit().putLong(k,seq).putString("status_"+run,"Wake browser #"+seq+" · memeriksa sesi").commit())return;
                KeepAliveService.wakeStatus="Wake browser #"+seq+" · membuka sesi ringan";
                try{
                    JSONObject result=browser.run(profile,()->current(id,run));
                    int code=result.optInt("http",0);String stage=result.optString("stage","browser"),vmState=result.optString("state","");
                    String status;
                    if(code==401||code==403){
                        status="Wake #"+messageSeq+" · "+stage+" HTTP "+code+" · pilot dijeda";
                        state.edit().putBoolean("browser_denied_"+run,true).commit();
                    }else if("running".equals(stage))status="VM dilaporkan aktif · #"+messageSeq+" tidak di-wake";
                    else if("disabled".equals(stage))status="VM dinonaktifkan · tidak di-wake";
                    else if("wake".equals(stage)&&code>=200&&code<300)status="Wake #"+messageSeq+" HTTP "+code+" · "+clock()+" (boot belum terverifikasi)";
                    else status="Wake #"+messageSeq+" · "+stage+(code>0?" HTTP "+code:"")+" · tidak diulang";
                    if(!vmState.isEmpty())status+=" · VM "+vmState;
                    if(current(id,run))record(run,messageSeq,status);
                }catch(Exception e){if(current(id,run))record(run,messageSeq,"Wake #"+messageSeq+" · browser timeout/gagal · tidak diulang");}
            }catch(HttpFailure e){KeepAliveService.wakeStatus="Pemeriksaan HTTP "+e.code+" · "+clock();}
            catch(Exception e){KeepAliveService.wakeStatus="Pemeriksaan tertunda · "+clock();}
            finally{busy.set(false);}});
        }catch(Exception e){KeepAliveService.wakeStatus="Pilot belum siap";busy.set(false);}
    }
    private static String clock(){return new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.getDefault()).format(new java.util.Date());}
    private void record(String run,long seq,String text){state.edit().putLong("cursor_"+run,seq).putString("status_"+run,text).commit();KeepAliveService.wakeStatus=text;}
    void close(){closed=true;browser.close();worker.shutdownNow();}
}
