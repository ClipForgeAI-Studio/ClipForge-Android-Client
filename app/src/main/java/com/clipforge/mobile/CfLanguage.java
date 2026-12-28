package com.clipforge.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Collections;

final class CfLanguage {
    private static volatile String lang = "ru";
    private static JSONObject dict = new JSONObject();
    private static final ArrayList<String> prefixes = new ArrayList<>();
    private static boolean loaded;
    private static final String KEY = "language";
    static synchronized void init(Context context) {
        lang = context.getSharedPreferences("settings",0).getString(KEY,"ru");
        if (!lang.equals("uk") && !lang.equals("en")) lang = "ru";
        if (loaded) return;
        try (InputStream in=context.getAssets().open("cf-languages.json"); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1) out.write(buf,0,n);
            dict=new JSONObject(out.toString("UTF-8"));
            Iterator<String> keys=dict.keys();
            while(keys.hasNext()){
                String k=keys.next();
                if(k.endsWith(":")||k.endsWith("#")||k.equals("Экспорт: активные")) prefixes.add(k);
            }
            Collections.sort(prefixes,(a,b)->Integer.compare(b.length(),a.length()));
            loaded=true;
        } catch(Exception ignored){}
    }
    static String code(){return lang;}
    static int index(){return lang.equals("uk")?0:lang.equals("en")?2:1;}
    static String display(){return new String[]{"UA","RU","ENG"}[index()];}
    static void set(Context context,int index){
        lang=new String[]{"uk","ru","en"}[Math.max(0,Math.min(2,index))];
        context.getSharedPreferences("settings",0).edit().putString(KEY,lang).apply();
    }
    static String tr(String raw){
        if(raw==null||raw.isEmpty()||lang.equals("ru"))return raw;
        String s=raw.trim();
        int i=lang.equals("uk")?0:1;
        JSONArray x=dict.optJSONArray(s);
        if(x!=null)return raw.replace(s,x.optString(i,s));
        if(s.contains(" · ")){
            String[] parts=s.split(" · ",-1);
            for(int j=0;j<parts.length;j++)parts[j]=tr(parts[j]);
            return android.text.TextUtils.join(" · ",parts);
        }
        if(s.endsWith(" ▾"))return tr(s.substring(0,s.length()-2))+" ▾";
        if(s.startsWith("● ")||s.startsWith("‹ ")||s.startsWith("↓ ")||s.startsWith("▶ "))return s.substring(0,2)+tr(s.substring(2));
        for(String key:prefixes)if(s.startsWith(key)&&s.length()>key.length()){
            JSONArray prefix=dict.optJSONArray(key);
            if(prefix!=null)return prefix.optString(i,key)+tr(s.substring(key.length()));
        }
        return raw;
    }
    static CharSequence tr(CharSequence text){return text==null?null:tr(text.toString());}
    static String[] items(String[] raw){String[] translated=raw.clone();for(int i=0;i<raw.length;i++)translated[i]=tr(raw[i]);return translated;}
}
