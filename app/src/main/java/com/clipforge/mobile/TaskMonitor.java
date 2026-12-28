package com.clipforge.mobile;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** Opt-in foreground polling, with a persistent server-side event cursor. */
public final class TaskMonitor extends Service {
    static final String LOCAL_EXPORT="com.clipforge.mobile.LOCAL_EXPORT",LOCAL_CANCEL="com.clipforge.mobile.LOCAL_CANCEL",LOCAL_CHANNEL="cf_local_export_v1";
    static final String CHANNEL="cf_tasks_v2", MONITOR="cf_monitor_v2", STOP="com.clipforge.mobile.STOP_MONITOR";
    static volatile boolean running=false;
    static volatile String status="Мониторинг выключен";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile int generation=0;
    private String base="";
    private NotificationManager nm;
    private SharedPreferences settings, cursor;
    private final Runnable poll=this::poll;
    private boolean localForeground=false;
    private final java.util.HashSet<String> localWatched=new java.util.HashSet<>();
    private final Runnable localPoll=this::pollLocal;
    private android.os.PowerManager.WakeLock localWake;

    @Override public void onCreate(){CfLanguage.init(this);
        super.onCreate();
        settings=getSharedPreferences("settings",0);
        cursor=getSharedPreferences("cf_task_cursor",0);
        nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Задачи ClipForge",NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(MONITOR,"Связь с ПК",NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(LOCAL_CHANNEL,"Локальный экспорт",NotificationManager.IMPORTANCE_LOW));
    }
    static String validate(String input)throws Exception {
        URI u=new URI(input);String h=u.getHost(),scheme=u.getScheme();
        if(h==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!("http".equals(scheme)||"https".equals(scheme)))throw new IOException("Некорректный адрес");
        if("http".equals(scheme)){
            if(!h.matches("[0-9.]+"))throw new IOException("Для HTTP нужен частный IPv4");
            String[] a=h.split("\\.");if(a.length!=4)throw new IOException("IPv4");
            int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(a[i]);if(n[i]<0||n[i]>255)throw new IOException("IPv4");}
            if(!(n[0]==10||n[0]==192&&n[1]==168||n[0]==172&&n[1]>=16&&n[1]<=31||n[0]==100&&n[1]>=64&&n[1]<=127))throw new IOException("Публичный HTTP запрещён");
        }
        return scheme+"://"+u.getRawAuthority();
    }
    private PendingIntent open(boolean history){
        Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(history?"cf_open_notifications":"cf_open_exports",true);
        return PendingIntent.getActivity(this,history?33:31,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification ongoing(){
        PendingIntent stop=PendingIntent.getService(this,32,new Intent(this,TaskMonitor.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,MONITOR).setSmallIcon(android.R.drawable.stat_notify_sync_noanim).setContentTitle(CfLanguage.tr("ClipForge · уведомления"))
            .setContentText(status).setColor(0xffb2a0ff).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open(true))
            .addAction(new Notification.Action.Builder(null,"Остановить",stop).build()).build();
    }
    private Notification localNotification(String body,int progress){
        PendingIntent stop=PendingIntent.getService(this,73,new Intent(this,TaskMonitor.class).setAction(LOCAL_CANCEL),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,LOCAL_CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("ClipForge · локальный экспорт").setContentText(body).setProgress(100,progress,false).setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open(false)).addAction(new Notification.Action.Builder(null,"Остановить",stop).build()).build();
    }
    private void pollLocal(){
        if(!localForeground)return;
        LocalWorkspace.Engine engine=LocalWorkspace.Engine.get(this);LocalWorkspace.Job active=null;int queued=0;
        for(LocalWorkspace.Job job:engine.snapshot()){
            if("running".equals(job.state))active=job;if("queued".equals(job.state))queued++;
            if(!job.pending()&&localWatched.remove(job.id)){
                boolean ok="done".equals(job.state);
                if(nm.areNotificationsEnabled()&&settings.getBoolean(ok?"notify_done":"notify_error",true)){
                    nm.notify("cf-local-"+job.id,813,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(ok?"Видео готово":"Локальная обработка завершена").setContentText(job.name+" · "+job.message).setContentIntent(open(false)).setAutoCancel(true).build());
                }
            }
        }
        if(!engine.busy()){localForeground=false;stopSelf();return;}
        String msg=active==null?"В очереди: "+queued:active.name+" · "+active.progress+"% · В очереди: "+queued;
        nm.notify(811,localNotification(msg,active==null?0:active.progress));handler.postDelayed(localPoll,1200);
    }
    private void releaseLocalWake(){if(localWake!=null){try{if(localWake.isHeld())localWake.release();}catch(Exception ignored){}localWake=null;}}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&LOCAL_CANCEL.equals(intent.getAction())){LocalWorkspace.Engine.get(this).cancelAll();return START_NOT_STICKY;}
        if(intent!=null&&LOCAL_EXPORT.equals(intent.getAction())&&"local".equals(settings.getString("work_mode",""))){
            generation++;running=false;handler.removeCallbacks(poll);handler.removeCallbacks(localPoll);localForeground=true;
            java.util.ArrayList<String> ids=intent.getStringArrayListExtra("local_ids");if(ids!=null)localWatched.addAll(ids);
            try{startForeground(811,localNotification("Подготовка…",0));
                if(localWake==null&&checkSelfPermission(android.Manifest.permission.WAKE_LOCK)==android.content.pm.PackageManager.PERMISSION_GRANTED){
                    android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);localWake=pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,"ClipForge:LocalExport");localWake.setReferenceCounted(false);localWake.acquire(6*60*60*1000L);
                }
                handler.post(localPoll);
            }catch(Exception e){localForeground=false;releaseLocalWake();stopSelf();}
            return START_NOT_STICKY;
        }
        if("local".equals(settings.getString("work_mode",""))||intent==null||STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        try{
            String next=validate(settings.getString("url",""));
            if(running&&next.equals(base))return START_NOT_STICKY;
            base=next;generation++;handler.removeCallbacks(poll);running=true;status="Подключение к ПК…";
            startForeground(811,ongoing());handler.post(poll);
        }catch(Exception e){running=false;status="Не удалось запустить мониторинг";stopSelf();}
        return START_NOT_STICKY;
    }
    private boolean allowed(JSONObject e){
        if("youtube".equals(e.optString("scope"))&&!settings.getBoolean("notify_youtube",true))return false;
        String kind=e.optString("kind");
        return ("done".equals(kind)||"error".equals(kind)||"queue".equals(kind))&&settings.getBoolean("notify_"+kind,true);
    }
    private void event(String journal,JSONObject e){
        String title=e.optString("title","ClipForge"),body=e.optString("body","");
        nm.notify("cf-"+journal,(int)e.optLong("id"),new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body)).setColor(0xffb2a0ff)
            .setContentIntent(open(false)).setAutoCancel(true).build());
    }
    static JSONObject read(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(3500);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        try{int code=c.getResponseCode();if(code==404)throw new IOException("Обновите ClipForge на ПК до 4.8.2");
            if(code!=200)throw new IOException("Нет связи с ПК");
            try(InputStream in=c.getInputStream()){return new JSONObject(PowerScreen.read(in,512*1024));}
        }finally{c.disconnect();}
    }
    private void poll(){
        if(!running||worker.isShutdown())return;
        final int g=generation;final String address=base, prefix=base+"|";
        worker.execute(()->{
            String message="ПК онлайн · ожидание событий";boolean more=false;
            try{
                com.tharunbirla.librecuts.ClientLicense.requireServer(this,address);
                String journal=cursor.getString(prefix+"journal","");long after=cursor.getLong(prefix+"after",0);
                JSONObject data=read(address+"/api/mobile/events?journal="+URLEncoder.encode(journal,"UTF-8")+"&after="+after);
                String id=data.getString("journal");long next=data.getLong("cursor");
                JSONArray events=data.getJSONArray("events");
                if(g!=generation||!running)return;
                if(nm.areNotificationsEnabled()){
                    for(int i=0;i<events.length();i++){
                        if(g!=generation||!running)return;
                        JSONObject e=events.getJSONObject(i);if(allowed(e))event(id,e);
                    }
                    // Persist after delivery; repeated IDs replace earlier notifications.
                    cursor.edit().putString(prefix+"journal",id).putLong(prefix+"after",next).commit();
                    more=data.optBoolean("more");
                }else message="Разрешите уведомления в Android";
                if(data.optLong("lost",0)>0)message="ПК онлайн · часть старых событий недоступна";
            }catch(Exception e){message=e.getMessage()!=null&&e.getMessage().startsWith("Обновите")?e.getMessage():"ПК недоступен · повторное подключение";}
            final String m=message;final boolean again=more;
            handler.post(()->{if(g!=generation||!running)return;if(!m.equals(status)){status=m;nm.notify(811,ongoing());}handler.postDelayed(poll,again?250:5000);});
        });
    }
    @Override public void onDestroy(){generation++;running=false;localForeground=false;releaseLocalWake();status="Мониторинг выключен";handler.removeCallbacksAndMessages(null);worker.shutdownNow();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
