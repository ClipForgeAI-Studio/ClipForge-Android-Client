package com.clipforge.mobile;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Native studio controls, using the same palette and navigation as PC mode. */
final class LocalUi {
    static final String INK="#f0effa", MUTED="#a5a8b9", ERROR="#ff727e";
    static final int SECONDARY=0, PRIMARY=1, DANGER=2, FIELD=3;
    static GradientDrawable surface(MainActivity a,String fill,String border,int radius){
        GradientDrawable d=a.bg(fill,radius);if(border!=null)d.setStroke(a.dp(1),a.color(border));return d;
    }
    static RippleDrawable ripple(MainActivity a,String fill,String border,int radius){
        return new RippleDrawable(ColorStateList.valueOf(0x16ffffff),surface(a,fill,border,radius),null);
    }
    static TextView heading(MainActivity a,String title,int size){TextView t=a.label(title,size,INK);t.setTypeface(null,Typeface.BOLD);t.setSingleLine(false);return t;}
    static TextView muted(MainActivity a,String text){TextView t=a.label(text,13,MUTED);t.setLineSpacing(a.dp(1),1f);return t;}
    static LinearLayout row(MainActivity a){LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);r.setBaselineAligned(false);return r;}
    static View rule(MainActivity a){View v=new View(a);v.setBackgroundColor(a.color(a.tone(2)));v.setLayoutParams(new LinearLayout.LayoutParams(-1,a.dp(1)));return v;}
    static LinearLayout card(MainActivity a,LinearLayout parent,String title){
        LinearLayout c=a.column();a.pad(c,12);c.setBackground(surface(a,a.tone(1),a.tone(2),14));
        if(title!=null&&!title.isEmpty())a.add(c,heading(a,title,16),10);a.add(parent,c,10);return c;
    }
    static Button action(MainActivity a,String title,int kind,Runnable click){
        Button b=new Button(a);b.setAllCaps(false);b.setText(CfLanguage.tr(title));b.setTextSize(14);
        b.setGravity(kind==FIELD?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);
        b.setSingleLine(false);b.setMinHeight(a.dp(44));b.setMinimumHeight(a.dp(44));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(a.dp(11),a.dp(9),a.dp(11),a.dp(9));
        b.setTextColor(a.color(kind==PRIMARY?"#101116":kind==DANGER?ERROR:INK));
        b.setTypeface(null,kind==PRIMARY?Typeface.BOLD:Typeface.NORMAL);
        String fill=kind==PRIMARY?a.tone(3):kind==FIELD?a.tone(0):kind==DANGER?a.tone(0):a.tone(2);
        b.setBackground(ripple(a,fill,kind==DANGER?ERROR:kind==PRIMARY?null:a.tone(2),9));
        b.setOnClickListener(v->click.run());return b;
    }
    static Button button(MainActivity a,LinearLayout parent,String title,int kind,Runnable click){
        Button b=action(a,title,kind,click);a.add(parent,b,7);return b;
    }
    static Button small(MainActivity a,String title,String description,Runnable click){
        Button b=action(a,title,FIELD,click);b.setGravity(Gravity.CENTER);b.setContentDescription(CfLanguage.tr(description));b.setPadding(a.dp(5),0,a.dp(5),0);b.setTextSize(23);return b;
    }
    static EditText field(MainActivity a,LinearLayout parent,String label,String value){
        a.add(parent,muted(a,label),4);EditText e=new EditText(a);e.setSingleLine(true);e.setTextColor(a.color(INK));e.setHintTextColor(a.color(MUTED));e.setTextSize(14);e.setText(value);
        e.setBackground(surface(a,a.tone(0),a.tone(2),9));e.setPadding(a.dp(10),a.dp(9),a.dp(10),a.dp(9));e.setMinHeight(a.dp(44));a.add(parent,e,8);return e;
    }
    static void choose(MainActivity a,String title,String[] options,int selected,IntConsumer callback){
        Dialog d=new Dialog(a);d.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout panel=a.column();a.pad(panel,14);panel.setBackground(surface(a,a.tone(1),a.tone(2),16));a.add(panel,heading(a,title,17),12);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);LinearLayout items=a.column();scroll.addView(items);
        int maxH=Math.min(a.dp(350),Math.round(a.getResources().getDisplayMetrics().heightPixels*.52f));
        int desired=a.dp(55*options.length);panel.addView(scroll,new LinearLayout.LayoutParams(-1,desired>maxH?maxH:-2));
        for(int i=0;i<options.length;i++){
            final int n=i;Button b=action(a,CfLanguage.tr(options[i])+(i==selected?"   ✓":""),i==selected?PRIMARY:FIELD,()->{d.dismiss();callback.accept(n);});
            b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setSelected(i==selected);a.add(items,b,5);
        }
        button(a,panel,"Отмена",SECONDARY,d::dismiss);d.setContentView(panel);d.show();Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setLayout(Math.min(a.dp(420),a.getResources().getDisplayMetrics().widthPixels-a.dp(28)),-2);}
    }

    /** Page shell: fixed toolbar/tabs/action strip and the same persistent bottom nav. */
    static int themeArt(MainActivity a){
        switch(a.themeIndex()){case 7:return R.drawable.cf72_titanium;case 9:return R.drawable.cf72_aurora;case 10:return R.drawable.cf72_forge;default:return R.drawable.cf71_hero;}
    }
    static final class Screen {
        final MainActivity a;final LinearLayout root,top,content,footer;final ScrollView scroll;
        Screen(MainActivity a,String title,Runnable back,int nav){
            this.a=a;root=a.column();if(a.themeIndex()>=7)root.setBackground(a.getDrawable(themeArt(a)));else root.setBackgroundColor(a.color(a.tone(0)));
            if(title!=null){LinearLayout bar=row(a);bar.setBackgroundColor(a.color(a.tone(1)));bar.setPadding(a.dp(10),a.dp(7),a.dp(12),a.dp(7));
                if(back!=null){Button previous=small(a,"‹","Назад",back);previous.setTextColor(a.color(a.tone(3)));bar.addView(previous,new LinearLayout.LayoutParams(a.dp(44),-2));}
                TextView t=heading(a,title,18);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.leftMargin=a.dp(back==null?2:10);bar.addView(t,tp);bar.setMinimumHeight(a.dp(56));root.addView(bar,new LinearLayout.LayoutParams(-1,-2));root.addView(rule(a));}
            top=a.column();root.addView(top,new LinearLayout.LayoutParams(-1,-2));
            scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setClipToPadding(false);content=a.column();a.pad(content,12);scroll.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            footer=a.column();root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
            if(nav>=0){root.addView(rule(a));root.addView(a.navigation(nav),new LinearLayout.LayoutParams(-1,-2));}
            a.getWindow().setStatusBarColor(a.color(a.tone(0)));a.getWindow().setNavigationBarColor(a.color(a.tone(0)));a.setContentView(root);a.seasonal.mount(top,0);
        }
    }

    static LinearLayout brandHeader(MainActivity a,String subtitle,Runnable settings,Runnable notifications){
        LinearLayout header=row(a);
        ImageView icon=new ImageView(a);icon.setImageResource(R.drawable.cf71_titanium);icon.setContentDescription("ClipForge AI");
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(a.dp(48),a.dp(48));ip.rightMargin=a.dp(12);header.addView(icon,ip);
        LinearLayout brand=a.column();a.add(brand,heading(a,a.client()?"ClipForge CLIENT":"ClipForge OWNER",21),3);a.add(brand,a.label(subtitle,12,MUTED),0);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        StudioCards.Icon bell=new StudioCards.Icon(a,"bell",a.tone(3));bell.setContentDescription(CfLanguage.tr("Центр экспорта"));bell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);bell.setOnClickListener(v->notifications.run());header.addView(bell,new LinearLayout.LayoutParams(a.dp(40),a.dp(40)));
        TextView gear=a.label("⚙",24,a.tone(3));gear.setGravity(Gravity.CENTER);gear.setContentDescription(CfLanguage.tr("Настройки"));gear.setOnClickListener(v->settings.run());header.addView(gear,new LinearLayout.LayoutParams(a.dp(44),a.dp(48)));return header;
    }
    static View hero(MainActivity a,Runnable upload,Runnable youtube){
        FrameLayout frame=new FrameLayout(a);frame.setBackground(surface(a,a.tone(0),a.tone(2),16));frame.setClipToOutline(true);
        ImageView artwork=new ImageView(a);artwork.setImageResource(themeArt(a));artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);frame.addView(artwork,new FrameLayout.LayoutParams(-1,-1));artwork.setAlpha(.90f);
        LinearLayout content=a.column();a.pad(content,18);content.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xe80a1011,0x660a1011,0x220a1011}));
        a.add(content,heading(a,"Твоя студия монтажа",24),7);a.add(content,muted(a,"Создавай клипы из длинных видео"),14);
        button(a,content,"Добавить видео",PRIMARY,upload);button(a,content,"YouTube",SECONDARY,youtube);frame.addView(content,new FrameLayout.LayoutParams(-1,-2));return frame;
    }
    static String version(MainActivity a){try{return a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception ignored){return "";}}
    /** Equal-height adaptive grid. Height is measured from its contents rather than fixed at 86dp. */
    static void tiles(MainActivity a,LinearLayout parent,String[] labels,int[] icons,String[] colors,int[] routes,IntConsumer select){
        int cols=(a.getResources().getConfiguration().screenWidthDp<300||a.getResources().getConfiguration().fontScale>=1.5f)?1:2;
        for(int i=0;i<labels.length;i+=cols){
            LinearLayout r=row(a);r.setGravity(Gravity.TOP);
            for(int k=i;k<Math.min(i+cols,labels.length);k++){
                final int route=routes[k];LinearLayout tile=a.column();a.pad(tile,12);tile.setMinimumHeight(a.dp(88));tile.setBackground(ripple(a,a.tone(1),a.tone(2),16));tile.setGravity(Gravity.TOP);
                MainActivity.ToolIcon symbol=a.new ToolIcon(icons[k],colors[k]);tile.addView(symbol,new LinearLayout.LayoutParams(-1,a.dp(32)));
                TextView text=a.label(labels[k],14,INK);text.setSingleLine(false);text.setHorizontallyScrolling(false);text.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);text.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                text.setPadding(0,a.dp(6),0,0);tile.addView(text,new LinearLayout.LayoutParams(-1,-2));
                tile.setContentDescription(CfLanguage.tr(labels[k]));tile.setFocusable(true);tile.setOnClickListener(v->{a.feedback(v);select.accept(route);});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);if(k<i+cols-1)lp.rightMargin=a.dp(10);r.addView(tile,lp);
            }
            for(int k=Math.min(i+cols,labels.length);k<i+cols;k++)r.addView(new View(a),new LinearLayout.LayoutParams(0,-2,1));
            a.add(parent,r,10);
        }
    }
    /** Scrollable, keyboard-accessible tab strip. Active tab is brought into view. */
    static void tabs(MainActivity a,LinearLayout host,String[] labels,String[] ids,String selected,java.util.function.Consumer<String> click){
        host.removeAllViews();host.setBackgroundColor(a.color(a.tone(1)));
        HorizontalScrollView hsv=new HorizontalScrollView(a);hsv.setHorizontalScrollBarEnabled(true);hsv.setScrollbarFadingEnabled(false);hsv.setFillViewport(false);hsv.setClipToPadding(false);
        LinearLayout row=row(a);row.setPadding(a.dp(10),a.dp(8),a.dp(10),a.dp(8));hsv.addView(row,new HorizontalScrollView.LayoutParams(-2,-2));View active=null;
        for(int i=0;i<labels.length;i++){
            final String id=ids[i];boolean on=id.equals(selected);Button b=action(a,labels[i],on?PRIMARY:FIELD,()->click.accept(id));b.setGravity(Gravity.CENTER);b.setSingleLine(true);b.setTextSize(13);b.setSelected(on);b.setContentDescription(CfLanguage.tr(labels[i])+(on?" · "+CfLanguage.tr("Выбрано"):""));b.setMinHeight(a.dp(42));b.setMinimumHeight(a.dp(42));b.setPadding(a.dp(12),a.dp(7),a.dp(12),a.dp(7));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.rightMargin=a.dp(6);row.addView(b,lp);if(on)active=b;
        }
        host.addView(hsv,new LinearLayout.LayoutParams(-1,-2));host.addView(rule(a));final View selectedView=active;if(selectedView!=null)hsv.post(()->hsv.scrollTo(Math.max(0,selectedView.getLeft()-a.dp(10)),0));
    }
}
