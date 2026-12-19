package com.ara.musestudio;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decode the original RFC 5987 name rather than Android's generic filename/.bin guess. */
final class RoomAttachmentNames {
    private static final Pattern EXTENDED=Pattern.compile("(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]*)",Pattern.CASE_INSENSITIVE);
    private static final Pattern BASIC=Pattern.compile("(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]*)\"|([^;]*))",Pattern.CASE_INSENSITIVE);
    private static String rawName(String disposition){
        if(disposition==null)return "";
        Matcher m=EXTENDED.matcher(disposition);
        if(m.find())try{return URLDecoder.decode(m.group(1).trim().replace("+","%2B"),"UTF-8");}catch(Exception ignored){}
        m=BASIC.matcher(disposition);return m.find()?(m.group(1)==null?m.group(2):m.group(1)).trim():"";
    }
    static String cleanMime(String type){return type==null?"application/octet-stream":type.split(";",2)[0].trim().toLowerCase(Locale.ROOT);}
    private static String rasterExtension(String mime){
        switch(cleanMime(mime)){case "image/png":return "png";case "image/jpeg":return "jpg";case "image/gif":return "gif";case "image/webp":return "webp";default:return "";}
    }
    private static String fit(String value,int max){
        StringBuilder b=new StringBuilder();int bytes=0;
        for(int i=0;i<value.length();){int cp=value.codePointAt(i);String s=new String(Character.toChars(cp));int len=s.getBytes(StandardCharsets.UTF_8).length;if(bytes+len>max)break;b.append(s);bytes+=len;i+=Character.charCount(cp);}
        return b.toString();
    }
    static String name(String disposition,String mime){
        String n=rawName(disposition).replaceAll("[\\\\/\\p{Cntrl}:*?\"<>|]","_").trim().replaceAll("^\\.+","");
        if(n.isEmpty()||n.equalsIgnoreCase("attachment"))n="lampiran";
        int dot=n.lastIndexOf('.');String ext=dot>0?n.substring(dot+1):"",base=dot>0?n.substring(0,dot):n;
        if(!ext.matches("[A-Za-z0-9]{1,12}")){base=n;ext="";}
        String image=rasterExtension(mime);
        if(!image.isEmpty()&&!(ext.equalsIgnoreCase(image)||image.equals("jpg")&&ext.equalsIgnoreCase("jpeg")))ext=image;
        base=fit(base,178).trim();if(base.isEmpty())base="lampiran";
        return base+(ext.isEmpty()?"":"."+ext);
    }
}