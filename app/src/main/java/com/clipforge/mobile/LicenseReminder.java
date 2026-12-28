package com.clipforge.mobile;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import com.tharunbirla.librecuts.ClientLicense;
import org.json.JSONObject;

/** Inexact, battery-friendly reminders based on the last verified, signed term.
 * Never uses cached display metadata to admit an export or other licensed job. */
public final class LicenseReminder extends BroadcastReceiver {
    private static final String CHANNEL="cf_license_reminders_v1";
    private static final int REQUEST=6421,NOTICE=6422;
    private static final long DAY=86400000L;
    static boolean canNotify(Context c){
        NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        return manager!=null&&manager.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||
            c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED);
    }
    private static PendingIntent alarm(Context c){
        return PendingIntent.getBroadcast(c,REQUEST,new Intent(c,LicenseReminder.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void reschedule(Context c){
        try{
            AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            if(manager==null)return;
            PendingIntent pending=alarm(c);manager.cancel(pending);
            JSONObject term=ClientLicense.licenseTerm(c);if(term==null)return;
            long expiry=term.optLong("license_expires",0)*1000L,now=System.currentTimeMillis();
            for(int days:new int[]{7,3,1,0}){
                long when=expiry-days*DAY;
                if(when>now){manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pending);break;}
            }
        }catch(Exception ignored){}
    }
    private static int tier(long remaining){return remaining<=0?0:remaining<=DAY?1:remaining<=3*DAY?3:remaining<=7*DAY?7:-1;}
    private static synchronized void evaluate(Context c,MainActivity visible){
        if(!ClientLicense.isClient(c))return;
        JSONObject term=ClientLicense.licenseTerm(c);
        if(term==null){reschedule(c);return;}
        long expiry=term.optLong("license_expires",0)*1000L,remaining=expiry-System.currentTimeMillis();
        int stage=tier(remaining);long days=Math.max(0,(remaining+DAY-1)/DAY);
        String fingerprint=term.optString("id")+":"+expiry;
        SharedPreferences prefs=c.getSharedPreferences("cf_license_reminder",Context.MODE_PRIVATE);
        int last=fingerprint.equals(prefs.getString("term",""))?prefs.getInt("stage",8):8;
        if(stage>=0&&stage<last){
            String message=stage==0?"Последний подтверждённый срок лицензии истёк. Проверьте или продлите ключ.":"По последней проверке лицензия действует ещё "+days+" дн. Продлите её в настройках.";
            boolean sent=false;
            if(canNotify(c))try{
                NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
                manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Лицензия ClipForge",NotificationManager.IMPORTANCE_DEFAULT));
                if(manager.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE){
                    Intent intent=new Intent(c,MainActivity.class).putExtra("cf_open_license",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    PendingIntent open=PendingIntent.getActivity(c,NOTICE,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                    Notification notification=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.logo).setContentTitle("Лицензия ClipForge CLIENT").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(open).setAutoCancel(true).build();
                    manager.notify(NOTICE,notification);sent=true;
                }
            }catch(Exception ignored){}
            // If Android system notifications are blocked, remind inside the open app.
            if(!sent&&visible!=null&&!visible.isFinishing()&&!visible.isDestroyed()){visible.toast(message);sent=true;}
            if(sent)prefs.edit().putString("term",fingerprint).putInt("stage",stage).apply();
        }
        reschedule(c);
    }
    static void foreground(MainActivity a){evaluate(a,a);}
    @Override public void onReceive(Context c,Intent i){evaluate(c,null);}
}
