package com.clipforge.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.*;
import android.view.View;
import com.tharunbirla.librecuts.StorageFolders;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.WeakHashMap;
import org.json.JSONObject;

final class FolderScreen {
    private static final int BASE=8841;
    private static final String[] KINDS={"exports","downloads","projects"};
    private static final String[] TITLES={"Экспорт видео","Скачивание с ПК","Резервные копии проектов"};
    private static final String[] DEFAULTS={"Movies/ClipForge (или внутри приложения)","Downloads","Выберите папку для копий"};
    private static final WeakHashMap<MainActivity,Runnable> RETURNS=new WeakHashMap<>();
    static void show(MainActivity a,Runnable back){
        RETURNS.put(a,back);
        LinearLayout page=a.column();a.pad(page,16);page.setBackgroundColor(a.color(a.tone(0)));
        ScrollView scroll=new ScrollView(a);scroll.addView(page);a.setContentView(scroll);
        LocalUi.button(a,page,"‹ Настройки",LocalUi.SECONDARY,()->{RETURNS.remove(a);back.run();});
        a.add(page,a.label("Папки телефона",23,"#f0effa"),16);
        a.add(page,a.label("Выбор папки действует для новых задач. Сохранённые видео не перемещаются.",13,"#b7bac9"),8);
        for(int i=0;i<KINDS.length;i++){
            final int index=i;String kind=KINDS[i];
            LinearLayout card=LocalUi.card(a,page,TITLES[i]);
            String value=StorageFolders.get(a,kind);
            a.add(card,a.label(value.isEmpty()?DEFAULTS[i]:StorageFolders.label(a,kind),14,"#b7bac9"),8);
            LocalUi.button(a,card,"Выбрать папку",LocalUi.PRIMARY,()->{
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                try{a.startActivityForResult(pick,BASE+index);}catch(Exception e){a.toast(e.getMessage());}
            });
            if(!value.isEmpty())LocalUi.button(a,card,"По умолчанию",LocalUi.SECONDARY,()->new AlertDialog.Builder(a)
                .setTitle("Сбросить папку?").setMessage("Ранее сохранённые файлы и уже принятые задачи не изменятся.")
                .setNegativeButton("Отмена",null).setPositiveButton("Сбросить",(d,w)->{try{StorageFolders.set(a,kind,null,0);show(a,back);}catch(Exception e){a.toast(e.getMessage());}}).show());
        }
        a.add(page,a.label("Папки на компьютере настраиваются на самом ПК в настройках ClipForge.",13,"#b7bac9"),12);
    }
    static boolean result(MainActivity a,int request,int code,Intent data){
        if(request<BASE||request>=BASE+KINDS.length)return false;
        if(code==Activity.RESULT_OK&&data!=null&&data.getData()!=null){
            try{StorageFolders.set(a,KINDS[request-BASE],data.getData(),data.getFlags());a.toast("Папка сохранена");}
            catch(Exception e){a.toast("Папка не сохранена: "+e.getMessage());}
        }
        Runnable back=RETURNS.get(a);show(a,back==null?a::settings:back);return true;
    }
    static void backup(MainActivity a,JSONObject[] values){
        String tree=StorageFolders.get(a,"projects");
        if(tree.isEmpty()){a.toast("Сначала выберите папку резервных копий");return;}
        try{
            JSONObject backup=new JSONObject();backup.put("schema","clipforge-mobile-settings-1");
            backup.put("draft",new JSONObject(values[0].toString()));backup.put("projects",new JSONObject(values[1].toString()));
            byte[] content=backup.toString(2).getBytes(StandardCharsets.UTF_8);
            new Thread(()->{try(InputStream in=new ByteArrayInputStream(content)){
                StorageFolders.write(a.getApplicationContext(),tree,"ClipForge-project-settings-"+System.currentTimeMillis()+".json","application/json",in,()->{});
                a.runOnUiThread(()->a.toast("Копия настроек сохранена (без видео)"));
            }catch(Exception e){a.runOnUiThread(()->a.toast("Не удалось сохранить копию: "+e.getMessage()));}}).start();
        }catch(Exception e){a.toast(e.getMessage());}
    }
    static void download(MainActivity a,String url,String name,String tree){
        try{StorageFolders.require(a,tree);}catch(Exception e){a.toast(e.getMessage());return;}
        a.toast("Скачивание в выбранную папку. Оставьте приложение открытым.");
        new Thread(()->{
            HttpURLConnection connection=null;File tmp=null;
            try{
                connection=(HttpURLConnection)new URL(url).openConnection();
                connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(15000);connection.setReadTimeout(30000);
                if(connection.getResponseCode()!=200)throw new IOException("HTTP "+connection.getResponseCode());
                long expected=connection.getContentLengthLong();
                if(expected<=0||expected>50L*1024*1024*1024)throw new IOException("Некорректный размер видео");
                if(a.getCacheDir().getUsableSpace()<expected+8L*1024*1024)throw new IOException("Недостаточно места для временной копии");
                tmp=File.createTempFile("cf-download-",".mp4",a.getCacheDir());
                try(InputStream in=connection.getInputStream();OutputStream out=new FileOutputStream(tmp)){
                    byte[] b=new byte[65536];long total=0;int n;
                    while((n=in.read(b))!=-1){total+=n;if(total>expected)throw new IOException("Размер видео изменился");out.write(b,0,n);}
                    if(total!=expected)throw new IOException("Скачивание прервано");
                }
                StorageFolders.copy(a.getApplicationContext(),tree,name,"video/mp4",tmp,()->{});
                a.runOnUiThread(()->a.toast("Видео сохранено в выбранной папке"));
            }catch(Exception e){a.runOnUiThread(()->a.toast("Не удалось скачать: "+e.getMessage()));}
            finally{if(connection!=null)connection.disconnect();if(tmp!=null)tmp.delete();}
        }).start();
    }
}
