package com.clipforge.mobile;

import java.io.File;
import java.net.URLDecoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class VideoNames {
    private static final Pattern UTF8 = Pattern.compile("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]+)");
    static String fromDisposition(String header,String fallback) {
        String name=fallback;
        if(header!=null){
            Matcher m=UTF8.matcher(header);
            if(m.find())try{name=URLDecoder.decode(m.group(1).trim().replace("+","%2B"),"UTF-8");}catch(Exception ignored){}
        }
        if(name==null)name="Видео.mp4";
        name=name.replaceAll("[<>:\"/\\\\|?*\\p{Cntrl}]","_").trim().replaceAll("^[ .]+|[ .]+$","");
        if(name.isEmpty())name="Видео.mp4";
        if(name.matches("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?$"))name="_"+name;
        return name;
    }
    static String available(File folder,String name){
        int dot=name.lastIndexOf('.');
        String base=dot>0?name.substring(0,dot):name,ext=dot>0?name.substring(dot):"";
        String candidate=name;
        try{for(int n=2;new File(folder,candidate).exists();n++)candidate=base+" ("+n+")"+ext;}catch(SecurityException ignored){}
        return candidate;
    }
}
