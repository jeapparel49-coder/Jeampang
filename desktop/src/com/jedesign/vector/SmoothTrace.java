package com.jedesign.vector;
import java.util.*;

/** Fit the same border from both sides in a canonical direction.
 * Multi-color junctions and image edges are fixed; curves are reversible. */
final class SmoothTrace {

    static int[] blend(int[] raw,int[] smooth){
        int[] out=raw.clone();
        for(int i=0;i<out.length;i++){
            int c=raw[i],d=smooth[i];if((c>>>24)!=255)continue;
            out[i]=VectorEngine.rgb((VectorEngine.r(c)+VectorEngine.r(d)+1)/2,(VectorEngine.g(c)+VectorEngine.g(d)+1)/2,(VectorEngine.b(c)+VectorEngine.b(d)+1)/2);
        }
        return out;
    }
    /** Suppress narrow near-tone ribbons and speckles with bounded local
     * color cost; no changes to alpha labels. */
    static int[] clean(int[] ids,int[] rgb,int[] pal,int w,int h,int detail){
        int[] choices=new int[81],votes=new int[81];
        int penalty=new int[]{1800,1500,1250,1050}[detail];
        for(int pass=0;pass<2;pass++){
            int[] out=ids.clone();
            for(int y=4;y<h-4;y++)for(int x=4;x<w-4;x++){
                int i=y*w+x,c=ids[i];if(c<0)continue;
                if(ids[i-1]==c&&ids[i+1]==c&&ids[i-w]==c&&ids[i+w]==c)continue;
                int n=1;choices[0]=c;votes[0]=0;
                for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){
                    int v=ids[i+dy*w+dx];if(v<0)continue;
                    int j=0;while(j<n&&choices[j]!=v)j++;if(j==n){choices[n]=v;votes[n++]=0;}
                    votes[j]+=(5-Math.abs(dx))*(5-Math.abs(dy));
                }
                int best=c,v0=StudioTrace.distance(rgb[i],pal[c]),cost=v0-penalty*votes[0]/40;
                for(int j=1;j<n;j++){
                    if(votes[j]<55)continue;
                    int v=StudioTrace.distance(rgb[i],pal[choices[j]]);
                    if(v-v0>5500)continue;
                    int sc=v-penalty*votes[j]/40;
                    if(sc+100<cost){best=choices[j];cost=sc;}
                }
                out[i]=best;
            }
            ids=out;
        }
        return ids;
    }
    /** Reassign whole small low-contrast components rather than drawing a
     * multitude of little paths. Tiny high contrast points only go when
     * extremely small and unsupported by the original color. */
    static int[] merge(int[] ids,int[] pix,int[] pal,int w,int h,int detail){
        int[] out=ids.clone(),queue=new int[ids.length],counts=new int[pal.length],touched=new int[pal.length];
        boolean[] seen=new boolean[ids.length];int cap=new int[]{260,210,160,120}[detail];
        for(int i=0;i<ids.length;i++){
            int c=ids[i];if(c<0||seen[i])continue;
            int head=0,tail=1,nt=0;queue[0]=i;seen[i]=true;
            while(head<tail){
                int k=queue[head++],x=k%w;
                for(int d=0;d<4;d++){
                    int p=d==0?(x>0?k-1:-1):d==1?(x<w-1?k+1:-1):d==2?k-w:k+w;
                    if(p<0||p>=ids.length)continue;
                    int v=ids[p];if(v==c){if(!seen[p]){queue[tail++]=p;seen[p]=true;}}
                    else if(v>=0&&tail<=cap){if(counts[v]++==0)touched[nt++]=v;}
                }
            }
            if(tail<=cap&&nt>0){
                int maxDist=tail<=4?12000:tail<=18?6200:tail<=50?3700:2300;
                double best=Double.MAX_VALUE;int dst=c;
                for(int j=0;j<nt;j++){
                    int v=touched[j],d=StudioTrace.distance(pal[c],pal[v]);if(d>maxDist)continue;
                    long delta=0;for(int k=0;k<tail;k++)delta+=(long)StudioTrace.distance(pix[queue[k]],pal[v])-StudioTrace.distance(pix[queue[k]],pal[c]);
                    double avg=delta/(double)tail;if(avg>maxDist*.8+500)continue;
                    double score=(Math.max(0,avg)+d*.5+200)/(1+Math.min(20,counts[v])*.35);
                    if(score<best){best=score;dst=v;}
                }
                if(dst!=c)for(int j=0;j<tail;j++)out[queue[j]]=dst;
            }
            for(int j=0;j<nt;j++)counts[touched[j]]=0;
        }
        return out;
    }
    static int cmp(VectorEngine.Point a,VectorEngine.Point b) {
        int c=Float.compare(a.x,b.x);return c==0?Float.compare(a.y,b.y):c;
    }
    static void append(VectorEngine.Layer l,ArrayList<VectorEngine.Point> ring,ArrayList<Integer> joins,int detail){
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
            fitSpan(l,seg,detail);
        }
        l.commands.add('Z');l.contours++;
    }
    static void fitSpan(VectorEngine.Layer target,ArrayList<VectorEngine.Point> points,int detail){
        int n=points.size();boolean reverse=false;
        for(int i=0;i<n/2+1;i++){int c=cmp(points.get(i),points.get(n-1-i));if(c!=0){reverse=c>0;break;}}
        if(reverse)Collections.reverse(points);
        float[] x=new float[n],y=new float[n];double[] len=new double[n];boolean[] corners=new boolean[n];
        int rad=detail>=2?9:11;
        for(int i=0;i<n;i++){
            VectorEngine.Point p=points.get(i);x[i]=p.x;y[i]=p.y;
            if(i==0||i==n-1){corners[i]=true;continue;}
            if(i>=8&&i+8<n){
                VectorEngine.Point a=points.get(i-8),b=points.get(i+8);
                double dx=p.x-a.x,dy=p.y-a.y,ex=b.x-p.x,ey=b.y-p.y,den=Math.hypot(dx,dy)*Math.hypot(ex,ey);
                if(den>28&&(dx*ex+dy*ey)/den<.32){
                    VectorEngine.Point a2=points.get(i-4),b2=points.get(i+4);
                    double ux=p.x-a2.x,uy=p.y-a2.y,vx=b2.x-p.x,vy=b2.y-p.y,d2=Math.hypot(ux,uy)*Math.hypot(vx,vy);
                    if(d2>7&&(ux*vx+uy*vy)/d2<.45)corners[i]=true;
                }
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
            double sx=xx/total,sy=yy/total,dd=Math.hypot(sx-x[i],sy-y[i]),k=Math.min(1,1.65/Math.max(.0001,dd));
            x[i]+=(sx-x[i])*k;y[i]+=(sy-y[i])*k;
        }
        for(int i=1;i<n;i++)len[i]=len[i-1]+Math.hypot(x[i]-x[i-1],y[i]-y[i-1]);
        double tolerance=new double[]{2.3,1.9,1.6,1.35}[detail];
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
