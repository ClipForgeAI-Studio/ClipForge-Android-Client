package com.clipforge.mobile;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import com.antonkarpenko.ffmpegkit.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Offline counterparts for the main Studio tabs. Jobs never send media to the PC. */
final class LocalWorkspace {
    static final int SOURCE=7201, BUMPER=7202, AD=7203, OVERLAY=7204, SAVE=7205;
    static final String[] SLOTS={"Левый знак","Правый знак","Центральный №1","Центральный №2","Дополнительный оверлей"};
    static final String[] BUILTINS={};
    final MainActivity a;final LocalStudio local;final SharedPreferences prefs;final Engine engine;
    final Handler handler=new Handler(Looper.getMainLooper());
    JSONObject draft;int mode=1,slot=0;VideoView preview;File copyFile;
    String group="video",previewSource="";int previewMs=0;boolean previewReady=false;
    LocalUi.Screen editorScreen;LinearLayout previewHost,tabsHost;View editorSpacer;FrameLayout previewFrame;Button editorSettingsButton;boolean editorSettingsOpen=false,editorWide=false;
    LocalWorkspace(LocalStudio local){
        this.local=local;this.a=local.a;this.prefs=a.getSharedPreferences("cf_local_workspace",0);
        engine=Engine.get(a);try{draft=new JSONObject(prefs.getString("draft","{}"));}catch(Exception e){draft=new JSONObject();}
        mode=draft.optInt("current_mode",1);slot=draft.optInt("pending_slot",0);group=prefs.getString("current_group","video");
    }
    void put(String k,Object v){try{draft.put(k,v);prefs.edit().putString("draft",draft.toString()).apply();}catch(JSONException e){a.toast(e.getMessage());}}
    JSONArray arr(String k){JSONArray j=draft.optJSONArray(k);return j==null?new JSONArray():j;}
    void stopPreview(){if(preview!=null){if(previewReady)previewMs=preview.getCurrentPosition();preview.stopPlayback();preview=null;}previewReady=false;previewFrame=null;}
    LinearLayout page(String title,Runnable back){stopPreview();return local.screen(title,back==null?()->local.home():back,0).content;}
    LinearLayout card(LinearLayout page,String title){return LocalUi.card(a,page,title);}
    Button button(LinearLayout c,String name,Runnable run){return LocalUi.button(a,c,name,LocalUi.SECONDARY,run);}
    void text(LinearLayout c,String s){a.add(c,a.label(s,13,"#b7bac9"),8);}
    String labelName(String item){
        if(item.startsWith("builtin:"))return item.substring(8);
        return displayName(a,Uri.parse(item));
    }
    static String displayName(Context c,Uri uri){
        try(android.database.Cursor cur=c.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cur!=null&&cur.moveToFirst()&&cur.getString(0)!=null)return cur.getString(0);
        }catch(Exception ignored){}
        String p=uri.getLastPathSegment();return p==null?"Видео":p;
    }
    static String stem(String name){String s=name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").replaceFirst("\\.[^.]+$","").trim();if(s.isEmpty())s="Видео";while(s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>160)s=s.substring(0,s.offsetByCodePoints(s.length(),-1));return s;}
    void open(int i){if(!LicenseScreen.allow(a))return;
        if(i==10){exports();return;}
        editorSettingsOpen=false;group=(i==0||i==2||i==4)?"cut":"video";
        if(i==5){youtube();return;}
        if(i==7){history();return;}
        if(i==8){statistics();return;}
        if(i==9){a.toast("Управление ПК доступно только в режиме ПК");return;}
        show(i);
    }
    String[] groupIds(){return mode==0||mode==2||mode==3||mode==4?new String[]{"video","cut","format","signs","overlays","audio","color","export","projects"}:new String[]{"video","format","signs","overlays","audio","color","export","projects"};}
    String groupName(String id){switch(id){case "video":return "Видео";case "cut":return "Нарезка";case "format":return "Формат";case "signs":return "Знаки";case "overlays":return "Оверлеи";case "audio":return "Звук и ИИ";case "color":return "Цвет";case "export":return "Экспорт";default:return "Проекты";}}
    void show(int i){
        if(i!=0&&i!=1&&i!=2&&i!=3&&i!=4&&i!=6)i=1;
        mode=i;put("current_mode",i);
        if(!Arrays.asList(groupIds()).contains(group))group="video";
        stopPreview();editorScreen=local.screen(a.tabNames[i],()->{if(editorSettingsOpen){editorSettingsOpen=false;applyEditorSettingsVisibility();}else local.home();},0);
        tabsHost=a.column();editorScreen.top.addView(tabsHost,new LinearLayout.LayoutParams(-1,-2));
        previewHost=a.column();a.pad(previewHost,8);
        editorWide=a.getResources().getConfiguration().screenWidthDp>=700;editorSpacer=null;
        if(editorWide){
            LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.HORIZONTAL);int index=editorScreen.root.indexOfChild(editorScreen.scroll);
            editorScreen.root.removeView(editorScreen.scroll);editorScreen.root.addView(body,index,new LinearLayout.LayoutParams(-1,0,1));
            body.addView(previewHost,new LinearLayout.LayoutParams(0,-1,1));body.addView(editorScreen.scroll,new LinearLayout.LayoutParams(a.dp(350),-1));
        }else{
            editorScreen.top.addView(previewHost,0,new LinearLayout.LayoutParams(-1,-2));
            editorSpacer=new View(a);int footerIndex=editorScreen.root.indexOfChild(editorScreen.footer);
            editorScreen.root.addView(editorSpacer,footerIndex,new LinearLayout.LayoutParams(-1,0,1));
        }
        renderGroup(false);
    }
    void applyEditorSettingsVisibility(){
        if(editorScreen==null)return;
        int visible=editorSettingsOpen?View.VISIBLE:View.GONE;
        tabsHost.setVisibility(visible);editorScreen.scroll.setVisibility(visible);
        if(editorSpacer!=null)editorSpacer.setVisibility(editorSettingsOpen?View.GONE:View.VISIBLE);
        if(editorSettingsButton!=null){editorSettingsButton.setText(CfLanguage.tr(editorSettingsOpen?"Скрыть настройки":"Настройки"));editorSettingsButton.setSelected(editorSettingsOpen);}
        if(previewFrame!=null){int h=a.getResources().getConfiguration().screenHeightDp;int dp=editorWide?Math.min(360,Math.max(140,h/2)):editorSettingsOpen?Math.min(180,Math.max(96,h/4)):Math.min(420,Math.max(160,(int)(h*.56f)));
            ViewGroup.LayoutParams p=previewFrame.getLayoutParams();p.height=a.dp(dp);previewFrame.setLayoutParams(p);}
    }
    void selectGroup(String next){if(next.equals(group))return;group=next;renderGroup(false);}
    void refreshGroup(){if(editorScreen==null||!editorScreen.root.isAttachedToWindow()){show(mode);return;}renderGroup(true);}
    void renderGroup(boolean preserveScroll){
        int y=preserveScroll?editorScreen.scroll.getScrollY():0;prefs.edit().putString("current_group",group).apply();
        String[] ids=groupIds(),labels=new String[ids.length];for(int k=0;k<ids.length;k++)labels[k]=groupName(ids[k]);
        LocalUi.tabs(a,tabsHost,labels,ids,group,this::selectGroup);
        String src=arr("sources").optString(0,"");
        if(previewHost.getChildCount()==0||!src.equals(previewSource)||(!src.isEmpty()&&preview==null)||(src.isEmpty()&&previewHost.getChildCount()>1)){
            stopPreview();previewHost.removeAllViews();previewSource=src;previewMs=0;
            if(src.isEmpty())LocalUi.button(a,previewHost,"+ Добавить видео",LocalUi.PRIMARY,()->pick(SOURCE));
            else previewButton(previewHost,src);
        }
        LinearLayout l=editorScreen.content;l.removeAllViews();int i=mode;
        switch(group){
            case "video":buildVideo(l);break;
            case "cut":buildCut(l,i);break;
            case "format":buildFormat(l);break;
            case "signs":buildSigns(l,0,2);break;
            case "overlays":buildSigns(l,2,SLOTS.length);break;
            case "audio":buildAudio(l);break;
            case "color":buildColor(l,i);break;
            case "export":buildExportSettings(l);break;
            case "projects":populateProjects(l,this::refreshGroup);break;
        }
        LinearLayout footer=editorScreen.footer;footer.removeAllViews();footer.setBackgroundColor(a.color(a.tone(1)));a.pad(footer,10);
        int count=arr("sources").length();String quality=draft.optString("resolution","720")+"p · "+draft.optString("fps","30")+" FPS";
        footer.setVisibility(View.VISIBLE);LinearLayout actions=LocalUi.row(a);
        editorSettingsButton=LocalUi.action(a,"Настройки",LocalUi.SECONDARY,()->{editorSettingsOpen=!editorSettingsOpen;applyEditorSettingsVisibility();});
        LinearLayout.LayoutParams settingsLp=new LinearLayout.LayoutParams(0,-1,1);settingsLp.rightMargin=a.dp(8);actions.addView(editorSettingsButton,settingsLp);
        Button export=LocalUi.action(a,count==0?"+ Добавить видео":"↓ Экспорт · "+quality+(count>1&&i!=2?" · "+count:""),LocalUi.PRIMARY,count==0?()->pick(SOURCE):this::enqueue);
        actions.addView(export,new LinearLayout.LayoutParams(0,-1,1.5f));footer.addView(actions,new LinearLayout.LayoutParams(-1,-2));
        applyEditorSettingsVisibility();
        final ScrollView sc=editorScreen.scroll;sc.post(()->sc.scrollTo(0,y));
    }
    void buildVideo(LinearLayout l){
        text(l,"● Локальная обработка · файлы остаются на телефоне");
        LinearLayout sources=card(l,"Исходное видео");
        JSONArray src=arr("sources");LocalUi.button(a,sources,"+ Добавить видео",src.length()==0?LocalUi.PRIMARY:LocalUi.SECONDARY,()->pick(SOURCE));
        for(int n=0;n<src.length();n++){
            final int idx=n;LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView title=a.label(labelName(src.optString(n)),14,"#f0effa");row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            Button b=LocalUi.small(a,"×","Удалить из проекта",()->{JSONArray next=new JSONArray();for(int k=0;k<src.length();k++)if(k!=idx)next.put(src.optString(k));put("sources",next);if(idx==0){put("ranges",new JSONArray());put("rangeStartText","00:00.000");put("rangeEndText","");stopPreview();previewSource="";previewMs=0;}refreshGroup();});
            row.addView(b,new LinearLayout.LayoutParams(a.dp(44),-2));a.add(sources,row,5);
        }
        if(src.length()>0)text(sources,"Предпросмотр находится над настройками.");
        if(mode==2)LocalUi.button(a,l,"Профессиональный редактор · дорожки и переходы",LocalUi.SECONDARY,this::advanced);
        if(mode==3)text(l,"Полный автомат: обработает все выбранные видео по очереди, применяя настройки и знаки.");
    }
    void previewButton(LinearLayout parent,String uri){
        Runnable open=()->{
            if(preview!=null){preview.start();return;}
            if(!uri.equals(previewSource)){previewMs=0;previewSource=uri;}
            VideoView p=new VideoView(a);preview=p;previewReady=false;
            FrameLayout frame=new FrameLayout(a);previewFrame=frame;frame.setBackgroundColor(a.color("#000000"));frame.addView(p,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
            parent.addView(frame,new LinearLayout.LayoutParams(-1,a.dp(a.getResources().getConfiguration().screenWidthDp>=700?300:160)));
            MediaController ctl=new MediaController(a);ctl.setAnchorView(frame);p.setMediaController(ctl);
            p.setOnErrorListener((x,y,z)->{a.toast("Не удалось открыть видео");return true;});
            p.setOnPreparedListener(x->{if(preview!=p)return;previewReady=true;p.seekTo(Math.max(1,previewMs));});p.setVideoURI(Uri.parse(uri));
        };
        button(parent,"▶ Воспроизвести / открыть видео",()->{if(previewReady)preview.start();else open.run();});
        open.run();
    }
    void trackTime(EditText field,String key){field.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){put(key,s.toString());}public void afterTextChanged(android.text.Editable e){}});}
    void buildCut(LinearLayout l,int i){
        if(i==2){
            LinearLayout trim=card(l,"Ручная нарезка");
            text(trim,"Выберите начало и конец по времени или по позиции в предпросмотре. Редактируется первое видео списка.");
            
            EditText start=LocalUi.field(a,trim,"Начало (ММ:СС.мс)",draft.optString("rangeStartText","00:00.000")),end=LocalUi.field(a,trim,"Конец (ММ:СС.мс)",draft.optString("rangeEndText",""));
            trackTime(start,"rangeStartText");trackTime(end,"rangeEndText");
            button(trim,"Начало с позиции видео",()->{if(previewReady)start.setText(LocalRender.timecode(preview.getCurrentPosition()/1000.));else if(arr("sources").length()>0&&previewSource.equals(arr("sources").optString(0)))start.setText(LocalRender.timecode(previewMs/1000.));else a.toast("Сначала откройте предпросмотр");});
            button(trim,"Конец с позиции видео",()->{if(previewReady)end.setText(LocalRender.timecode(preview.getCurrentPosition()/1000.));else if(arr("sources").length()>0&&previewSource.equals(arr("sources").optString(0)))end.setText(LocalRender.timecode(previewMs/1000.));else a.toast("Сначала откройте предпросмотр");});
            button(trim,"+ Добавить участок",()->{
                try{double from=LocalRender.parseTime(start.getText().toString()),to=LocalRender.parseTime(end.getText().toString());if(to-from<.08)throw new IllegalArgumentException("Конец должен быть позже начала");
                    JSONArray ranges=arr("ranges");if(ranges.length()>=120)throw new IllegalArgumentException("Не более 120 участков");
                    ranges.put(new JSONObject().put("start",from).put("end",to));put("ranges",ranges);refreshGroup();
                }catch(Exception e){a.toast("Проверьте начало и конец: "+e.getMessage());}
            });
            JSONArray ranges=arr("ranges");if(ranges.length()==0)text(trim,"Участки не выбраны — экспортируется полный исходник.");
            for(int n=0;n<ranges.length();n++){
                final int index=n;JSONObject r=ranges.optJSONObject(n);if(r==null)continue;
                button(trim,LocalRender.timecode(r.optDouble("start"))+" — "+LocalRender.timecode(r.optDouble("end"))+" · Удалить",()->{
                    JSONArray next=new JSONArray();for(int k=0;k<ranges.length();k++)if(k!=index)next.put(ranges.optJSONObject(k));put("ranges",next);refreshGroup();
                });
            }
            check(trim,"Объединить участки в один ролик","joinRanges",true);
            button(trim,"Профессиональный редактор · дорожки и переходы",()->advanced());
        }
        if(i==0||i==3){
            LinearLayout detect=card(l,"Способ нарезки");
            if(i==0)option(detect,"Режим","cutKind",new String[]{"По заставкам","По смене сцен","По длительности","Участок от–до"},new String[]{"bumper","scene","length","excerpt"},"bumper");
            String kind=i==3?"bumper":draft.optString("cutKind","bumper");
            if("scene".equals(kind)){
                slider(detect,"Чувствительность","sceneSensitivity",45,1,100,"%");
                check(detect,"Любая длительность","sceneAny",true);
                text(detect,"Поиск резких смен кадра через FFmpeg. При ограничениях используются ближайшие допустимые границы.");
            }
            if("length".equals(kind)||("scene".equals(kind)&&!draft.optBoolean("sceneAny",true))){
                EditText min=LocalUi.field(a,detect,"От, секунд",draft.optString("autoMin","61"));
                EditText max=LocalUi.field(a,detect,"До, секунд",draft.optString("autoMax","90"));trackTime(min,"autoMin");trackTime(max,"autoMax");text(detect,"Равные значения — точная длительность; короткий остаток сохраняется.");
            }
            if("excerpt".equals(kind)){
                EditText start=LocalUi.field(a,detect,"Начало",draft.optString("autoFrom","00:00")),end=LocalUi.field(a,detect,"Конец",draft.optString("autoTo","01:01"));trackTime(start,"autoFrom");trackTime(end,"autoTo");
                button(detect,"Начало с позиции видео",()->{if(previewReady)start.setText(LocalRender.timecode(preview.getCurrentPosition()/1000.));});
                button(detect,"Конец с позиции видео",()->{if(previewReady)end.setText(LocalRender.timecode(preview.getCurrentPosition()/1000.));});
            }
            if("bumper".equals(kind)){
            refs(detect,"Эталоны заставок","bumpers",BUMPER);
            refs(detect,"Эталоны рекламы","ads",AD);
            text(detect,"Клипы от 01:01. Короткие участки объединяются. Сопоставление по кадрам экспериментальное — проверяйте результат.");
            slider(detect,"Чувствительность","sensitivity",45,15,85,"%");
            check(detect,"Подрезать финальную заставку","outro",true);}
        }
        if(i==4){
            LinearLayout ai=card(l,"Поиск кандидатов на интересные моменты");
            text(ai,"Локальная оценка движения в кадре, без Ollama. Это кандидаты для проверки, а не понимание сюжета.");
            slider(ai,"Количество кандидатов на видео","candidates",3,1,5,"");
            button(ai,"Автоматические субтитры · локальная модель",()->local.models(true,this::refreshOrReturn));
        }
    }
    void buildFormat(LinearLayout l){
        LinearLayout format=card(l,"Оформление видео");
        option(format,"Соотношение сторон","ratio",new String[]{"9:16","4:5","1:1","16:9","Оригинал"},new String[]{"9:16","4:5","1:1","16:9","source"},"9:16");
        check(format,"Размытие фона","blur",true);
        slider(format,"Размытие","radius",24,1,50," px");
        slider(format,"Масштаб основного кадра","zoom",100,50,200,"%");
    }
    void buildSigns(LinearLayout l,int from,int to){
        LinearLayout signs=card(l,from==0?"Водяные знаки":"Наложения и хромакей");
        for(int n=from;n<to;n++){
            final int k=n;String key="slot"+n,raw=draft.optString(key,"off");
            LocalUi.button(a,signs,SLOTS[n]+" · "+("off".equals(raw)?"не выбран":labelName(raw))+" ▾",LocalUi.FIELD,()->LocalUi.choose(a,SLOTS[k],new String[]{"Выбрать с телефона","Отключить"},-1,x->{
                if(x==0){slot=k;put("pending_slot",k);pick(OVERLAY);}
                else{put(key,"off");refreshGroup();}
            }));
            if(!"off".equals(raw)){check(signs,"Хромакей · "+SLOTS[n],"key"+n,"builtin:social.mp4".equals(raw));slider(signs,"Размер · "+SLOTS[n],"width"+n,n==0?30:n==1?20:55,8,100,"%");}
        }
        text(signs,"Левый и правый знак — на всю длину; центральные видео — только на собственную длительность. Пропорции сохраняются.");
    }
    void buildAudio(LinearLayout l){
        LinearLayout fx=card(l,"Обработка звука и ИИ-инструменты");
        check(fx,"Шумоподавление","denoise",false);check(fx,"Улучшение голоса","voice",false);check(fx,"Нормализация −16 LUFS","normalize",false);
        check(fx,"Удаление пауз (−35 дБ, от 0,8 сек.)","pauses",false);
        button(fx,"Автоматические субтитры (SRT)",()->local.models(true,this::refreshOrReturn));
        LinearLayout separate=card(l,"Отдельная обработка");
        button(separate,"Обработка звука отдельного видео",()->local.sound(this::refreshOrReturn));
        button(separate,"Удаление пауз отдельного видео",()->local.pauses(this::refreshOrReturn));
    }
    void refreshOrReturn(){show(mode);}
    void buildColor(LinearLayout l,int i){
        LinearLayout color=card(l,"Цветокоррекция");
        slider(color,"Яркость","brightness",0,-40,40,"%");slider(color,"Контраст","contrast",100,50,200,"%");slider(color,"Насыщенность","saturation",100,0,200,"%");
        check(color,"Повысить резкость","sharpen",false);
        if(i==6){check(color,"Удалить метаданные","metadata",false);slider(color,"Скорость","speed",100,50,200,"%");text(color,"Выбирайте эффекты по необходимости. Уникальность или прохождение проверок платформ не гарантируется.");}
    }
    void buildExportSettings(LinearLayout l){
        LinearLayout exp=card(l,"Общие настройки экспорта");
        option(exp,"Разрешение","resolution",new String[]{"720p (рекомендуется для телефона)","1080p"},new String[]{"720","1080"},"720");
        option(exp,"FPS","fps",new String[]{"24","30","60"},new String[]{"24","30","60"},"30");
        performanceOption(exp,this::refreshGroup);
        button(exp,"Папка экспорта: "+com.tharunbirla.librecuts.StorageFolders.label(a,"exports"),()->FolderScreen.show(a,()->show(mode)));
        text(exp,"MP4 · H.264. Одна тяжёлая задача одновременно. Папка сохранения выбирается в настройках телефона.");
    }
    void performanceOption(LinearLayout c,Runnable refresh){
        String[] names={"Экономный","Сбалансированный","Максимальный"},values={"1","2","4"};
        int pos=Arrays.asList(values).indexOf(draft.optString("threads","2"));final int selected=pos<0?1:pos;
        LocalUi.button(a,c,"Режим производительности: "+names[selected]+" ▾",LocalUi.FIELD,()->LocalUi.choose(a,"Режим производительности",names,selected,i->{put("threads",values[i]);refresh.run();}));
    }
    void refs(LinearLayout c,String title,String k,int request){
        JSONArray values=arr(k);button(c,title+" · "+values.length(),()->pick(request));
        for(int n=0;n<values.length();n++)text(c,labelName(values.optString(n)));
        if(values.length()>0)button(c,"Очистить: "+title,()->{put(k,new JSONArray());refreshGroup();});
    }
    void check(LinearLayout c,String name,String key,boolean def){
        CheckBox b=new CheckBox(a);b.setText(CfLanguage.tr(name));b.setTextColor(a.color("#f0effa"));b.setButtonTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));b.setChecked(draft.optBoolean(key,def));b.setTextSize(14);b.setSingleLine(false);b.setMinHeight(a.dp(44));a.add(c,b,3);b.setOnCheckedChangeListener((v,x)->{put(key,x);if("sceneAny".equals(key))refreshGroup();});
    }
    void slider(LinearLayout c,String label,String key,int def,int min,int max,String suffix){
        int value=Math.max(min,Math.min(max,draft.optInt(key,def)));TextView t=a.label(label+": "+value+suffix,13,"#e5e7ee");a.add(c,t,2);
        SeekBar b=new SeekBar(a);b.setMax(max-min);b.setProgress(value-min);b.setProgressTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));b.setThumbTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));a.add(c,b,8);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar v,int n,boolean user){int q=n+min;t.setText(CfLanguage.tr(label)+": "+q+suffix);if(user)put(key,q);}public void onStartTrackingTouch(SeekBar v){}public void onStopTrackingTouch(SeekBar v){}});
    }
    void option(LinearLayout c,String title,String key,String[] labels,String[] values,String def){
        int pos=Arrays.asList(values).indexOf(draft.optString(key,def));if(pos<0)pos=0;
        final int selected=pos;LocalUi.button(a,c,title+": "+labels[pos]+" ▾",LocalUi.FIELD,()->LocalUi.choose(a,title,labels,selected,i->{put(key,values[i]);refreshGroup();}));
    }
    void pick(int request){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(request==SOURCE?"video/*":"*/*");if(request!=SOURCE)intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,request!=OVERLAY);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{a.startActivityForResult(intent,request);}catch(Exception e){a.toast(e.getMessage());}
    }
    boolean result(int request,int code,Intent data){
        if(request<SOURCE||request>SAVE)return false;
        if(code!=Activity.RESULT_OK||data==null)return true;
        if(request==SAVE){
            File saved=copyFile;copyFile=null;Uri dest=data.getData();if(saved==null||dest==null)return true;
            new Thread(()->{try(InputStream in=new FileInputStream(saved);OutputStream out=a.getContentResolver().openOutputStream(dest)){if(out==null)throw new IOException("Файл недоступен");LocalStudio.copy(in,out);a.runOnUiThread(()->a.toast("Копия сохранена"));}catch(Exception e){a.runOnUiThread(()->a.toast(e.getMessage()));}}).start();return true;
        }
        String key=request==SOURCE?"sources":request==BUMPER?"bumpers":request==AD?"ads":"slot"+slot;
        LinkedHashSet<String> list=new LinkedHashSet<>();if(request!=OVERLAY){JSONArray old=arr(key);for(int i=0;i<old.length();i++)list.add(old.optString(i));}
        ArrayList<Uri> uris=new ArrayList<>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)uris.add(data.getData());
        for(Uri u:uris){
            try{a.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}
            if(request==OVERLAY){put(key,u.toString());break;}else if(list.size()<60)list.add(u.toString());
        }
        if(request!=OVERLAY)put(key,new JSONArray(list));group=request==SOURCE?"video":request==OVERLAY?(slot<2?"signs":"overlays"):"cut";show(mode);return true;
    }
    void enqueue(){
        JSONArray src=arr("sources");if(src.length()==0){a.toast("Добавьте видео");return;}
        if((mode==0||mode==3)&&arr("bumpers").length()==0&&arr("ads").length()==0){a.toast("Добавьте хотя бы один эталон заставки или рекламы");return;}
        if(local.busy){a.toast("Дождитесь окончания распознавания или обработки звука");return;}
        int current=mode;final int count=current==2?1:src.length();
        new AlertDialog.Builder(a).setTitle("Запустить локальную обработку?").setMessage("Видео: "+count+". Результаты сохраняются на телефон. Во время длительной обработки Android покажет уведомление. Не выгружайте ClipForge принудительно.").setNegativeButton("Отмена",null).setPositiveButton("Запустить",(d,w)->{
            try{JSONObject cfg=new JSONObject(draft.toString());ArrayList<String> ids=new ArrayList<>();for(int i=0;i<count;i++)ids.add(engine.enqueue(current,src.optString(i),cfg).id);
                if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED&&!a.prefs.getBoolean("local_notification_requested",false)){a.prefs.edit().putBoolean("local_notification_requested",true).apply();a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},8720);}
                try{a.startForegroundService(new Intent(a,TaskMonitor.class).setAction(TaskMonitor.LOCAL_EXPORT).putStringArrayListExtra("local_ids",ids));}catch(Exception e){a.toast("Фоновое уведомление недоступно; оставьте приложение открытым");}exportFilter="active";exports();}catch(Exception e){a.toast(e.getMessage());}
        }).show();
    }
    void advanced(){
        if(engine.busy()||local.busy){a.toast("Сначала завершите локальную обработку");return;}
        SharedPreferences.Editor ed=a.getSharedPreferences("cf_editor_style",0).edit();
        if(draft.has("ratio")&&!"source".equals(draft.optString("ratio")))ed.putString("ratio",draft.optString("ratio"));
        if(draft.has("blur"))ed.putBoolean("blur",draft.optBoolean("blur"));
        if(draft.has("radius"))ed.putInt("radius",draft.optInt("radius"));
        if(draft.has("zoom"))ed.putFloat("scale",draft.optInt("zoom")/100f);
        for(int i=0;i<SLOTS.length;i++){if(draft.has("slot"+i))ed.putString("slot"+i,draft.optString("slot"+i));if(draft.has("key"+i))ed.putBoolean("key"+i,draft.optBoolean("key"+i));}ed.apply();
        local.editor();
    }
    void projects(){projects(()->show(mode));}
    void projects(Runnable back){populateProjects(local.screen("Проекты и черновики",back,3).content,()->projects(back));}
    void populateProjects(LinearLayout l,Runnable refresh){
        LinearLayout project=card(l,"Проекты и черновики");l=project;text(l,"Текущий черновик сохраняется автоматически. Исходники остаются в выбранных папках.");
        JSONObject projects;try{projects=new JSONObject(prefs.getString("projects","{}"));}catch(Exception e){projects=new JSONObject();}
        final JSONObject records=projects;
        button(l,"Резервная копия настроек проектов",()->FolderScreen.backup(a,new JSONObject[]{draft,records}));

        button(l,"Сохранить проект",()->{EditText input=new EditText(a);input.setSingleLine(true);input.setHint("Название проекта");new AlertDialog.Builder(a).setTitle("Название").setView(input).setPositiveButton("Сохранить",(d,x)->{String name=input.getText().toString().trim();if(name.isEmpty())return;try{records.put(name,new JSONObject(draft.toString()).put("mode",mode));prefs.edit().putString("projects",records.toString()).apply();refresh.run();}catch(Exception e){a.toast(e.getMessage());}}).setNegativeButton("Отмена",null).show();});
        Iterator<String> keys=records.keys();while(keys.hasNext()){String name=keys.next();button(l,name,()->new AlertDialog.Builder(a).setItems(new String[]{"Открыть","Удалить"},(d,x)->{if(x==0){try{draft=new JSONObject(records.getJSONObject(name).toString());prefs.edit().putString("draft",draft.toString()).apply();group="video";show(draft.optInt("mode",1));}catch(Exception e){a.toast(e.getMessage());}}else{records.remove(name);prefs.edit().putString("projects",records.toString()).apply();refresh.run();}}).show());}
        button(l,"Профессиональные проекты видеоредактора",()->advanced());
    }
    void youtube(){
        LinearLayout l=page("YouTube",()->local.home());
        text(l,"Прямой загрузчик YouTube пока работает только в режиме ПК. В локальном режиме можно открыть YouTube и добавить видео, которое уже сохранено на телефоне и разрешено к обработке.");
        button(l,"Открыть YouTube",()->{try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/")));}catch(Exception e){a.toast(e.getMessage());}});
        button(l,"Добавить готовое видео с телефона",()->{mode=1;put("current_mode",1);group="video";pick(SOURCE);});
    }
    String exportFilter="all";
    static final class ExportRow{
        final TextView status,details;final ProgressBar progress;
        ExportRow(TextView status,TextView details,ProgressBar progress){this.status=status;this.details=details;this.progress=progress;}
    }
    void exports(){
        LocalUi.Screen screen=local.screen("Центр экспорта",()->local.home(),1);
        LinearLayout l=screen.content;
        LinearLayout stats=card(l,null);LinearLayout metrics=LocalUi.row(a);
        TextView[] counts=new TextView[3];String[] labels={"Активные","В очереди","Готово"};
        for(int i=0;i<3;i++){LinearLayout cell=a.column();a.add(cell,LocalUi.muted(a,labels[i]),4);counts[i]=LocalUi.heading(a,"0",22);a.add(cell,counts[i],0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i<2)lp.rightMargin=a.dp(8);metrics.addView(cell,lp);}
        a.add(stats,metrics,10);
        Button cancel=LocalUi.button(a,stats,"Остановить все экспорты",LocalUi.DANGER,()->new AlertDialog.Builder(a).setTitle("Отменить очередь?").setPositiveButton("Остановить",(d,w)->engine.cancelAll()).setNegativeButton("Назад",null).show());
        cancel.setVisibility(View.GONE);
        LinearLayout special=card(l,"Отдельная обработка");TextView specialText=LocalUi.muted(a,"");a.add(special,specialText,0);special.setVisibility(View.GONE);
        LinearLayout list=a.column();a.add(l,list,0);Map<String,ExportRow> widgets=new HashMap<>();final String[] last={""};
        Runnable update=new Runnable(){public void run(){
            if(!screen.root.isAttachedToWindow())return;
            List<Job> jobs=engine.snapshot();special.setVisibility(local.busy?View.VISIBLE:View.GONE);specialText.setText(CfLanguage.tr(local.message));int active=0,queued=0,done=0;
            for(Job j:jobs){if("running".equals(j.state))active++;else if("queued".equals(j.state))queued++;else if("done".equals(j.state))done++;}
            counts[0].setText(""+active);counts[1].setText(""+queued);counts[2].setText(""+done);cancel.setVisibility(active+queued>0?View.VISIBLE:View.GONE);
            List<Job> shown=new ArrayList<>();for(Job j:jobs)if("all".equals(exportFilter)||"active".equals(exportFilter)&&j.pending()||"done".equals(exportFilter)&&"done".equals(j.state))shown.add(j);
            // Show running and queued first; completed jobs most recent first.
            shown.sort((x,y)->{int px="running".equals(x.state)?0:"queued".equals(x.state)?1:2,py="running".equals(y.state)?0:"queued".equals(y.state)?1:2;return px!=py?Integer.compare(px,py):px==2?Integer.compare(jobs.indexOf(y),jobs.indexOf(x)):0;});
            StringBuilder key=new StringBuilder(exportFilter);for(Job j:shown)key.append(j.id).append(j.state).append(j.outputs).append(j.files);
            if(!key.toString().equals(last[0])){
                last[0]=key.toString();list.removeAllViews();widgets.clear();
                if(shown.isEmpty()){LinearLayout empty=card(list,null);text(empty,"active".equals(exportFilter)?"Нет активных или ожидающих задач":"done".equals(exportFilter)?"Готовых экспортов пока нет":"Нет локальных задач");}
                for(Job j:shown){
                    LinearLayout c=card(list,j.name);
                    TextView status=a.label("",14,a.tone(3));a.add(c,status,7);
                    ProgressBar p=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);p.setMax(100);p.setProgressTintList(android.content.res.ColorStateList.valueOf(a.color(a.tone(3))));c.addView(p,new LinearLayout.LayoutParams(-1,a.dp(6)));
                    TextView details=LocalUi.muted(a,"");a.add(c,details,8);widgets.put(j.id,new ExportRow(status,details,p));
                    if(j.pending())LocalUi.button(a,c,"Остановить экспорт",LocalUi.DANGER,()->engine.cancel(j));
                    else for(File f:j.files)button(c,"Сохранить копию "+readyName(f),()->saveCopy(f));
                    for(String u:j.outputs)button(c,"Посмотреть видео",()->view(u));
                    if(j.source!=null&&!j.source.isEmpty())button(c,"Посмотреть исходник",()->view(j.source));
                }
            }
            for(Job j:shown){ExportRow row=widgets.get(j.id);if(row==null)continue;
                row.status.setText(CfLanguage.tr(j.message));row.status.setTextColor(a.color("error".equals(j.state)?LocalUi.ERROR:"done".equals(j.state)?"#32d39a":j.pending()?a.tone(3):LocalUi.MUTED));
                row.progress.setProgress(j.progress);row.details.setText(j.progress+"% · "+(j.outputs.size()+j.files.size())+" "+CfLanguage.tr("готовых файлов"));
            }
            handler.postDelayed(this,650);
        }};
        String[] ids={"all","active","done"},tabLabels={"Все","Активные","Готовые"};
        java.util.function.Consumer<String> filter=new java.util.function.Consumer<String>(){public void accept(String next){exportFilter=next;LocalUi.tabs(a,screen.top,tabLabels,ids,exportFilter,this);handler.removeCallbacks(update);list.post(update);}};
        LocalUi.tabs(a,screen.top,tabLabels,ids,exportFilter,filter);list.post(update);
    }
    void view(String uri){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(uri),"video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(i);}catch(Exception e){a.toast("Просмотр недоступен: "+e.getMessage());}}
    static String readyName(File f){return f.getName().replaceFirst("^(?:manual-)?[0-9a-fA-F-]{36}-","");}
    void saveCopy(File f){copyFile=f;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("video/mp4").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,readyName(f));a.startActivityForResult(i,SAVE);}
    void history(){
        LinearLayout l=local.screen("История готовых видео",()->local.home(),2).content;int n=0;for(Job j:engine.snapshot())if(!j.outputs.isEmpty()||!j.files.isEmpty()){LinearLayout c=card(l,j.name);for(String uri:j.outputs){n++;button(c,"Открыть "+displayName(a,Uri.parse(uri)),()->view(uri));}for(File f:j.files){n++;button(c,"Сохранить копию "+readyName(f),()->saveCopy(f));}}
        if(n==0)text(l,"Готовых файлов в локальной истории пока нет");button(l,"Открыть галерею / файлы",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE);a.startActivityForResult(i,7105);});
    }
    void statistics(){
        LinearLayout l=page("Статистика телефона",()->local.home());ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();a.getSystemService(ActivityManager.class).getMemoryInfo(mem);
        text(card(l,"Память и хранилище"),"RAM свободно: "+mem.availMem/1048576+" МБ / "+mem.totalMem/1048576+" МБ · Хранилище: "+a.getFilesDir().getUsableSpace()/1048576+" МБ свободно");
        int done=0,failed=0,waiting=0,outputs=0;for(Job j:engine.snapshot()){outputs+=j.outputs.size()+j.files.size();if("done".equals(j.state))done++;if("error".equals(j.state))failed++;if(j.pending())waiting++;}
        text(card(l,"Локальные задания"),"Готово: "+done+" · Ошибки: "+failed+" · Активные/в очереди: "+waiting+" · Файлов: "+outputs);
        button(l,"Центр экспорта",()->exports());
    }

    static final class Job{
        String id=UUID.randomUUID().toString(),source,name;volatile String state="queued",message="В очереди";int mode;volatile int progress=0;volatile boolean cancel=false;volatile long session=-1;
        String destination="";JSONObject cfg;final CopyOnWriteArrayList<File> files=new CopyOnWriteArrayList<>();final CopyOnWriteArrayList<String> outputs=new CopyOnWriteArrayList<>();
        boolean pending(){return "queued".equals(state)||"running".equals(state);}
        JSONObject json(){JSONObject j=new JSONObject();JSONArray retained=new JSONArray();for(File f:files)retained.put(f.getAbsolutePath());try{j.put("id",id).put("source",source).put("name",name).put("mode",mode).put("state",state).put("message",message).put("progress",progress).put("outputs",new JSONArray(outputs)).put("files",retained);}catch(Exception ignored){}return j;}
    }
    static final class Meta{int w,h;double duration;boolean audio;}
    static final class Mark {final double t;final int[] pixels;Mark(double t,int[] pixels){this.t=t;this.pixels=pixels;}}
    static final class Engine{
        static Engine instance;
        static synchronized Engine get(Context c){if(instance==null)instance=new Engine(c.getApplicationContext());return instance;}
        final Context c;final SharedPreferences prefs;final ExecutorService worker=Executors.newSingleThreadExecutor();final ArrayList<Job> jobs=new ArrayList<>();
        Engine(Context c){this.c=c;prefs=c.getSharedPreferences("cf_local_queue",0);File[] stale=c.getCacheDir().listFiles((dir,name)->name.matches("cf-work-[0-9a-f-]{36}"));if(stale!=null)for(File f:stale)LocalStudio.delete(f);
            try{JSONArray rows=new JSONArray(prefs.getString("history","[]"));for(int i=0;i<rows.length();i++){JSONObject x=rows.getJSONObject(i);Job j=new Job();j.id=x.optString("id");j.source=x.optString("source","");j.name=x.optString("name","Видео");j.state=x.optString("state");j.message=x.optString("message");j.progress=x.optInt("progress");
                if(j.pending()){j.state="interrupted";j.message="Прервано после закрытия процесса. Можно запустить заново из черновика.";}
                JSONArray uri=x.optJSONArray("outputs");if(uri!=null)for(int k=0;k<uri.length();k++)j.outputs.add(uri.optString(k));
                JSONArray stored=x.optJSONArray("files");if(stored!=null)for(int k=0;k<stored.length();k++){File f=new File(stored.optString(k));if(f.isFile()&&f.getCanonicalPath().startsWith(new File(c.getFilesDir(),"cf-local-ready").getCanonicalPath()+File.separator))j.files.add(f);}jobs.add(j);
            }}catch(Exception ignored){}
        }
        synchronized List<Job> snapshot(){
            ArrayList<Job> result=new ArrayList<>(jobs);SharedPreferences manual=c.getSharedPreferences("cf_local_manual",0);
            try{JSONArray rows=new JSONArray(manual.getString("history","[]"));for(int i=0;i<rows.length();i++){
                JSONObject x=rows.optJSONObject(i);if(x==null)continue;Job j=new Job();j.id=x.optString("id");j.name=x.optString("name","Видео");j.mode=2;j.state=x.optString("state");j.message=x.optString("message");j.progress=x.optInt("progress");String u=x.optString("uri");if(!u.isEmpty())j.outputs.add(u);String retained=x.optString("retained","");if(!retained.isEmpty()){File f=new File(retained);try{if(f.isFile()&&f.getCanonicalPath().startsWith(new File(c.getFilesDir(),"cf-local-ready").getCanonicalPath()+File.separator))j.files.add(f);}catch(IOException ignored){}}result.add(j);
            }
            if(com.tharunbirla.librecuts.services.ExportService.localRendering){
                JSONObject x=new JSONObject(manual.getString("active","{}"));Job j=new Job();j.id=x.optString("id","manual-active");j.mode=2;j.name=x.optString("name","Ручной монтаж");j.state="running";j.message=x.optBoolean("saving")?"Сохранение файла…":"Экспорт ручного монтажа";j.progress=x.optInt("progress");result.add(j);
            }}catch(Exception ignored){}return result;
        }
        synchronized boolean busy(){if(com.tharunbirla.librecuts.services.ExportService.localRendering)return true;for(Job j:jobs)if(j.pending())return true;return false;}
        synchronized void persist(){JSONArray rows=new JSONArray();for(Job j:jobs)rows.put(j.json());prefs.edit().putString("history",rows.toString()).apply();}
        synchronized Job enqueue(int mode,String source,JSONObject config)throws Exception{
            com.tharunbirla.librecuts.ClientLicense.require(c);
            if(com.tharunbirla.librecuts.services.ExportService.localRendering)throw new IOException("Дождитесь завершения ручного экспорта");Job j=new Job();j.mode=mode;j.source=source;j.name=stem(displayName(c,Uri.parse(source)));j.cfg=new JSONObject(config.toString());j.destination=com.tharunbirla.librecuts.StorageFolders.get(c,"exports");if(!j.destination.isEmpty())com.tharunbirla.librecuts.StorageFolders.require(c,j.destination);jobs.add(j);persist();worker.submit(()->run(j));return j;
        }
        void cancel(Job j){if(!j.pending())return;
            if(j.id.startsWith("manual-")){try{c.startService(new Intent(c,com.tharunbirla.librecuts.services.ExportService.class).setAction("com.clipforge.mobile.CANCEL_LOCAL_MANUAL"));}catch(Exception ignored){}return;}j.cancel=true;long id=j.session;if(id>=0)FFmpegKit.cancel(id);if("queued".equals(j.state)){j.state="cancelled";j.message="Отменено";persist();}}
        void cancelAll(){for(Job j:snapshot())cancel(j);}
        void verify(Job j)throws InterruptedIOException{if(j.cancel)throw new InterruptedIOException("Отменено");}
        void phase(Job j,String message,int pct){j.message=message;j.progress=Math.max(0,Math.min(100,pct));}
        File importFile(Job j,String value,File dir,String prefix)throws Exception{
            String ext=value.startsWith("builtin:")?value.substring(8):displayName(c,Uri.parse(value));int dot=ext.lastIndexOf('.');ext=dot>=0?ext.substring(dot).toLowerCase(Locale.ROOT):".media";if(!ext.matches("\\.[a-z0-9]{1,8}"))ext=".media";
            File file=new File(dir,prefix+ext);
            InputStream raw=value.startsWith("builtin:")?c.getAssets().open("cf_overlays/"+value.substring(8)):c.getContentResolver().openInputStream(Uri.parse(value));
            if(raw==null)throw new IOException("Не удалось открыть файл: "+value);
            try(InputStream in=raw;OutputStream out=new FileOutputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){verify(j);out.write(b,0,n);}}
            return file;
        }
        static Meta metadata(File f)throws Exception{
            Meta x=new Meta();MediaMetadataRetriever r=new MediaMetadataRetriever();
            try{r.setDataSource(f.getAbsolutePath());x.duration=Double.parseDouble(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION))/1000.;x.w=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));x.h=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));String rot=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);if("90".equals(rot)||"270".equals(rot)){int n=x.w;x.w=x.h;x.h=n;}x.audio="yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));}finally{r.release();}if(x.duration<=0||x.w<=0||x.h<=0)throw new IOException("Видео не распознано");return x;
        }
        static int[] pixels(Bitmap b){
            if(b==null)return null;Bitmap small=Bitmap.createScaledBitmap(b,16,12,true);int[] px=new int[192];small.getPixels(px,0,16,0,0,16,12);if(small!=b)small.recycle();b.recycle();return px;
        }
        static int[] frame(MediaMetadataRetriever r,double t){
            try{Bitmap b=null;if(Build.VERSION.SDK_INT>=27)try{b=r.getScaledFrameAtTime((long)(t*1000000),MediaMetadataRetriever.OPTION_CLOSEST,16,12);}catch(Exception ignored){}
                if(b==null)b=r.getFrameAtTime((long)(t*1000000),MediaMetadataRetriever.OPTION_CLOSEST);return pixels(b);
            }catch(Exception e){return null;}
        }
        static double distance(int[] a,int[] b){
            if(a==null||b==null)return 255;double n=0;for(int i=0;i<a.length;i++){int p=a[i],q=b[i];n+=Math.abs(Color.red(p)-Color.red(q))+Math.abs(Color.green(p)-Color.green(q))+Math.abs(Color.blue(p)-Color.blue(q));}return n/(3*a.length);
        }
        List<int[]> references(Job j,JSONArray arr,File dir,String prefix)throws Exception{
            List<int[]> out=new ArrayList<>();if(arr==null)return out;
            for(int k=0;k<arr.length();k++){
                verify(j);File f=importFile(j,arr.optString(k),dir,prefix+k);
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),bounds);
                if(bounds.outWidth>0&&bounds.outHeight>0){BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=Math.max(1,Integer.highestOneBit(Math.max(bounds.outWidth,bounds.outHeight)/64));int[] px=pixels(BitmapFactory.decodeFile(f.getAbsolutePath(),opt));if(px!=null)out.add(px);}
                else{Meta m=metadata(f);MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(f.getAbsolutePath());double step=Math.max(.5,m.duration/120);for(double t=0;t<m.duration;t+=step){verify(j);int[] px=frame(r,t);if(px!=null)out.add(px);}}finally{r.release();}}
            }return out;
        }
        static double best(int[] a,List<int[]> refs){double d=255;for(int[] b:refs)d=Math.min(d,distance(a,b));return d;}
        List<LocalRender.Range> matches(Job j,File file,double duration,List<int[]> refs,String name)throws Exception{
            List<LocalRender.Range> out=new ArrayList<>();if(refs.isEmpty())return out;
            MediaMetadataRetriever r=new MediaMetadataRetriever();double step=.5,start=-1,last=-1;int hits=0;double threshold=8+j.cfg.optInt("sensitivity",45)*.35;
            try{r.setDataSource(file.getAbsolutePath());for(double t=0;t<duration;t+=step){verify(j);int[] px=frame(r,t);if(px!=null&&best(px,refs)<=threshold){if(start<0){start=t;hits=0;}last=t;hits++;}else if(start>=0&&t-last>step+.01){if(hits>=2)out.add(new LocalRender.Range(Math.max(0,start-step/2),Math.min(duration,last+step/2)));start=-1;}
                if(((int)(t*2))%20==0)phase(j,name+" · "+Math.min(99,(int)(t*100/duration))+"%",(int)(t*20/duration));}
                if(start>=0&&hits>=2)out.add(new LocalRender.Range(Math.max(0,start-step/2),Math.min(duration,last+step/2)));
            }finally{r.release();}return out;
        }
        List<Double> scenes(Job j,File file,double duration)throws Exception{
            double threshold=.60-.0045*Math.max(1,Math.min(100,j.cfg.optInt("sceneSensitivity",45)));
            phase(j,"Поиск смены сцен…",0);
            FFmpegSession session=ff(j,new String[]{"-hide_banner","-nostdin","-threads","2","-i",file.getAbsolutePath(),"-map","0:v:0","-an","-sn","-vf","scale=160:-2:flags=fast_bilinear,select=gt(scene\\,"+LocalRender.f(threshold)+"),showinfo","-f","null","-"},duration,0,20,360);
            List<Double> cuts=new ArrayList<>();String logs=session.getAllLogsAsString();
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("pts_time:([0-9.eE+\\-]+)").matcher(logs==null?"":logs);
            while(m.find()){double t=Double.parseDouble(m.group(1));if(t>.01&&t<duration-.01&&(cuts.isEmpty()||t-cuts.get(cuts.size()-1)>=.08))cuts.add(t);if(cuts.size()>5000)throw new IOException("Слишком много смен сцен. Уменьшите чувствительность.");}
            return cuts;
        }
        List<List<LocalRender.Range>> candidates(Job j,File file,double duration)throws Exception{
            if(duration<1)return Collections.emptyList();double length=Math.min(61,duration),step=Math.max(2,duration/180),deadline=SystemClock.elapsedRealtime()+180000;
            MediaMetadataRetriever r=new MediaMetadataRetriever();ArrayList<Double> motion=new ArrayList<>();int[] prev=null;
            try{r.setDataSource(file.getAbsolutePath());for(double t=0;t<duration;t+=step){verify(j);if(SystemClock.elapsedRealtime()>deadline)throw new IOException("Поиск моментов: превышено время анализа");int[] px=frame(r,t);motion.add(prev==null||px==null?0.:distance(prev,px));prev=px;phase(j,"Оценка движения · "+Math.min(99,(int)(t*100/duration))+"%",(int)(t*20/duration));}}finally{r.release();}
            ArrayList<double[]> best=new ArrayList<>();for(int i=0;i<motion.size();i++){double start=Math.min(i*step,Math.max(0,duration-length));double score=0;for(int k=i;k<Math.min(motion.size(),i+Math.max(1,(int)Math.ceil(length/step)));k++)score+=motion.get(k);if(score>0)best.add(new double[]{start,score});}
            best.sort((x,y)->Double.compare(y[1],x[1]));List<List<LocalRender.Range>> result=new ArrayList<>();List<LocalRender.Range> used=new ArrayList<>();
            for(double[] x:best){boolean overlap=false;for(LocalRender.Range u:used)if(x[0]<u.end&&x[0]+length>u.start)overlap=true;if(overlap)continue;LocalRender.Range v=new LocalRender.Range(x[0],x[0]+length);used.add(v);result.add(Collections.singletonList(v));if(result.size()>=Math.max(1,Math.min(5,j.cfg.optInt("candidates",3))))break;}return result;
        }
        FFmpegSession ff(Job j,String[] args,double duration,int base,int span)throws Exception{return ff(j,args,duration,base,span,0);}
        FFmpegSession ff(Job j,String[] args,double duration,int base,int span,int seconds)throws Exception{
            verify(j);long deadline=SystemClock.elapsedRealtime()+seconds*1000L;CountDownLatch latch=new CountDownLatch(1);AtomicReference<FFmpegSession> result=new AtomicReference<>();
            FFmpegSession session=FFmpegKit.executeWithArgumentsAsync(args,done->{result.set(done);latch.countDown();},log->{},stats->{if(duration>0)j.progress=Math.min(99,base+(int)(Math.min(1,stats.getTime()/1000.0/duration)*span));});
            j.session=session.getSessionId();if(j.cancel)FFmpegKit.cancel(j.session);
            while(!latch.await(250,TimeUnit.MILLISECONDS)){if(j.cancel)FFmpegKit.cancel(j.session);if(seconds>0&&SystemClock.elapsedRealtime()>deadline){FFmpegKit.cancel(j.session);latch.await(5,TimeUnit.SECONDS);j.session=-1;throw new IOException("Превышено время анализа");}}
            j.session=-1;verify(j);FFmpegSession done=result.get();
            if(done==null||!ReturnCode.isSuccess(done.getReturnCode())){
                String log=done==null?"":done.getAllLogsAsString();if(log==null)log="";throw new IOException("FFmpeg: "+log.substring(Math.max(0,log.length()-650)));
            }return done;
        }
        LocalRender.Style style(Job j){
            JSONObject x=j.cfg;LocalRender.Style s=new LocalRender.Style();s.ratio=x.optString("ratio","9:16");s.resolution=x.optInt("resolution",720);s.fps=x.optInt("fps",30);s.threads=Math.max(1,Math.min(4,x.optInt("threads",2)));s.zoom=x.optInt("zoom",100)/100.;s.blur=x.optBoolean("blur",true);s.blurRadius=x.optInt("radius",24);
            s.brightness=x.optInt("brightness",0)/100.;s.contrast=x.optInt("contrast",100)/100.;s.saturation=x.optInt("saturation",100)/100.;s.denoise=x.optBoolean("denoise");s.voice=x.optBoolean("voice");s.normalize=x.optBoolean("normalize");s.sharpen=x.optBoolean("sharpen");s.stripMetadata=j.mode==6&&x.optBoolean("metadata");s.speed=j.mode==6?x.optInt("speed",100)/100.:1;return s;
        }
        List<LocalRender.Overlay> overlays(Job j,File dir)throws Exception{
            ArrayList<LocalRender.Overlay> out=new ArrayList<>();for(int i=0;i<SLOTS.length;i++){String raw=j.cfg.optString("slot"+i,"off");if("off".equals(raw))continue;File f=importFile(j,raw,dir,"overlay"+i);boolean video=false;double duration=0;try{duration=metadata(f).duration;video=true;}catch(Exception ignored){}
                boolean loop=i<2;double start=i==2?.5:i==3?1.5:0;double x=i==0?.17:i==1?.85:.5,y=i<2?.9:i==3?.68:.55;
                LocalRender.Overlay o=new LocalRender.Overlay(f.getAbsolutePath(),video,loop,j.cfg.optBoolean("key"+i,"builtin:social.mp4".equals(raw)),start,duration,x,y,j.cfg.optInt("width"+i,i==0?30:i==1?20:55)/100.,i<2?.20:.40);out.add(o);
            }return out;
        }
        void run(Job j){
            if(j.cancel){j.state="cancelled";persist();return;}j.state="running";persist();File dir=new File(c.getCacheDir(),"cf-work-"+j.id);dir.mkdirs();
            try{
                phase(j,"Копирование исходника…",0);File file=importFile(j,j.source,dir,"source");Meta m=metadata(file);LocalRender.Style style=style(j);
                List<List<LocalRender.Range>> clips;
                String kind=j.mode==0?j.cfg.optString("cutKind","bumper"):"bumper";
                if(j.mode==0&&!"bumper".equals(kind)){
                    boolean any="scene".equals(kind)&&j.cfg.optBoolean("sceneAny",true);
                    double min=any||"excerpt".equals(kind)?1:Double.parseDouble(j.cfg.optString("autoMin","61").replace(',','.')),max=any||"excerpt".equals(kind)?1:Double.parseDouble(j.cfg.optString("autoMax","90").replace(',','.'));
                    clips=LocalRender.plan(m.duration,kind,min,max,any,"excerpt".equals(kind)?LocalRender.parseTime(j.cfg.optString("autoFrom","00:00")):0,"excerpt".equals(kind)?LocalRender.parseTime(j.cfg.optString("autoTo","01:01")):0,"scene".equals(kind)?scenes(j,file,m.duration):Collections.emptyList());
                }else if(j.mode==0||j.mode==3){List<int[]> br=references(j,j.cfg.optJSONArray("bumpers"),dir,"bumper"),ar=references(j,j.cfg.optJSONArray("ads"),dir,"ad");List<LocalRender.Range> b=matches(j,file,m.duration,br,"Поиск заставок"),ads=matches(j,file,m.duration,ar,"Поиск рекламы");if(b.isEmpty()&&ads.isEmpty())throw new IOException("Эталоны не найдены. Проверьте эталоны или чувствительность.");clips=LocalRender.auto(m.duration,b,ads,61,j.cfg.optBoolean("outro",true));}
                else if(j.mode==4)clips=candidates(j,file,m.duration);
                else if(j.mode==2){
                    clips=new ArrayList<>();JSONArray ranges=j.cfg.optJSONArray("ranges");List<LocalRender.Range> keep=new ArrayList<>();
                    if(ranges!=null)for(int k=0;k<ranges.length();k++){JSONObject p=ranges.optJSONObject(k);if(p==null)continue;double a=p.optDouble("start"),b=p.optDouble("end");if(!Double.isFinite(a)||!Double.isFinite(b)||a<0||a>=m.duration||b<=a)throw new IOException("Участок вне длительности исходника");keep.add(new LocalRender.Range(a,Math.min(m.duration,b)));}
                    if(keep.isEmpty())keep.add(new LocalRender.Range(0,m.duration));
                    if(j.cfg.optBoolean("joinRanges",true))clips.add(keep);else for(LocalRender.Range r:keep)clips.add(Collections.singletonList(r));
                }else{clips=new ArrayList<>();clips.add(Collections.singletonList(new LocalRender.Range(0,m.duration)));}
                if(clips.isEmpty())throw new IOException("Не найдено подходящих клипов. Проверьте настройки и исходник.");
                if(j.cfg.optBoolean("pauses")&&m.audio){
                    phase(j,"Поиск пауз…",20);FFmpegSession result=ff(j,new String[]{"-hide_banner","-nostdin","-threads","2","-i",file.getAbsolutePath(),"-map","0:a:0","-vn","-af","silencedetect=noise=-35dB:d=0.8","-f","null","-"},0,20,0);List<LocalRender.Range> cuts=LocalRender.silence(result.getAllLogsAsString(),m.duration);
                    List<List<LocalRender.Range>> kept=new ArrayList<>();for(List<LocalRender.Range> old:clips){List<LocalRender.Range> next=new ArrayList<>();for(LocalRender.Range r:old)next.addAll(LocalRender.subtract(r,cuts));double min=(j.mode==3||(j.mode==0&&"bumper".equals(kind)))?61:.5;if(LocalRender.length(next)>=min)kept.add(next);else if(LocalRender.length(old)>=min)kept.add(old);}
                    clips=kept;
                }
                if(clips.isEmpty())throw new IOException("После фильтрации не осталось видео");List<LocalRender.Overlay> overlays=overlays(j,dir);
                for(int i=0;i<clips.size();i++){
                    verify(j);List<LocalRender.Range> clip=clips.get(i);File out=new File(dir,"out-"+i+".mp4");String name=j.name+(clips.size()>1?String.format(Locale.ROOT," - %02d",i+1):"")+".mp4";
                    phase(j,"Кодирование "+(i+1)+"/"+clips.size(),20+i*75/clips.size());
                    ff(j,LocalRender.command(file.getAbsolutePath(),out.getAbsolutePath(),m.w,m.h,m.audio,clip,style,overlays),LocalRender.length(clip)/style.speed,20+i*75/clips.size(),Math.max(1,75/clips.size()));
                    verify(j);save(j,out,name);persist();
                }
                j.state="done";phase(j,!j.files.isEmpty()?"Готово · сохраните копию":"Готово · сохранено на телефоне",100);
            }catch(Exception|LinkageError e){j.state=j.cancel?"cancelled":"error";j.message=j.cancel?"Отменено":String.valueOf(e.getMessage());}
            finally{j.session=-1;LocalStudio.delete(dir);persist();}
        }
        void save(Job j,File f,String name)throws Exception{
            if(f.length()==0)throw new IOException("FFmpeg не создал видео");
            if(!j.destination.isEmpty()){
                try{
                    Uri uri=com.tharunbirla.librecuts.StorageFolders.copy(c,j.destination,name,"video/mp4",f,()->verify(j));
                    j.outputs.add(uri.toString());return;
                }catch(Exception e){
                    if(!j.cancel){
                        File dir=new File(c.getFilesDir(),"cf-local-ready");dir.mkdirs();
                        File dst=new File(dir,j.id+"-"+name);
                        if(f.renameTo(dst)){j.files.add(dst);persist();}
                    }
                    throw e;
                }
            }

            if(Build.VERSION.SDK_INT>=29){
                ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.DISPLAY_NAME,name);cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/ClipForge");cv.put(MediaStore.Video.Media.IS_PENDING,1);
                Uri uri=c.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Не удалось создать файл в галерее");
                try(InputStream in=new FileInputStream(f);OutputStream out=c.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Не удалось сохранить");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){verify(j);out.write(b,0,n);}}catch(Exception e){c.getContentResolver().delete(uri,null,null);throw e;}
                ContentValues ready=new ContentValues();ready.put(MediaStore.Video.Media.IS_PENDING,0);c.getContentResolver().update(uri,ready,null,null);j.outputs.add(uri.toString());
            }else{
                File dir=new File(c.getFilesDir(),"cf-local-ready");dir.mkdirs();File dst=new File(dir,j.id+"-"+name);if(!f.renameTo(dst))throw new IOException("Не удалось сохранить файл");j.files.add(dst);if(j.cfg.optJSONArray("sources")!=null&&j.mode==0)j.message="Готово. Сохраните копию из центра экспорта.";
            }
        }
    }
}
