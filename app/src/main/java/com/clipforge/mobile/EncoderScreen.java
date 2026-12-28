package com.clipforge.mobile;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashSet;
import java.util.Set;

/** Read-only PC diagnostics and Android codec inventory. No remote probe/configuration. */
final class EncoderScreen {
    private static final String[] BACKENDS={"NVIDIA NVENC","Intel Quick Sync","AMD AMF","CPU"};
    private static final String[][] CODECS={
        {"h264_nvenc","hevc_nvenc"},{"h264_qsv","hevc_qsv"},
        {"h264_amf","hevc_amf"},{"libx264","libx265"}
    };
    private final MainActivity a;
    private final boolean local;
    private final LinearLayout page, results;
    private final Button refresh;
    private final TextView status;
    private EncoderScreen(MainActivity activity,boolean phone) {
        a=activity;local=phone;
        page=a.detailPage(local?"Кодировщики телефона":"Кодировщики ПК","‹ Настройки",a::settings);
        status=a.label("",13,LocalUi.MUTED);a.add(page,status,8);
        results=a.column();a.add(page,results,8);
        refresh=LocalUi.button(a,page,"Обновить сведения",LocalUi.SECONDARY,this::load);
        a.add(page,LocalUi.muted(a,local?
            "Локальный экспорт сейчас использует FFmpeg H.264 (CPU). Список MediaCodec показывает возможности устройства, а не результат теста экспорта.":
            "Результаты проверки получены с ПК. Запуск теста, смена кодировщика и очистка кеша выполняются в настройках сайта на ПК."),8);
        load();
    }
    static void remote(MainActivity a){new EncoderScreen(a,false);}
    static void local(MainActivity a){new EncoderScreen(a,true);}
    private void load(){
        refresh.setEnabled(false);status.setText(CfLanguage.tr("Получение сведений…"));
        new Thread(()->{
            if(local){
                try {
                    MediaCodecInfo[] infos=new MediaCodecList(MediaCodecList.ALL_CODECS).getCodecInfos();
                    String[][] values={inventory(infos,"video/avc"),inventory(infos,"video/hevc")};
                    post(()->showLocal(values));
                } catch(Exception e){post(()->error("Не удалось получить список MediaCodec"));}
            } else {
                try {
                    JSONObject data=a.getJson("/api/mobile/encoding",65536,20000);
                    post(()->showRemote(data));
                }catch(Exception e){
                    String version="";
                    try{version=a.getJson("/api/edition").optString("version","");}catch(Exception ignored){}
                    final String current=version;
                    post(()->error(current.isEmpty()?"Нет связи с ПК":"Сведения недоступны. Обновите сайт до 6.2.3 или проверьте соединение."));
                }
            }
        },"ClipForgeEncoderStatus").start();
    }
    private void post(Runnable task){
        a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed()||!page.isAttachedToWindow())return;refresh.setEnabled(true);task.run();});
    }
    private void error(String message){
        results.removeAllViews();status.setText(CfLanguage.tr(message));
    }
    private static JSONObject find(JSONArray rows,String name){
        if(rows!=null)for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row!=null&&name.equals(row.optString("name")))return row;
        }
        return new JSONObject();
    }
    static String state(String value){
        switch(value){
            case "working":return "Работает";
            case "failed":return "Ошибка проверки";
            case "not_present":return "Оборудование отсутствует";
            case "not_listed":return "Не поддерживается FFmpeg";
            case "ffmpeg_missing":return "FFmpeg не найден";
            case "untested":return "Не проверено";
            default:return "Нет сведений";
        }
    }
    private void showRemote(JSONObject data){
        results.removeAllViews();
        String pref=data.optString("encoder","auto");
        switch(pref){case "nvenc":pref=BACKENDS[0];break;case "qsv":pref=BACKENDS[1];break;case "amf":pref=BACKENDS[2];break;case "cpu":pref=BACKENDS[3];break;default:pref=CfLanguage.tr("Автоматически");}
        status.setText(CfLanguage.tr("Сайт ПК:")+" "+data.optString("version","—")+" · "+CfLanguage.tr("Кодировщик:")+" "+pref);
        JSONArray rows=data.optJSONArray("encoders");
        for(int i=0;i<BACKENDS.length;i++){
            LinearLayout card=LocalUi.card(a,results,BACKENDS[i]);
            for(int j=0;j<2;j++){
                JSONObject row=find(rows,CODECS[i][j]);String state=row.optString("status");
                String line=(j==0?"H.264: ":"HEVC: ")+CfLanguage.tr(state(state));
                if("working".equals(state)&&"probe".equals(row.optString("source"))&&row.optLong("elapsed_ms",-1)>=0)
                    line+=" · "+String.format(java.util.Locale.getDefault(),"%.2f",row.optLong("elapsed_ms")/1000d)+" "+CfLanguage.tr("сек");
                if("timeout".equals(row.optString("reason"))&&"failed".equals(state))line+=" · "+CfLanguage.tr("Тайм-аут");
                a.add(card,a.label(line,14,"working".equals(state)?a.tone(3):LocalUi.MUTED),5);
            }
        }
    }
    private static String[] inventory(MediaCodecInfo[] infos,String mime){
        Set<String> names=new LinkedHashSet<>();
        for(MediaCodecInfo info:infos){
            if(!info.isEncoder())continue;
            if(Build.VERSION.SDK_INT>=29&&info.isAlias())continue;
            boolean supports=false;
            for(String type:info.getSupportedTypes())if(mime.equalsIgnoreCase(type)){supports=true;break;}
            if(!supports)continue;
            String kind="Не определено";
            if(Build.VERSION.SDK_INT>=29){
                if(info.isHardwareAccelerated())kind="Аппаратный";
                else if(info.isSoftwareOnly())kind="Программный";
            }
            names.add(info.getName()+" · "+CfLanguage.tr(kind));
        }
        return names.toArray(new String[0]);
    }
    private void showLocal(String[][] codecs){
        results.removeAllViews();status.setText(CfLanguage.tr("Приложение:")+" "+LocalUi.version(a));
        for(int i=0;i<codecs.length;i++){
            LinearLayout card=LocalUi.card(a,results,i==0?"H.264 (AVC)":"HEVC (H.265)");
            if(codecs[i].length==0)a.add(card,LocalUi.muted(a,"Кодировщик не найден"),6);
            else for(String name:codecs[i])a.add(card,a.label(name,13,LocalUi.MUTED),6);
        }
    }
}
