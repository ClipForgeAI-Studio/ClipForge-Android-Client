package com.clipforge.mobile;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Shared visual language for the notification and performance cards. */
final class StudioCards {
    static final String SUCCESS="#35d399",ERROR="#ff727e",BLUE="#69baff",GOLD="#ffc36a",SECONDARY="#a5a8b9";
    static GradientDrawable frame(MainActivity a){GradientDrawable d=a.bg(a.tone(0),18);d.setStroke(a.dp(1),a.color(a.tone(1)));return d;}
    static TextView heading(MainActivity a,String s,int size){TextView t=a.label(s,size,"#f0effa");t.setTypeface(null,Typeface.BOLD);return t;}
    static TextView description(MainActivity a,String s,int size){TextView t=a.label(s,size,SECONDARY);t.setLineSpacing(a.dp(2),1f);return t;}
    static LinearLayout row(MainActivity a){LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    static void icon(MainActivity a,LinearLayout row,String name,String color,int size,int margin){
        Icon i=new Icon(a,name,color);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(a.dp(size),a.dp(size));lp.rightMargin=a.dp(margin);row.addView(i,lp);
    }
    static final class Icon extends View {
        final String name;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int ink;
        Icon(MainActivity a,String name,String color){super(a);this.name=name;ink=a.color(color);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();float size=Math.min(getWidth(),getHeight());canvas.translate((getWidth()-size)/2,(getHeight()-size)/2);canvas.scale(size/24f,size/24f);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);p.setColor(ink);
            switch(name){
                case "bell":path(canvas,18,8,18,13,20,17,4,17,6,13,6,8);canvas.drawArc(6,2,18,14,180,180,false,p);canvas.drawArc(9,16,15,22,0,180,false,p);break;
                case "check":canvas.drawCircle(12,12,10,p);path(canvas,7,12,10.5f,15.5f,17,8.5f);break;
                case "error":canvas.drawCircle(12,12,10,p);path(canvas,12,6.5f,12,12.5f);canvas.drawPoint(12,16.5f,p);break;
                case "download":path(canvas,12,2,12,15,7,10);path(canvas,12,15,17,10);path(canvas,3,16,3,21,21,21,21,16);break;
                case "list":path(canvas,2,5,4.5f,7.5f,8,3);path(canvas,2,12,4.5f,14.5f,8,10);path(canvas,2,19,4.5f,21.5f,8,17);path(canvas,12,6,22,6);path(canvas,12,13,22,13);path(canvas,12,20,22,20);break;
                case "game":
                    Path g=new Path();g.moveTo(7,6);g.lineTo(17,6);g.cubicTo(20,6,21,9,22,15);g.cubicTo(23,21,19,21,16,17);g.lineTo(8,17);g.cubicTo(5,21,1,21,2,15);g.cubicTo(3,9,4,6,7,6);canvas.drawPath(g,p);
                    path(canvas,5.5f,11.5f,10.5f,11.5f);path(canvas,8,9,8,14);canvas.drawPoint(16,10,p);canvas.drawPoint(19,13,p);break;
                case "scale":path(canvas,12,3,12,21);path(canvas,7,21,17,21);path(canvas,3,6,21,6);path(canvas,5,6,1.8f,14,8.2f,14,5,6);path(canvas,19,6,15.8f,14,22.2f,14,19,6);canvas.drawArc(1.8f,10.8f,8.2f,17.2f,0,180,false,p);canvas.drawArc(15.8f,10.8f,22.2f,17.2f,0,180,false,p);break;
                case "zap":path(canvas,13,2,3,14,11,14,10,22,21,10,13,10,13,2);break;
            }
            canvas.restore();
        }
        private void path(Canvas c,float... v){Path x=new Path();x.moveTo(v[0],v[1]);for(int i=2;i<v.length;i+=2)x.lineTo(v[i],v[i+1]);c.drawPath(x,p);}
    }
}
