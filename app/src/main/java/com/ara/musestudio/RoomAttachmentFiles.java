package com.ara.musestudio;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.UUID;

/** Private, bounded transfers using only the existing authenticated Room session. */
final class RoomAttachmentFiles {
    private static final long MAX=10L*1024*1024, CACHE_TTL=24L*60*60*1000;
    private static final String URL_PATTERN="https://ara-muse-room\\.ar4kiara-vps\\.workers\\.dev/api/v1/attachments/att_[0-9a-f]{32}";
    static final class Result {
        final File file;final String name,mime;
        Result(File f,String n,String m){file=f;name=n;mime=m;}
    }
    private static void deleteFolder(File dir){
        if(dir==null)return;
        File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.isFile())f.delete();
        dir.delete();
    }
    static void remove(Result file){if(file!=null)deleteFolder(file.file.getParentFile());}
    private static String mime(String raw,String name){
        String type=RoomAttachmentNames.cleanMime(raw);
        if(!type.isEmpty()&&!type.equals("application/octet-stream"))return type;
        int dot=name.lastIndexOf('.');String ext=dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);
        String known=MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return known==null?"application/octet-stream":known;
    }
    static Result fetch(Context c,String url,String cookie,String ua)throws IOException{
        if(url==null||!url.matches(URL_PATTERN)||cookie==null||cookie.isEmpty())throw new IOException("Invalid attachment request");
        File root=new File(c.getCacheDir(),"room-attachments");
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cache unavailable");
        File[] previous=root.listFiles();long now=System.currentTimeMillis();
        if(previous!=null)for(File dir:previous)if(dir.isDirectory()&&now-dir.lastModified()>CACHE_TTL)deleteFolder(dir);
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();File dir=null;
        try{
            conn.setInstanceFollowRedirects(false);conn.setRequestMethod("GET");conn.setConnectTimeout(15000);conn.setReadTimeout(30000);
            conn.setRequestProperty("Cookie",cookie);conn.setRequestProperty("Accept-Encoding","identity");
            if(ua!=null&&!ua.isEmpty())conn.setRequestProperty("User-Agent",ua);
            if(conn.getResponseCode()!=200)throw new IOException("Attachment unavailable");
            long reported=conn.getContentLengthLong();if(reported==0||reported>MAX)throw new IOException("Invalid attachment size");
            String raw=conn.getHeaderField("Content-Type");
            if(RoomAttachmentNames.cleanMime(raw).equals("application/json"))throw new IOException("Unexpected response");
            String name=RoomAttachmentNames.name(conn.getHeaderField("Content-Disposition"),raw);
            // Only the genuine artifact endpoint provides this header; never save a login page.
            if(conn.getHeaderField("Content-Disposition")==null)throw new IOException("Missing attachment metadata");
            String type=mime(raw,name);
            dir=new File(root,UUID.randomUUID().toString());if(!dir.mkdir())throw new IOException("Cache unavailable");
            File local=new File(dir,name);long count=0;
            try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(local)){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();count+=n;if(count>MAX)throw new IOException("Attachment too large");out.write(buf,0,n);}
            }
            if(count==0||(reported>=0&&reported!=count))throw new IOException("Incomplete attachment");
            return new Result(local,name,type);
        }catch(IOException|RuntimeException e){deleteFolder(dir);throw e;}finally{conn.disconnect();}
    }
    static void copyTo(Context c,Result file,Uri dest)throws IOException{
        try(InputStream in=new FileInputStream(file.file);OutputStream out=c.getContentResolver().openOutputStream(dest,"w")){
            if(out==null)throw new IOException("Cannot write attachment");
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();out.write(buf,0,n);}
        }
    }
    static void saveToDownloads(Context c,Result file)throws IOException{
        if(Build.VERSION.SDK_INT<29)throw new IOException("Save picker required");
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,file.name);v.put(MediaStore.MediaColumns.MIME_TYPE,file.mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/ARA Muse Studio");v.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri dest=c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(dest==null)throw new IOException("Downloads unavailable");
        boolean done=false;
        try{copyTo(c,file,dest);ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);if(c.getContentResolver().update(dest,ready,null,null)<1)throw new IOException("Cannot finish download");done=true;}
        finally{if(!done)c.getContentResolver().delete(dest,null,null);}
    }
}
