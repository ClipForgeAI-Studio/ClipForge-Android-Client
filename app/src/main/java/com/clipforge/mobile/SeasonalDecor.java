package com.clipforge.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Small decorative strip in native home chrome; no touch handling or video surface changes. */
final class SeasonalDecor {
    private static final String SERVICE="https://clipforge-ai-studio-dp3.pages.dev/api/seasonal";
    private final MainActivity a;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Strip strip;
    private String season="off", intensity="balanced";
    private boolean animation=false, running=false, fetching=false;
    private final Runnable tick=new Runnable(){public void run(){if(!running)return;refresh();handler.postDelayed(this,60000);}};
    SeasonalDecor(MainActivity a){this.a=a;}
    void resume(){if(running)return;running=true;handler.removeCallbacks(tick);tick.run();apply();}
    void pause(){running=false;handler.removeCallbacks(tick);if(strip!=null)strip.invalidate();}
    void destroy(){pause();strip=null;}
    boolean motionAllowed(){return a.prefs==null||!a.prefs.getBoolean("cf_seasonal_motion_off",false);}
    String motionLabel(){return motionAllowed()?"Сезонная анимация: вкл.":"Сезонная анимация: выкл.";}
    void toggleMotion(){if(a.prefs!=null)a.prefs.edit().putBoolean("cf_seasonal_motion_off",motionAllowed()).apply();apply();}
    void mount(LinearLayout parent,int index) {
        if(strip!=null&&strip.getParent() instanceof LinearLayout)((LinearLayout)strip.getParent()).removeView(strip);
        strip=new Strip(a);strip.setVisibility(View.GONE);
        parent.addView(strip,Math.max(0,Math.min(index,parent.getChildCount())),new LinearLayout.LayoutParams(-1,0));
        apply();
    }
    private static boolean valid(String s,String... items){for(String item:items)if(item.equals(s))return true;return false;}
    private void refresh(){
        if(fetching)return;fetching=true;
        new Thread(()->{
            String mode="off",level="balanced";boolean motion=false; HttpsURLConnection conn=null;
            try{
                conn=(HttpsURLConnection)new URL(SERVICE).openConnection();
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(5000);conn.setReadTimeout(5000);conn.setUseCaches(false);
                conn.setRequestProperty("Accept","application/json");if(conn.getResponseCode()!=200)throw new IllegalStateException("seasonal unavailable");
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=conn.getInputStream()){byte[] buffer=new byte[512];int n;while((n=in.read(buffer))!=-1){if(bytes.size()+n>2048)throw new IllegalStateException("response too large");bytes.write(buffer,0,n);}}
                JSONObject j=new JSONObject(bytes.toString("UTF-8"));
                String s=j.optString("season",""),i=j.optString("intensity","");
                if(valid(s,"off","winter","spring","summer","autumn")&&valid(i,"minimal","balanced","festive")&&j.opt("animation") instanceof Boolean){mode=s;level=i;motion=j.getBoolean("animation");}
            }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
            final String next=mode, amount=level;final boolean animate=motion;
            handler.post(()->{fetching=false;if(!running||a.isFinishing()||a.isDestroyed())return;season=next;intensity=amount;animation=animate;apply();});
        },"cf-seasonal").start();
    }
    private void apply(){
        Strip v=strip;if(v==null)return;
        boolean enabled=!"off".equals(season);
        if(enabled&&!season.equals(v.loaded)){
            try(InputStream in=a.getAssets().open("seasonal/"+season+".png")){v.art=BitmapFactory.decodeStream(in);v.loaded=season;}
            catch(Exception e){v.art=null;}
        }
        int height=enabled&&v.art!=null?a.dp("minimal".equals(intensity)?15:"festive".equals(intensity)?34:25):0;
        if(v.getLayoutParams().height!=height){v.getLayoutParams().height=height;v.requestLayout();}
        v.setVisibility(height==0?View.GONE:View.VISIBLE);v.invalidate();
    }
    private final class Strip extends View {
        Bitmap art;String loaded="";final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final RectF rect=new RectF();
        Strip(Context c){super(c);setClickable(false);setFocusable(false);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas canvas){
            if(art==null||"off".equals(season))return;
            float h=getHeight(),w=Math.min(getWidth()/2f,h*art.getWidth()/art.getHeight());
            p.setAlpha(255);rect.set(0,0,w,h);canvas.drawBitmap(art,null,rect,p);
            canvas.save();canvas.translate(getWidth(),0);canvas.scale(-1,1);canvas.drawBitmap(art,null,rect,p);canvas.restore();
            if(!running||!animation||!motionAllowed()||"minimal".equals(intensity)||!isShown()||(Build.VERSION.SDK_INT>=26&&!ValueAnimator.areAnimatorsEnabled()))return;
            long t=SystemClock.uptimeMillis();int count="festive".equals(intensity)?9:4;
            int color="spring".equals(season)?0xffffc7de:"summer".equals(season)?0xffffe7a6:"autumn".equals(season)?0xfff6ad62:0xffd9f4ff;
            p.setColor(color);
            for(int i=0;i<count;i++){float f=((t+i*477)%3200)/3200f;p.setAlpha((int)(130*Math.sin(Math.PI*f)));canvas.drawCircle(getWidth()*(.1f+.8f*i/count),h*(.3f+.55f*f),a.dp(1),p);}
            postInvalidateDelayed(160);
        }
    }
}
