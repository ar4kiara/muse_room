package com.ara.musestudio;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Only the local dashboard can call these Room operations. No cookies cross the bridge. */
final class TeamRoom {
    static final String ROOM="https://ara-muse-room.ar4kiara-vps.workers.dev";
    private static JSONObject http(String cookie,String path,JSONObject body,String key)throws Exception{
        if(cookie.isEmpty())throw new IOException("Masuk sebagai Owner di Obrolan dahulu.");
        HttpURLConnection c=(HttpURLConnection)new URL(ROOM+"/api/v1/"+path).openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(10000);c.setReadTimeout(18000);
            c.setRequestProperty("Cookie",cookie);c.setRequestProperty("Origin",ROOM);
            c.setRequestProperty("User-Agent","ARA-Muse-Studio/0.6.0 Android Room");
            c.setRequestProperty("Accept","application/json");
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                if(!key.isEmpty())c.setRequestProperty("Idempotency-Key",key);
                byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int code=c.getResponseCode();
            if(code<200||code>=300)throw new IOException("Room HTTP "+code+(code==401?" · Masuk kembali di Obrolan":""));
            try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;
                while((n=in.read(b))!=-1){if(buf.size()+n>2048000)throw new IOException("Respons Room terlalu besar");buf.write(b,0,n);}
                return new JSONObject(buf.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    static JSONObject call(String cookie,JSONObject j)throws Exception{
        String op=j.getString("op"),tid=j.optString("thread"),key=j.optString("key");
        long after=Math.max(0,j.optLong("after"));
        JSONObject me=http(cookie,"me",null,"").getJSONObject("principal");
        if(!"owner".equals(me.getString("kind")))throw new IOException("Perlu sesi Owner Room");
        if("directory".equals(op)){
            JSONObject d=http(cookie,"principals",null,"");d.put("owner",me.getString("id"));
            try{d.put("health",http(cookie,"agents/receiving",null,"").getJSONArray("items"));}catch(Exception ignored){}
            return d;
        }
        if(!me.getString("id").equals(j.optString("owner")))throw new IOException("Owner berubah. Periksa ulang tim.");
        if("groups".equals(op))return http(cookie,"threads?limit=30&after="+after,null,"");
        if("group".equals(op))return http(cookie,"threads",new JSONObject().put("kind","group").put("title",j.getString("title")).put("members",j.getJSONArray("members")),"");
        if(!tid.matches("thr_[A-Za-z0-9_-]{1,76}"))throw new IOException("ID grup tidak valid");
        if("read".equals(op))return http(cookie,"threads/"+tid+"?limit=30&after="+after,null,"");
        if("send".equals(op)&&key.matches("ams-[a-zA-Z0-9_-]{3,110}")&&j.getString("agent").matches("agt_[a-zA-Z0-9_-]{1,96}")){
            return http(cookie,"messages",new JSONObject().put("thread_id",tid).put("type","text").put("content",j.getString("content")).put("mentions",new JSONArray().put(j.getString("agent"))),key);
        }
        throw new IOException("Operasi tidak tersedia");
    }
}
