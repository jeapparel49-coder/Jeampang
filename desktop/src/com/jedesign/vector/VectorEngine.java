package com.jedesign.vector;

import java.util.*;
import java.io.*;

/** Local raster-to-contour tracing, with no network or Android dependencies. */
final class VectorEngine {
    static final class Point {
        final float x,y;
        Point(float x,float y){this.x=x;this.y=y;}
    }
    static final class Command {
        final char type; final float[] p;
        Command(char t,float... p){type=t;this.p=p;}
    }
    // Compact primitive storage; avoids retaining nearly a million Java objects on phones.
    static final class Commands implements Iterable<Command> {
        private byte[] types=new byte[64];
        private float[] values=new float[64*4];
        private int size;
        int size(){return size;}
        boolean isEmpty(){return size==0;}
        char type(int i){return (char)types[i];}
        float value(int i,int j){return values[i*4+j];}
        void add(char c,float... p){
            if(size==types.length){int n=types.length*2;types=Arrays.copyOf(types,n);values=Arrays.copyOf(values,n*4);}
            types[size]=(byte)c;
            for(int j=0;j<p.length;j++)values[4*size+j]=p[j];
            size++;
        }
        @Override public Iterator<Command> iterator(){return new Iterator<Command>(){
            int i;
            public boolean hasNext(){return i<size;}
            public Command next(){if(!hasNext())throw new NoSuchElementException();int j=i++;char c=type(j);int n=c=='Z'?0:c=='Q'?4:2;float[] p=new float[n];for(int k=0;k<n;k++)p[k]=value(j,k);return new Command(c,p);}
        };}
    }
    static final class Layer {
        int color;
        boolean visible=true;
        float seamStroke=0;
        final Commands commands;
        int contours;
        int alpha=255,outlineColor=0xff000000;
        boolean gradient=false,gradientVertical=false;int gradientColor=0xffffffff;
        ProDocument.TextSpec textSpec;
        float outline=0;
        float a=1,b=0,c=0,d=1,tx=0,ty=0;
        Layer(int color){this(color,new Commands());}
        Layer(int color,Commands commands){this.color=color;this.commands=commands;}
    }
    static final class Result {
        final int width,height;
        final ArrayList<Layer> layers=new ArrayList<>();
        Result(int w,int h){width=w;height=h;}
        int contourCount(){int n=0;for(Layer l:layers)if(l.visible)n+=l.contours;return n;}
        String svg(double mm) {
            StringBuilder s=new StringBuilder();
            try{writeSvg(s,mm);}catch(IOException impossible){throw new AssertionError(impossible);}
            return s.toString();
        }
        // Stream SVG directly to the output and use relative deltas to keep paths compact.
        void writeSvg(Appendable s,double mm)throws IOException {writeSvg(s,mm,mm*height/width);}
        void writeSvg(Appendable s,double mm,double heightMm)throws IOException {
            s.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.1\" width=\"")
                .append(fmt((float)mm)).append("mm\" height=\"").append(fmt((float)heightMm))
                .append("mm\" viewBox=\"0 0 ").append(Integer.toString(width)).append(' ').append(Integer.toString(height)).append("\" preserveAspectRatio=\"none\">\n");
            int i=0;
            for(Layer l:layers){
                if(!l.visible||l.commands.isEmpty())continue;
                s.append("<path id=\"warna-").append(Integer.toString(++i)).append("\" fill=\"").append(hex(l.color)).append("\" fill-rule=\"evenodd\"");
                if(l.alpha<255)s.append(" fill-opacity=\"").append(Float.toString(l.alpha/255f)).append("\"");
                if(l.outline>0||l.seamStroke>0)s.append(" stroke=\"").append(hex(l.outline>0?l.outlineColor:l.color)).append("\" stroke-opacity=\"").append(Float.toString(l.alpha/255f)).append("\" stroke-width=\"").append(fmt(l.outline>0?l.outline:l.seamStroke)).append("\" stroke-linejoin=\"round\" stroke-linecap=\"round\"");
                s.append(" d=\"");
                Commands a=l.commands;int px=0,py=0;char last=0;
                for(int j=0;j<a.size();j++){
                    char c=a.type(j);
                    if(c=='Z'){s.append('z');last='z';continue;}
                    int x=Math.round(VectorEdit.x(l,a.value(j,0),a.value(j,1))*100),y=Math.round(VectorEdit.y(l,a.value(j,0),a.value(j,1))*100);
                    if(c=='M'){s.append('M').append(fmt100(x)).append(' ').append(fmt100(y)).append(' ');px=x;py=y;last='M';}
                    else if(c=='L'){
                        if(last!='l')s.append('l');s.append(fmt100(x-px)).append(' ').append(fmt100(y-py)).append(' ');px=x;py=y;last='l';
                    }else if(c=='Q'){
                        int ex=Math.round(VectorEdit.x(l,a.value(j,2),a.value(j,3))*100),ey=Math.round(VectorEdit.y(l,a.value(j,2),a.value(j,3))*100);
                        if(last!='q')s.append('q');s.append(fmt100(x-px)).append(' ').append(fmt100(y-py)).append(' ').append(fmt100(ex-px)).append(' ').append(fmt100(ey-py)).append(' ');px=ex;py=ey;last='q';
                    }
                }
                s.append("\"/>\n");
            }
            s.append("</svg>\n");
        }
    }
    static String hex(int c){return String.format(Locale.US,"#%06X",c&0xffffff);}
    static String fmt(float x){return fmt100(Math.round(x*100));}
    static String fmt100(int x){
        if(x==0)return "0";
        boolean neg=x<0;int n=Math.abs(x),frac=n%100;
        return (neg?"-":"")+(n/100)+(frac==0?"":frac%10==0?"."+(frac/10):"."+(frac<10?"0":"")+frac);
    }
    static int rgb(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
    static int r(int c){return (c>>>16)&255;} static int g(int c){return(c>>>8)&255;} static int b(int c){return c&255;}
    static int dist(int a,int c){int x=r(a)-r(c),y=g(a)-g(c),z=b(a)-b(c);return x*x+y*y+z*z;}
    static int nearest(int c,int[] p){int k=0,best=Integer.MAX_VALUE;for(int i=0;i<p.length;i++){int d=dist(c,p[i]);if(d<best){k=i;best=d;}}return k;}
    enum Profile { CLASSIC, LOGO, PHOTO, PRECISION, ILLUSTRATION, ULTRA, RESTORE, STUDIO, SMOOTH, FLOW, LOGO_HD }
    private static int metric(int a,int c,Profile profile){
        if(profile!=Profile.PHOTO)return dist(a,c);
        int x=r(a)-r(c),y=g(a)-g(c),z=b(a)-b(c);
        return (2*x*x+4*y*y+3*z*z)/3;
    }
    static int nearest(int c,int[] p,Profile profile){
        if(profile==Profile.CLASSIC)return nearest(c,p);
        int k=0,best=Integer.MAX_VALUE;
        for(int i=0;i<p.length;i++){int d=metric(c,p[i],profile);if(d<best){k=i;best=d;}}
        return k;
    }
    private static final int BINS=32768;
    static int bin(int c){return ((r(c)>>3)<<10)|((g(c)>>3)<<5)|(b(c)>>3);}
    static final class Quantized {
        final int[] palette,lookup;
        Quantized(int[] p,int[] l){palette=p;lookup=l;}
    }
    // Weighted 5-bit RGB histogram with deterministic farthest-color initialization.
    // A lookup table avoids 256 distance comparisons per input pixel.
    static Quantized quantize(int[] pix,int count) {return quantize(pix,count,Profile.CLASSIC);}
    static Quantized quantize(int[] pix,int count,Profile profile) {
        count=Math.max(2,Math.min(profile==Profile.PHOTO?512:256,count));
        int[] hist=new int[BINS],keys=new int[BINS],cols=new int[BINS],rr=new int[BINS],gg=new int[BINS],bb=new int[BINS];
        for(int c:pix)if((c>>>24)>=32){int k=bin(c);hist[k]++;rr[k]+=r(c);gg[k]+=g(c);bb[k]+=b(c);}
        int n=0,first=0;
        for(int k=0;k<BINS;k++)if(hist[k]>0){
            keys[n++]=k;cols[k]=rgb(Math.round((float)rr[k]/hist[k]),Math.round((float)gg[k]/hist[k]),Math.round((float)bb[k]/hist[k]));
            if(hist[k]>hist[first])first=k;
        }
        if(n==0)return new Quantized(new int[0],new int[BINS]);
        int[] p=new int[Math.min(count,n)];p[0]=cols[first];
        int[] bestDist=new int[BINS];Arrays.fill(bestDist,Integer.MAX_VALUE);
        double[] weight=new double[BINS];for(int i=0;i<n;i++){int k=keys[i];weight[k]=Math.sqrt(hist[k]);}
        for(int i=1;i<p.length;i++){
            double best=-1;int sel=first;
            for(int j=0;j<n;j++){int k=keys[j];bestDist[k]=Math.min(bestDist[k],metric(cols[k],p[i-1],profile));double score=bestDist[k]*weight[k];if(score>best){best=score;sel=k;}}
            p[i]=cols[sel];
        }
        for(int pass=0;pass<8;pass++){
            long[] a=new long[p.length],d=new long[p.length],e=new long[p.length],size=new long[p.length];
            for(int j=0;j<n;j++){int k=keys[j],i=nearest(cols[k],p,profile);size[i]+=hist[k];a[i]+=rr[k];d[i]+=gg[k];e[i]+=bb[k];}
            for(int i=0;i<p.length;i++)if(size[i]>0)p[i]=rgb((int)((a[i]+size[i]/2)/size[i]),(int)((d[i]+size[i]/2)/size[i]),(int)((e[i]+size[i]/2)/size[i]));
        }
        int[] lookup=new int[BINS];for(int j=0;j<n;j++){int k=keys[j];lookup[k]=nearest(cols[k],p,profile);}
        return new Quantized(p,lookup);
    }
    // Merge tiny near-color connected regions rather than dropping their area.
    // High contrast specks such as fine lettering are retained.
    static int[] mergeTiny(int[] input,int w,int h,int[] pal,int detail,int pass){
        return mergeTiny(input,w,h,pal,detail,pass,Profile.CLASSIC);
    }
    static int[] mergeTiny(int[] input,int w,int h,int[] pal,int detail,int pass,Profile profile){
        int[] output=input.clone(),queue=new int[input.length],counts=new int[pal.length],touched=new int[pal.length];
        boolean[] seen=new boolean[input.length];
        int maxSize=(pal.length>=192?14:pal.length>=80?8:3)+(detail==0?6:detail==1?3:0);
        int maxDist=(pal.length>=192?2250:pal.length>=80?1650:1000)+(detail==0?800:detail==1?350:0);
        // Keep thin lettering and contrasting detail; photo mode removes only
        // near-tone specks, not dissimilar pixels.
        if(profile==Profile.LOGO){maxSize=detail<=1?3:1;maxDist=detail<=1?650:220;}
        if(profile==Profile.PRECISION){maxSize=5;maxDist=4000;}
        if(profile==Profile.PHOTO){maxSize=detail<=1?12:6;maxDist=detail<=1?1250:650;}
        if(profile==Profile.ILLUSTRATION){maxSize=detail<=1?16:8;maxDist=detail<=1?2000:1150;}
        if(profile==Profile.ULTRA){maxSize=detail<=1?24:12;maxDist=detail<=1?3800:2600;}
        if(profile==Profile.RESTORE){maxSize=detail<=1?100:45;maxDist=detail<=1?5200:3600;}
        for(int k=0;k<input.length;k++){
            int color=input[k];if(seen[k]||color<0)continue;
            int tail=1,head=0,nt=0;queue[0]=k;seen[k]=true;
            while(head<tail){
                int pos=queue[head++],x=pos%w;
                for(int dir=0;dir<4;dir++){
                    int n=dir==0?(x==0?-1:pos-1):dir==1?(x==w-1?-1:pos+1):dir==2?pos-w:pos+w;
                    if(n<0||n>=input.length)continue;
                    int nc=input[n];if(nc==color){if(!seen[n]){seen[n]=true;queue[tail++]=n;}}
                    else if(nc>=0&&tail<=maxSize&&dist(pal[nc],pal[color])<=maxDist){
                        if(counts[nc]++==0)touched[nt++]=nc;
                    }
                }
            }
            if(tail<=maxSize&&nt>0){
                int best=-1;double score=Double.MAX_VALUE;
                for(int j=0;j<nt;j++){int nc=touched[j];double sc=(dist(pal[nc],pal[color])+150.0)/(1+0.35*Math.min(counts[nc],10));if(sc<score){score=sc;best=nc;}}
                if(best>=0)for(int j=0;j<tail;j++)output[queue[j]]=best;
            }
            for(int j=0;j<nt;j++)counts[touched[j]]=0;
        }
        return output;
    }
    static Result trace(int[] pix,int w,int h,int colors,int detail,boolean mono){
        return trace(pix,w,h,colors,detail,mono,Profile.CLASSIC);
    }
    static Result trace(int[] pix,int w,int h,int colors,int detail,boolean mono,Profile profile){
        if(w<1||h<1||pix.length!=w*h)throw new IllegalArgumentException("Ukuran gambar tidak valid");
        if(profile==Profile.LOGO_HD&&!mono)return HighResTrace.trace(pix,w,h,colors,detail);
        if(profile==Profile.FLOW&&!mono)return StudioTrace.trace(pix,w,h,colors,detail,true,true);
        if(profile==Profile.SMOOTH&&!mono)return StudioTrace.trace(pix,w,h,colors,detail,true);
        if(profile==Profile.STUDIO&&!mono)return StudioTrace.trace(pix,w,h,colors,detail);
        if(profile==Profile.RESTORE&&!mono)return RestoreTrace.trace(pix,w,h,colors,detail);
        if(profile==Profile.ULTRA&&!mono)return UltraTrace.trace(pix,w,h,colors,detail);
        if(profile==Profile.ILLUSTRATION&&!mono)return IllustrationTrace.trace(pix,w,h,colors,detail);
        Result out=new Result(w,h);
        Quantized q=mono?null:quantize(pix,colors,profile);
        int[] pal=mono?new int[]{0xff000000,0xffffffff}:q.palette;
        if(pal.length==0)return out;
        int[] ids=new int[pix.length];
        for(int i=0;i<ids.length;i++){
            int c=pix[i];ids[i]=(c>>>24)<32?-1:mono?((299*r(c)+587*g(c)+114*b(c)<128000)?0:1):q.lookup[bin(c)];
        }
        // Remove isolated near-color compression speckles without erasing high-contrast text.
        if(!mono&&w>2&&h>2){
            int[] copy=ids.clone();
            int[] neighbors=new int[8],votes=new int[8];
            int tolerance=detail==0?1600:detail==1?1150:detail==2?700:440;
            if(profile==Profile.LOGO||profile==Profile.PRECISION)tolerance=Math.min(250,tolerance);
            if(profile==Profile.PHOTO)tolerance=Math.min(500,tolerance);
            for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
                int k=y*w+x,cur=ids[k];if(cur<0)continue;
                if(ids[k-1]==cur||ids[k+1]==cur||ids[k-w]==cur||ids[k+w]==cur)continue;
                int count=0,win=-1,high=0;
                for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
                    if(i==0&&j==0)continue;
                    int v=ids[k+j*w+i];if(v<0||v==cur||dist(pal[v],pal[cur])>tolerance)continue;
                    int idx=0;while(idx<count&&neighbors[idx]!=v)idx++;
                    if(idx==count){neighbors[count]=v;votes[count++]=0;}
                    if(++votes[idx]>high){high=votes[idx];win=v;}
                }
                if(win>=0&&high>=(detail==0?2:3))copy[k]=win;
            }
            ids=copy;
        }
        if(!mono&&pal.length>8){ids=mergeTiny(ids,w,h,pal,detail,0,profile);if(pal.length>=64&&profile!=Profile.LOGO&&profile!=Profile.PRECISION)ids=mergeTiny(ids,w,h,pal,detail,1,profile);}
        if(profile==Profile.PRECISION&&!mono&&pal.length>2){ids=PrecisionCurve.flattenEdges(ids,w,h,pal);ids=PrecisionCurve.flattenEdges(ids,w,h,pal);ids=mergeTiny(ids,w,h,pal,detail,0,Profile.PRECISION);ids=PrecisionCurve.flattenEdges(ids,w,h,pal);}
        byte[] edges=new byte[ids.length];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int k=y*w+x,c=ids[k];if(c<0)continue;int f=0;
            if(y==0||ids[k-w]!=c)f|=1;
            if(x==w-1||ids[k+1]!=c)f|=2;
            if(y==h-1||ids[k+w]!=c)f|=4;
            if(x==0||ids[k-1]!=c)f|=8;
            edges[k]=(byte)f;
        }
        Layer[] layers=new Layer[pal.length];for(int i=0;i<pal.length;i++){layers[i]=new Layer(pal[i]);layers[i].seamStroke=profile==Profile.PRECISION&&pal.length>2?1.0f:mono?0.24f:0.25f;}
        int[] dx={1,0,-1,0},dy={0,1,0,-1};
        int[] ox={0,1,1,0},oy={0,0,1,1};
        int[] turns={1,0,3,2}; int commandCount=0,contourCount=0;
        for(int k=0;k<ids.length;k++){
            while(edges[k]!=0){
                int c=ids[k],d=Integer.numberOfTrailingZeros(edges[k]&15);
                int x=k%w+ox[d],y=k/w+oy[d],sx=x,sy=y;
                ArrayList<Point> points=new ArrayList<>();int last=-1,guard=0;
                while(true){
                    if(d!=last)points.add(new Point(x,y));
                    int at=edgeCell(x,y,d,w,h);
                    if(at<0||ids[at]!=c||(edges[at]&(1<<d))==0)throw new IllegalStateException("Kontur tidak tersambung");
                    edges[at]=(byte)(edges[at]&~(1<<d));
                    x+=dx[d];y+=dy[d];last=d;
                    if(x==sx&&y==sy)break;
                    int next=-1;
                    for(int turn:turns){
                        int nd=(d+turn)&3,ni=edgeCell(x,y,nd,w,h);
                        if(ni>=0&&ids[ni]==c&&(edges[ni]&(1<<nd))!=0){next=nd;break;}
                    }
                    if(next<0||++guard>4L*ids.length)throw new IllegalStateException("Kontur tidak tertutup");
                    d=next;
                }
                if(points.size()<3)continue;
                double area=0;for(int i=0;i<points.size();i++){Point a=points.get(i),b=points.get((i+1)%points.size());area+=a.x*b.y-b.x*a.y;}
                // Preserve even single-pixel holes and isolated regions at high detail.
                if(Math.abs(area)<(detail==0?4:detail==1?2:0.9))continue;
                double tolerance=detail==0?1.05:detail==1?0.86:detail==2?0.75:0.55;
                if(profile==Profile.LOGO||profile==Profile.PRECISION)tolerance*=0.75;
                if(profile==Profile.PHOTO)tolerance*=0.90;
                List<Point> poly=simplifyClosed(points,tolerance);
                int prev=layers[c].commands.size();
                if(profile==Profile.PRECISION&&!PrecisionCurve.append(layers[c],points,detail,Math.abs(area)*.5)){
                    appendContour(layers[c],poly,true,Profile.LOGO);
                }else if(profile!=Profile.PRECISION)appendContour(layers[c],poly,true,profile);
                commandCount+=layers[c].commands.size()-prev;
                if(++contourCount>160000||commandCount>1250000)throw new IllegalArgumentException("Gambar terlalu rumit. Kurangi detail atau jumlah warna.");
            }
        }
        for(Layer l:layers)if(!l.commands.isEmpty())out.layers.add(l);
        return out;
    }
    static int edgeCell(int x,int y,int d,int w,int h){
        int px=x-(d==1||d==2?1:0),py=y-(d==2||d==3?1:0);
        return px<0||py<0||px>=w||py>=h?-1:py*w+px;
    }
    static double distance2(Point p,Point a,Point b){
        double dx=b.x-a.x,dy=b.y-a.y,den=dx*dx+dy*dy;
        double t=den==0?0:Math.max(0,Math.min(1,((p.x-a.x)*dx+(p.y-a.y)*dy)/den));
        double ex=p.x-a.x-t*dx,ey=p.y-a.y-t*dy;return ex*ex+ey*ey;
    }
    static void rdp(List<Point> a,int start,int end,double tol2,boolean[] keep){
        ArrayDeque<int[]> stack=new ArrayDeque<>();stack.push(new int[]{start,end});
        while(!stack.isEmpty()){
            int[] pair=stack.pop();int lo=pair[0],hi=pair[1],at=-1;double best=tol2;
            for(int i=lo+1;i<hi;i++){double v=distance2(a.get(i),a.get(lo),a.get(hi));if(v>best){best=v;at=i;}}
            if(at>=0){keep[at]=true;stack.push(new int[]{lo,at});stack.push(new int[]{at,hi});}
        }
    }
    static List<Point> simplifyClosed(ArrayList<Point> p,double tol){
        if(p.size()<5||tol<=0)return p;
        ArrayList<Point> a=new ArrayList<>(p);a.add(p.get(0));
        int split=1;double best=-1;
        for(int i=1;i<p.size();i++){double d=distance2(p.get(i),p.get(0),p.get(0));if(d>best){best=d;split=i;}}
        boolean[] keep=new boolean[a.size()];keep[0]=keep[split]=keep[p.size()]=true;
        rdp(a,0,split,tol*tol,keep);rdp(a,split,p.size(),tol*tol,keep);
        ArrayList<Point> z=new ArrayList<>();for(int i=0;i<p.size();i++)if(keep[i])z.add(p.get(i));
        return z.size()<3?p:z;
    }
    static Point mix(Point a,Point b,float t){return new Point(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t);}
    static void appendContour(Layer layer,List<Point> p,boolean smooth){appendContour(layer,p,smooth,Profile.CLASSIC);}
    static void appendContour(Layer layer,List<Point> p,boolean smooth,Profile profile){
        int n=p.size();if(n<3)return;
        Point[] before=new Point[n],after=new Point[n];
        for(int i=0;i<n;i++){
            Point a=p.get((i+n-1)%n),b=p.get(i),c=p.get((i+1)%n);
            double len1=Math.hypot(a.x-b.x,a.y-b.y),len2=Math.hypot(c.x-b.x,c.y-b.y);
            double dot=len1*len2==0?-1:((b.x-a.x)*(c.x-b.x)+(b.y-a.y)*(c.y-b.y))/(len1*len2);
            // Round gentle bends; preserve sharp corners and very small contours.
            double radius=smooth&&n>=5&&(dot>0.15||(dot>=-0.01&&Math.min(len1,len2)<=2&&Math.max(len1,len2)<=8))?Math.min(1.45,Math.min(len1,len2)*0.34):0;
            if(smooth&&profile==Profile.LOGO){if(dot<0.30)radius=0;else radius=Math.min(radius,0.9);}
            if(smooth&&profile==Profile.PHOTO&&n>=5&&dot>=-0.01&&Math.min(len1,len2)<=3&&Math.max(len1,len2)<=10)
                radius=Math.max(radius,Math.min(1.6,Math.min(len1,len2)*0.42));
            before[i]=radius==0?b:mix(b,a,(float)(radius/len1));
            after[i]=radius==0?b:mix(b,c,(float)(radius/len2));
        }
        layer.commands.add('M',before[0].x,before[0].y);
        for(int i=0;i<n;i++){
            if(i>0)layer.commands.add('L',before[i].x,before[i].y);
            if(before[i]!=after[i])layer.commands.add('Q',p.get(i).x,p.get(i).y,after[i].x,after[i].y);
        }
        layer.commands.add('Z');layer.contours++;
    }
}
