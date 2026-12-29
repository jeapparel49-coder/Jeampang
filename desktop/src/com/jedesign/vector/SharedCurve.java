package com.jedesign.vector;
import java.util.*;

/** Fit the same border from both sides in a canonical direction.
 * Multi-color junctions and image edges are fixed; curves are reversible. */
final class SharedCurve {
    static int cmp(VectorEngine.Point a,VectorEngine.Point b) {
        int c=Float.compare(a.x,b.x);return c==0?Float.compare(a.y,b.y):c;
    }
    static void append(VectorEngine.Layer l,ArrayList<VectorEngine.Point> ring,ArrayList<Integer> joins,int detail){
        append(l,ring,joins,detail,false);
    }
    static void append(VectorEngine.Layer l,ArrayList<VectorEngine.Point> ring,ArrayList<Integer> joins,int detail,boolean studio){
        int n=ring.size();if(n<3)return;
        if(joins.isEmpty()){
            // Choose two deterministic extremal anchors for closed 2-color rings.
            int lo=0,hi=0;
            for(int i=1;i<n;i++){if(cmp(ring.get(i),ring.get(lo))<0)lo=i;if(cmp(ring.get(i),ring.get(hi))>0)hi=i;}
            joins.add(Math.min(lo,hi));if(lo!=hi)joins.add(Math.max(lo,hi));
        }
        int first=joins.get(0);
        l.commands.add('M',ring.get(first).x,ring.get(first).y);
        for(int j=0;j<joins.size();j++){
            int a=joins.get(j),b=j+1==joins.size()?first+n:joins.get(j+1);
            int len=b-a+1;if(len<2)continue;
            ArrayList<VectorEngine.Point> seg=new ArrayList<>(len);for(int i=a;i<=b;i++)seg.add(ring.get(i%n));
            fitSpan(l,seg,detail,studio);
        }
        l.commands.add('Z');l.contours++;
    }
    static void fitSpan(VectorEngine.Layer target,ArrayList<VectorEngine.Point> points,int detail){
        fitSpan(target,points,detail,false);
    }
    static void fitSpan(VectorEngine.Layer target,ArrayList<VectorEngine.Point> points,int detail,boolean studio){
        int n=points.size();boolean reverse=false;
        for(int i=0;i<n/2+1;i++){int c=cmp(points.get(i),points.get(n-1-i));if(c!=0){reverse=c>0;break;}}
        if(reverse)Collections.reverse(points);
        float[] x=new float[n],y=new float[n];double[] len=new double[n];boolean[] corners=new boolean[n];
        int rad=studio?(detail>=2?5:6):(detail>=2?3:4);
        for(int i=0;i<n;i++){
            VectorEngine.Point p=points.get(i);x[i]=p.x;y[i]=p.y;
            if(i==0||i==n-1){corners[i]=true;continue;}
            if(i>=4&&i+4<n){
                VectorEngine.Point a=points.get(i-4),b=points.get(i+4);
                double dx=p.x-a.x,dy=p.y-a.y,ex=b.x-p.x,ey=b.y-p.y,den=Math.hypot(dx,dy)*Math.hypot(ex,ey);
                if(den>7&&(dx*ex+dy*ey)/den<.23)corners[i]=true;
            }
        }
        for(int i=1;i<n-1;i++){
            if(corners[i])continue;
            int r=Math.min(rad,Math.min(i,n-1-i));for(int j=1;j<=r;j++)if(corners[i-j]||corners[i+j]){r=j-1;break;}
            if(r==0)continue;
            double xx=0,yy=0,total=0;
            for(int j=-r;j<=r;j++){
                int wt=r+1-Math.abs(j);VectorEngine.Point p=points.get(i+j);xx+=wt*p.x;yy+=wt*p.y;total+=wt;
            }
            double sx=xx/total,sy=yy/total,dd=Math.hypot(sx-x[i],sy-y[i]),k=Math.min(1,1.0/Math.max(.0001,dd));
            x[i]+=(sx-x[i])*k;y[i]+=(sy-y[i])*k;
        }
        for(int i=1;i<n;i++)len[i]=len[i-1]+Math.hypot(x[i]-x[i-1],y[i]-y[i-1]);
        double tolerance=(studio?new double[]{1.7,1.4,1.12,.95}:new double[]{1.15,.95,.75,.60})[detail];
        // On a one-pixel-wide stroke both shared edges can be within 0.5
        // pixels of the same chord. Detect coherent shallow bowing rather
        // than accepting a collapsed line for both sides.
        double dx=x[n-1]-x[0],dy=y[n-1]-y[0],chord=Math.hypot(dx,dy);
        if(n>=5&&chord>2){
            double sum=0,abs=0,max=0;
            for(int i=1;i<n-1;i++){double d=(dx*(y[i]-y[0])-dy*(x[i]-x[0]))/chord;sum+=d;abs+=Math.abs(d);max=Math.max(max,Math.abs(d));}
            if(max<1.25&&Math.abs(sum)/(n-2)>.22&&Math.abs(sum)>.7*abs)tolerance=Math.min(tolerance,.27);
        }
        VectorEngine.Layer temp=new VectorEngine.Layer(0);
        int at=0;
        for(int i=1;i<n;i++)if(corners[i]||i-at>=384){PrecisionCurve.fit(temp,x,y,len,at,i,tolerance,0);at=i;}
        var cmds=temp.commands;
        if(!reverse){for(int j=0;j<cmds.size();j++){char t=cmds.type(j);if(t=='Q')target.commands.add(t,cmds.value(j,0),cmds.value(j,1),cmds.value(j,2),cmds.value(j,3));else target.commands.add('L',cmds.value(j,0),cmds.value(j,1));}}
        else for(int j=cmds.size()-1;j>=0;j--){
            float endX=j==0?x[0]:cmds.value(j-1,cmds.type(j-1)=='Q'?2:0),endY=j==0?y[0]:cmds.value(j-1,cmds.type(j-1)=='Q'?3:1);
            if(cmds.type(j)=='Q')target.commands.add('Q',cmds.value(j,0),cmds.value(j,1),endX,endY);else target.commands.add('L',endX,endY);
        }
    }
}
