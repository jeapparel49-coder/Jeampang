package com.jedesign.vector;

import java.util.*;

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
    static final class Layer {
        int color;
        boolean visible=true;
        final ArrayList<Command> commands=new ArrayList<>();
        int contours;
        Layer(int c){color=c;}
    }
    static final class Result {
        final int width,height;
        final ArrayList<Layer> layers=new ArrayList<>();
        Result(int w,int h){width=w;height=h;}
        int contourCount(){int n=0;for(Layer l:layers)if(l.visible)n+=l.contours;return n;}
        String svg(double mm) {
            StringBuilder s=new StringBuilder();
            s.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.1\" width=\"")
                .append(fmt((float)mm)).append("mm\" height=\"").append(fmt((float)(mm*height/width)))
                .append("mm\" viewBox=\"0 0 ").append(width).append(' ').append(height).append("\">\n");
            int i=0;
            for(Layer l:layers){
                if(!l.visible||l.commands.isEmpty())continue;
                s.append("<path id=\"warna-").append(++i).append("\" fill=\"").append(hex(l.color))
                    .append("\" fill-rule=\"evenodd\" d=\"");
                for(Command c:l.commands){
                    s.append(c.type);
                    for(float p:c.p)s.append(fmt(p)).append(' ');
                }
                s.append("\"/>\n");
            }
            return s.append("</svg>\n").toString();
        }
    }
    static String hex(int c){return String.format(Locale.US,"#%06X",c&0xffffff);}
    static String fmt(float x){
        long n=Math.round(x*100.0); if(n==0)return "0";
        boolean neg=n<0; n=Math.abs(n);
        long frac=n%100;
        return (neg?"-":"")+(n/100)+(frac==0?"":frac%10==0?"."+(frac/10):"."+(frac<10?"0":"")+frac);
    }
    static int rgb(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
    static int r(int c){return (c>>>16)&255;} static int g(int c){return(c>>>8)&255;} static int b(int c){return c&255;}
    static int dist(int a,int c){int x=r(a)-r(c),y=g(a)-g(c),z=b(a)-b(c);return x*x+y*y+z*z;}
    static int nearest(int c,int[] p){int k=0,best=Integer.MAX_VALUE;for(int i=0;i<p.length;i++){int d=dist(c,p[i]);if(d<best){k=i;best=d;}}return k;}
    static int[] palette(int[] pix,int count) {
        int[] hist=new int[4096]; long[] rr=new long[4096],gg=new long[4096],bb=new long[4096];
        for(int c:pix)if((c>>>24)>=32){int k=((r(c)>>4)<<8)|((g(c)>>4)<<4)|(b(c)>>4);hist[k]++;rr[k]+=r(c);gg[k]+=g(c);bb[k]+=b(c);}
        ArrayList<Integer> keys=new ArrayList<>();int[] cols=new int[4096]; int first=0;
        for(int k=0;k<4096;k++)if(hist[k]>0){keys.add(k);cols[k]=rgb((int)(rr[k]/hist[k]),(int)(gg[k]/hist[k]),(int)(bb[k]/hist[k]));if(hist[k]>hist[first])first=k;}
        if(keys.isEmpty())return new int[0];
        int[] p=new int[Math.min(count,keys.size())];p[0]=cols[first];
        for(int i=1;i<p.length;i++){
            double best=-1;int sel=first;
            for(int k:keys){int d=Integer.MAX_VALUE;for(int j=0;j<i;j++)d=Math.min(d,dist(cols[k],p[j]));double score=d*Math.sqrt(hist[k]);if(score>best){best=score;sel=k;}}
            p[i]=cols[sel];
        }
        for(int pass=0;pass<7;pass++){
            long[] a=new long[p.length],d=new long[p.length],e=new long[p.length],n=new long[p.length];
            for(int k:keys){int i=nearest(cols[k],p);n[i]+=hist[k];a[i]+=rr[k];d[i]+=gg[k];e[i]+=bb[k];}
            for(int i=0;i<p.length;i++)if(n[i]>0)p[i]=rgb((int)(a[i]/n[i]),(int)(d[i]/n[i]),(int)(e[i]/n[i]));
        }
        return p;
    }
    static Result trace(int[] pix,int w,int h,int colors,int detail,boolean mono){
        if(w<1||h<1||pix.length!=w*h)throw new IllegalArgumentException("Ukuran gambar tidak valid");
        Result out=new Result(w,h);
        int[] pal=mono?new int[]{0xff000000,0xffffffff}:palette(pix,colors);
        if(pal.length==0)return out;
        int[] ids=new int[pix.length];
        for(int i=0;i<ids.length;i++){
            int c=pix[i];ids[i]=(c>>>24)<32?-1:mono?((299*r(c)+587*g(c)+114*b(c)<128000)?0:1):nearest(c,pal);
        }
        // Reduce isolated color noise only at lower detail; keep transparency unchanged.
        if(detail<2 && w>2&&h>2){
            int[] copy=ids.clone(); int[] votes=new int[pal.length];
            for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
                int k=y*w+x,cur=ids[k];if(cur<0)continue;
                Arrays.fill(votes,0);
                for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){int v=ids[k+j*w+i];if(v>=0)votes[v]++;}
                for(int c=0;c<pal.length;c++)if(votes[c]>=6&&votes[cur]<=2){copy[k]=c;break;}
            }
            ids=copy;
        }
        byte[] edges=new byte[ids.length];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int k=y*w+x,c=ids[k];if(c<0)continue;int f=0;
            if(y==0||ids[k-w]!=c)f|=1;
            if(x==w-1||ids[k+1]!=c)f|=2;
            if(y==h-1||ids[k+w]!=c)f|=4;
            if(x==0||ids[k-1]!=c)f|=8;
            edges[k]=(byte)f;
        }
        Layer[] layers=new Layer[pal.length];for(int i=0;i<pal.length;i++)layers[i]=new Layer(pal[i]);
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
                List<Point> poly=simplifyClosed(points,detail==0?1.1:detail==1?0.65:detail==2?0.35:0.0);
                int prev=layers[c].commands.size();
                appendContour(layers[c],poly,detail>0&&detail<3);
                commandCount+=layers[c].commands.size()-prev;
                if(++contourCount>40000||commandCount>300000)throw new IllegalArgumentException("Gambar terlalu rumit. Kurangi detail atau jumlah warna.");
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
    static void appendContour(Layer layer,List<Point> p,boolean smooth){
        int n=p.size();if(n<3)return;
        Point[] before=new Point[n],after=new Point[n];
        for(int i=0;i<n;i++){
            Point a=p.get((i+n-1)%n),b=p.get(i),c=p.get((i+1)%n);
            double len1=Math.hypot(a.x-b.x,a.y-b.y),len2=Math.hypot(c.x-b.x,c.y-b.y);
            double dot=len1*len2==0?-1:((b.x-a.x)*(c.x-b.x)+(b.y-a.y)*(c.y-b.y))/(len1*len2);
            // Round gentle bends; preserve sharp corners and very small contours.
            double radius=smooth&&n>=5&&(dot>0.15||(dot>=-0.01&&Math.min(len1,len2)<=2&&Math.max(len1,len2)<=8))?Math.min(1.0,Math.min(len1,len2)*0.25):0;
            before[i]=radius==0?b:mix(b,a,(float)(radius/len1));
            after[i]=radius==0?b:mix(b,c,(float)(radius/len2));
        }
        layer.commands.add(new Command('M',before[0].x,before[0].y));
        for(int i=0;i<n;i++){
            if(i>0)layer.commands.add(new Command('L',before[i].x,before[i].y));
            if(before[i]!=after[i])layer.commands.add(new Command('Q',p.get(i).x,p.get(i).y,after[i].x,after[i].y));
        }
        layer.commands.add(new Command('Z'));layer.contours++;
    }
}
