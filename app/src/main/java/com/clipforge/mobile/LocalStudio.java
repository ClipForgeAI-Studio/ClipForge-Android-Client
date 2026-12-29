package com.clipforge.mobile;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.Locale;
import java.util.zip.*;
import org.json.*;
import org.vosk.Model;
import org.vosk.Recognizer;
import com.antonkarpenko.ffmpegkit.FFmpegKit;
import com.antonkarpenko.ffmpegkit.ReturnCode;

/** On-device tools. No PC URL or media transfer is used in local mode. */
final class LocalStudio {
    static final int PICK_SUBTITLE=7101, SAVE_SUBTITLE=7102, PICK_SOUND=7103, SAVE_SOUND=7104, PICK_PAUSES=7106;
    static final String[] IDS={"vosk-model-small-ru-0.22","vosk-model-ru-0.22","vosk-model-ru-0.42"};
    static final String[] TITLE={"Лёгкая","Сбалансированная","Мощная"};
    static final String[] DETAILS={"Русская речь · 45 МБ · для смартфонов","Русская речь · 1,5 ГБ · большая серверная модель (эксперимент)","Русская речь · 1,8 ГБ · большая серверная модель (эксперимент)"};
    static final long GB=1024L*1024*1024;
    final MainActivity a;
    LocalWorkspace workspace;
    LocalWorkspace workspace(){if(workspace==null)workspace=new LocalWorkspace(this);return workspace;}
    boolean processing(){return busy||workspace().engine.busy();}
    volatile boolean busy=false; volatile String message="";
    TextView status;
    File output; String outputName; boolean denoise,voice,normalize;
    LocalStudio(MainActivity activity){a=activity;}
    boolean local(){return "local".equals(a.prefs.getString("work_mode",""));}
    String mode(){return a.prefs.getString("work_mode","");}
    Runnable onResize;
    void resize(){if(onResize!=null)onResize.run();}
    LocalUi.Screen screen(String title,Runnable back,int nav){
        if(workspace!=null)workspace.stopPreview();if(a.toolOpen)a.suspendMainPreview();if(a.studio!=null&&a.studio.isOpen())a.studio.detach();if(a.power!=null)a.power.close();
        a.toolOpen=false;a.selectionGeneration++;a.nativeSettingsPage=true;a.nativeBack=back;onResize=title==null?this::home:null;
        return new LocalUi.Screen(a,title,back,local()?nav:-1);
    }
    LinearLayout page(String title,Runnable back){return screen(title,back,-1).content;}
    void choose(){if(!LicenseScreen.allow(a))return;
        LinearLayout l=page("Режим работы",mode().isEmpty()?null:()->a.home());
        CheckBox remember=new CheckBox(a);remember.setText(CfLanguage.tr("Запоминать выбранный режим"));remember.setTextColor(a.color("#f0effa"));remember.setChecked(a.prefs.getBoolean("remember_mode",true));
        modeCard(l,"Работа на телефоне","Монтаж, обработка и сохранение видео непосредственно на устройстве. Компьютер не требуется.","Локальный режим","#32d39a",true,()->select("local",remember.isChecked()));
        modeCard(l,"Работа через ПК","Удалённый монтаж с использованием мощности компьютера и его видеокарты.","Режим ПК","#b2a0ff",false,()->select("pc",remember.isChecked()));
        a.add(l,remember,12);a.add(l,a.label("Режим можно изменить в настройках.",13,"#9699ad"),0);
    }
    void modeCard(LinearLayout l,String title,String text,String action,String accent,boolean phone,Runnable run){
        LinearLayout card=a.column();a.pad(card,15);card.setBackground(a.bg(a.tone(1),16));
        View icon=new View(a){protected void onDraw(android.graphics.Canvas c){super.onDraw(c);android.graphics.Paint p=new android.graphics.Paint(3);p.setColor(a.color(accent));p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(a.dp(2));float w=getWidth(),h=getHeight();if(phone){c.drawRoundRect(w*.30f,h*.10f,w*.70f,h*.90f,a.dp(3),a.dp(3),p);c.drawCircle(w*.5f,h*.77f,a.dp(1),p);}else{c.drawRoundRect(w*.12f,h*.14f,w*.88f,h*.72f,a.dp(3),a.dp(3),p);c.drawLine(w*.5f,h*.72f,w*.5f,h*.88f,p);c.drawLine(w*.34f,h*.88f,w*.66f,h*.88f,p);}}};
        card.addView(icon,new LinearLayout.LayoutParams(a.dp(33),a.dp(33)));
        TextView t=a.label(title,17,"#f0effa");t.setTypeface(null,1);a.add(card,t,8);a.add(card,a.label(text,14,"#b7bac9"),12);
        Button b=new Button(a);b.setAllCaps(false);b.setText(CfLanguage.tr(action));b.setTextColor(a.color("#101116"));b.setBackground(a.bg(accent,10));b.setMinHeight(a.dp(46));b.setOnClickListener(v->run.run());a.add(card,b,0);a.add(l,card,12);
    }
    void select(String mode,boolean remember){
        if(processing()){a.toast("Дождитесь окончания локальной обработки");return;}
        a.prefs.edit().putString("work_mode",mode).putBoolean("remember_mode",remember).apply();
        if("local".equals(mode)){a.stopService(new Intent(a,TaskMonitor.class));a.suspendMainPreview();}
        a.home();
    }
    void home(){
        LocalUi.Screen screen=screen(null,()->a.finish(),0);LinearLayout l=screen.content;
        a.add(l,LocalUi.brandHeader(a,"Мобильная студия · "+LocalUi.version(a),this::settings,()->workspace().exports()),14);
        a.add(l,LocalUi.hero(a,()->{if(!LicenseScreen.allow(a))return;workspace().open(0);workspace().pick(LocalWorkspace.SOURCE);},()->workspace().open(5)),14);
        LinearLayout c=LocalUi.card(a,l,null);LinearLayout statusRow=LocalUi.row(a);
        TextView status=a.label("● Локальный режим",14,a.tone(3));statusRow.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        Button mode=LocalUi.action(a,"Сменить",LocalUi.FIELD,this::choose);mode.setTextSize(12);statusRow.addView(mode,new LinearLayout.LayoutParams(-2,-2));a.add(c,statusRow,8);
        ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();a.getSystemService(ActivityManager.class).getMemoryInfo(memory);
        LinearLayout metrics=LocalUi.row(a);String[] labels={"RAM свободно","Хранилище свободно"};
        long[] free={memory.availMem,a.getFilesDir().getUsableSpace()},total={memory.totalMem,a.getFilesDir().getTotalSpace()};
        for(int i=0;i<2;i++){LinearLayout cell=a.column();a.add(cell,LocalUi.muted(a,labels[i]),4);
            a.add(cell,LocalUi.heading(a,String.format(Locale.US,"%.1f GB",free[i]/(double)GB),20),7);
            ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);
            bar.setProgress((int)Math.max(0,Math.min(100,100-(total[i]>0?100*free[i]/total[i]:0))));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));
            cell.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(5)));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);if(i==0)cp.rightMargin=a.dp(14);metrics.addView(cell,cp);}
        a.add(c,metrics,0);
        a.add(l,LocalUi.heading(a,"Инструменты",18),10);
        String[] names={"Авто-нарезка ≥ 61 сек","Ручной монтаж","Водяные знаки и 9:16","Полный автомат","YouTube","ИИ-уникализация","Вирусные моменты","Экспорт","История","Статистика"};
        LocalUi.tiles(a,l,names,new int[]{0,1,2,3,4,5,6,9,10,13},a.colors,new int[]{0,2,1,3,5,6,4,10,7,8},i->workspace().open(i));
        LinearLayout recent=LocalUi.card(a,l,"Проекты и черновики");
        try{org.json.JSONObject records=new org.json.JSONObject(workspace().prefs.getString("projects","{}"));java.util.Iterator<String> keys=records.keys();int shown=0;
            while(keys.hasNext()&&shown<3){String name=keys.next();a.add(recent,LocalUi.muted(a,name),6);shown++;}
            if(shown==0)a.add(recent,LocalUi.muted(a,"Пока нет сохранённых проектов"),6);
        }catch(Exception ignored){}
        LocalUi.button(a,recent,"Открыть проекты",LocalUi.SECONDARY,()->workspace().projects(this::home));
    }
    void editor(){if(!LicenseScreen.allow(a))return;if(processing()){a.toast("Дождитесь окончания локальной обработки");return;}workspace().stopPreview();Intent edit=new Intent();edit.setClassName(a,"com.tharunbirla.librecuts.MainActivity");a.startActivity(edit);}
    void settings(){
        if(!LicenseScreen.allow(a))return;
        LinearLayout l=screen("Настройки",this::home,3).content;
        LinearLayout work=LocalUi.card(a,l,"Режим работы");
        LocalUi.button(a,work,"Локальный режим · телефон ▾",LocalUi.FIELD,this::choose);
        LocalUi.button(a,work,"Лицензия CLIENT",LocalUi.SECONDARY,()->LicenseScreen.show(a));
        LinearLayout style=LocalUi.card(a,l,"Оформление");
        LocalUi.button(a,style,"Тема: "+a.themeNames[a.themeIndex()]+" ▾",LocalUi.FIELD,()->LocalUi.choose(a,"Оформление",a.themeNames,a.themeIndex(),i->{a.prefs.edit().putInt("theme",i).apply();settings();}));
        LocalUi.button(a,style,"Язык: "+CfLanguage.display()+" ▾",LocalUi.FIELD,()->LocalUi.choose(a,"Язык интерфейса",new String[]{"UA — Українська","RU — Русский","ENG — English"},CfLanguage.index(),i->{CfLanguage.set(a,i);settings();}));
        LinearLayout processing=LocalUi.card(a,l,"Обработка");
        workspace().performanceOption(processing,this::settings);
        LocalUi.button(a,processing,"Кодировщики телефона",LocalUi.SECONDARY,()->EncoderScreen.local(a));
        LocalUi.button(a,processing,"Локальные ИИ-модели",LocalUi.SECONDARY,()->models(false,this::settings));
        LinearLayout projects=LocalUi.card(a,l,"Проекты");
        LocalUi.button(a,projects,"Проекты и черновики",LocalUi.SECONDARY,()->workspace().projects(this::settings));
        LocalUi.button(a,projects,"Папки телефона",LocalUi.SECONDARY,()->FolderScreen.show(a,this::settings));
        LinearLayout app=LocalUi.card(a,l,"Приложение");
        LocalUi.button(a,app,"Обновление приложения · "+LocalUi.version(a),LocalUi.SECONDARY,()->a.newUpdaterSettings());LocalUi.button(a,app,"Инструкция по приложению",LocalUi.SECONDARY,()->AppGuide.show(a));
    }
    File root(){File r=new File(a.getFilesDir(),"cf-models");r.mkdirs();return r;}
    File model(int n){return new File(root(),IDS[n]);}
    boolean installed(int n){return new File(model(n),"am/final.mdl").isFile()&&new File(model(n),"conf/model.conf").isFile();}
    int selected(){return Math.max(0,Math.min(2,a.prefs.getInt("local_model",0)));}
    Runnable modelBack;
    void models(boolean subtitle){models(subtitle,()->{if(local())settings();else a.settings();});}
    void models(boolean subtitle,Runnable back){modelBack=back;modelsPage(subtitle);}
    void modelsPage(boolean subtitle){
        LinearLayout l=screen("Локальные ИИ-модели",modelBack,local()?0:-1).content;
        for(int i=0;i<IDS.length;i++){
            final int n=i;boolean ready=installed(n);
            LinearLayout card=LocalUi.card(a,l,null);
            String accent=i==0?"#32d39a":i==1?"#b2a0ff":"#ffc36a";
            TextView title=a.label((i==0?"♧ ":i==1?"⚖ ":"ϟ ")+TITLE[i],17,accent);title.setTypeface(null,1);a.add(card,title,6);
            a.add(card,a.label(DETAILS[i],13,"#b7bac9"),9);
            LocalUi.button(a,card,ready?(selected()==i?"✓ Выбрана":"Выбрать"):"↓ Скачать",ready?LocalUi.SECONDARY:LocalUi.PRIMARY,()->{if(processing()){a.toast("Выполняется другая задача");return;}if(installed(n)){a.prefs.edit().putInt("local_model",n).apply();modelsPage(subtitle);}else confirmModel(n,subtitle);});
            if(ready)LocalUi.button(a,card,"Удалить модель",LocalUi.DANGER,()->new AlertDialog.Builder(a).setMessage("Удалить "+TITLE[n]+"?").setPositiveButton("Удалить",(d,w)->{if(!busy){delete(model(n));modelsPage(subtitle);}}).setNegativeButton("Отмена",null).show());
        }
        a.add(l,a.label("Загрузка модели требует интернета. После загрузки распознавание русской речи выполняется на телефоне без сервера. Большие модели изначально предназначены для ПК/серверов; на смартфоне их запуск не гарантирован.",13,"#9699ad"),12);
        LocalUi.button(a,l,"Выбрать видео и создать SRT",LocalUi.PRIMARY,()->{if(processing()){a.toast("Дождитесь завершения");return;}if(!installed(selected())){a.toast("Сначала скачайте и выберите модель");return;}pick(PICK_SUBTITLE);});
        setStatus(l);
    }
    void setStatus(LinearLayout l){status=a.label(message,13,a.tone(3));status.setVisibility(message.isEmpty()?View.GONE:View.VISIBLE);a.add(l,status,12);}
    void update(String s){message=s;a.runOnUiThread(()->{if(status!=null&&status.isAttachedToWindow()){status.setText(s);status.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}});}
    void confirmModel(int n,boolean subtitle){
        if(n>0&&!memoryOK(n)){a.toast("Недостаточно свободной оперативной памяти для серверной модели");return;}
        long free=root().getUsableSpace(),need=n==0?250L*1024*1024:n==1?5*GB:6*GB;
        if(free<need){a.toast("Недостаточно свободного места: нужно "+(n==0?"250 МБ":n==1?"5 ГБ":"6 ГБ"));return;}
        final TextView modelStatus=status;new AlertDialog.Builder(a).setTitle(TITLE[n]).setMessage(DETAILS[n]+". Скачивание по интернету. Продолжить?").setNegativeButton("Отмена",null).setPositiveButton("Скачать",(d,w)->{if(processing())return;busy=true;new Thread(()->{try{download(n);a.prefs.edit().putInt("local_model",n).apply();update("Модель установлена");}catch(Exception e){update("Ошибка модели: "+e.getMessage());}finally{busy=false;a.runOnUiThread(()->{if(!a.isFinishing()&&modelStatus!=null&&modelStatus==status&&modelStatus.isAttachedToWindow())modelsPage(subtitle);});}}).start();}).show();
    }
    boolean memoryOK(int n){if(n==0)return true;ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();a.getSystemService(ActivityManager.class).getMemoryInfo(mi);return mi.availMem>=(n==1?4:6)*GB;}
    void download(int n)throws Exception{
        File stage=new File(root(),".stage-"+IDS[n]);delete(stage);stage.mkdirs();
        File zip=new File(stage,"model.zip");HttpURLConnection c=(HttpURLConnection)new URL("https://alphacephei.com/vosk/models/"+IDS[n]+".zip").openConnection();
        c.setConnectTimeout(20000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);
        try{
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            long total=c.getContentLengthLong(),done=0,limit=n==0?100L*1024*1024:3*GB;
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(zip)){byte[] buf=new byte[65536];int read;long last=0;while((read=in.read(buf))!=-1){done+=read;if(done>limit)throw new IOException("Слишком большой архив");out.write(buf,0,read);if(SystemClock.elapsedRealtime()-last>500){last=SystemClock.elapsedRealtime();update("Загрузка "+(total>0?done*100/total+"%":done/1048576+" МБ"));}}}
            update("Распаковка модели…");long unpacked=0;int entries=0;String base=stage.getCanonicalPath()+File.separator;
            try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){ZipEntry e;byte[] buf=new byte[65536];while((e=in.getNextEntry())!=null){if(++entries>30000)throw new IOException("Слишком много файлов");File f=new File(stage,e.getName());if(!f.getCanonicalPath().startsWith(base+IDS[n]+File.separator)&&!f.getCanonicalPath().equals(base+IDS[n]))throw new IOException("Недопустимый путь в архиве");if(e.isDirectory()){f.mkdirs();continue;}f.getParentFile().mkdirs();try(OutputStream out=new FileOutputStream(f)){int read;while((read=in.read(buf))!=-1){unpacked+=read;if(unpacked>(n==0?250L*1024*1024:5*GB))throw new IOException("Слишком большая модель");out.write(buf,0,read);}}}}
            File extracted=new File(stage,IDS[n]);if(!new File(extracted,"am/final.mdl").isFile()||!new File(extracted,"conf/model.conf").isFile())throw new IOException("Неполная модель");if(!extracted.renameTo(model(n)))throw new IOException("Не удалось сохранить модель");
        }finally{c.disconnect();delete(stage);}
    }
    static void delete(File f){File[] files=f.listFiles();if(files!=null)for(File x:files)delete(x);f.delete();}
    void pick(int request){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("video/*");a.startActivityForResult(i,request);}
    void sound(){sound(this::home);}
    void sound(Runnable back){
        LinearLayout l=screen("Обработка звука",back,0).content;LinearLayout card=LocalUi.card(a,l,"Эффекты");
        CheckBox d=check(card,"Шумоподавление",true),v=check(card,"Улучшение голоса",false),n=check(card,"Нормализация громкости −16 LUFS",false);
        LocalUi.button(a,card,"Выбрать видео и обработать",LocalUi.PRIMARY,()->{if(processing()){a.toast("Другая задача выполняется");return;}denoise=d.isChecked();voice=v.isChecked();normalize=n.isChecked();if(!denoise&&!voice&&!normalize){a.toast("Выберите эффекты");return;}pick(PICK_SOUND);});setStatus(l);
    }
    void pauses(Runnable back){
        LinearLayout l=screen("Удаление пауз",back,0).content;LinearLayout card=LocalUi.card(a,l,"Анализ тишины");
        a.add(card,LocalUi.muted(a,"Будут найдены участки тише −35 дБ длительностью от 0,8 секунды. Исходник не изменится. После анализа можно подтвердить обработку."),10);
        LocalUi.button(a,card,"Выбрать видео",LocalUi.PRIMARY,()->{if(processing())a.toast("Другая задача выполняется");else pick(PICK_PAUSES);});setStatus(l);
    }
    CheckBox check(LinearLayout l,String text,boolean checked){CheckBox b=new CheckBox(a);b.setText(CfLanguage.tr(text));b.setChecked(checked);b.setTextSize(14);b.setMinHeight(a.dp(44));b.setSingleLine(false);b.setTextColor(a.color("#f0effa"));b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));a.add(l,b,5);return b;}
    String name(Uri uri){try(android.database.Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0).replaceAll("[\\\\/:*?\"<>|]","_").replaceFirst("\\.[^.]+$","");}catch(Exception ignored){}return "ClipForge";}
    boolean result(int request,int code,Intent data){
        if(request>=LocalWorkspace.SOURCE&&request<=LocalWorkspace.SAVE)return workspace().result(request,code,data);
        if(request<7101||request>7106)return false;
        Uri uri=data==null?null:data.getData();
        if(request==7105){if(code==Activity.RESULT_OK&&uri!=null){Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"video/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{a.startActivity(i);}catch(Exception e){a.toast(e.getMessage());}}return true;}
        if(request==SAVE_SOUND||request==SAVE_SUBTITLE){
            final File f=output;output=null;if(f==null){busy=false;return true;}if(code!=Activity.RESULT_OK||uri==null){f.delete();busy=false;update("Сохранение отменено");return true;}
            new Thread(()->{try(OutputStream out=a.getContentResolver().openOutputStream(uri);InputStream in=new FileInputStream(f)){if(out==null)throw new IOException("Не удалось открыть файл");copy(in,out);update("Сохранено на телефоне");}catch(Exception e){update("Ошибка сохранения: "+e.getMessage());}finally{f.delete();busy=false;}}).start();return true;
        }
        if(code!=Activity.RESULT_OK||uri==null)return true;
        if(!LicenseScreen.allow(a))return true;
        if(processing()){a.toast("Дождитесь завершения");return true;}
        final boolean subtitles=request==PICK_SUBTITLE,pauses=request==PICK_PAUSES;final int n=selected();
        if(subtitles&&(!installed(n)||!memoryOK(n))){a.toast("Модель не готова или недостаточно памяти");return true;}
        busy=true;outputName=name(uri)+(subtitles?".srt":".mp4");
        new Thread(()->{File work=null;try{
            work=File.createTempFile("cf-input-",".video",a.getCacheDir());update("Копирование исходника…");
            try(InputStream in=a.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(work)){if(in==null)throw new IOException("Видео недоступно");copy(in,out);}
            if(subtitles)output=recognize(work,n);else if(pauses)output=removePauses(work);else output=processSound(work);
            update("Готово. Выберите место сохранения.");a.runOnUiThread(()->{if(a.isFinishing()){if(output!=null)output.delete();output=null;busy=false;return;}Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(subtitles?"application/x-subrip":"video/mp4");i.putExtra(Intent.EXTRA_TITLE,outputName);try{a.startActivityForResult(i,subtitles?SAVE_SUBTITLE:SAVE_SOUND);}catch(Exception e){if(output!=null)output.delete();output=null;busy=false;update(e.getMessage());}});
        }catch(Exception|LinkageError e){if(output!=null)output.delete();output=null;busy=false;update("Ошибка: "+e.getMessage());}finally{if(work!=null)work.delete();}}).start();return true;
    }
    static void copy(InputStream in,OutputStream out)throws IOException{byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
    static void ff(String... args)throws IOException{if(!ReturnCode.isSuccess(FFmpegKit.executeWithArguments(args).getReturnCode()))throw new IOException("FFmpeg не смог обработать файл. Проверьте формат и свободное место.");}
    File processSound(File input)throws Exception{
        File dest=File.createTempFile("cf-processed-",".mp4",a.getCacheDir());java.util.List<String> filters=new java.util.ArrayList<>();if(denoise)filters.add("afftdn=nr=12");if(voice)filters.add("highpass=f=90,lowpass=f=8000,acompressor=threshold=0.125:ratio=3:attack=20:release=250");if(normalize)filters.add("loudnorm=I=-16:TP=-1.5:LRA=11,aresample=48000");
        filters.add("aeval=exprs='if(isnan(val(ch))+isinf(val(ch)),0,val(ch))':c=same");
        try{update("Обработка звука…");ff("-y","-threads","2","-i",input.getAbsolutePath(),"-map","0:v:0","-map","0:a:0","-c:v","copy","-af",String.join(",",filters),"-c:a","aac","-b:a","192k","-movflags","+faststart",dest.getAbsolutePath());return dest;}catch(Exception e){dest.delete();throw e;}
    }
    File removePauses(File input)throws Exception{
        update("Поиск тихих участков…");
        com.antonkarpenko.ffmpegkit.FFmpegSession session=FFmpegKit.executeWithArguments(new String[]{"-hide_banner","-nostdin","-threads","2","-i",input.getAbsolutePath(),"-map","0:a:0","-vn","-af","silencedetect=noise=-35dB:d=0.8","-f","null","-"});
        if(!ReturnCode.isSuccess(session.getReturnCode()))throw new IOException("Нет звуковой дорожки или анализ не удался");
        String log=session.getAllLogsAsString();
        java.util.regex.Matcher dm=java.util.regex.Pattern.compile("Duration: (\\d+):(\\d+):([\\d.]+)").matcher(log);
        if(!dm.find())throw new IOException("Не удалось определить длительность");
        double duration=Double.parseDouble(dm.group(1))*3600+Double.parseDouble(dm.group(2))*60+Double.parseDouble(dm.group(3));
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("silence_(start|end):\\s*([\\d.]+)").matcher(log);
        java.util.List<double[]> keep=new java.util.ArrayList<>();double begin=-1,cursor=0,removed=0;int cuts=0;
        while(m.find()&&cuts<120){double t=Double.parseDouble(m.group(2));if("start".equals(m.group(1)))begin=t;else if(begin>=0){double a0=Math.max(cursor,begin+.12),b=Math.min(duration,t-.12);if(b-a0>=.35){if(a0>cursor+.03)keep.add(new double[]{cursor,a0});cursor=b;removed+=b-a0;cuts++;}begin=-1;}}
        if(duration>cursor+.03)keep.add(new double[]{cursor,duration});
        if(cuts==0)throw new IOException("Паузы не найдены");if(removed>duration-1||keep.isEmpty())throw new IOException("Практически весь ролик тихий; автоматическая обрезка отменена");
        final int count=cuts;final double total=removed;
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);java.util.concurrent.atomic.AtomicBoolean approved=new java.util.concurrent.atomic.AtomicBoolean(false);
        a.runOnUiThread(()->{if(a.isFinishing()){done.countDown();return;}new AlertDialog.Builder(a).setTitle("Найдены паузы").setMessage(String.format(Locale.ROOT,"Участков: %d. Сокращение: %.1f сек. Исходник останется без изменений. Создать новый клип?",count,total)).setPositiveButton("Обработать",(d,w)->{approved.set(true);done.countDown();}).setNegativeButton("Отмена",(d,w)->done.countDown()).setOnCancelListener(d->done.countDown()).show();});
        if(!done.await(10,java.util.concurrent.TimeUnit.MINUTES)||!approved.get())throw new IOException("Обрезка отменена");
        StringBuilder graph=new StringBuilder(),labels=new StringBuilder();for(int i=0;i<keep.size();i++){double[] range=keep.get(i);graph.append("[0:v]trim=start=").append(range[0]).append(":end=").append(range[1]).append(",setpts=PTS-STARTPTS[v").append(i).append("];[0:a]atrim=start=").append(range[0]).append(":end=").append(range[1]).append(",asetpts=PTS-STARTPTS[a").append(i).append("];");labels.append("[v").append(i).append("][a").append(i).append("]");}
        graph.append(labels).append("concat=n=").append(keep.size()).append(":v=1:a=1[v][a]");
        File file=File.createTempFile("cf-pauses-",".mp4",a.getCacheDir());
        try{update("Удаление пауз и кодирование…");ff("-y","-threads","2","-i",input.getAbsolutePath(),"-filter_complex_threads","2","-filter_complex",graph.toString(),"-map","[v]","-map","[a]","-c:v","libx264","-preset","ultrafast","-crf","21","-threads","3","-c:a","aac","-b:a","192k","-movflags","+faststart",file.getAbsolutePath());return file;}catch(Exception e){file.delete();throw e;}
    }
    File recognize(File input,int n)throws Exception{
        File pcm=File.createTempFile("cf-speech-",".pcm",a.getCacheDir()),srt=File.createTempFile("cf-subtitles-",".srt",a.getCacheDir());
        try{update("Извлечение речи…");ff("-y","-threads","2","-i",input.getAbsolutePath(),"-map","0:a:0","-vn","-ac","1","-ar","16000","-f","s16le",pcm.getAbsolutePath());update("Распознавание речи…");
            try(Model model=new Model(model(n).getAbsolutePath());Recognizer rec=new Recognizer(model,16000f);InputStream in=new FileInputStream(pcm);Writer writer=new OutputStreamWriter(new FileOutputStream(srt),java.nio.charset.StandardCharsets.UTF_8)){
                rec.setWords(true);byte[] bytes=new byte[8000];int read;long total=0;int row=1;
                while((read=in.read(bytes))!=-1){if(rec.acceptWaveForm(bytes,read))row=writeSegment(rec.getResult(),writer,row);total+=read;if(total%320000<bytes.length)update("Распознавание "+Math.min(99,total*100/Math.max(1,pcm.length()))+"%");}
                row=writeSegment(rec.getFinalResult(),writer,row);if(row==1)throw new IOException("Речь не распознана");
            }return srt;
        }catch(Exception|LinkageError e){srt.delete();throw e;}finally{pcm.delete();}
    }
    static int writeSegment(String json,Writer out,int index)throws Exception{
        JSONArray words=new JSONObject(json).optJSONArray("result");if(words==null)return index;
        for(int i=0;i<words.length();){int first=i;JSONObject start=words.getJSONObject(i);double a=start.getDouble("start"),b=a;StringBuilder line=new StringBuilder();
            while(i<words.length()&&i-first<9){JSONObject w=words.getJSONObject(i);if(i>first&&(w.getDouble("end")-a>5||w.getDouble("start")-b>1))break;if(line.length()>0)line.append(' ');line.append(w.optString("word"));b=w.getDouble("end");i++;}
            if(line.length()>0&&b>a)out.write((index++)+"\n"+stamp(a)+" --> "+stamp(b)+"\n"+line+"\n\n");
        }return index;
    }
    static String stamp(double seconds){long ms=Math.max(0,Math.round(seconds*1000));return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,ms/60000%60,ms/1000%60,ms%1000);}
}
