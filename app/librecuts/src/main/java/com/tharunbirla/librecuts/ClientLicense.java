package com.tharunbirla.librecuts;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

/** Phone-local, edition-aware offline entitlement. Job admission checks are shared with LibreCuts. */
public final class ClientLicense {
    private ClientLicense(){}
    public static boolean isClient(Context c){return "com.clipforge.mobile.client".equals(c.getPackageName());}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("cf61_license",0);}
    public static String device(Context c)throws Exception{
        String id=Settings.Secure.getString(c.getContentResolver(),Settings.Secure.ANDROID_ID);
        if(id==null||id.isEmpty())throw new IOException("Код устройства недоступен");
        byte[] b=MessageDigest.getInstance("SHA-256").digest(("ClipForge-Android-6.1:"+c.getPackageName()+":"+id).getBytes(StandardCharsets.UTF_8));
        StringBuilder s=new StringBuilder();for(int i=0;i<16;i++)s.append(String.format(Locale.ROOT,"%02x",b[i]&255));return s.toString();
    }
    private static String text(InputStream in,int limit)throws IOException{
        if(in==null)throw new IOException("Файл недоступен");ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] v=new byte[4096];int n;
        while((n=in.read(v))!=-1){if(b.size()+n>limit)throw new IOException("Файл слишком большой");b.write(v,0,n);}return new String(b.toByteArray(),StandardCharsets.UTF_8);
    }
    private static JSONObject check(Context c,String encoded,boolean cloud)throws Exception{return check(c,encoded,cloud,true);}
    private static JSONObject check(Context c,String encoded,boolean cloud,boolean requireCurrent)throws Exception{
        if(encoded==null||encoded.isEmpty()||encoded.length()>65536)throw new Exception("Требуется лицензия CLIENT");
        String pub;if(cloud)pub=config(c).getString("public_key");else try(InputStream in=c.getAssets().open("cf-license-public.txt")){pub=text(in,256).trim();}
        JSONObject doc=new JSONObject(encoded);if(doc.length()!=2)throw new Exception("Неверный формат лицензии");
        byte[] raw=LicenseCrypto.verify(pub,doc.getString("payload"),doc.getString("signature"));
        JSONObject claims=new JSONObject(new String(raw,StandardCharsets.UTF_8));
        if(claims.optInt("schema")!=1||!"license".equals(claims.optString("type"))||!"CLIENT".equals(claims.optString("edition"))||!"android".equals(claims.optString("platform"))||!device(c).equals(claims.optString("device")))throw new Exception("Лицензия для другого устройства или редакции");
        long now=System.currentTimeMillis()/1000,issued=claims.getLong("issued"),expires=claims.getLong("expires"),last=prefs(c).getLong("last_seen",0);
        if(now<last-120)throw new Exception("Проверьте дату и время устройства");
        if(cloud&&claims.has("license_expires")&&claims.getLong("license_expires")<expires)throw new Exception("Некорректный срок лицензии");
        if(issued>now+120||(requireCurrent&&expires<=now)||issued>=expires||(cloud&&expires-issued>86400))throw new Exception("Срок лицензии истёк или ещё не начался");
        if(requireCurrent&&now>last+60)prefs(c).edit().putLong("last_seen",now).apply();
        return claims;
    }
    private static JSONObject config(Context c)throws Exception{
        JSONObject o;try(InputStream in=c.getAssets().open("cf-cloud-config.json")){o=new JSONObject(text(in,4096));}
        URL url=new URL(o.getString("base_url"));String host=url.getHost();
        if(!"https".equals(url.getProtocol())||host.isEmpty()||url.getUserInfo()!=null||url.getQuery()!=null||url.getRef()!=null||!(url.getPath().isEmpty()||"/".equals(url.getPath()))||!o.getString("public_key").matches("[a-f0-9]{64}"))throw new IOException("Облачный сервис CLIENT не настроен");
        return o;
    }
    public static boolean cloudConfigured(Context c){try{config(c);return true;}catch(Exception e){return false;}}
    public static String buyUrl(Context c){try{return config(c).getString("base_url").replaceFirst("/+$","")+"/#plans";}catch(Exception e){return "";}}
    public static String renewUrl(Context c){try{return config(c).getString("base_url").replaceFirst("/+$","")+"/#renewal";}catch(Exception e){return "";}}
    // Previously signed data for reminders only. This cannot grant access.
    public static JSONObject licenseTerm(Context c){
        if(!isClient(c)||!hasCloudCode(c))return null;
        for(String name:new String[]{"cloud_lease","cloud_last_lease"})try{
            JSONObject doc=check(c,prefs(c).getString(name,""),true,false);
            if(doc.has("license_expires")&&doc.getLong("license_expires")>=doc.getLong("expires")&&!doc.optString("id").isEmpty())return doc;
        }catch(Exception ignored){}
        return null;
    }
    public static long fullExpiry(Context c){JSONObject term=licenseTerm(c);return term==null?0:term.optLong("license_expires",0);}
    public static String copyStoredKey(Context c)throws Exception{
        if(!isClient(c)||!hasCloudCode(c))throw new IOException("Нет сохранённого ключа");
        String key=unseal(prefs(c).getString("cloud_code",""));if(!key.matches("CF-[0-9a-f]{64}"))throw new IOException("Ключ недоступен");return key;
    }
    private static JSONObject current(Context c)throws Exception{
        if(hasCloudCode(c))return check(c,prefs(c).getString("cloud_lease",""),true);
        return check(c,prefs(c).getString("license",""),false);
    }
    public static boolean active(Context c){if(!isClient(c))return true;try{current(c);return true;}catch(Exception e){return false;}}
    public static String status(Context c){if(!isClient(c))return "OWNER · без лицензии";java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault());try{JSONObject o=current(c);String lease=f.format(new java.util.Date(o.getLong("expires")*1000));if(hasCloudCode(c)){if(o.has("license_expires"))return "Лицензия до "+f.format(new java.util.Date(o.getLong("license_expires")*1000))+" · автономно до "+lease;return "Автономное разрешение до "+lease;}return "Лицензия активна до "+lease;}catch(Exception e){long exp=fullExpiry(c);if(exp>0)return (exp<=System.currentTimeMillis()/1000?"Последний подтверждённый срок истёк: ":"Требуется онлайн-проверка. Последний срок: ")+f.format(new java.util.Date(exp*1000));return hasCloudCode(c)?"Требуется онлайн-проверка ключа":"Активируйте лицензию CLIENT";}}
    private static SecretKey storageKey()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        String alias="clipforge_cloud_client_v1";
        if(!store.containsAlias(alias)){
            KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());gen.generateKey();
        }
        return (SecretKey)store.getKey(alias,null);
    }
    private static String seal(String code)throws Exception{
        Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.ENCRYPT_MODE,storageKey());
        return android.util.Base64.encodeToString(x.getIV(),android.util.Base64.NO_WRAP)+":"+android.util.Base64.encodeToString(x.doFinal(code.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);
    }
    private static String unseal(String stored)throws Exception{
        String[] a=stored.split(":",-1);if(a.length!=2)throw new IOException("Введите ключ заново");
        Cipher x=Cipher.getInstance("AES/GCM/NoPadding");x.init(Cipher.DECRYPT_MODE,storageKey(),new GCMParameterSpec(128,android.util.Base64.decode(a[0],android.util.Base64.NO_WRAP)));
        return new String(x.doFinal(android.util.Base64.decode(a[1],android.util.Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    public static boolean hasCloudCode(Context c){return !prefs(c).getString("cloud_code","").isEmpty();}
    private static final class Rejected extends IOException{Rejected(){super("Ключ недоступен: проверьте срок, оплату или привязку телефона");}}
    private static String fetchLease(Context c,String code)throws Exception{
        if(!isClient(c)||!code.matches("CF-[0-9a-f]{64}"))throw new IOException("Неверный формат ключа CF-");
        String url=config(c).getString("base_url").replaceFirst("/+$","")+"/api/license/activate";
        JSONObject request=new JSONObject().put("code",code).put("machine",device(c)).put("platform","android");
        byte[] body=request.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        try{
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(10000);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json");conn.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=conn.getOutputStream()){out.write(body);}
            int status=conn.getResponseCode();
            if(status==403||status==410){
                // A Cloudflare/CDN error is not a confirmed license denial.
                boolean denied=false;
                try(InputStream in=conn.getErrorStream()){
                    String content=conn.getContentType();
                    if(content!=null&&"application/json".equalsIgnoreCase(content.split(";",2)[0].trim())&&in!=null)
                        denied="license_rejected".equals(new JSONObject(text(in,4096)).optString("error_code"));
                }catch(Exception ignored){}
                if(denied)throw new Rejected();
            }
            if(status!=200)throw new IOException("Сервис лицензий временно недоступен");
            String raw;try(InputStream in=conn.getInputStream()){raw=text(in,65536);}
            check(c,raw,true);return raw;
        }finally{conn.disconnect();}
    }
    public static synchronized void activateCloud(Context c,String input)throws Exception{
        String code=input.trim();if(code.length()!=67||!code.regionMatches(true,0,"CF-",0,3))throw new IOException("Введите ключ CF-");
        code="CF-"+code.substring(3).toLowerCase(Locale.ROOT);
        String lease=fetchLease(c,code),encrypted=seal(code);
        if(!prefs(c).edit().putString("cloud_code",encrypted).putString("cloud_lease",lease).remove("cloud_last_lease").remove("license").commit())throw new IOException("Не удалось сохранить ключ");
    }
    public static synchronized void startTrial(Context c)throws Exception{
        if(!isClient(c)||active(c))throw new IOException("Уже есть действующая лицензия");
        String url=config(c).getString("base_url").replaceFirst("/+$","")+"/api/trial/start";
        byte[] body=new JSONObject().put("product","clipforge").put("platform","android").put("machine",device(c)).toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        try{
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(8000);conn.setReadTimeout(10000);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json");conn.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=conn.getOutputStream()){out.write(body);}
            int status=conn.getResponseCode();
            if(status==409)throw new IOException("Пробный период уже использован");
            if(status!=200)throw new IOException("Пробный период недоступен");
            JSONObject data;try(InputStream in=conn.getInputStream()){data=new JSONObject(text(in,4096));}
            if(!"clipforge".equals(data.optString("product")))throw new IOException("Неверный ответ сервера");
            activateCloud(c,data.getString("code"));
        }finally{conn.disconnect();}
    }
    public static synchronized void refreshCloud(Context c)throws Exception{
        if(!hasCloudCode(c))throw new IOException("Введите ключ CF-");
        String code=unseal(prefs(c).getString("cloud_code",""));
        try{String lease=fetchLease(c,code);if(!prefs(c).edit().putString("cloud_lease",lease).remove("cloud_last_lease").commit())throw new IOException("Не удалось сохранить разрешение");}
        catch(Rejected e){String old=prefs(c).getString("cloud_lease","");SharedPreferences.Editor edit=prefs(c).edit().remove("cloud_lease");if(!old.isEmpty())edit.putString("cloud_last_lease",old);edit.commit();throw e;}
    }
    public static void require(Context c)throws IOException{if(!active(c))throw new IOException(status(c));}
    public static void activate(Context c,InputStream in)throws Exception{
        if(!isClient(c))throw new IOException("OWNER не требует лицензии");
        String raw;try(InputStream stream=in){raw=text(stream,65536);}
        check(c,raw,false);if(!prefs(c).edit().putString("license",raw).remove("cloud_code").remove("cloud_lease").remove("cloud_last_lease").commit())throw new IOException("Не удалось сохранить лицензию");
    }
    /** Only run off the UI thread. Reject accidental connections from CLIENT to OWNER. */
    public static void requireServer(Context c,String base)throws IOException{
        if(!isClient(c))return;require(c);
        HttpURLConnection conn=null;
        try{
            conn=(HttpURLConnection)new URL(base.replaceFirst("/+$","")+"/api/edition").openConnection();
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(5000);conn.setReadTimeout(5000);
            if(conn.getResponseCode()!=200)throw new IOException("Сервер не поддерживает редакции 6.1");
            JSONObject info;try(InputStream in=conn.getInputStream()){info=new JSONObject(text(in,16384));}
            if(!"CLIENT".equals(info.optString("edition")))throw new IOException("Подключите CLIENT на ПК или сайте (не OWNER)");
            if(!info.optBoolean("licensed"))throw new IOException("Активируйте лицензию на ПК/сайте CLIENT");
        }catch(IOException e){throw e;}catch(Exception e){throw new IOException("Не удалось проверить редакцию сервера",e);}
        finally{if(conn!=null)conn.disconnect();}
    }
}
