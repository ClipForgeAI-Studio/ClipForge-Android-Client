package com.clipforge.mobile;

import android.content.SharedPreferences;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.net.URLEncoder;
import java.text.DateFormat;
import java.util.*;

/** Real server events, newest first; cached on this device for offline viewing. */
final class NotificationCenter {
    private final MainActivity a;
    private final LinearLayout panel, rows;
    private final TextView status;
    private final SharedPreferences cache;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=this::refresh;
    private boolean busy; private int generation=0;
    private String address="", shown="";
    private static final int LIMIT=100;
    static void show(MainActivity a,boolean fromSettings){new NotificationCenter(a,fromSettings);}
    private NotificationCenter(MainActivity a,boolean fromSettings){
        this.a=a;cache=a.getSharedPreferences("cf_notification_history",0);
        LinearLayout page=a.detailPage("Уведомления",fromSettings?"‹ Настройки":"‹ Главная",fromSettings?a::settings:a::home);
        LinearLayout actions=StudioCards.row(a);a.buttonInRow(actions,"Настройки",()->a.notificationSettings(fromSettings));a.buttonInRow(actions,"Обновить",this::refresh);a.add(page,actions,12);
        panel=a.column();a.pad(panel,16);panel.setBackground(StudioCards.frame(a));
        LinearLayout head=StudioCards.row(a);StudioCards.icon(a,head,"bell",a.tone(3),24,10);
        head.addView(StudioCards.heading(a,"ClipForge AI",19),new LinearLayout.LayoutParams(0,-2,1));a.add(panel,head,10);
        status=StudioCards.description(a,"Загрузка уведомлений…",12);a.add(panel,status,12);
        rows=a.column();a.add(panel,rows,0);
        a.add(page,panel,12);
        try{address=a.validated(a.prefs.getString("url",""));JSONObject saved=snapshot();render(saved.optJSONArray("events"));}catch(Exception ignored){render(null);}
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){handler.post(poll);}
            public void onViewDetachedFromWindow(View v){generation++;busy=false;handler.removeCallbacks(poll);}
        });
        if(panel.isAttachedToWindow())handler.post(poll);
    }
    private JSONObject snapshot(){try{return new JSONObject(cache.getString(address,"{}"));}catch(Exception e){return new JSONObject();}}
    private JSONObject fetch(String base,JSONObject previous)throws Exception {
        String journal=previous.optString("journal","");long cursor=previous.optLong("cursor",0);List<JSONObject> list=new ArrayList<>();
        JSONArray old=previous.optJSONArray("events");
        if(old!=null)for(int i=0;i<old.length();i++){JSONObject e=old.optJSONObject(i);if(e!=null)list.add(e);}
        // First request establishes the journal ID. Pull historical entries on the
        // same journal separately; never change TaskMonitor's notification cursor.
        for(int page=0;page<8;page++){
            JSONObject result=TaskMonitor.read(base+"/api/mobile/events?journal="+URLEncoder.encode(journal,"UTF-8")+"&after="+cursor);
            String nextJournal=result.getString("journal");
            if(result.optBoolean("baseline")||!journal.equals(nextJournal)){
                journal=nextJournal;cursor=0;list.clear();continue;
            }
            JSONArray events=result.getJSONArray("events");
            for(int i=0;i<events.length();i++){JSONObject e=events.getJSONObject(i);long id=e.getLong("id");if(id>cursor)list.add(e);}
            long next=result.getLong("cursor");if(next<cursor){cursor=0;list.clear();continue;}
            cursor=next;
            if(list.size()>LIMIT)list=new ArrayList<>(list.subList(list.size()-LIMIT,list.size()));
            if(!result.optBoolean("more"))return new JSONObject().put("journal",journal).put("cursor",cursor).put("events",new JSONArray(list));
        }
        throw new java.io.IOException("Журнал обновляется. Повторяем…");
    }
    private void refresh(){
        if(busy||!panel.isAttachedToWindow())return;
        handler.removeCallbacks(poll);busy=true;final int g=generation;final String base=address;
        if(base.isEmpty()){busy=false;status.setText(CfLanguage.tr("Проверьте адрес сервера в настройках."));return;}
        final JSONObject previous=snapshot();
        new Thread(()->{
            JSONObject result=null;String error=null;
            try{result=fetch(base,previous);}catch(Exception e){error=e.getMessage();}
            final JSONObject data=result;final String err=error;
            handler.post(()->{
                if(g!=generation||!panel.isAttachedToWindow()||a.isDestroyed())return;
                busy=false;
                if(data!=null){cache.edit().putString(base,data.toString()).apply();render(data.optJSONArray("events"));status.setText(CfLanguage.tr("ПК онлайн · последние уведомления"));}
                else{status.setText(CfLanguage.tr(err!=null&&err.startsWith("Обновите")?err:"Нет связи с ПК · сохранённые уведомления"));}
                handler.postDelayed(poll,5000);
            });
        },"ClipForgeNotificationHistory").start();
    }
    private void render(JSONArray events){
        String key=events==null?"[]":events.toString();if(key.equals(shown))return;shown=key;rows.removeAllViews();
        if(events==null||events.length()==0){a.add(rows,StudioCards.description(a,"Пока нет уведомлений. Здесь появятся готовые видео, ошибки и завершённые очереди.",14),0);return;}
        for(int i=events.length()-1;i>=0;i--){
            JSONObject e=events.optJSONObject(i);if(e==null)continue;
            String kind=e.optString("kind"),scope=e.optString("scope"),icon="check",ink=StudioCards.SUCCESS;
            if("error".equals(kind)){icon="error";ink=StudioCards.ERROR;}
            else if("queue".equals(kind)){icon="list";}
            else if("youtube".equals(scope)){icon="download";ink=a.tone(3);}
            LinearLayout item=StudioCards.row(a);a.pad(item,14);item.setMinimumHeight(a.dp(88));item.setBackground(a.bg(a.tone(1),14));
            StudioCards.icon(a,item,icon,ink,24,12);
            LinearLayout copy=a.column();
            String title=e.optString("title","ClipForge");
            String description=e.optString("body","");
            if("done".equals(kind)&&"youtube".equals(scope)){title="YouTube";description="Загрузка видео завершена"+(description.isEmpty()?"":" · "+description);}
            else if("done".equals(kind)&&"export".equals(scope)){description="Экспорт успешно завершён"+(description.isEmpty()?"":" · "+description);}
            a.add(copy,StudioCards.heading(a,title,17),5);a.add(copy,StudioCards.description(a,description,14),5);
            long time=e.optLong("time");if(time>0)a.add(copy,StudioCards.description(a,DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(time*1000)),11),0);
            item.addView(copy,new LinearLayout.LayoutParams(0,-2,1));item.setFocusable(true);item.setOnClickListener(v->a.exportCenter());a.add(rows,item,8);
        }
    }
}
