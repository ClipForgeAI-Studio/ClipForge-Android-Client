package com.clipforge.mobile;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;

final class PowerScreen {
    final MainActivity a;
    final Handler handler=new Handler(Looper.getMainLooper());
    final String defaultHost;
    boolean visible=false,inFlight=false,connected=false,pending=false,executing=false,paused=false,confirming=false;
    int generation=0;
    String host="",key="";
    TextView status,detail,countdown;
    Button off,restart,sleep,cancel;
    LinearLayout root;
    final Runnable poll=()->{if(visible&&!paused&&!confirming&&!inFlight)request("status");};
    PowerScreen(MainActivity activity){
        a=activity;
        String h="";try{h=new URI(a.prefs.getString("url","")).getHost();}catch(Exception ignored){}
        defaultHost=privateIp(h)?h:"192.168.1.100";
    }
    boolean isOpen(){return visible;}
    void close(){visible=false;generation++;inFlight=false;confirming=false;handler.removeCallbacks(poll);}
    void pause(){paused=true;handler.removeCallbacks(poll);}
    void resume(){paused=false;if(visible&&!inFlight&&!confirming&&validKey(key))request("status");}
    void back(){close();a.home();}
    static boolean privateIp(String ip){
        if(ip==null||!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;
        String[] p=ip.split("\\."); int[] n=new int[4];
        for(int i=0;i<4;i++){n[i]=Integer.parseInt(p[i]);if(n[i]>255||!p[i].equals(Integer.toString(n[i])))return false;}
        return n[0]==10||n[0]==192&&n[1]==168||n[0]==172&&n[1]>=16&&n[1]<=31;
    }
    static boolean validKey(String k){return k!=null&&k.matches("[0-9a-f]{64}");}
    File credentials(){return new File(a.getNoBackupFilesDir(),"power-pairing.json");}
    void load(){
        host=defaultHost;key="";
        try(FileInputStream in=new FileInputStream(credentials())){
            JSONObject o=new JSONObject(read(in,1024));String h=o.getString("host"),k=o.getString("key");
            if(privateIp(h)&&validKey(k)){host=h;key=k;}
        }catch(Exception ignored){}
    }
    void save(String h,String k)throws Exception{
        File file=credentials(),tmp=new File(file.getParentFile(),"power-pairing.tmp");
        try(FileOutputStream out=new FileOutputStream(tmp)){out.write(new JSONObject().put("host",h).put("key",k).toString().getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
        if(!tmp.renameTo(file)){tmp.delete();throw new IOException("Не удалось сохранить код");}
        host=h;key=k;
    }
    void show(){
        close();load();visible=true;paused=false;connected=false;pending=false;executing=false;
        a.pauseMainPreview();if(a.studio!=null&&a.studio.isOpen())a.studio.detach();
        a.selectionGeneration++;a.toolOpen=false;
        root=a.column();root.setBackgroundColor(a.color(a.tone(0)));
        ScrollView sc=new ScrollView(a);sc.setFillViewport(true);
        LinearLayout page=a.column();a.pad(page,16);sc.addView(page);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));a.setContentView(root);
        a.getWindow().setStatusBarColor(a.color(a.tone(0)));a.getWindow().setNavigationBarColor(a.color(a.tone(0)));
        a.button(page,"‹ Главная",this::back);
        TextView heading=a.label("Управление ПК",24,"#f0effa");heading.setTypeface(null,Typeface.BOLD);a.add(page,heading,12);
        LinearLayout card=a.column();a.pad(card,16);card.setBackground(a.bg(a.tone(1),16));
        status=a.label("Проверка подключения…",17,a.tone(3));status.setTypeface(null,Typeface.BOLD);a.add(card,status,8);
        detail=a.label("Локальный модуль питания · порт 8766",13,"#9699ad");a.add(card,detail,8);
        countdown=a.label("",18,"#f5b96b");countdown.setVisibility(View.GONE);a.add(card,countdown,0);
        a.add(page,card,14);
        a.button(page,"Включить компьютер",()->{a.wakeSaved();});
        off=actionButton(page,"Выключить компьютер","shutdown");
        restart=actionButton(page,"Перезагрузить компьютер","restart");
        sleep=actionButton(page,"Спящий режим","sleep");
        cancel=actionButton(page,"Отменить действие","cancel");
        a.button(page,"Подключение модуля питания",this::pair);
        PerformancePanel.addTo(a,page);
        a.button(page,"Настройки сайта и автозапуска",()->{close();a.openWebTool(9);});
        a.add(page,a.label("Выключение, перезагрузка и сон — после подтверждения и отсчёта 30 секунд. Сохрани работу и закончи стрим или экспорт.",13,"#9699ad"),0);
        root.addView(a.navigation(0));a.animate(root);
        buttons();
        if(validKey(key))request("status");else{status.setText(CfLanguage.tr("Модуль не подключён"));detail.setText(CfLanguage.tr("Установи модуль на ПК и введи код подключения."));}
    }
    Button actionButton(LinearLayout page,String label,String action){
        Button b=new Button(a);b.setText(label);b.setAllCaps(false);b.setTextColor(a.color("#f0effa"));
        b.setBackground(a.bg(a.tone(1),12));b.setMinHeight(a.dp(48));a.add(page,b,10);
        b.setOnClickListener(v->{if(action.equals("cancel")){request(action);return;}confirm(action);});return b;
    }
    void buttons(){
        if(off==null)return;
        boolean can=connected&&!inFlight&&!pending&&!executing;
        for(Button b:new Button[]{off,restart,sleep}){b.setEnabled(can);b.setAlpha(can?1f:.42f);}
        boolean canCancel=validKey(key)&&!inFlight&&pending&&!executing;
        cancel.setEnabled(canCancel);cancel.setAlpha(canCancel?1f:.42f);
    }
    void confirm(String action){
        String title=action.equals("shutdown")?"Выключить ПК?":action.equals("restart")?"Перезагрузить ПК?":"Перевести ПК в сон?";
        final int g=generation;
        confirming=true;handler.removeCallbacks(poll);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(title).setMessage(CfLanguage.tr("Действие начнётся через 30 секунд. Оно может прервать стрим, игру и экспорт. Сохрани открытые файлы.")).setNegativeButton(CfLanguage.tr("Назад"),null)
          .setPositiveButton(CfLanguage.tr("Подтвердить"),(d,w)->{if(visible&&generation==g&&connected&&!pending&&!executing&&!inFlight)request(action);}).create();
        dialog.setOnDismissListener(d->{confirming=false;if(visible&&generation==g&&!inFlight&&!paused)handler.postDelayed(poll,250);});dialog.show();
    }
    void pair(){
        LinearLayout box=a.column();a.pad(box,20);
        EditText ip=a.field(box,"IPv4 компьютера (локальная сеть)",host);
        EditText secret=a.field(box,"Код из SHOW_CODE.cmd",key);
        secret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle(CfLanguage.tr("Подключение ПК")).setView(box).setNegativeButton(CfLanguage.tr("Отмена"),null).setPositiveButton(CfLanguage.tr("Сохранить"),null).create();
        dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String h=ip.getText().toString().trim(),k=secret.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
            if(!privateIp(h)){ip.setError("Нужен частный IPv4, например 192.168.1.100");return;}
            if(!validKey(k)){secret.setError("Код должен содержать 64 шестнадцатеричных символа");return;}
            try{save(h,k);dlg.dismiss();show();}catch(Exception e){a.toast("Не удалось сохранить подключение");}
        }));dlg.show();
    }
    static String read(InputStream in,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[512];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Ответ слишком большой");out.write(b,0,n);}
        return out.toString("UTF-8");
    }
    static String sign(String secret,String text)throws Exception{
        byte[] key=new byte[32];for(int i=0;i<32;i++)key[i]=(byte)Integer.parseInt(secret.substring(i*2,i*2+2),16);
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));
        StringBuilder hex=new StringBuilder(64);for(byte b:mac.doFinal(text.getBytes(StandardCharsets.UTF_8)))hex.append(Character.forDigit((b&255)>>4,16)).append(Character.forDigit(b&15,16));
        return hex.toString();
    }
    static HttpURLConnection conn(String host,String path)throws Exception{
        if(!privateIp(host))throw new IOException("Недопустимый адрес ПК");
        HttpURLConnection c=(HttpURLConnection)new URL("http://"+host+":8766"+path).openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept","application/json");return c;
    }
    static JSONObject exchange(String host,String key,String action)throws Exception{
        if(!validKey(key))throw new IOException("Сначала введи код");
        String nonce;
        HttpURLConnection c=conn(host,"/v1/challenge");
        try{if(c.getResponseCode()!=200)throw new IOException("Модуль недоступен");try(InputStream in=c.getInputStream()){nonce=new JSONObject(read(in,1024)).getString("nonce");}}finally{c.disconnect();}
        if(!validKey(nonce))throw new IOException("Неверный ответ модуля");
        c=conn(host,"/v1/command/"+action);
        try{
            c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(0);
            c.setRequestProperty("X-CF-Nonce",nonce);c.setRequestProperty("X-CF-Signature",sign(key,"CFPOWER1\nrequest\n"+nonce+"\n"+action));
            try(OutputStream out=c.getOutputStream()){}
            int code=c.getResponseCode();if(code==403)throw new IOException("Код подключения не принят");if(code!=200)throw new IOException("Ошибка модуля: "+code);
            String body;try(InputStream in=c.getInputStream()){body=read(in,2048);}
            String sig=c.getHeaderField("X-CF-Signature");
            if(sig==null||!MessageDigest.isEqual(sig.getBytes(StandardCharsets.US_ASCII),sign(key,"CFPOWER1\nresponse\n"+nonce+"\n"+action+"\n"+body).getBytes(StandardCharsets.US_ASCII)))throw new IOException("Подлинность ответа не подтверждена");
            return new JSONObject(body);
        }finally{c.disconnect();}
    }
    void request(String action){
        if(!visible||inFlight||!validKey(key))return;
        handler.removeCallbacks(poll);inFlight=true;buttons();
        final int g=generation;final String h=host,k=key;
        new Thread(()->{
            JSONObject result=null;String error="";
            try{result=exchange(h,k,action);}catch(Exception e){error=e instanceof SocketTimeoutException?"Нет ответа от ПК":e instanceof ConnectException?"Модуль недоступен":e.getMessage();}
            final JSONObject res=result;final String message=error;
            handler.post(()->{
                if(!visible||generation!=g||a.isDestroyed())return;
                inFlight=false;
                if(res==null){
                    connected=false;status.setText(CfLanguage.tr("Связь с модулем потеряна"));status.setTextColor(a.color("#f5b96b"));
                    if(!action.equals("status")&&!action.equals("cancel"))pending=true;
                    detail.setText(CfLanguage.tr((message==null?"Нет ответа":message)+(pending?" · состояние действия неизвестно":" · проверь ПК и Wi-Fi")));
                    countdown.setVisibility(pending?View.VISIBLE:View.GONE);countdown.setText(CfLanguage.tr("Если команда была принята, попробуй отменить."));
                }else{
                    connected=true;status.setText(CfLanguage.tr("● Модуль питания онлайн"));status.setTextColor(a.color("#35d399"));
                    String p=res.optString("pending",""),last=res.optString("last","");pending=!p.isEmpty();executing=res.optBoolean("executing",false);
                    detail.setText(CfLanguage.tr(h+":8766 · "+(last.equals("failed")?"Windows отклонила действие":last.equals("expired")?"Отложенное действие просрочено и отменено":last.equals("submitted")?"Команда передана Windows":last.equals("cancelled")?"Действие отменено":"Связь подтверждена")));
                    countdown.setVisibility(pending||executing?View.VISIBLE:View.GONE);
                    countdown.setText(CfLanguage.tr(executing?"Windows выполняет команду…":(p.equals("shutdown")?"Выключение":p.equals("restart")?"Перезагрузка":"Сон")+" через "+res.optInt("remaining",0)+" сек"));
                    if(!action.equals("status")){String code=res.optString("code");a.toast(code.equals("scheduled")?"Действие запланировано на 30 секунд":code.equals("cancelled")?"Действие отменено":code.equals("already_pending")?"Действие уже запланировано":code.equals("no_pending")?"Нет отложенных действий":"Действие уже выполняется");}
                }
                buttons();if(visible&&!paused&&!confirming)handler.postDelayed(poll,pending?900:3500);
            });
        },"ClipForgePower").start();
    }
}
