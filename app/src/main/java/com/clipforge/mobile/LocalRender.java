package com.clipforge.mobile;

import java.util.*;
import java.util.regex.*;

/** Pure render planning: no network, Android UI, or process globals. */
final class LocalRender {
    static final class Range {
        final double start,end;
        Range(double start,double end){this.start=start;this.end=end;}
        double length(){return end-start;}
    }
    static final class Style {
        String ratio="9:16"; int resolution=720,fps=30,threads=2;
        boolean blur=true,denoise=false,voice=false,normalize=false,stripMetadata=false,sharpen=false;
        double blurRadius=24,zoom=1,brightness=0,contrast=1,saturation=1,speed=1;
    }
    static final class Overlay {
        String path; boolean moving,loop,key; double start,duration,similarity=.18,x,y,boxW,boxH;
        Overlay(String path,boolean moving,boolean loop,boolean key,double start,double duration,double x,double y,double w,double h){
            this.path=path;this.moving=moving;this.loop=loop;this.key=key;this.start=start;this.duration=duration;this.x=x;this.y=y;boxW=w;boxH=h;
        }
    }
    static double clamp(double n,double a,double b){return Math.max(a,Math.min(b,n));}
    static String f(double n){return String.format(Locale.US,"%.5f",n);}
    static double parseTime(String value){
        String t=value.trim().replace(',','.');String[] parts=t.split(":",-1);
        if(parts.length>3||t.isEmpty())throw new IllegalArgumentException("Введите время в формате ММ:СС.мс");
        double n=0;for(int i=0;i<parts.length;i++){double v=Double.parseDouble(parts[i]);if(!Double.isFinite(v)||v<0||(i>0&&v>=60))throw new IllegalArgumentException("Некорректное время");n=n*60+v;}return n;
    }
    static String timecode(double seconds){
        long ms=Math.max(0,Math.round(seconds*1000));return String.format(Locale.ROOT,"%02d:%02d.%03d",ms/60000,(ms/1000)%60,ms%1000);
    }
    static int even(double n){return Math.max(2,((int)Math.round(n/2))*2);}
    static int[] canvas(Style s,int srcW,int srcH){
        double ar=srcW/(double)Math.max(1,srcH);
        switch(s.ratio){case "9:16":ar=9./16;break;case "4:5":ar=.8;break;case "1:1":ar=1;break;case "16:9":ar=16./9;break;}
        int shortSide=Math.max(144,Math.min(1080,s.resolution));
        return ar>=1?new int[]{even(shortSide*ar),shortSide}:new int[]{shortSide,even(shortSide/ar)};
    }
    static List<Range> merge(List<Range> raw,double duration){
        List<Range> sorted=new ArrayList<>();
        for(Range r:raw){double a=clamp(r.start,0,duration),b=clamp(r.end,0,duration);if(b-a>.025)sorted.add(new Range(a,b));}
        sorted.sort(Comparator.comparingDouble(r->r.start));List<Range> out=new ArrayList<>();
        for(Range r:sorted){
            if(out.isEmpty()||r.start>out.get(out.size()-1).end+.02)out.add(r);
            else {Range prev=out.remove(out.size()-1);out.add(new Range(prev.start,Math.max(prev.end,r.end)));}
        }
        return out;
    }
    static List<Range> subtract(Range base,List<Range> cuts){
        List<Range> out=new ArrayList<>();double pos=base.start;
        for(Range r:merge(cuts,base.end)){
            if(r.end<=pos||r.start>=base.end)continue;
            if(r.start>pos+.03)out.add(new Range(pos,Math.min(r.start,base.end)));
            pos=Math.max(pos,r.end);
        }
        if(base.end>pos+.03)out.add(new Range(pos,base.end));return out;
    }
    static double length(List<Range> r){double n=0;for(Range x:r)n+=x.length();return n;}
    /** Bumpers remain inside clips that are shorter than the threshold; ads never remain. */
    static List<List<Range>> auto(double duration,List<Range> bumpers,List<Range> ads,double min,boolean trimOutro){
        List<List<Range>> out=new ArrayList<>();double cursor=0;
        List<Range> b=merge(bumpers,duration),a=merge(ads,duration);
        for(Range marker:b){
            if(marker.start<cursor)continue;
            List<Range> candidate=subtract(new Range(cursor,marker.start),a);
            if(length(candidate)>=min){
                if(trimOutro&&marker.end>=duration-2){out.add(candidate);cursor=duration;break;}
                out.add(candidate);cursor=marker.end;
            }
        }
        if(cursor<duration){
            List<Range> tail=subtract(new Range(cursor,duration),a);
            if(length(tail)>=min)out.add(tail);
            else if(!tail.isEmpty()&&!out.isEmpty()){
                // Restore the final split bumper to avoid producing a sub-minimum final clip.
                List<Range> last=out.remove(out.size()-1);
                double earliest=last.get(0).start;
                List<Range> joined=subtract(new Range(earliest,duration),a);if(length(joined)>=min)out.add(joined);
            }
        }
        return out;
    }
    static List<List<Range>> plan(double d,String kind,double min,double max,boolean any,double from,double to,List<Double> scenes){
        if(!Double.isFinite(d)||d<=0)throw new IllegalArgumentException("Видео не распознано");
        List<List<Range>> out=new ArrayList<>();
        if(kind.equals("excerpt")){
            if(!Double.isFinite(from)||!Double.isFinite(to)||from<0||to<=from||to>d+.001)throw new IllegalArgumentException("Начало и конец должны быть в пределах видео");
            out.add(Collections.singletonList(new Range(from,Math.min(d,to))));return out;
        }
        TreeSet<Double> bounds=new TreeSet<>();bounds.add(0.);bounds.add(d);
        for(double x:scenes)if(Double.isFinite(x)&&x>0.001&&x<d-.001)bounds.add(x);
        if(kind.equals("scene")&&any){
            if(bounds.size()>501)throw new IllegalArgumentException("Больше 500 клипов. Уменьшите чувствительность.");
            double start=0;for(double end:bounds){if(end>start){out.add(Collections.singletonList(new Range(start,end)));start=end;}}return out;
        }
        if(!Double.isFinite(min)||!Double.isFinite(max)||min<=0||max<min)throw new IllegalArgumentException("Проверьте диапазон длительности");
        double low=Math.ceil(d/max-1e-6),high=Math.floor(d/min+1e-6);
        if(low>500)throw new IllegalArgumentException("Больше 500 клипов. Увеличьте длительность.");
        if(low>high){
            if(Math.abs(min-max)>1e-6)throw new IllegalArgumentException("Невозможно разделить видео в этом диапазоне");
            for(double a=0;a<d-1e-6;){double b=Math.min(d,a+max);out.add(Collections.singletonList(new Range(a,b)));a=b;}return out;
        }
        int n=(int)Math.max(1,low);
        if(kind.equals("scene"))n=(int)Math.min(Math.min(500,high),Math.max(low,bounds.size()-1));
        double a=0;
        for(int left=n;left>0;left--){
            double b=d;
            if(left>1){double lo=Math.max(a+min,d-(left-1)*max),hi=Math.min(a+max,d-(left-1)*min),ideal=a+(d-a)/left;b=ideal;
                if(kind.equals("scene")){double best=Double.POSITIVE_INFINITY;for(double t:bounds)if(t>=lo-1e-6&&t<=hi+1e-6&&Math.abs(t-ideal)<best){best=Math.abs(t-ideal);b=t;}}
                b=clamp(b,lo,hi);
            }
            out.add(Collections.singletonList(new Range(a,b)));a=b;
        }return out;
    }
    static List<Range> silence(String logs,double duration){
        List<Range> cuts=new ArrayList<>();Matcher m=Pattern.compile("silence_(start|end):\\s*(-?[0-9]+(?:\\.[0-9]+)?)").matcher(logs);
        Double open=null;
        while(m.find()&&cuts.size()<120){
            double t=Double.parseDouble(m.group(2));
            if("start".equals(m.group(1)))open=t;
            else if(open!=null){double a=Math.max(0,open+.12),b=Math.min(duration,t-.12);if(b-a>.35)cuts.add(new Range(a,b));open=null;}
        }
        if(open!=null&&duration-open>.8)cuts.add(new Range(Math.max(0,open+.12),duration));
        return merge(cuts,duration);
    }
    static String[] command(String src,String dst,int sw,int sh,boolean audio,List<Range> ranges,Style s,List<Overlay> overlays){
        if(ranges.isEmpty()||length(ranges)<.08)throw new IllegalArgumentException("Нет материала для экспорта");
        double speed=clamp(s.speed,.5,2),duration=length(ranges)/speed;
        int[] size=canvas(s,sw,sh);int w=size[0],h=size[1];int zoomW=even(w*clamp(s.zoom,.5,2)),zoomH=even(h*clamp(s.zoom,.5,2));
        List<String> args=new ArrayList<>(Arrays.asList("-hide_banner","-nostdin","-y","-threads",Integer.toString(s.threads)));
        boolean one=ranges.size()==1;
        if(one)args.addAll(Arrays.asList("-ss",f(ranges.get(0).start)));
        args.addAll(Arrays.asList("-i",src));
        for(Overlay o:overlays){
            if(o.moving&&o.loop)args.addAll(Arrays.asList("-stream_loop","-1"));
            args.addAll(Arrays.asList("-i",o.path));
        }
        StringBuilder g=new StringBuilder();String v="0:v:0",a="0:a:0";
        if(!one){
            StringBuilder labels=new StringBuilder();
            for(int i=0;i<ranges.size();i++){
                Range r=ranges.get(i);
                g.append("[0:v:0]trim=start=").append(f(r.start)).append(":end=").append(f(r.end)).append(",setpts=PTS-STARTPTS[v").append(i).append("];");
                labels.append("[v").append(i).append("]");
                if(audio){g.append("[0:a:0]atrim=start=").append(f(r.start)).append(":end=").append(f(r.end)).append(",asetpts=PTS-STARTPTS[a").append(i).append("];");labels.append("[a").append(i).append("]");}
            }
            g.append(labels).append("concat=n=").append(ranges.size()).append(":v=1:a=").append(audio?1:0).append("[joined]");
            if(audio)g.append("[joinedAudio]");g.append(";");v="joined";a="joinedAudio";
        }
        g.append("[").append(v).append("]setpts=(PTS-STARTPTS)/").append(f(speed)).append(",setsar=1,eq=brightness=").append(f(s.brightness)).append(":contrast=").append(f(s.contrast)).append(":saturation=").append(f(s.saturation));
        if(s.sharpen)g.append(",unsharp=5:5:0.55:5:5:0");
        if(s.blur){
            g.append(",split=2[fg0][bg0];[bg0]scale=").append(w).append(":").append(h).append(":force_original_aspect_ratio=increase:force_divisible_by=2,crop=").append(w).append(":").append(h).append(",gblur=sigma=").append(f(clamp(s.blurRadius,1,50))).append("[bg];");
        }else{
            g.append("[fg0];color=c=black:s=").append(w).append("x").append(h).append(":r=").append(s.fps).append(":d=").append(f(duration)).append("[bg];");
        }
        g.append("[fg0]scale=").append(zoomW).append(":").append(zoomH).append(":force_original_aspect_ratio=decrease:force_divisible_by=2,setsar=1[fg];[bg][fg]overlay=(W-w)/2:(H-h)/2:shortest=1[base];");
        String prev="base";
        for(int i=0;i<overlays.size();i++){
            Overlay o=overlays.get(i);int input=i+1;
            double start=clamp(o.start,0,duration),end=o.loop||!o.moving?duration:Math.min(duration,start+o.duration);
            if(end<=start+.01)continue;
            int ow=even(w*clamp(o.boxW,.02,1)),oh=even(h*clamp(o.boxH,.02,1));
            g.append("[").append(input).append(":v:0]setpts=PTS-STARTPTS+").append(f(start)).append("/TB,scale=").append(ow).append(":").append(oh).append(":force_original_aspect_ratio=decrease:force_divisible_by=2,setsar=1,format=rgba");
            if(o.key)g.append(",colorkey=0x00ff00:").append(f(clamp(o.similarity,.01,.5))).append(":0.05");
            String mark="mark"+i,next="layout"+i;g.append("[").append(mark).append("];[").append(prev).append("][").append(mark).append("]overlay=x='max(0,min(W-w,W*").append(f(o.x)).append("-w/2))':y='max(0,min(H-h,H*").append(f(o.y)).append("-h/2))':enable='between(t,").append(f(start)).append(",").append(f(end)).append(")'");
            g.append(o.moving&&!o.loop?":eof_action=pass:repeatlast=0":":eof_action=repeat:repeatlast=1").append("[").append(next).append("];");prev=next;
        }
        g.append("[").append(prev).append("]fps=").append(s.fps).append(",format=yuv420p[outv]");
        if(audio){
            g.append(";[").append(a).append("]asetpts=PTS-STARTPTS,atempo=").append(f(speed));
            if(s.denoise)g.append(",afftdn=nr=12");
            if(s.voice)g.append(",highpass=f=90,lowpass=f=8000,acompressor=threshold=0.125:ratio=3:attack=20:release=250");
            if(s.normalize)g.append(",loudnorm=I=-16:TP=-1.5:LRA=11");
            g.append(",aresample=48000[outa]");
        }
        args.addAll(Arrays.asList("-filter_complex_threads",Integer.toString(s.threads),"-filter_complex",g.toString(),"-map","[outv]"));
        if(audio)args.addAll(Arrays.asList("-map","[outa]","-c:a","aac","-b:a","160k"));
        if(s.stripMetadata)args.addAll(Arrays.asList("-map_metadata","-1","-map_chapters","-1"));
        args.addAll(Arrays.asList("-t",f(duration),"-c:v","libx264","-preset","veryfast","-crf","22","-threads",Integer.toString(s.threads),"-pix_fmt","yuv420p","-movflags","+faststart",dst));
        return args.toArray(new String[0]);
    }
}
