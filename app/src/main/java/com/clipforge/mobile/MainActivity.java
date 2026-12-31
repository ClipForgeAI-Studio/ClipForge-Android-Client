package com.clipforge.mobile;
import android.app.*;import android.os.*;import android.content.*;import android.net.Uri;import android.webkit.*;import android.widget.*;import android.view.*;import java.net.*;import java.io.*;
public class MainActivity extends Activity {
 final SeasonalDecor seasonal=new SeasonalDecor(this);
 boolean client(){return com.tharunbirla.librecuts.ClientLicense.isClient(this);}
 int remoteCheck=0;
 void guardRemote(Runnable run){
  if(!LicenseScreen.allow(this))return;
  if(!client()){run.run();return;}
  String base;try{base=validated(prefs.getString("url",""));}catch(Exception e){toast(e.getMessage());settings();return;}
  int request=++remoteCheck;
  new Thread(()->{try{com.tharunbirla.librecuts.ClientLicense.requireServer(this,base);runOnUiThread(()->{if(!isFinishing()&&request==remoteCheck&&LicenseScreen.allow(this))run.run();});}
   catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&request==remoteCheck)toast(e.getMessage());});}}).start();
 }

 PowerScreen power;
 LocalStudio localStudio;
 LocalStudio localStudio(){if(localStudio==null)localStudio=new LocalStudio(this);return localStudio;}
 void newUpdaterSettings(){new Updater(this).settings();}
 StudioScreen studio;
 StudioScreen studio(){if(studio==null)studio=new StudioScreen(this);return studio;}
 void openStudio(){guardRemote(()->studio().show());}
 void suspendMainPreview(){if(web!=null&&same(web.getUrl()))web.evaluateJavascript("window.cfSuspendManualPreview&&window.cfSuspendManualPreview()",null);pauseMainPreview();}
 void pauseMainPreview(){if(web!=null&&same(web.getUrl()))web.evaluateJavascript("(function(){try{if(window.clipForgeProPreview){window.clipForgeProPreview.video.pause();}document.querySelectorAll('video,audio').forEach(v=>v.pause());if(typeof state!=='undefined')state.isPlaying=false;}catch(e){}})()",null);}
 WebView web; EditText address,mac,broadcast; TextView status; android.content.SharedPreferences prefs; ValueCallback<Uri[]> chooser; String origin=""; Uri pendingDownload; String downloadName;
 void toast(String s){android.widget.FrameLayout root=findViewById(android.R.id.content); if(root==null){Toast.makeText(this,CfLanguage.tr(s),Toast.LENGTH_LONG).show();return;} TextView t=label(s,14,"#ffffff");t.setPadding(dp(16),dp(12),dp(16),dp(12));t.setBackground(bg(tone(2),16));android.widget.FrameLayout.LayoutParams lp=new android.widget.FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);lp.setMargins(dp(16),0,dp(16),dp(68));root.addView(t,lp);t.setTranslationY(dp(40));t.setAlpha(0);t.animate().translationY(0).alpha(1).setDuration(220).start();t.postDelayed(()->t.animate().alpha(0).setDuration(200).withEndAction(()->root.removeView(t)).start(),3200);}
 EditText field(LinearLayout l,String hint,String value){add(l,label(hint,13,"#9699ad"),3);EditText e=new EditText(this);e.setSingleLine(true);e.setHint(CfLanguage.tr(hint));e.setText(value);e.setTextColor(color("#f0effa"));e.setHintTextColor(color("#9699ad"));e.setBackground(bg(tone(1),12));e.setPadding(dp(12),dp(10),dp(12),dp(10));add(l,e,12);return e;}
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(CfLanguage.tr(s));b.setAllCaps(false);b.setTextColor(color("#f0effa"));b.setBackground(bg(tone(1),12));b.setMinHeight(dp(48));add(l,b,10);b.setOnClickListener(v->r.run());}
 void buttonInRow(LinearLayout row,String title,Runnable action){Button b=new Button(this);b.setText(CfLanguage.tr(title));b.setAllCaps(false);b.setTextColor(color("#f0effa"));b.setBackground(bg(tone(1),12));b.setMinHeight(dp(44));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.setMargins(dp(6),0,dp(6),dp(6));row.addView(b,lp);b.setOnClickListener(v->action.run());}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("settings",0);CfLanguage.init(this);if(!LicenseScreen.allow(this))return;
  getWindow().setStatusBarColor(color("#09090f"));getWindow().setNavigationBarColor(color("#09090f"));
  android.widget.FrameLayout splash=new android.widget.FrameLayout(this);
  splash.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{color("#09090f"),color("#171125"),color("#09090f")}));
  LinearLayout center=column();center.setGravity(Gravity.CENTER);center.setPadding(dp(24),0,dp(24),0);
  splash.addView(center,new android.widget.FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.splash_brand);logo.setContentDescription("ClipForge AI");center.addView(logo,new LinearLayout.LayoutParams(dp(88),dp(88)));
  TextView title=label("ClipForge AI",30,"#f4efff");title.setGravity(Gravity.CENTER);title.setTypeface(null,1);title.setPadding(0,dp(18),0,0);add(center,title,5);
  TextView subtitle=label("Мобильная видеостудия",14,"#b9accf");subtitle.setGravity(Gravity.CENTER);add(center,subtitle,20);
  ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(color("#b2a0ff")));center.addView(progress,new LinearLayout.LayoutParams(dp(112),dp(4)));
  setContentView(splash);center.setAlpha(0f);center.animate().alpha(1f).setDuration(220).start();
  new Handler(Looper.getMainLooper()).postDelayed(()->{if(!isFinishing()&&!isDestroyed()){boolean openUpdate=getIntent()!=null&&getIntent().getBooleanExtra("cf_open_update",false);if(prefs.getString("work_mode","").isEmpty()||!prefs.getBoolean("remember_mode",true))localStudio().choose();else{home();handleLaunch(getIntent());}if(openUpdate){if(getIntent().getBooleanExtra("cf_open_update",false))handleLaunch(getIntent());}else if(prefs.getBoolean("update_auto",true))new Updater(this).check(false);}},850);
 }
 String[][] palettes={{"#101116","#1c1e28","#30254c","#b2a0ff"},{"#000000","#151515","#242033","#b2a0ff"},{"#0c161d","#172b35","#153c49","#22d3ee"},{"#160e12","#301e25","#48232f","#ff526d"},{"#0d1324","#1c2945","#243b60","#60a5fa"},{"#0c1713","#19332a","#214537","#34d399"},{"#0e1116","#181d25","#2b323d","#35d99a"},{"#090c0d","#161c20","#465158","#27e589"},{"#071111","#122321","#29514a","#24dbae"},{"#0b1020","#151e34","#41465f","#75ebcd"},{"#0a1011","#161e20","#3d4d4c","#17ef8b"}};
 String[] themeNames={"Original Purple","AMOLED Black","Cyber Cyan","Crimson Red","Midnight Blue","Emerald","Графит + зелёный","Titanium Forge","Cinematic Studio","Aurora Vision","Titanium × Cinematic"};
 int themeIndex(){return Math.max(0,Math.min(palettes.length-1,prefs.getInt("theme",10)));}
 String tone(int i){return palettes[themeIndex()][i];}
 void feedback(View v){}
 void animate(View v){v.setAlpha(0f);v.animate().alpha(1f).setDuration(180).start();}
 int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 int color(String c){return android.graphics.Color.parseColor(c);}
 android.graphics.drawable.GradientDrawable bg(String c,int r){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color(c));d.setCornerRadius(dp(r));return d;}
 TextView label(String text,int size,String c){TextView t=new TextView(this);t.setText(CfLanguage.tr(text));t.setTextSize(size);t.setTextColor(color(c));return t;}
 LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 void pad(LinearLayout l,int n){l.setPadding(dp(n),dp(n),dp(n),dp(n));}
 void add(LinearLayout l,View v,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(gap);l.addView(v,p);}
 String[] names={"Авто-нарезка","Ручной монтаж","Водяные знаки","Полный автомат","YouTube","ИИ-уникализация","Вирусные моменты","Управление ПК","История","Статистика"};
 String[] symbols={"✂","▤","▱","ϟ","▶","✦","✧","▣"};
 String[] colors={"#b2a0ff","#69baff","#4ed8ba","#ffc36a","#ff727e","#c98bff","#f0a4dc","#79b9ff","#b2a0ff","#4ed8ba"};
 int[] mapping={0,2,1,3,5,6,4,9,7,8}; int active=0; boolean toolOpen=false; boolean ready=false;
 void home(){remoteCheck++;if(!LicenseScreen.allow(this))return;if(localStudio().local()){localStudio().home();return;}nativeSettingsPage=false;if(toolOpen)suspendMainPreview();if(power!=null)power.close();selectionGeneration++;toolOpen=false;getWindow().setStatusBarColor(color(tone(0)));getWindow().setNavigationBarColor(color(tone(0)));LinearLayout root=column();if(themeIndex()>=7)root.setBackground(getDrawable(LocalUi.themeArt(this)));else root.setBackgroundColor(color(tone(0)));ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout l=column();pad(l,16);sc.addView(l);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);seasonal.mount(root,0);animate(root);
 LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);ImageView brandIcon=new ImageView(this);brandIcon.setImageResource(R.drawable.cf71_titanium);brandIcon.setContentDescription("ClipForge AI");LinearLayout.LayoutParams iconLp=new LinearLayout.LayoutParams(dp(48),dp(48));iconLp.rightMargin=dp(12);header.addView(brandIcon,iconLp);LinearLayout brandBlock=column();TextView brand=label(client()?"ClipForge CLIENT":"ClipForge OWNER",21,"#e9e5ff");brand.setTypeface(null,1);add(brandBlock,brand,3);String version="";try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception ignored){}add(brandBlock,label("Мобильная студия · "+version,12,"#9699ad"),0);header.addView(brandBlock,new LinearLayout.LayoutParams(0,-2,1));TextView gear=label("⚙",26,tone(3));gear.setGravity(Gravity.CENTER);gear.setContentDescription(CfLanguage.tr("Настройки"));gear.setOnClickListener(v->settings());StudioCards.Icon bell=new StudioCards.Icon(this,"bell",tone(3));header.addView(bell,new LinearLayout.LayoutParams(dp(36),dp(36)));bell.setContentDescription(CfLanguage.tr("Уведомления"));bell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);bell.setOnClickListener(v->NotificationCenter.show(this,false));header.addView(gear,new LinearLayout.LayoutParams(dp(40),dp(48)));add(l,header,16);

 LinearLayout connection=column();pad(connection,14);connection.setBackground(bg(tone(1),16));LinearLayout statusRow=new LinearLayout(this);TextView st=label("● Проверка подключения…",14,"#9699ad");statusRow.addView(st,new LinearLayout.LayoutParams(0,-2,1));ToolIcon wifi=new ToolIcon(12,"#35d399");statusRow.setGravity(Gravity.CENTER_VERTICAL);statusRow.addView(wifi,new LinearLayout.LayoutParams(dp(24),dp(24)));add(connection,statusRow,12);LinearLayout metrics=new LinearLayout(this);TextView[] values=new TextView[3];ProgressBar[] bars=new ProgressBar[3];String[] keys={"CPU","GPU","RAM"};for(int i=0;i<3;i++){LinearLayout cell=column();add(cell,label(keys[i],13,"#9699ad"),6);values[i]=label("—",23,"#f0effa");values[i].setTypeface(null,1);add(cell,values[i],8);bars[i]=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bars[i].setMax(100);bars[i].setProgressDrawable(metricTrack());cell.addView(bars[i],new LinearLayout.LayoutParams(-1,dp(6)));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);if(i<2)cp.rightMargin=dp(12);metrics.addView(cell,cp);}add(connection,metrics,12);View rule=new View(this);rule.setBackgroundColor(color("#373b49"));LinearLayout.LayoutParams ruleLp=new LinearLayout.LayoutParams(-1,dp(1));ruleLp.bottomMargin=dp(10);connection.addView(rule,ruleLp);LinearLayout tempRow=new LinearLayout(this);tempRow.setGravity(Gravity.CENTER_VERTICAL);tempRow.addView(new ToolIcon(14,tone(3)),new LinearLayout.LayoutParams(dp(22),dp(24)));TextView tempLabel=label("Температура GPU",13,"#9699ad");tempRow.addView(tempLabel,new LinearLayout.LayoutParams(0,-2,1));TextView temp=label("—",15,"#f0effa");temp.setTypeface(null,1);temp.setGravity(Gravity.END);tempRow.addView(temp);add(connection,tempRow,0);add(l,connection,12);LinearLayout tasks=column();add(l,tasks,12);pollTasks(tasks);pollHardware(values,bars,temp,st,wifi);
 button(l,"Производительность ПК",()->showPerformance());
 add(l,label("Инструменты",18,"#ffffff"),10);
 if(client()){String[] labels=new String[9],ink=new String[9];int[] icons=new int[9],map=new int[9];int[] original={0,1,2,3,4,5,6,7,10,13};int j=0;for(int i=0;i<mapping.length;i++)if(mapping[i]!=9){labels[j]=names[i];ink[j]=colors[i];icons[j]=original[i];map[j++]=mapping[i];}LocalUi.tiles(this,l,labels,icons,ink,map,this::openTool);}else LocalUi.tiles(this,l,names,new int[]{0,1,2,3,4,5,6,7,10,13},colors,mapping,this::openTool);
 root.addView(navigation(0));}
 LinearLayout navigation(int selected){LinearLayout nav=new LinearLayout(this);nav.setBackgroundColor(color(tone(1)));String[] n={"Главная","Экспорт","История","Настройки"};for(int i=0;i<4;i++){final int k=i;LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(62));item.setPadding(dp(2),dp(5),dp(2),dp(5));String ink=i==selected?tone(3):"#9699ad";item.addView(new ToolIcon(8+i,ink));TextView t=label(n[i],12,ink);t.setGravity(Gravity.CENTER);item.addView(t);t.setSingleLine(false);nav.addView(item,new LinearLayout.LayoutParams(0,-2,1));item.setSelected(i==selected);item.setContentDescription(CfLanguage.tr(n[i]));item.setOnClickListener(v->{feedback(v);if(k==0)home();else if(k==1)exportCenter();else if(k==2)openTool(7);else settings();});}return nav;}
 void settings(){remoteCheck++;if(!LicenseScreen.allow(this))return;if(localStudio().local()){localStudio().settings();return;}nativeSettingsPage=false;if(toolOpen)suspendMainPreview();if(power!=null)power.close();selectionGeneration++;toolOpen=false;LinearLayout l=column();pad(l,16);l.setBackgroundColor(color(tone(0)));ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);seasonal.mount(l,0);add(l,label("Настройки подключения",23,"#e9e5ff"),16);button(l,seasonal.motionLabel(),()->{seasonal.toggleMotion();settings();});button(l,"Режим работы · ПК",()->localStudio().choose());button(l,"Лицензия CLIENT",()->LicenseScreen.show(this));button(l,"Локальные ИИ-модели",()->localStudio().models(false));button(l,"Папки телефона",()->FolderScreen.show(this,this::settings));add(l,label("Файлы на ПК: настройки папок в ClipForge на компьютере.",13,"#9699ad"),8);button(l,CfLanguage.tr("Тема:")+" "+CfLanguage.tr(themeNames[themeIndex()]),()->new AlertDialog.Builder(this).setTitle(CfLanguage.tr("Оформление")).setSingleChoiceItems(CfLanguage.items(themeNames),themeIndex(),(d,i)->{save();prefs.edit().putInt("theme",i).apply();d.dismiss();settings();}).show());button(l,"Язык: "+CfLanguage.display(),()->new AlertDialog.Builder(this).setTitle(CfLanguage.tr("Язык интерфейса")).setSingleChoiceItems(new String[]{"UA — Українська","RU — Русский","ENG — English"},CfLanguage.index(),(d,i)->{save();CfLanguage.set(this,i);d.dismiss();settings();}).show());button(l,"Обновление приложения",()->{save();newUpdaterSettings();});button(l,"Инструкция по приложению",()->AppGuide.show(this));button(l,"Уведомления о задачах",()->{try{validated(address.getText().toString().trim());save();guardRemote(()->NotificationCenter.show(this,true));}catch(Exception e){toast(e.getMessage());}});button(l,"Диагностика",()->diagnostics());button(l,"Кодировщики ПК",()->{try{validated(address.getText().toString().trim());save();EncoderScreen.remote(this);}catch(Exception e){toast(e.getMessage());}});button(l,"Производительность",()->{try{validated(address.getText().toString().trim());save();showPerformance(true);}catch(Exception e){toast(e.getMessage());}});button(l,"Статистика",()->openTool(8));add(l,label("Подключение к ПК",18,tone(3)),10);address=field(l,"Адрес сервера",prefs.getString("url",""));mac=field(l,"MAC компьютера",prefs.getString("mac",""));broadcast=field(l,"Broadcast",prefs.getString("broadcast",""));button(l,"Сохранить и вернуться",()->{try{validated(address.getText().toString().trim());save();home();}catch(Exception e){toast(e.getMessage());}});button(l,"Назад",()->home());}
 void openTool(int i){if(!LicenseScreen.allow(this))return;if(client()&&i==9){toast("Управление питанием доступно в OWNER");return;}if(localStudio().local()){localStudio().workspace().open(i);return;}nativeSettingsPage=false;if(i==9){if(toolOpen)suspendMainPreview();if(power==null)power=new PowerScreen(this);power.show();return;}if(i==2){new android.app.AlertDialog.Builder(this).setTitle(CfLanguage.tr("Ручной монтаж")).setItems(CfLanguage.items(new String[]{"ClipForge Studio — видеоредактор на ПК","Ручной монтаж — на ПК","Локальный редактор LibreCuts — без ПК"}),(dialog,which)->{if(which==0)openStudio();else if(which==1)openWebTool(2);else{suspendMainPreview();Intent edit=new Intent();edit.setClassName(this,"com.tharunbirla.librecuts.MainActivity");startActivity(edit);}}).show();return;}openWebTool(i);}
 void openWebTool(int i){guardRemote(()->openWebToolReady(i));}
 void openWebToolReady(int i){if(localStudio().local()){localStudio().home();return;}if(toolOpen&&active!=i)suspendMainPreview();if(power!=null)power.close();if(studio!=null&&studio.isOpen())studio.detach();active=i;try{String next=validated(prefs.getString("url",""));if(web!=null&&!next.equals(origin)){web.destroy();web=null;ready=false;}origin=next;}catch(Exception e){toast(e.getMessage());settings();return;}connect();}
 int selectionGeneration=0;
 void selectTool(WebView v,int attempt){selectTool(v,attempt,++selectionGeneration,active);}
 void selectTool(WebView v,int attempt,int generation,int target){if(v!=web||!toolOpen||generation!=selectionGeneration||!same(v.getUrl()))return;mobileLayout(v);studio().adaptMain(v);String id=tabIds[target];v.evaluateJavascript("(function(){var b=document.getElementById('"+id+"');if(!b||b.disabled||typeof window.cfShowPage!=='function'||!document.getElementById('tabModePower'))return false;b.click();var main=document.getElementById('cfEditorMain'),host=document.getElementById('cfStandalone');if(!main||!host)return false;var editor="+(target==0||target==1||target==2||target==4)+";if(main.hidden===editor||host.hidden!==editor)return false;var header=document.querySelector('body>header');if(header){header.style.setProperty('display','none','important');}if("+(target==0||target==1||target==2||target==4)+")window.cfResumeManualPreview?.();window.scrollTo(0,0);return true;})()",result->{if(v!=web||!toolOpen||generation!=selectionGeneration)return;if("true".equals(result)){v.setVisibility(View.VISIBLE);if(loadingView!=null)loadingView.setVisibility(View.GONE);animate(v);ready=true;applyShare();}else if(attempt<40)v.postDelayed(()->selectTool(v,attempt+1,generation,target),300);else{ready=false;if(loadingView!=null)loadingView.setText(CfLanguage.tr("Раздел недоступен · нажми ↻"));toast("Раздел не загрузился. Проверь сервер 4.8.1 и нажми обновить.");}});}
 void save(){prefs.edit().putString("url",address.getText().toString().trim()).putString("mac",mac.getText().toString().trim()).putString("broadcast",broadcast.getText().toString().trim()).apply();}
 String validated(String raw)throws Exception{URI u=new URI(raw);String h=u.getHost();if(h==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!("http".equals(u.getScheme())||"https".equals(u.getScheme())))throw new Exception("Некорректный адрес");if("http".equals(u.getScheme())){if(!h.matches("[0-9.]+"))throw new Exception("Для HTTP нужен частный IPv4");String[] a=h.split("\\.");if(a.length!=4)throw new Exception("IPv4");int[] n=new int[4];for(int i=0;i<4;i++){n[i]=Integer.parseInt(a[i]);if(n[i]<0||n[i]>255)throw new Exception("IPv4");}if(!(n[0]==10||n[0]==192&&n[1]==168||n[0]==172&&n[1]>=16&&n[1]<=31||n[0]==100&&n[1]>=64&&n[1]<=127))throw new Exception("Публичный HTTP запрещён");}return u.getScheme()+"://"+u.getRawAuthority();}
 boolean same(String url){if(url==null)return false;try{return origin.equalsIgnoreCase(validated(url.split("[?#]",2)[0]));}catch(Exception e){return false;}}
 String[] tabIds={"tabModeAuto","tabModeStyle","tabModeManual","tabModeNight","tabModeAI","tabModeYT","tabModeUnique","tabModeHistory","tabModeStats","tabModePower"};
 String[] tabNames={"Авто-нарезка","Только знаки и 9:16","Ручная нарезка","Полный автомат","ИИ — вирусные моменты","YouTube","ИИ-уникализация","История","Статистика","Управление ПК"};
 boolean compactPreview=true;
 void mobileLayout(WebView v){if(v!=web||!same(v.getUrl()))return;int ti=themeIndex();if(ti>=7)v.evaluateJavascript("window.cfThemeApply&&window.cfThemeApply('"+new String[]{"titanium","cinematic","aurora","forge"}[ti-7]+"')",null);v.evaluateJavascript("(function(){if(!document.getElementById('cfEditorMain'))return;var s=document.getElementById('cfNativeMobile');if(!s){s=document.createElement('style');s.id='cfNativeMobile';document.head.appendChild(s);}s.textContent='html:root,html[data-cf-theme]{--studio-bg:"+tone(0)+"!important;--studio-panel:"+tone(1)+"!important;--studio-edge:"+tone(2)+"!important;--studio-track:"+tone(2)+"!important;--studio-accent:"+tone(3)+"!important} .studio-card{border-radius:16px!important;border-color:var(--studio-edge)!important} input[type=range]{accent-color:var(--studio-accent)} #previewBox{overflow:hidden;border-radius:14px;background:#08090c} #previewBox canvas{object-fit:contain} html.cfCompactPreview #previewBox:not(:fullscreen){max-height: min(34vh,260px)!important;width:100%!important;aspect-ratio:auto!important;height: min(34vh,260px)!important} html.cfCompactPreview #previewBox:not(:fullscreen) canvas{width:100%!important;height:100%!important;object-fit:contain!important} #previewBox:fullscreen{width:100vw!important;height:100vh!important;max-height:none!important;aspect-ratio:auto!important} #previewBox:fullscreen canvas{width:100%!important;height:100%!important;object-fit:contain!important} #uqBefore,#uqAfter,#ytPlayer{max-width:100%;border-radius:12px} @media(orientation:landscape){html.cfCompactPreview #previewBox:not(:fullscreen){height:42vh!important;max-height:42vh!important}} button,input,select{border-radius:10px!important} .hidden,[hidden],#cfEditorMain[hidden],#cfStandalone[hidden],#cfStandalone>[hidden]{display:none!important} body>header,body>header nav,#cfAppPanel{display:none!important} body:has(#cfUpdateToggle)>div:has(>#cfUpdateToggle){display:none!important} #cfEditorMain:not([hidden]):not(.hidden){grid-template-columns:minmax(0,1fr)!important} #cfEditorMain,#cfStandalone{max-width:100%!important;min-width:0!important;padding:10px!important} #cfEditorMain>section,#cfEditorMain>aside,#cfStandalone>*{min-width:0!important;max-width:100%!important} #cfEditorMain>aside>.studio-card{position:relative!important;top:auto!important;max-height:none!important} #cfHistoryPage article,#cfHistoryPage .studio-card{border-radius:18px!important;padding:12px!important} #cfExportShared:not(.cf42-closed)>div{animation:cfMobileReveal .22s ease-out} @keyframes cfMobileReveal{from{opacity:0;transform:translateY(-6px)}to{opacity:1;transform:translateY(0)}} #btnExportVideo{position:sticky!important;bottom:8px;z-index:20;min-height:48px} html.cfNativeManual #cfEditorMain>aside{order:-1;grid-column:1/-1!important} html.cfNativeManual #cfEditorMain>section{grid-column:1/-1!important} html.cfNativeManual #previewBox{min-height:160px!important} #proStudio:not([hidden]){display:flex!important;flex-direction:column!important;overflow-y:auto!important;overflow-x:hidden!important;padding:10px!important;box-sizing:border-box!important;z-index:10000!important} #proStudio:not([hidden])>div:nth-child(2){display:flex!important;flex-direction:column!important;flex:none!important;min-height:0!important} #proStudio>div:nth-child(2)>div:first-child{height: min(42vh,340px)!important;min-height:160px!important;flex:none!important} #pePreview{width:100%!important;height:100%!important;object-fit:contain!important} #proStudio>div:nth-child(2)>aside{max-height:35vh!important;overflow:auto!important} #proStudio>div:last-child{flex:none!important;min-width:0!important} #proStudio .toolbar{flex-wrap:wrap!important} #peScroll{min-width:0!important} #cfNativeYtNotice{position:fixed;left:12px;right:12px;top:10px;z-index:20000;background:var(--studio-panel,#202332);color:var(--studio-ink,#fff);border:1px solid var(--studio-accent,#a99aff);padding:12px;border-radius:12px;box-shadow:0 4px 18px #0008;pointer-events:none} .cf42-closed>.cf42-heading:not([hidden]){display:flex!important;visibility:visible!important;opacity:1!important;min-height:44px!important;overflow:visible!important} .cf42-closed .cf42-heading h2,.cf42-closed .cf42-collapse{display:flex!important;visibility:visible!important;opacity:1!important;pointer-events:auto!important} .cf42-collapse{display:inline-flex!important;align-items:center!important;justify-content:center!important;box-sizing:border-box!important;width:44px!important;height:44px!important;min-width:44px!important;min-height:44px!important;max-width:44px!important;max-height:44px!important;flex:0 0 44px!important;padding:0!important;margin:0 0 0 auto!important;line-height:1!important;touch-action:manipulation}.cf42-collapse svg{display:block!important;width:18px!important;height:18px!important;flex:none!important;margin:0!important;position:static!important;transform-origin:center!important}.cf42-heading h2,.cf42-heading:is(h2){align-items:center!important;flex-wrap:nowrap!important}.cf42-heading .cf42-collapse{align-self:center!important} @media(prefers-reduced-motion:reduce){*{animation:none!important}}';document.documentElement.classList.toggle('cfCompactPreview',"+compactPreview+");document.documentElement.classList.toggle('cfNativeManual',"+(active==2)+");if(!window.cfNative210){window.cfNative210=true;const notice=(t)=>{let n=document.getElementById('cfNativeYtNotice');if(!n){n=document.createElement('div');n.id='cfNativeYtNotice';n.setAttribute('role','status');document.body.append(n);}n.textContent=t;n.hidden=false;clearTimeout(window.cfNativeNoticeTimer);window.cfNativeNoticeTimer=setTimeout(()=>n.hidden=true,4200);};let waiting=false,started=false;document.addEventListener('click',e=>{if(document.getElementById('ytLinks'))return;const b=e.target.closest('#cfYTGrid button');if(!b||(window.cfOriginalText?window.cfOriginalText(b):b.textContent).trim()!=='Скачать')return;const permission=document.getElementById('ytPermission');const cancel=document.getElementById('ytCancel');if(cancel&&!cancel.disabled){notice('Загрузка уже выполняется');return;}if(!permission||!permission.checked){notice('Подтвердите разрешение на скачивание');return;}waiting=true;started=false;notice('Запрос на скачивание отправляется…');},true);const st=document.getElementById('ytStatus'),cancel=document.getElementById('ytCancel');if(st&&cancel){new MutationObserver(()=>{if(waiting&&!started&&!cancel.disabled){started=true;notice('Загрузка YouTube начата');}if(waiting&&cancel.disabled&&started){waiting=false;notice(st.textContent||'Загрузка завершена');}else if(waiting&&!started&&cancel.disabled&&st.textContent){waiting=false;notice(st.textContent);}}).observe(st,{childList:true,characterData:true,subtree:true});new MutationObserver(()=>{if(waiting&&!started&&!cancel.disabled){started=true;notice('Загрузка YouTube начата');}}).observe(cancel,{attributes:true,attributeFilter:['disabled']});}document.addEventListener('change',e=>{if(e.target.id==='sourceVideoInput'&&document.documentElement.classList.contains('cfNativeManual')&&e.target.files.length){setTimeout(()=>{const p=document.getElementById('previewBox');if(p)p.scrollIntoView({block:'center'});},350);}},true);} })()",null);}
 void sections(){Dialog d=new Dialog(this);LinearLayout panel=column();pad(panel,16);panel.setBackground(bg(tone(1),20));add(panel,label("Инструменты",20,"#ffffff"),12);ScrollView sc=new ScrollView(this);LinearLayout rows=column();sc.addView(rows);panel.addView(sc,new LinearLayout.LayoutParams(-1,dp(320)));for(int i=0;i<tabNames.length;i++){if(client()&&i==9)continue;final int k=i;button(rows,tabNames[i],()->{d.dismiss();openTool(k);});}d.setContentView(panel);android.view.Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.45f);}d.show();if(w!=null)w.setLayout(-1,-2);animate(panel);}
 void closeToolOrSettings(){
  final WebView v=web;final int generation=selectionGeneration;
  if(v==null||!same(v.getUrl())){pauseMainPreview();home();return;}
  v.evaluateJavascript("Boolean(window.cfAndroidMainCloseSettings&&window.cfAndroidMainCloseSettings())",result->{if(!toolOpen||web!=v||selectionGeneration!=generation)return;if(!"true".equals(result)){pauseMainPreview();home();}});
 }
 void youtubeQuickActions(LinearLayout host){
  LinearLayout row=LocalUi.row(this);row.setPadding(dp(10),dp(8),dp(10),dp(6));row.setBackgroundColor(color(tone(0)));
  Button paste=LocalUi.action(this,"Вставить ссылки",LocalUi.PRIMARY,this::pasteYouTubeLinks);
  paste.setTextSize(13);LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1.3f);left.rightMargin=dp(8);row.addView(paste,left);
  Button more=LocalUi.action(this,"Ещё ▾",LocalUi.SECONDARY,()->new AlertDialog.Builder(this).setTitle(CfLanguage.tr("YouTube")).setItems(CfLanguage.items(new String[]{"К очереди","Авторизация","Компоненты ПК"}),(dialog,which)->{if(which==0)scrollToYouTubeQueue();else if(which==1)scrollToYouTubeAuth();else scrollToYouTubeComponents();}).show());
  more.setTextSize(13);row.addView(more,new LinearLayout.LayoutParams(0,-2,1));
  host.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 void connect(){toolOpen=true;LinearLayout l=column();l.setBackgroundColor(color(tone(0)));LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),dp(4),dp(8),dp(4));bar.setBackground(bg(tone(1),10));TextView back=label("‹",30,tone(3));back.setGravity(17);bar.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));back.setOnClickListener(v->closeToolOrSettings());TextView title=label(tabNames[active],18,"#e9e5ff");title.setTypeface(null,1);title.setGravity(19);bar.addView(title,new LinearLayout.LayoutParams(0,dp(44),1));TextView refresh=label("↻",26,tone(3));refresh.setGravity(17);bar.addView(refresh,new LinearLayout.LayoutParams(dp(44),dp(44)));refresh.setOnClickListener(v->{if(web!=null){ready=false;selectionGeneration++;web.setVisibility(View.INVISIBLE);if(loadingView!=null){loadingView.setVisibility(View.VISIBLE);loadingView.setText(CfLanguage.tr("Загрузка инструмента…"));}web.reload();}});l.addView(bar);TextView full=label("Полноэкранный режим",13,tone(3));full.setPadding(dp(12),dp(8),dp(12),dp(8));LinearLayout previewActions=new LinearLayout(this);previewActions.addView(full,new LinearLayout.LayoutParams(0,-2,1));TextView compact=label(compactPreview?"Развернуть":"Компактно",13,tone(3));compact.setPadding(dp(12),dp(8),dp(12),dp(8));previewActions.addView(compact);if(active==5)youtubeQuickActions(l);else if(active==0||active==1||active==2||active==4)l.addView(previewActions);compact.setOnClickListener(v->{compactPreview=!compactPreview;compact.setText(CfLanguage.tr(compactPreview?"Развернуть":"Компактно"));if(web!=null)mobileLayout(web);});full.setOnClickListener(v->{feedback(v);if(web!=null&&same(web.getUrl()))web.evaluateJavascript("(function(){var pro=document.getElementById('proStudio');var p=pro&&!pro.hidden?document.getElementById('pePreview').parentElement:document.getElementById('previewBox');if(p&&p.getClientRects().length){p.requestFullscreen().catch(()=>{});}})()",null);});TextView loading=label("Загрузка инструмента…",14,tone(3));loading.setGravity(17);l.addView(loading);loadingView=loading;loading.setBackground(bg(tone(1),12));loading.setMinHeight(dp(64));boolean existing=web!=null;if(existing&&web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);if(!existing)web=new WebView(this);web.setVisibility(View.INVISIBLE);l.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);seasonal.mount(l,0);animate(l);if(existing){if(ready)selectTool(web,0);else web.loadUrl(origin);return;}WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(false);s.setDomStorageEnabled(true);s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setAllowFileAccess(false);s.setAllowContentAccess(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);web.setWebViewClient(new WebViewClient(){@Override public void onPageFinished(WebView v,String url){super.onPageFinished(v,url);selectTool(v,0);}public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !same(r.getUrl().toString());}public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()){if(loadingView!=null)loadingView.setText(CfLanguage.tr("Сервер недоступен · нажми ↻"));toast("Сервер недоступен. Проверь Wi-Fi и START.bat");}}});web.setWebChromeClient(new WebChromeClient(){public void onShowCustomView(View view,CustomViewCallback cb){fullscreen=view;fullscreenCallback=cb;addContentView(view,new ViewGroup.LayoutParams(-1,-1));}public void onHideCustomView(){closeFullscreen();}public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;try{startActivityForResult(p.createIntent(),1);}catch(Exception e){chooser.onReceiveValue(null);chooser=null;}return true;}});web.setDownloadListener((url,ua,cd,mime,len)->{if(!same(url)){toast("Этот тип скачивания пока не поддерживается");return;}try{DownloadManager.Request r=new DownloadManager.Request(Uri.parse(url));String name=VideoNames.fromDisposition(cd,URLUtil.guessFileName(url,cd,mime));name=VideoNames.available(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).getPath()),name);r.setTitle(name);r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);String cookie=android.webkit.CookieManager.getInstance().getCookie(url);if(cookie!=null)r.addRequestHeader("Cookie",cookie);r.addRequestHeader("User-Agent",ua);((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(r);toast("Скачивание начато");}catch(Exception e){toast(e.toString());}});web.loadUrl(origin);}
 void wake(){save();wakeSaved();}
 void wakeSaved(){if(client())return;String m=prefs.getString("mac","").replace(":","").replace("-","").trim();String ip=prefs.getString("broadcast","").trim();new Thread(()->{try{if(!m.matches("[0-9a-fA-F]{12}"))throw new Exception("Неверный MAC");byte[] p=new byte[102];java.util.Arrays.fill(p,0,6,(byte)255);for(int i=6;i<102;i++)p[i]=(byte)Integer.parseInt(m.substring((i-6)%6*2,(i-6)%6*2+2),16);try(DatagramSocket d=new DatagramSocket()){d.setBroadcast(true);for(int i=0;i<3;i++){d.send(new DatagramPacket(p,p.length,InetAddress.getByName(ip),9));Thread.sleep(150);}}runOnUiThread(()->toast("Пакет отправлен. Это не подтверждение включения ПК."));}catch(Exception e){runOnUiThread(()->toast(e.toString()));}}).start();}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(LicenseScreen.result(this,r,c,d))return;if(FolderScreen.result(this,r,c,d))return;if(localStudio!=null&&localStudio.result(r,c,d))return;if(studio!=null&&studio.activityResult(r,c,d))return;if(r==1&&chooser!=null){chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(c,d));chooser=null;}}
 TextView loadingView; View fullscreen; WebChromeClient.CustomViewCallback fullscreenCallback;
 void closeFullscreen(){if(fullscreen!=null){if(fullscreen.getParent() instanceof ViewGroup)((ViewGroup)fullscreen.getParent()).removeView(fullscreen);fullscreen=null;WebChromeClient.CustomViewCallback cb=fullscreenCallback;fullscreenCallback=null;if(cb!=null)cb.onCustomViewHidden();}}
 @Override public void onBackPressed(){if(fullscreen!=null)closeFullscreen();else if(studio!=null&&studio.isOpen())studio.back();else if(power!=null&&power.isOpen())power.back();else if(toolOpen){closeToolOrSettings();}else if(nativeSettingsPage){if(nativeBack!=null)nativeBack.run();else if(prefs.getString("work_mode","").isEmpty())finish();else settings();}else super.onBackPressed();}
 void pollHardware(TextView[] values,ProgressBar[] bars,TextView temp,TextView st,View wifi){new Thread(()->{org.json.JSONObject result=null;try{String base=validated(prefs.getString("url",""));com.tharunbirla.librecuts.ClientLicense.requireServer(this,base);HttpURLConnection c=(HttpURLConnection)new URL(base+"/api/hardware").openConnection();c.setConnectTimeout(3000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);try(InputStream in=c.getInputStream()){result=new org.json.JSONObject(readText(in));}finally{c.disconnect();}}catch(Exception e){}final org.json.JSONObject j=result;runOnUiThread(()->{if(!st.isAttachedToWindow())return;st.setText(CfLanguage.tr(j!=null?"● Компьютер онлайн":"● ПК недоступен"));st.setTextColor(color(j!=null?"#35d399":"#f5b96b"));wifi.setAlpha(j!=null?1f:.35f);String[] keys={"cpu","gpu","ram"};for(int i=0;i<3;i++){double v=j==null?Double.NaN:j.optDouble(keys[i],Double.NaN);boolean valid=Double.isFinite(v)&&v>=0&&v<=100;values[i].setText(valid?Math.round(v)+"%":"—");bars[i].setProgress(valid?(int)Math.round(v):0,true);}double degrees=j==null?Double.NaN:j.optDouble("temp",Double.NaN);temp.setText(Double.isFinite(degrees)?Math.round(degrees)+" °C":"—");st.postDelayed(()->{if(st.isAttachedToWindow())pollHardware(values,bars,temp,st,wifi);},10000);});}).start();}
 String readText(InputStream in)throws IOException{return readText(in,65536);}
 String readText(InputStream in,int limit)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>limit)throw new IOException("Response too large");}return b.toString("UTF-8");}
 String pct(org.json.JSONObject j,String k){return j.isNull(k)?"—":j.optString(k,"—")+"%";}
 void exportCenter(){if(!LicenseScreen.allow(this))return;if(localStudio().local()){localStudio().workspace().exports();return;}guardRemote(this::exportCenterReady);}
 void exportCenterReady(){if(localStudio().local()){localStudio().workspace().exports();return;}nativeSettingsPage=false;if(toolOpen)suspendMainPreview();if(power!=null)power.close();selectionGeneration++;toolOpen=false;LinearLayout root=column();root.setBackgroundColor(color(tone(0)));pad(root,16);button(root,"‹ Главная",()->home());add(root,label("Центр экспорта",24,"#ffffff"),12);button(root,"Продолжить работу",()->sections());button(root,"Очередь YouTube",()->openTool(5));button(root,"История готовых видео",()->openTool(7));ScrollView scroll=new ScrollView(this);LinearLayout list=column();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);seasonal.mount(root,0);animate(root);add(list,label("Загрузка заданий…",15,tone(3)),12);pollExports(list);}
 volatile String exportSleepHint="";
 void pollExports(LinearLayout list){new Thread(()->{
  try{
   java.util.List<org.json.JSONObject> rows=phoneJobs();
   runOnUiThread(()->{
    if(!list.isAttachedToWindow())return;
    String key=rows.toString()+exportSleepHint;if(key.equals(list.getTag()))return;list.setTag(key);list.removeAllViews();
    int waiting=0,running=0,done=0,cancelled=0,failed=0;
    for(org.json.JSONObject j:rows){if(!"export".equals(taskKind(j)))continue;String state=j.optString("state");if(isQueued(j))waiting++;else if("running".equals(state))running++;else if("done".equals(state))done++;else if(j.optBoolean("cancelled"))cancelled++;else if("error".equals(state))failed++;}
    add(list,label("Экспорт: активные "+running+" · В очереди: "+waiting+" · Готово: "+done+" · Отменено: "+cancelled+" · Ошибки: "+failed,14,"#9699ad"),6);
    add(list,label("Один тяжёлый экспорт или предпросмотр одновременно на ПК. Можно выйти из центра и продолжить работу.",12,"#9699ad"),6);
    add(list,label(exportSleepHint,13,"#9699ad"),10);
    boolean bulk=false;for(org.json.JSONObject j:rows)if("export".equals(taskKind(j))&&j.optBoolean("can_cancel")&&!j.optBoolean("cancel")&&(isQueued(j)||"running".equals(j.optString("state")))){bulk=true;break;}
    if(bulk)button(list,"Остановить все экспорты",()->new AlertDialog.Builder(this).setTitle(CfLanguage.tr("Остановить все экспорты?"))
       .setMessage(CfLanguage.tr("Будут отменены активные и ожидающие экспорты, которые ещё можно остановить. Превью, YouTube и готовые файлы не затрагиваются."))
       .setNegativeButton(CfLanguage.tr("Назад"),null).setPositiveButton(CfLanguage.tr("Остановить"),(d,w)->{
        if(pendingExportCancels.add("all"))requestExportCancel("all","export",list);
       }).show());
    String[] kinds={"export","preview","youtube"},headings={"Экспорт видео","Подготовка превью","YouTube"};
    for(int group=0;group<kinds.length;group++){
     String kind=kinds[group];add(list,label(headings[group],19,"#ffffff"),8);
     int shown=0;
     for(org.json.JSONObject j:rows){if(!kind.equals(taskKind(j))||(shown>=100&&!isQueued(j)&&!"running".equals(j.optString("state"))))continue;shown++;
      LinearLayout card=column();pad(card,14);card.setBackground(bg(tone(1),16));
      String state=j.optString("state");add(card,label(j.optString("name","Видео"),16,"#ffffff"),6);
      add(card,label(jobState(j),14,state.equals("error")?(j.optBoolean("cancelled")||j.optBoolean("cancel")?"#9699ad":"#ff727e"):state.equals("done")?"#35d399":tone(3)),6);
      if(!isQueued(j)||j.optBoolean("uploading")){ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setProgressDrawable(metricTrack());progress.setMax(100);progress.setProgress(Math.max(0,Math.min(100,j.optInt(j.optBoolean("uploading")?"upload_percent":"percent"))),true);add(card,progress,6);}
      add(card,label((j.optBoolean("uploading")?"Передано "+j.optInt("upload_percent")+"% · ":isQueued(j)?"":j.optInt("percent")+"% · ")+jobPhase(j),13,"#9699ad"),0);
      String codec=j.optString("encoder","");if(!codec.isEmpty()&&!codec.equals("null"))add(card,label((codec.endsWith("_nvenc")?"GPU · ":"CPU · ")+codec,13,codec.endsWith("_nvenc")?"#35d399":"#f5b96b"),6);
      timingRow(card,j);
      String saved=j.isNull("saved_path")?"":j.optString("saved_path","");
      if(state.equals("done")){
       if(kind.equals("preview"))add(card,label(j.optBoolean("cache_hit")?"Повторно использовано из кеша":"Предпросмотр готов · не итоговое видео",13,"#35d399"),6);
       else if(saved.isEmpty())add(card,label("Путь сохранения не подтверждён сервером",13,"#f5b96b"),6);
       else{TextView pathLabel=label("Сохранено на ПК: "+saved,13,"#35d399");pathLabel.setTextIsSelectable(true);add(card,pathLabel,6);button(card,"Копировать путь",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Путь видео",saved));toast("Путь скопирован");});}
      }
      if(kind.equals("export")&&state.equals("done")&&!saved.isEmpty())button(card,"Скачать на телефон",()->downloadFinishedExport(j));
      if(kind.equals("export")&&j.optBoolean("source_available"))button(card,"Посмотреть исходник",()->showExportSource(j));
      if(!kind.equals("youtube")&&(isQueued(j)||state.equals("running"))){
       if(j.optBoolean("cancel"))add(card,label("Остановка на ПК…",13,tone(3)),8);
       else if(j.optBoolean("can_cancel"))exportCancelButton(card,list,j);
       else if(!j.has("kind"))add(card,label("Обнови сайт до 4.8.1 для управления задачами.",13,"#9699ad"),8);
       else add(card,label("Отмена временно недоступна: подготовка ИИ или сохранение файла.",13,"#9699ad"),8);
      }
      if(kind.equals("youtube")&&(isQueued(j)||state.equals("running")||state.equals("error")))button(card,"Открыть очередь YouTube",()->openTool(5));
      add(list,card,10);
     }
     if(shown==0)add(list,label("Нет задач",13,"#9699ad"),10);
     if(shown==100&&kind.equals("youtube"))button(list,"Вся очередь YouTube",()->openTool(5));
    }
   });
  }catch(Exception e){runOnUiThread(()->{if(list.isAttachedToWindow()){list.setTag(null);list.removeAllViews();add(list,label("Центр недоступен. Проверь подключение к ПК.",14,"#f5b96b"),10);}});}
  finally{runOnUiThread(()->{if(list.isAttachedToWindow())list.postDelayed(()->{if(list.isAttachedToWindow())pollExports(list);},2000);});}
 }).start();}
 void downloadFinishedExport(org.json.JSONObject job){
  try{
   String id=job.optString("id");if(!id.matches("[a-f0-9]{32}"))throw new Exception("Некорректный ID экспорта");
   String base=validated(prefs.getString("url",""));
   String name=VideoNames.available(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),VideoNames.fromDisposition(null,job.optString("name","Видео.mp4")));
   String folder=com.tharunbirla.librecuts.StorageFolders.get(this,"downloads");
   if(!folder.isEmpty()){FolderScreen.download(this,base+"/api/download/"+id,name,folder);return;}
   DownloadManager.Request request=new DownloadManager.Request(Uri.parse(base+"/api/download/"+id));
   request.setTitle(name);request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);
   request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
   ((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(request);toast("Скачивание начато");
  }catch(Exception e){toast("Не удалось скачать: "+e.getMessage());}
 }
 void showExportSource(org.json.JSONObject job){
  try{
   String base=validated(prefs.getString("url",""));
   String id=job.optString("id");if(!id.matches("[a-f0-9]{32}"))return;
   LinearLayout view=column();pad(view,12);
   add(view,label("Исходник на ПК · без эффектов текущего экспорта",13,"#9699ad"),8);
   FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(color("#090a0d"));
   VideoView player=new VideoView(this);frame.addView(player,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
   view.addView(frame,new LinearLayout.LayoutParams(-1,dp(240)));
   AlertDialog dialog=new AlertDialog.Builder(this).setTitle(CfLanguage.tr(job.optString("name","Исходник"))).setView(view).setNegativeButton(CfLanguage.tr("Закрыть"),null).create();
   dialog.setOnDismissListener(d->player.stopPlayback());dialog.show();
   MediaController controller=new MediaController(this);controller.setAnchorView(player);player.setMediaController(controller);
   player.setOnPreparedListener(mp->{double start=job.optDouble("source_start",0);int at=(int)Math.min(Math.max(0,player.getDuration()-1),Math.max(0,start*1000));if(at>0)player.seekTo(at);player.start();});
   player.setOnErrorListener((mp,what,extra)->{toast("Исходник недоступен или формат не поддерживается телефоном.");dialog.dismiss();return true;});
   player.setVideoURI(Uri.parse(base+"/api/export/source?id="+id));
  }catch(Exception e){toast("Не удалось открыть исходник: "+e.getMessage());}
 }
 final java.util.HashSet<String> pendingExportCancels=new java.util.HashSet<>();
 void exportCancelButton(LinearLayout card,LinearLayout list,org.json.JSONObject job){
  String id=job.optString("id"),name=job.optString("name","Задача"),kind=taskKind(job);boolean preview=kind.equals("preview");
  Button b=new Button(this);b.setAllCaps(false);b.setMinHeight(dp(44));b.setTextColor(color("#ff8994"));
  android.graphics.drawable.GradientDrawable outline=bg(tone(2),12);outline.setStroke(dp(1),color("#a54b60"));b.setBackground(outline);
  boolean busy=pendingExportCancels.contains(id);b.setEnabled(!busy);b.setText(CfLanguage.tr(busy?"Отмена…":preview?"■ Остановить превью":"■ Остановить экспорт"));
  add(card,b,8);
  b.setOnClickListener(v->{
   if(pendingExportCancels.contains(id))return;
   AlertDialog dialog=new AlertDialog.Builder(this).setTitle(CfLanguage.tr(preview?"Остановить превью?":"Остановить экспорт?"))
    .setMessage(CfLanguage.tr(name+(preview?"\nПодготовка кадров прекратится. Исходное видео не удаляется.":"\nНезавершённый результат будет удалён. Остальные задания продолжат работу.")))
    .setNegativeButton(CfLanguage.tr("Продолжить"),null)
    .setPositiveButton(CfLanguage.tr("Остановить"),(d,w)->{
     if(!pendingExportCancels.add(id))return;
     b.setEnabled(false);b.setText(CfLanguage.tr("Отмена…"));
     requestExportCancel(id,kind,list);
    }).create();
   dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(color("#ff8994"));dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(color(tone(3)));
  });
 }
 void requestExportCancel(String id,String kind,LinearLayout list){
  final String rawBase=prefs.getString("url","");
  new Thread(()->{
   String message;
   HttpURLConnection c=null;
   try{
    String base=validated(rawBase);
    String route=id.equals("all")?"/api/export/cancel-all":kind.equals("preview")?"/api/preview/cancel":"/api/export/cancel";
    c=(HttpURLConnection)new URL(base+route).openConnection();
    c.setRequestMethod("POST");c.setConnectTimeout(3000);c.setReadTimeout(10000);c.setInstanceFollowRedirects(false);c.setDoOutput(true);
    byte[] data=new org.json.JSONObject().put("id",id).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(data.length);
    try(OutputStream out=c.getOutputStream()){out.write(data);}
    int status=c.getResponseCode();
    if(status==404||status==405)message="Задание не найдено. Проверь версию сайта на ПК (4.8.1).";
    else {
     InputStream response=status>=200&&status<300?c.getInputStream():c.getErrorStream();
     if(response==null)throw new IOException("HTTP "+status);
     org.json.JSONObject result;
     try(InputStream in=response){result=new org.json.JSONObject(readText(in,65536));}
     if(status>=200&&status<300&&result.optBoolean("ok"))message=id.equals("all")?"Отмена принята для "+result.optInt("accepted")+" экспортов":"cancelled".equals(result.optString("state"))?"Задание уже отменено":"Команда остановки отправлена";
     else message=result.optString("error","Не удалось остановить экспорт");
    }
   }catch(Exception e){message="Не удалось подтвердить отмену. Проверь соединение с ПК и состояние задания.";}
   finally{if(c!=null)c.disconnect();}
   final String feedback=message;
   runOnUiThread(()->{pendingExportCancels.remove(id);if(list.isAttachedToWindow()){list.setTag(null);toast(feedback);}});
  }).start();
 }
 android.graphics.drawable.Drawable metricTrack(){android.graphics.drawable.GradientDrawable track=bg("#373b49",4),fill=bg(tone(3),4);android.graphics.drawable.ClipDrawable clip=new android.graphics.drawable.ClipDrawable(fill,Gravity.LEFT,android.graphics.drawable.ClipDrawable.HORIZONTAL);android.graphics.drawable.LayerDrawable layers=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{track,clip});layers.setId(0,android.R.id.background);layers.setId(1,android.R.id.progress);return layers;}
 class ToolIcon extends View {int kind,ink;android.graphics.Paint p=new android.graphics.Paint(3);ToolIcon(int k,String c){super(MainActivity.this);kind=k;ink=color(c);setMinimumHeight(dp(30));}protected void onMeasure(int w,int h){setMeasuredDimension(resolveSize(dp(36),w),resolveSize(dp(32),h));}protected void onDraw(android.graphics.Canvas c){super.onDraw(c);c.save();float size=Math.min(Math.min(getWidth(),getHeight()),dp(30));c.translate((getWidth()-size)/2f,(getHeight()-size)/2f);c.scale(size/30f,size/30f);p.setColor(ink);p.setStrokeWidth(2);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);switch(kind){case 0:c.drawCircle(7,22,4,p);c.drawCircle(22,22,4,p);c.drawLine(9,18,23,3,p);c.drawLine(20,18,6,3,p);break;case 1:c.drawRoundRect(3,4,27,26,3,3,p);for(int y=8;y<26;y+=6){c.drawLine(4,y,8,y,p);c.drawLine(22,y,26,y,p);}break;case 2:for(int y=5;y<=17;y+=6)c.drawRoundRect(4,y,26,y+8,2,2,p);break;case 3:c.drawLine(17,2,6,16,p);c.drawLine(6,16,16,16,p);c.drawLine(16,16,12,28,p);c.drawLine(12,28,25,12,p);c.drawLine(25,12,15,12,p);break;case 4:c.drawRoundRect(2,6,28,24,5,5,p);c.drawLine(12,10,20,15,p);c.drawLine(20,15,12,20,p);c.drawLine(12,20,12,10,p);break;case 5:case 6:c.drawLine(15,2,15,28,p);c.drawLine(2,15,28,15,p);c.drawLine(6,6,24,24,p);c.drawLine(24,6,6,24,p);break;case 8:c.drawLine(3,14,15,3,p);c.drawLine(15,3,27,14,p);c.drawRect(6,14,24,27,p);c.drawRect(12,19,18,27,p);break;case 9:c.drawLine(15,3,15,20,p);c.drawLine(9,9,15,3,p);c.drawLine(15,3,21,9,p);c.drawLine(4,20,4,27,p);c.drawLine(4,27,26,27,p);c.drawLine(26,27,26,20,p);break;case 10:c.drawCircle(15,15,11,p);c.drawLine(15,8,15,15,p);c.drawLine(15,15,21,18,p);break;case 11:c.drawCircle(15,15,9,p);c.drawCircle(15,15,3,p);for(int a=0;a<8;a++){double r=a*Math.PI/4;c.drawLine(15+(float)Math.cos(r)*9,15+(float)Math.sin(r)*9,15+(float)Math.cos(r)*13,15+(float)Math.sin(r)*13,p);}break;case 12:c.drawArc(1,5,29,31,225,90,false,p);c.drawArc(6,11,24,29,225,90,false,p);c.drawCircle(15,23,1,p);break;case 14:c.drawRoundRect(12,3,18,20,3,3,p);c.drawCircle(15,23,5,p);p.setStyle(android.graphics.Paint.Style.FILL);c.drawCircle(15,23,2.5f,p);c.drawRect(14,11,16,23,p);break;case 13:c.drawLine(5,26,5,15,p);c.drawLine(15,26,15,5,p);c.drawLine(25,26,25,10,p);break;default:c.drawRoundRect(2,3,28,22,3,3,p);c.drawLine(15,22,15,27,p);c.drawLine(8,27,22,27,p);}c.restore();}}
 @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(localStudio().local()){localStudio().resize();return;}if(power!=null&&power.isOpen())return;if(studio!=null&&studio.isOpen())return;if(toolOpen&&web!=null){mobileLayout(web);studio().adaptMain(web);}else if(!toolOpen&&address==null)home();}



 final java.util.LinkedHashSet<String> pendingYouTubeLinks=new java.util.LinkedHashSet<>();
 boolean applyingYouTubeLinks=false;
 private final android.os.Handler cfLeaseHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private final Runnable cfLeaseTick=new Runnable(){public void run(){LicenseScreen.refreshAutomatic(MainActivity.this);cfLeaseHandler.postDelayed(this,30*60*1000L);}};
 @Override protected void onPause(){seasonal.pause();cfLeaseHandler.removeCallbacks(cfLeaseTick);super.onPause();if(power!=null)power.pause();if(studio!=null&&studio.isOpen())studio.pause();else pauseMainPreview();}
 @Override protected void onResume(){super.onResume();seasonal.resume();cfLeaseHandler.removeCallbacks(cfLeaseTick);cfLeaseTick.run();if(prefs!=null&&!com.tharunbirla.librecuts.ClientLicense.active(this)){if(!LicenseScreen.isVisible(this))LicenseScreen.show(this);return;}if(power!=null)power.resume();if(studio!=null)studio.resume();}
 @Override protected void onDestroy(){seasonal.destroy();cfLeaseHandler.removeCallbacks(cfLeaseTick);if(localStudio!=null&&localStudio.workspace!=null)localStudio.workspace.stopPreview();suspendMainPreview();if(power!=null)power.close();if(studio!=null)studio.destroy();super.onDestroy();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleLaunch(i);}
 void receiveShare(Intent i){
  if(i==null)return;
  String action=i.getAction();if(!Intent.ACTION_SEND.equals(action)&&!Intent.ACTION_SEND_MULTIPLE.equals(action))return;
  java.util.LinkedHashSet<String> links=new java.util.LinkedHashSet<>();
  try{
   if(Intent.ACTION_SEND.equals(action))links.addAll(YouTubeLinks.parse(i.getCharSequenceExtra(Intent.EXTRA_TEXT)));
   else {java.util.ArrayList<CharSequence> values=i.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT);if(values!=null)for(CharSequence value:values)links.addAll(YouTubeLinks.parse(value));}
   android.content.ClipData clip=i.getClipData();if(clip!=null)for(int n=0;n<clip.getItemCount();n++)links.addAll(YouTubeLinks.parse(clip.getItemAt(n).getText()));
  }catch(Exception ignored){}
  i.setAction(null);
  if(links.isEmpty()){toast("Ссылки на видео YouTube не найдены");return;}
  pendingYouTubeLinks.addAll(links);
  if(toolOpen&&active==5&&ready&&web!=null){applyShare();return;}
  openTool(5);
 }
 void pasteYouTubeLinks(){
  android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  if(cb==null||!cb.hasPrimaryClip()){toast("Буфер обмена пуст");return;}
  ClipData clip=cb.getPrimaryClip();java.util.LinkedHashSet<String> found=new java.util.LinkedHashSet<>();
  if(clip!=null)for(int i=0;i<clip.getItemCount();i++)found.addAll(YouTubeLinks.parse(clip.getItemAt(i).getText()));
  if(found.isEmpty()){toast("Скопируй ссылки на видео YouTube");return;}
  pendingYouTubeLinks.addAll(found);applyShare();
 }
 void scrollToYouTubeAuth(){
  if(web==null||!same(web.getUrl())||!ready){toast("Дождись подключения к ПК");return;}
  web.evaluateJavascript("Boolean(window.cfAndroidScrollYouTubeAuth&&window.cfAndroidScrollYouTubeAuth())",r->{if(!"true".equals(r))toast("Обнови сайт ClipForge на ПК до 4.8.6");});
 }
 void scrollToYouTubeComponents(){
  if(web==null||!same(web.getUrl())||!ready){toast("Дождись подключения к ПК");return;}
  final WebView target=web;
  target.evaluateJavascript("(function(){var panel=document.getElementById('ytAuthPanel'),components=document.getElementById('ytComponents');if(!panel||!components)return false;panel.open=true;if(window.cfAndroidScrollYouTubeAuth)window.cfAndroidScrollYouTubeAuth();components.scrollIntoView({block:'start',behavior:'auto'});return true;})()",r->{if(web==target&&!"true".equals(r))toast("Для проверки компонентов обнови сайт ClipForge на ПК до 4.8.7");});
 }
 void scrollToYouTubeQueue(){
  if(web==null||!same(web.getUrl())||!ready){toast("Дождись подключения к ПК");return;}
  web.evaluateJavascript("Boolean(window.cfAndroidScrollYouTubeQueue&&window.cfAndroidScrollYouTubeQueue())",r->{if(!"true".equals(r))toast("Обнови сайт ClipForge на ПК до 4.8.1");});
 }
 void applyShare(){
  if(!toolOpen||active!=5||pendingYouTubeLinks.isEmpty()||web==null||!ready||applyingYouTubeLinks||!same(web.getUrl()))return;
  final WebView target=web;
  final java.util.ArrayList<String> snapshot=new java.util.ArrayList<>(pendingYouTubeLinks);
  final String data=new org.json.JSONArray(snapshot).toString();
  applyingYouTubeLinks=true;
  target.evaluateJavascript("(function(){if(window.cfAndroidAddYouTubeLinks)return window.cfAndroidAddYouTubeLinks("+data+");return -1;})()",r->{
   applyingYouTubeLinks=false;
   if(!toolOpen||active!=5||target!=web||!same(target.getUrl())){if(toolOpen&&active==5)applyShare();return;}
   if("-1".equals(r)||"null".equals(r)){
    toast("Обнови сайт до 4.8.1: очередь недоступна. Ссылки сохранены до повторного входа.");
    return;
   }
   try{int inserted=Integer.parseInt(r);if(inserted<0)return;pendingYouTubeLinks.removeAll(snapshot);
    toast(inserted>0?"Добавлено ссылок: "+inserted+". Выбери качество и подтверди скачивание.":"Эти ссылки уже добавлены.");
   }catch(NumberFormatException e){return;}
   if(!pendingYouTubeLinks.isEmpty())applyShare();
  });
 }
 org.json.JSONObject getJson(String path)throws Exception{return getJson(path,65536);}
 org.json.JSONObject getJson(String path,int maxBytes)throws Exception{return getJson(path,maxBytes,5000);}
 org.json.JSONObject getJson(String path,int maxBytes,int readTimeout)throws Exception{
  String base=validated(prefs.getString("url",""));
  HttpURLConnection c=(HttpURLConnection)new URL(base+path).openConnection();c.setConnectTimeout(3000);c.setReadTimeout(readTimeout);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
  try(InputStream in=c.getInputStream()){return new org.json.JSONObject(readText(in,maxBytes));}finally{c.disconnect();}
 }
 // The mobile endpoint lists recent jobs. Fetch complete YouTube queue separately so the
 // running/queued tasks do not disappear when more than 100 items were added.
 java.util.List<org.json.JSONObject> phoneJobs()throws Exception{
  org.json.JSONObject data=getJson("/api/mobile/exports",16*1024*1024);
  org.json.JSONObject guard=data.optJSONObject("sleep_guard");
  exportSleepHint=guard==null?"Обнови сервер ПК для защиты от сна.":guard.optBoolean("error")?"Не удалось включить защиту от сна Windows.":guard.optBoolean("active")?"Автоматический сон ПК заблокирован на время обработки.":guard.optBoolean("supported")?"Защита от сна включится при обработке.":"Защита от сна доступна на Windows.";
  org.json.JSONArray recent=data.getJSONArray("jobs");
  java.util.LinkedHashMap<String,org.json.JSONObject> items=new java.util.LinkedHashMap<>();
  for(int i=0;i<recent.length();i++){org.json.JSONObject j=recent.optJSONObject(i);if(j!=null)items.put(j.optString("id"),j);}
  try {
   org.json.JSONArray all=getJson("/api/yt/queue",16*1024*1024).getJSONArray("jobs");
   for(int i=0;i<all.length();i++){org.json.JSONObject j=all.optJSONObject(i);if(j==null)continue;
    j.put("kind","youtube");if(!j.has("name"))j.put("name",j.optString("title",j.optString("video_id","Видео YouTube")));
    items.put(j.optString("id"),j);
   }
  }catch(java.io.FileNotFoundException oldServer){/* Old PC version, keep recent exports working. */}
  catch(Exception unavailable){/* A temporary queue failure must not hide ordinary exports. */}
  java.util.ArrayList<org.json.JSONObject> result=new java.util.ArrayList<>(items.values());
  result.sort((a,b)->Integer.compare(jobRank(a),jobRank(b)));
  return result;
 }
 String taskKind(org.json.JSONObject j){String k=j.optString("kind");return k.isEmpty()?(j.has("delivery")?"youtube":"export"):k;}
 int jobRank(org.json.JSONObject j){String state=j.optString("state");return "running".equals(state)?("youtube".equals(j.optString("kind"))||j.has("delivery")?1:0):"queued".equals(state)?2:3;}
 boolean isQueued(org.json.JSONObject j){return "queued".equals(j.optString("state"));}
 String jobState(org.json.JSONObject j){
  switch(j.optString("state")){
   case "queued":return j.optBoolean("waiting_upload")?"Ожидает передачу исходника":j.optBoolean("uploading")?"Передача исходника":"В очереди";
   case "running":return j.optBoolean("cancel")?"Отмена…":"Выполняется";
   case "done":return "Готово";
   case "error":return (j.optBoolean("cancelled")||j.optBoolean("cancel"))?"Отменено":"Ошибка";
   default:return "Подготовка";
  }
 }
 String jobPhase(org.json.JSONObject j){
  String state=j.optString("state");if("running".equals(state)&&j.optBoolean("cancel"))return "Остановка задачи";if("queued".equals(state))return j.optString("phase","Ожидает предыдущие задания");
  if("error".equals(state)){String error=j.optString("error");return error.isEmpty()?jobState(j):error;}
  if("done".equals(state))return "Завершено";
  String phase=j.optString("phase");
  switch(phase){case "download":return "Скачивание";case "merge":return "Объединение видео и звука";case "remux":return "Упаковка MP4";case "convert":return "Конвертация GPU / FFmpeg";case "convert_cpu":return "Конвертация CPU";case "waiting_codec":return "Ожидает очередь обработки";case "queued":return "В очереди";case "done":return "Готово";default:return phase;}
 }
 static class RateSample { double percent,rate; long time,lastAdvance; RateSample(double p,long t){percent=p;time=t;lastAdvance=t;} }
 final java.util.LinkedHashMap<String,RateSample> rates=new java.util.LinkedHashMap<>();
 String taskTiming(org.json.JSONObject j){
  if(!"running".equals(j.optString("state"))||j.optBoolean("cancel"))return "";
  String currentPhase=jobPhase(j);if("youtube".equals(taskKind(j))&&(currentPhase.contains("через ")||currentPhase.startsWith("Пауза")||currentPhase.startsWith("Авторизация")))return "";
  if(!"youtube".equals(taskKind(j))){
   double fps=j.optDouble("fps",Double.NaN),eta=j.optDouble("eta",Double.NaN);
   if(Double.isFinite(fps)&&fps>0){String t=String.format(java.util.Locale.ROOT,"%.0f FPS",fps);if(Double.isFinite(eta)&&eta>=0){long sec=(long)Math.ceil(eta);t+=String.format(java.util.Locale.ROOT," · Осталось ≈ %d:%02d",sec/60,sec%60);}return t;}
  }
  if("pc".equals(j.optString("delivery"))){
   double speed=j.optDouble("speed",Double.NaN),eta=j.optDouble("eta",Double.NaN);
   String speedText=Double.isFinite(speed)&&speed>0?String.format(java.util.Locale.ROOT,"%.1f МБ/с",speed/1048576.0):"— МБ/с";
   String left="—";
   if(Double.isFinite(eta)&&eta>=0){long sec=(long)Math.ceil(eta);left=sec>86400?"> 24 ч":String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60);}
   return speedText+" · Осталось "+left;
  }
  String id=j.optString("id"); double p=j.optDouble("percent",Double.NaN); if(id.isEmpty()||Double.isNaN(p)||p<0||p>=100)return "Скорость и время: —";
  long now=SystemClock.elapsedRealtime(); RateSample r=rates.get(id);
  if(r==null||p<r.percent||now-r.time>60000){r=new RateSample(p,now);rates.put(id,r);while(rates.size()>250)rates.remove(rates.keySet().iterator().next());}
  else if(p>r.percent&&now-r.time>=1000){double speed=(p-r.percent)*1000/(now-r.time);r.rate=r.rate>0?0.65*r.rate+0.35*speed:speed;r.percent=p;r.time=now;r.lastAdvance=now;}
  if(r.rate<=0||now-r.lastAdvance>15000)return "Скорость и время: ожидание данных";
  long sec=(long)Math.ceil((100-p)/r.rate); String eta=sec>86400?"> 24 ч":sec>=3600?String.format(java.util.Locale.ROOT,"%d ч %02d мин",sec/3600,sec%3600/60):String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60);
  return String.format(java.util.Locale.ROOT,"%.2f %%/с · Осталось ≈ %s",r.rate,eta);
 }
 void timingRow(LinearLayout card,org.json.JSONObject j){String t=taskTiming(j);if(!t.isEmpty())add(card,label(t,12,"#9699ad"),0);}
 void pollTasks(LinearLayout l){new Thread(()->{
  try{java.util.List<org.json.JSONObject> rows=phoneJobs();
   runOnUiThread(()->{
    if(!l.isAttachedToWindow())return;l.removeAllViews();
    int waiting=0,activeCount=0;for(org.json.JSONObject j:rows){if(isQueued(j))waiting++;else if("running".equals(j.optString("state")))activeCount++;}
    if(waiting>0||activeCount>0){
     add(l,label("Активные задачи: "+activeCount+" · В очереди: "+waiting,18,"#ffffff"),8);
     int shown=0;for(org.json.JSONObject j:rows){
      if(!"running".equals(j.optString("state"))||shown++>=4)continue;
      LinearLayout c=column();pad(c,12);c.setBackground(bg(tone(1),16));add(c,label(j.optString("name","Задача"),15,"#ffffff"),6);
      ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setProgressDrawable(metricTrack());b.setMax(100);b.setProgress(Math.max(0,Math.min(100,j.optInt("percent"))),true);c.addView(b,new LinearLayout.LayoutParams(-1,dp(6)));
      add(c,label(j.optInt("percent")+"% · "+jobPhase(j),13,"#9699ad"),0);timingRow(c,j);c.setOnClickListener(v->exportCenter());add(l,c,8);
     }
     if(waiting>0)button(l,"Открыть центр задач",()->exportCenter());
    }else add(l,label("Нет активных серверных задач",13,"#9699ad"),0);
   });
  }catch(Exception e){runOnUiThread(()->{if(l.isAttachedToWindow()){l.removeAllViews();add(l,label("Статус задач недоступен",13,"#9699ad"),0);}});}
  finally{runOnUiThread(()->{if(l.isAttachedToWindow())l.postDelayed(()->{if(l.isAttachedToWindow())pollTasks(l);},3000);});}
 }).start();}
 void diagnostics(){new Thread(()->{StringBuilder b=new StringBuilder();for(String path:new String[]{"/cf-app-health","/api/hardware","/api/ollama-status","/api/mobile/exports","/api/yt/queue"}){try{org.json.JSONObject j=getJson(path,path.endsWith("/queue")?16*1024*1024:1024*1024);b.append(path).append(": OK");if(path.endsWith("/queue"))b.append(" · задач: ").append(j.optJSONArray("jobs")!=null?j.optJSONArray("jobs").length():0);else if(!path.endsWith("exports"))b.append(" ").append(j.toString());}catch(Exception e){b.append(path).append(": ").append(e.getClass().getSimpleName());}b.append("\n");}String report=b.toString();runOnUiThread(()->new AlertDialog.Builder(this).setTitle(CfLanguage.tr("Диагностика")).setMessage(report).setPositiveButton(CfLanguage.tr("Копировать"),(d,w)->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("ClipForge",report));}).setNegativeButton(CfLanguage.tr("Закрыть"),null).show());}).start();}
 boolean nativeSettingsPage=false;Runnable nativeBack;
 void handleLaunch(Intent i){if(i!=null&&i.getBooleanExtra("cf_open_license",false)){i.removeExtra("cf_open_license");LicenseScreen.show(this);return;}if(!LicenseScreen.allow(this))return;if(i!=null&&i.getBooleanExtra("cf_open_update",false)){i.removeExtra("cf_open_update");newUpdaterSettings();return;}if(localStudio().local()){if(i!=null&&i.getBooleanExtra("cf_open_exports",false)){i.removeExtra("cf_open_exports");localStudio().workspace().exports();}return;}if(prefs.getString("work_mode","").isEmpty())return;if(i!=null&&i.getBooleanExtra("cf_open_notifications",false)){i.removeExtra("cf_open_notifications");guardRemote(()->NotificationCenter.show(this,false));return;}if(i!=null&&i.getBooleanExtra("cf_open_exports",false)){i.removeExtra("cf_open_exports");if(studio!=null&&studio.isOpen())studio.detach();exportCenter();}else receiveShare(i);}
 LinearLayout settingsPage(String title){return detailPage(title,"‹ Настройки",this::settings);}
 LinearLayout detailPage(String title,String backLabel,Runnable back){
  if(toolOpen)suspendMainPreview();if(power!=null)power.close();if(studio!=null&&studio.isOpen())studio.detach();selectionGeneration++;toolOpen=false;nativeSettingsPage=true;nativeBack=back;
  LinearLayout root=column();root.setBackgroundColor(color(tone(0)));ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout page=column();pad(page,16);sc.addView(page);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);seasonal.mount(root,0);root.addView(navigation(3));animate(root);button(page,backLabel,back);if(!title.isEmpty()){TextView heading=label(title,24,"#f0effa");heading.setTypeface(null,1);add(page,heading,14);}return page;
 }
 void showPerformance(){showPerformance(false);}
 void showPerformance(boolean fromSettings){guardRemote(()->showPerformanceReady(fromSettings));}
 void showPerformanceReady(boolean fromSettings){LinearLayout page=detailPage("",fromSettings?"‹ Настройки":"‹ Главная",fromSettings?this::settings:this::home);PerformancePanel.addTo(this,page);}
 void notificationSettings(boolean fromSettings){
  LinearLayout page=detailPage("Настройки уведомлений","‹ Уведомления",()->NotificationCenter.show(this,fromSettings));LinearLayout card=column();pad(card,14);card.setBackground(bg(tone(1),16));add(page,card,14);
  TextView title=label("Состояние мониторинга",17,"#f0effa");title.setTypeface(null,1);add(card,title,8);
  TextView st=label(TaskMonitor.status,14,tone(3));add(card,st,12);
  button(card,"Включить мониторинг",()->enableMonitor());
  button(card,"Выключить мониторинг",()->{stopService(new Intent(this,TaskMonitor.class));});
  add(card,label("Получение событий в фоне при связи с ПК. Android показывает постоянное уведомление о мониторинге. После принудительной остановки приложения включите мониторинг снова.",13,"#9699ad"),0);
  LinearLayout types=column();pad(types,14);types.setBackground(bg(tone(1),16));add(page,types,14);
  TextView t=label("О чём уведомлять",17,"#f0effa");t.setTypeface(null,1);add(types,t,8);
  String[] keys={"done","error","queue","youtube"},labels={"Готовые видео","Ошибки задач","Завершение очереди","Задачи YouTube"};
  for(int i=0;i<keys.length;i++){final String key="notify_"+keys[i];Switch sw=new Switch(this);sw.setText(labels[i]);sw.setTextColor(color("#f0effa"));sw.setPadding(dp(4),dp(8),dp(4),dp(8));sw.setChecked(prefs.getBoolean(key,true));sw.setThumbTintList(new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{color(tone(3)),color("#9699ad")}));sw.setTrackTintList(android.content.res.ColorStateList.valueOf(color(tone(2))));sw.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean(key,b).apply());add(types,sw,6);}
  add(types,label("Отмена и подготовка превью не создают уведомления об ошибках.",13,"#9699ad"),0);
  button(page,"Системные настройки уведомлений",()->{Intent i=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);});
  Runnable refresh=new Runnable(){public void run(){if(!st.isAttachedToWindow())return;boolean enabled=getSystemService(NotificationManager.class).areNotificationsEnabled();st.setText(CfLanguage.tr(enabled?TaskMonitor.status:"Уведомления запрещены в Android"));st.setTextColor(color(enabled&&TaskMonitor.running?tone(3):"#9699ad"));st.postDelayed(this,1000);}};st.post(refresh);
 }
 void enableMonitor(){if(localStudio().local())return;try{validated(prefs.getString("url",""));if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},28);return;}startForegroundService(new Intent(this,TaskMonitor.class));toast("Запуск мониторинга…");}catch(Exception e){toast("Не удалось включить мониторинг: "+e.getMessage());}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==643){LicenseReminder.foreground(this);return;}if(r==28){if(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)enableMonitor();else toast("Разрешите уведомления для ClipForge в настройках Android.");}}
}
