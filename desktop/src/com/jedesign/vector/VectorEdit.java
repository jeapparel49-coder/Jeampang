package com.jedesign.vector;

import java.util.*;

/** Geometry editing with immutable-by-convention path storage and lightweight style copies. */
final class VectorEdit {
    static VectorEngine.Layer copy(VectorEngine.Layer l){return style(l,l.commands,l.contours);}
    static VectorEngine.Layer style(VectorEngine.Layer l,VectorEngine.Commands commands,int n){
        VectorEngine.Layer q=new VectorEngine.Layer(l.color,commands);
        q.contours=n;q.visible=l.visible;q.gradient=l.gradient;q.gradientColor=l.gradientColor;q.gradientVertical=l.gradientVertical;q.textSpec=l.textSpec;q.alpha=l.alpha;q.outline=l.outline;q.outlineColor=l.outlineColor;q.seamStroke=l.seamStroke;
        q.a=l.a;q.b=l.b;q.c=l.c;q.d=l.d;q.tx=l.tx;q.ty=l.ty;
        return q;
    }
    static float x(VectorEngine.Layer l,float x,float y){return l.a*x+l.c*y+l.tx;}
    static float y(VectorEngine.Layer l,float x,float y){return l.b*x+l.d*y+l.ty;}
    static VectorEngine.Layer move(VectorEngine.Layer l,float dx,float dy){
        VectorEngine.Layer q=copy(l);q.tx+=dx;q.ty+=dy;return q;
    }
    static VectorEngine.Layer transform(VectorEngine.Layer l,float sx,float sy,float degrees,float px,float py){
        double angle=Math.toRadians(degrees);float a=(float)Math.cos(angle)*sx,b=(float)Math.sin(angle)*sx,c=-(float)Math.sin(angle)*sy,d=(float)Math.cos(angle)*sy;
        VectorEngine.Layer q=copy(l);q.a=a*l.a+c*l.b;q.b=b*l.a+d*l.b;q.c=a*l.c+c*l.d;q.d=b*l.c+d*l.d;
        q.tx=px+a*(l.tx-px)+c*(l.ty-py);q.ty=py+b*(l.tx-px)+d*(l.ty-py);
        return q;
    }
    static float[] local(VectorEngine.Layer l,float x,float y){
        float det=l.a*l.d-l.b*l.c;if(Math.abs(det)<1e-10f)return null;
        x-=l.tx;y-=l.ty;return new float[]{(l.d*x-l.c*y)/det,(-l.b*x+l.a*y)/det};
    }
    static final class Box {
        float left=Float.POSITIVE_INFINITY,top=Float.POSITIVE_INFINITY,right=Float.NEGATIVE_INFINITY,bottom=Float.NEGATIVE_INFINITY;
        void add(float x,float y){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x);bottom=Math.max(bottom,y);}
        boolean contains(float x,float y){return x>=left&&x<=right&&y>=top&&y<=bottom;}
        boolean contains(Box q){return q.left>=left-0.001f&&q.top>=top-0.001f&&q.right<=right+0.001f&&q.bottom<=bottom+0.001f;}
        float area(){return Math.max(0,right-left)*Math.max(0,bottom-top);}
        float cx(){return (left+right)*0.5f;}float cy(){return (top+bottom)*0.5f;}
    }
    static Box bounds(VectorEngine.Layer l){
        Box box=new Box();
        for(int i=0;i<l.commands.size();i++){char t=l.commands.type(i);int n=t=='Q'?4:t=='Z'?0:2;for(int j=0;j<n;j+=2){float a=l.commands.value(i,j),b=l.commands.value(i,j+1);box.add(x(l,a,b),y(l,a,b));}}
        return box;
    }
    static final class Ring {
        final int start,end;final Box box;
        Ring(int s,int e,Box b){start=s;end=e;box=b;}
    }
    private static final WeakHashMap<VectorEngine.Commands,ArrayList<Ring>> ringCache=new WeakHashMap<>();
    static synchronized ArrayList<Ring> rings(VectorEngine.Commands commands){
        ArrayList<Ring> cached=ringCache.get(commands);if(cached!=null)return cached;
        ArrayList<Ring> out=new ArrayList<>();int start=0;Box b=new Box();
        for(int i=0;i<commands.size();i++){
            char t=commands.type(i);if(t=='M'){start=i;b=new Box();}
            if(t=='Z'){out.add(new Ring(start,i+1,b));continue;}
            b.add(commands.value(i,0),commands.value(i,1));if(t=='Q')b.add(commands.value(i,2),commands.value(i,3));
        }
        ringCache.put(commands,out);return out;
    }
    private static boolean crossing(double ax,double ay,double bx,double by,double px,double py){
        return (ay>py)!=(by>py)&&px<(bx-ax)*(py-ay)/(by-ay)+ax;
    }
    private static double quad(double a,double b,double c,double t){double u=1-t;return u*u*a+2*u*t*b+t*t*c;}
    /** Exact monotonic quadratic y intersections, including the two sides of an extremum. */
    private static boolean quadCross(double ax,double ay,double bx,double by,double cx,double cy,double px,double py){
        double denom=ay-2*by+cy,t=denom==0?-1:(ay-by)/denom;
        if(t>0&&t<1)return interval(ax,ay,bx,by,cx,cy,px,py,0,t)^interval(ax,ay,bx,by,cx,cy,px,py,t,1);
        return interval(ax,ay,bx,by,cx,cy,px,py,0,1);
    }
    private static boolean interval(double ax,double ay,double bx,double by,double cx,double cy,double px,double py,double lo,double hi){
        double yl=quad(ay,by,cy,lo),yh=quad(ay,by,cy,hi);
        if((yl>py)==(yh>py))return false;
        boolean increasing=yh>yl;
        for(int i=0;i<28;i++){double m=(lo+hi)*0.5,ym=quad(ay,by,cy,m);if((ym<py)==increasing)lo=m;else hi=m;}
        return px<quad(ax,bx,cx,(lo+hi)*0.5);
    }
    static boolean inside(VectorEngine.Commands c,Ring r,float x,float y){
        if(!r.box.contains(x,y))return false;
        double sx=c.value(r.start,0),sy=c.value(r.start,1),ax=sx,ay=sy;boolean in=false;
        for(int i=r.start+1;i<r.end;i++){
            char t=c.type(i);
            if(t=='Z'){in^=crossing(ax,ay,sx,sy,x,y);continue;}
            if(t=='Q'){double bx=c.value(i,0),by=c.value(i,1),cx=c.value(i,2),cy=c.value(i,3);in^=quadCross(ax,ay,bx,by,cx,cy,x,y);ax=cx;ay=cy;}
            else if(t=='L'){double bx=c.value(i,0),by=c.value(i,1);in^=crossing(ax,ay,bx,by,x,y);ax=bx;ay=by;}
        }
        return in;
    }
    static boolean hit(VectorEngine.Layer l,float worldX,float worldY){
        if(!l.visible||l.alpha==0)return false;float[] p=local(l,worldX,worldY);if(p==null)return false;
        boolean in=false;for(Ring ring:rings(l.commands))if(inside(l.commands,ring,p[0],p[1]))in=!in;return in;
    }
    private static void append(VectorEngine.Commands dst,VectorEngine.Commands src,Ring r){
        for(int i=r.start;i<r.end;i++){char t=src.type(i);if(t=='Z')dst.add(t);else if(t=='Q')dst.add(t,src.value(i,0),src.value(i,1),src.value(i,2),src.value(i,3));else dst.add(t,src.value(i,0),src.value(i,1));}
    }
    /** Isolate clicked connected contour with enclosed rings (holes and nested islands). */
    static VectorEngine.Layer[] split(VectorEngine.Layer l,float worldX,float worldY){
        if(l.contours<2)return null;float[] p=local(l,worldX,worldY);if(p==null)return null;
        ArrayList<Ring> rings=rings(l.commands);Ring chosen=null;int n=0;
        for(Ring r:rings)if(inside(l.commands,r,p[0],p[1])){n++;if(chosen==null||r.box.area()<chosen.box.area())chosen=r;}
        if((n&1)==0||chosen==null)return null;
        VectorEngine.Commands rest=new VectorEngine.Commands(),picked=new VectorEngine.Commands();int a=0,b=0;
        for(Ring r:rings){
            boolean include=r==chosen;
            if(!include&&chosen.box.contains(r.box)){
                float rx=l.commands.value(r.start,0),ry=l.commands.value(r.start,1);
                include=inside(l.commands,chosen,rx,ry);
            }
            if(include){append(picked,l.commands,r);a++;}else{append(rest,l.commands,r);b++;}
        }
        if(a==0||b==0)return null;
        VectorEngine.Layer r=style(l,rest,b),p2=style(l,picked,a);r.textSpec=null;p2.textSpec=null;return new VectorEngine.Layer[]{r,p2};
    }
    static VectorEngine.Layer shape(String kind,int color,float cx,float cy,float w,float h){
        VectorEngine.Layer l=new VectorEngine.Layer(color);
        if(kind.equals("ellipse")){
            int n=8;double step=2*Math.PI/n;float rx=w/2,ry=h/2;
            l.commands.add('M',cx+rx,cy);
            for(int i=0;i<n;i++){
                double a=step*i,b=a+step,m=(a+b)/2,sec=1/Math.cos(step/2);
                l.commands.add('Q',cx+rx*(float)(Math.cos(m)*sec),cy+ry*(float)(Math.sin(m)*sec),cx+rx*(float)Math.cos(b),cy+ry*(float)Math.sin(b));
            }
            l.commands.add('Z');l.contours=1;
        }else{
            if(kind.equals("line"))h=Math.max(1,h*.06f);
            VectorEngine.appendContour(l,Arrays.asList(new VectorEngine.Point(cx-w/2,cy-h/2),new VectorEngine.Point(cx+w/2,cy-h/2),new VectorEngine.Point(cx+w/2,cy+h/2),new VectorEngine.Point(cx-w/2,cy+h/2)),false);
        }
        return l;
    }
}
