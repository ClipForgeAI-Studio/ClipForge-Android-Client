package com.clipforge.mobile;

import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;

final class PerformancePanel {
    private final MainActivity a;
    private final LinearLayout card;
    private final TextView status;
    private final StudioCards.Icon[] checks=new StudioCards.Icon[3];
    private final LinearLayout[] options=new LinearLayout[3];
    private final String[] modes={"game","balanced","maximum"};
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=()->request(null);
    private boolean inflight=false;private int generation=0;
    private PerformancePanel(MainActivity activity,LinearLayout parent){
        a=activity;card=a.column();a.pad(card,16);card.setBackground(StudioCards.frame(a));
        a.add(card,StudioCards.heading(a,"Производительность",22),10);
        a.add(card,StudioCards.description(a,"Единый режим для ПК и телефона.",14),14);
        String[] names={"Игровой режим","Сбалансированный","Максимальная производительность"};
        String[] details={"Блокировка новых тяжёлых задач ClipForge и освобождение модели Whisper.","Ограничение нагрузки процессора и фоновый приоритет FFmpeg.","Больше потоков CPU и обычный приоритет FFmpeg."};
        String[] icons={"game","scale","zap"}, colors={StudioCards.BLUE,a.tone(3),StudioCards.GOLD};
        for(int i=0;i<3;i++){
            final String mode=modes[i];LinearLayout opt=StudioCards.row(a);a.pad(opt,14);options[i]=opt;opt.setMinimumHeight(a.dp(108));
            StudioCards.icon(a,opt,icons[i],colors[i],26,12);
            LinearLayout copy=a.column();a.add(copy,StudioCards.heading(a,names[i],17),5);
            a.add(copy,StudioCards.description(a,details[i],14),0);
            opt.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
            StudioCards.Icon check=new StudioCards.Icon(a,"check",a.tone(3));checks[i]=check;LinearLayout.LayoutParams checkLp=new LinearLayout.LayoutParams(a.dp(18),a.dp(18));checkLp.leftMargin=a.dp(8);opt.addView(check,checkLp);check.setVisibility(View.GONE);
            opt.setFocusable(true);opt.setContentDescription(names[i]+". "+details[i]);
            opt.setOnClickListener(v->request(mode));a.add(card,opt,9);
        }
        status=a.label("Проверка подключения…",13,"#9699ad");a.add(card,status,0);show(null,true);
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){handler.post(poll);}
            public void onViewDetachedFromWindow(View v){generation++;inflight=false;handler.removeCallbacks(poll);}
        });a.add(parent,card,14);
    }
    static void addTo(MainActivity a,LinearLayout parent){new PerformancePanel(a,parent);}
    private void show(JSONObject j,boolean busy){
        String active=j==null?"":j.optString("mode");boolean locked=j==null||j.optBoolean("busy")||busy;
        for(int i=0;i<3;i++){
            boolean selected=modes[i].equals(active);LinearLayout opt=options[i];GradientDrawable bg=a.bg(selected?a.tone(2):a.tone(1),14);
            if(selected)bg.setStroke(a.dp(1),a.color(a.tone(3)));opt.setBackground(bg);
            checks[i].setVisibility(selected?View.VISIBLE:View.GONE);opt.setSelected(selected);opt.setEnabled(!locked&&!selected);opt.setAlpha(locked&&!selected?.65f:1f);
        }
        if(j!=null)status.setText(CfLanguage.tr(j.optBoolean("busy")?"Задачи выполняются. Смена режима — после завершения или отмены.":active.equals("game")?"Новые задачи обработки заблокированы.":"Потоки CPU: "+j.optInt("cpu_threads")+" · фильтры: "+j.optInt("filter_threads")+" · декодер: "+j.optInt("decoder_threads")+" · одно кодирование за раз."));
    }
    private void request(String mode){
        if(inflight||!card.isAttachedToWindow())return;
        handler.removeCallbacks(poll);inflight=true;final int g=generation;
        if(mode!=null){for(LinearLayout o:options)o.setEnabled(false);status.setText(CfLanguage.tr("Применение режима…"));}
        new Thread(()->{
            JSONObject result=null;String error=null;
            try{
                String base=a.validated(a.prefs.getString("url",""));
                HttpURLConnection c=(HttpURLConnection)new URL(base+"/api/performance").openConnection();
                c.setConnectTimeout(3500);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
                try{
                    if(mode!=null){byte[] body=new JSONObject().put("mode",mode).toString().getBytes("UTF-8");c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(body.length);try(OutputStream out=c.getOutputStream()){out.write(body);}}
                    int code=c.getResponseCode();if(code==404)throw new IOException("Обновите ПК до 4.8.2");
                    try(InputStream in=code==200?c.getInputStream():c.getErrorStream()){if(in==null)throw new IOException("Нет ответа");JSONObject j=new JSONObject(PowerScreen.read(in,16384));if(code!=200)throw new IOException(j.optString("error","Ошибка "+code));result=j;}
                }finally{c.disconnect();}
            }catch(Exception e){error=e instanceof SocketTimeoutException||e instanceof ConnectException?"ПК не отвечает":e.getMessage();}
            final JSONObject j=result;final String err=error;
            handler.post(()->{if(g!=generation||!card.isAttachedToWindow()||a.isDestroyed())return;inflight=false;show(j,false);if(j==null)status.setText(CfLanguage.tr(err==null?"Нет связи с ПК":err));handler.postDelayed(poll,3500);});
        },"ClipForgePerformance").start();
    }
}
