package com.clipforge.mobile;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.*;
import com.tharunbirla.librecuts.ClientLicense;
import java.util.concurrent.atomic.AtomicBoolean;

final class LicenseScreen {
    static final int PICK=8911;
    private static final AtomicBoolean busy=new AtomicBoolean(false);
    private static long lastAttempt=0;
    private static java.lang.ref.WeakReference<TextView> currentStatus=new java.lang.ref.WeakReference<>(null);
    static boolean isVisible(MainActivity a){TextView v=currentStatus.get();return v!=null&&v.isAttachedToWindow()&&v.getContext()==a;}
    static boolean allow(MainActivity a){if(ClientLicense.active(a))return true;show(a);return false;}
    private static void open(MainActivity a){if(a.prefs.getString("work_mode","").isEmpty())a.localStudio().choose();else a.home();}
    static void show(MainActivity a){
        if(!ClientLicense.isClient(a)){a.settings();return;}
        a.suspendMainPreview();if(a.studio!=null&&a.studio.isOpen())a.studio.detach();a.toolOpen=false;a.nativeSettingsPage=false;
        LinearLayout page=a.column();a.pad(page,16);page.setBackgroundColor(a.color(a.tone(0)));ScrollView sc=new ScrollView(a);sc.addView(page);a.setContentView(sc);
        LocalUi.button(a,page,"‹ Назад",LocalUi.SECONDARY,()->{if(ClientLicense.active(a))a.settings();else a.finish();});
        a.add(page,a.label("ClipForge CLIENT",24,"#f0effa"),14);
        LinearLayout card=LocalUi.card(a,page,"Лицензия");
        a.add(card,a.label("Один ключ · 1 ПК + 1 телефон",15,a.tone(3)),10);
        TextView status=a.label(ClientLicense.status(a),15,a.tone(3));a.add(card,status,10);currentStatus=new java.lang.ref.WeakReference<>(status);
        long expiry=ClientLicense.fullExpiry(a);
        if(expiry>0){long days=Math.max(0,(expiry-System.currentTimeMillis()/1000+86399)/86400);a.add(card,a.label(days==0?"Последний срок истёк":(ClientLicense.active(a)?"Осталось дней: ":"По последней проверке осталось дней: ")+days,16,days<=7?"#e5a73c":a.tone(3)),10);}
        if(ClientLicense.cloudConfigured(a)){
            EditText code=LocalUi.field(a,card,"Ключ CLIENT","");
            code.setSingleLine(true);code.setHint("CF-…");code.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            LocalUi.button(a,card,"Активировать ключ",LocalUi.PRIMARY,()->run(a,status,code.getText().toString(),false));
            if(!ClientLicense.active(a))LocalUi.button(a,card,"Начать пробный период",LocalUi.PRIMARY,()->new android.app.AlertDialog.Builder(a).setTitle("Пробный период").setMessage("Начать бесплатный период сейчас? Один раз на устройство.").setNegativeButton("Отмена",null).setPositiveButton("Начать",(dialog,which)->run(a,status,"__trial__",false)).show());
            if(ClientLicense.hasCloudCode(a)){
                LocalUi.button(a,card,"Проверить лицензию",LocalUi.SECONDARY,()->run(a,status,null,false));
                LocalUi.button(a,card,"Копировать сохранённый ключ",LocalUi.SECONDARY,()->new android.app.AlertDialog.Builder(a).setTitle("Личный ключ CLIENT").setMessage("Копировать ключ в буфер обмена? Не передавайте его другим.").setNegativeButton("Отмена",null).setPositiveButton("Копировать",(dlg,i)->{
                    try{ClipData clip=ClipData.newPlainText("ClipForge CLIENT",ClientLicense.copyStoredKey(a));if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(clip);a.toast("Ключ скопирован");}catch(Exception e){a.toast("Не удалось скопировать ключ");}
                }).show());
            }
            String renew=ClientLicense.renewUrl(a);
            if(!renew.isEmpty())LocalUi.button(a,card,"Продлить лицензию",LocalUi.PRIMARY,()->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(renew)));}catch(Exception e){a.toast("Откройте магазин в браузере");}});
            if(!LicenseReminder.canNotify(a))LocalUi.button(a,card,"Разрешить уведомления о лицензии",LocalUi.SECONDARY,()->{
                if(android.os.Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},643);
                else a.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,a.getPackageName()));
            });
            String link=ClientLicense.buyUrl(a);
            if(!link.isEmpty())LocalUi.button(a,card,"Получить лицензию",LocalUi.SECONDARY,()->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(Exception ex){a.toast("Откройте магазин в браузере");}});
        }else a.add(card,a.label("Облачная активация ещё не настроена в сборке.",13,"#b7bac9"),8);
        a.add(page,a.label("После проверки разрешение действует до 24 часов без интернета. Наличие ПК для локального монтажа не требуется.",13,"#b7bac9"),12);
        LocalUi.button(a,page,"Обновление приложения",LocalUi.SECONDARY,()->a.newUpdaterSettings());LocalUi.button(a,page,"Инструкция по приложению",LocalUi.SECONDARY,()->AppGuide.show(a));
        if(ClientLicense.active(a))LocalUi.button(a,page,"Продолжить",LocalUi.PRIMARY,()->open(a));
        LinearLayout legacy=LocalUi.card(a,page,"Старая лицензия JSON");
        try{String device=ClientLicense.device(a);a.add(legacy,a.label("Код телефона",13,"#b7bac9"),6);TextView v=a.label(device,15,"#f0effa");v.setTextIsSelectable(true);a.add(legacy,v,10);
            LocalUi.button(a,legacy,"Копировать код устройства",LocalUi.SECONDARY,()->{((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("ClipForge",device));a.toast("Код скопирован");});
        }catch(Exception ex){a.toast("Код устройства недоступен");}
        LocalUi.button(a,legacy,"Импорт старой лицензии",LocalUi.SECONDARY,()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);a.startActivityForResult(i,PICK);});
    }
    private static void run(MainActivity a,TextView label,String code,boolean automatic){
        if(!busy.compareAndSet(false,true)){if(!automatic)a.toast("Проверка уже выполняется");return;}
        lastAttempt=android.os.SystemClock.elapsedRealtime();
        if(label!=null)label.setText("Проверка…");
        Context context=a.getApplicationContext();
        new Thread(()->{
            String error=null;
            try{if("__trial__".equals(code))ClientLicense.startTrial(context);else if(code==null)ClientLicense.refreshCloud(context);else ClientLicense.activateCloud(context,code);}
            catch(Exception e){error=e instanceof java.io.IOException&&e.getMessage()!=null?e.getMessage():"Не удалось проверить ключ";}
            final String issue=error;
            LicenseReminder.reschedule(context);
            new Handler(Looper.getMainLooper()).post(()->{
                busy.set(false);
                if(a.isFinishing()||a.isDestroyed())return;
                LicenseReminder.foreground(a);
                if(label!=null&&label.isAttachedToWindow()){
                    if(issue==null){a.toast("Лицензия активна");show(a);}else{label.setText("Не удалось проверить: "+issue);}
                }else if(automatic){TextView visible=currentStatus.get();if(visible!=null&&visible.isAttachedToWindow()&&visible.getContext()==a){visible.setText(ClientLicense.status(a));if(issue==null&&ClientLicense.active(a))a.toast("Лицензия проверена. Нажмите «Назад» для продолжения.");}}
                else if(!automatic&&issue!=null)a.toast("Не удалось проверить ключ");
            });
        },"cf-license").start();
    }
    static void refreshAutomatic(MainActivity a){
        if(!ClientLicense.isClient(a)||!ClientLicense.hasCloudCode(a)||!ClientLicense.cloudConfigured(a))return;
        LicenseReminder.foreground(a);
        long now=android.os.SystemClock.elapsedRealtime();
        if(lastAttempt==0||now-lastAttempt>=300000)run(a,null,null,true);
    }
    static boolean result(MainActivity a,int request,int code,Intent data){
        if(request!=PICK)return false;
        if(code==Activity.RESULT_OK&&data!=null&&data.getData()!=null){
            try{ClientLicense.activate(a,a.getContentResolver().openInputStream(data.getData()));a.toast("Лицензия активирована");}catch(Exception e){a.toast("Лицензия не принята");}
        }
        show(a);return true;
    }
}
