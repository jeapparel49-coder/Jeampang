package com.jedesign.vector;

import java.util.*;

/** Fits lines and quadratic Beziers to the sampled contour, not individual
 * pixel stairs. Small and thin contours keep their original topology. */
final class PrecisionCurve {
    // Remove intermediate anti-alias bands only when two contrasting,
    // well-supported neighboring colors explain the pixel as a mixture.
    // This yields cleaner flat lettering without a global color threshold.
    static int[] flattenEdges(int[] ids,int w,int h,int[] palette){
        int pale=-1;int brightness=0;
        for(int i=0;i<palette.length;i++){int c=palette[i],r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c);
            int mn=Math.min(r,Math.min(g,b)),mx=Math.max(r,Math.max(g,b));
            if(mn>=218&&mx-mn<=24&&r+g+b>brightness){pale=i;brightness=r+g+b;}
        }
        int[] out=ids.clone(),count=new int[palette.length],sx=new int[palette.length],sy=new int[palette.length],seen=new int[25];
        for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
            int pos=y*w+x,cur=ids[pos];
            if(cur<0||(ids[pos-1]==cur&&ids[pos+1]==cur&&ids[pos-w]==cur&&ids[pos+w]==cur))continue;
            int n=0;
            for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){
                int k=ids[pos+dy*w+dx];if(k<0)continue;
                if(count[k]++==0)seen[n++]=k;
                sx[k]+=dx;sy[k]+=dy;
            }
            int c=palette[cur],best=cur;double score=Double.MAX_VALUE;
            if(count[cur]<=9)for(int i=0;i<n;i++){
                int a=seen[i],ca=palette[a];if(a==cur||count[a]<4)continue;
                for(int j=i+1;j<n;j++){
                    int b=seen[j],cb=palette[b];if(b==cur||count[b]<4||count[a]+count[b]<11)continue;
                    // Candidate regions lie on opposite sides of the
                    // transition; don't flatten an isolated colored detail.
                    if(sx[a]*sx[b]+sy[a]*sy[b]>=0)continue;
                    int dr=VectorEngine.r(cb)-VectorEngine.r(ca),dg=VectorEngine.g(cb)-VectorEngine.g(ca),db=VectorEngine.b(cb)-VectorEngine.b(ca);
                    int span=dr*dr+dg*dg+db*db;if(span<11000)continue;
                    int cr=VectorEngine.r(c)-VectorEngine.r(ca),cg=VectorEngine.g(c)-VectorEngine.g(ca),cz=VectorEngine.b(c)-VectorEngine.b(ca);
                    double t=(cr*dr+cg*dg+cz*db)/(double)span;
                    if(t<.025||t>.975)continue;
                    double er=cr-t*dr,eg=cg-t*dg,eb=cz-t*db,res=er*er+eg*eg+eb*eb;
                    if(res>1100||res>span*.055)continue;
                    double value=(res+50)/(count[a]+count[b]);
                    if(value<score){score=value;best=t<.5?a:b;}
                }
            }
            // Light neutral rim colors often come from anti-aliasing white
            // letters. Only consolidate where the local white region dominates.
            // The precision mode intentionally favors solid inks over subtle
            // highlights; leave gradients to Photo HD.
            if(best==cur&&pale>=0&&cur!=pale&&count[pale]>=5&&count[cur]<=7){
                int rr=VectorEngine.r(c),gg=VectorEngine.g(c),bb=VectorEngine.b(c);
                int lo=Math.min(rr,Math.min(gg,bb)),hi=Math.max(rr,Math.max(gg,bb));
                if(lo>=185&&hi-lo<=65)best=pale;
            }
            out[pos]=best;
            for(int i=0;i<n;i++){int k=seen[i];count[k]=sx[k]=sy[k]=0;}
        }
        return out;
    }
    static boolean append(VectorEngine.Layer layer,List<VectorEngine.Point> corners,int detail,double area){
        if(corners.size()<5||area<12)return false;
        int n=corners.size(),perimeter=0;
        for(int i=0;i<n;i++){
            VectorEngine.Point a=corners.get(i),b=corners.get((i+1)%n);
            perimeter+=Math.round(Math.abs(a.x-b.x)+Math.abs(a.y-b.y));
        }
        if(perimeter<20||perimeter>180000||area/perimeter<.85)return false;
        float[] x=new float[perimeter],y=new float[perimeter];
        boolean[] corner=new boolean[perimeter];
        int pos=0;
        for(int i=0;i<n;i++){
            VectorEngine.Point a=corners.get(i),b=corners.get((i+1)%n),p=corners.get((i+n-1)%n);
            int len=Math.round(Math.abs(a.x-b.x)+Math.abs(a.y-b.y)),prev=Math.round(Math.abs(p.x-a.x)+Math.abs(p.y-a.y));
            // Preserve deliberate right angles between long, straight runs.
            if(len>=4&&prev>=4)corner[pos]=true;
            for(int j=0;j<len;j++){
                x[pos]=a.x+(b.x-a.x)*j/len;y[pos]=a.y+(b.y-a.y)*j/len;pos++;
            }
        }
        if(pos!=perimeter)return false;
        // On aliased sloping strokes the real boundary lies between the
        // stair vertices. Symmetric 7-point filtering reduces 1px oscillation.
        // Never blur across a locked corner. The same shared edge receives
        // the same filter from either direction.
        int[] weights={1,2,3,4,3,2,1};
        float[] sx=x.clone(),sy=y.clone();
        for(int i=0;i<perimeter;i++){
            if(corner[i])continue;
            boolean near=false;
            for(int j=-3;j<=3;j++)if(corner[(i+j+perimeter)%perimeter]){near=true;break;}
            if(near)continue;
            float xx=0,yy=0;
            for(int j=-3;j<=3;j++){int k=(i+j+perimeter)%perimeter;xx+=weights[j+3]*x[k];yy+=weights[j+3]*y[k];}
            sx[i]=xx/16;sy[i]=yy/16;
        }
        // Choose an exact corner when available; otherwise choose an extremum.
        int start=0;
        for(int i=1;i<perimeter;i++)if((corner[i]&&!corner[start])||(corner[i]==corner[start]&&(sx[i]<sx[start]||(sx[i]==sx[start]&&sy[i]<sy[start]))))start=i;
        // Linearized closed contour, with arc-length cumulative parameter.
        float[] px=new float[perimeter+1],py=new float[perimeter+1];
        double[] length=new double[perimeter+1];
        TreeSet<Integer> anchors=new TreeSet<>();
        anchors.add(0);anchors.add(perimeter);
        for(int i=0;i<=perimeter;i++){
            int j=(i+start)%perimeter;px[i]=sx[j];py[i]=sy[j];
            if(corner[j])anchors.add(i);
            if(i>0)length[i]=length[i-1]+Math.hypot(px[i]-px[i-1],py[i]-py[i-1]);
        }
        // Closed rings need separate spans, even with no distinct corners.
        anchors.add(perimeter/2);
        // Cap the fitting work for extremely long paths.
        for(int i=512;i<perimeter;i+=512)anchors.add(i);
        double tolerance=new double[]{.76,.58,.42,.33}[detail];
        layer.commands.add('M',px[0],py[0]);
        int at=0;for(int end:anchors){if(end>at){fit(layer,px,py,length,at,end,tolerance,0);at=end;}}
        layer.commands.add('Z');layer.contours++;
        return true;
    }
    /** Fit a closed contour sampled at fractional pixel positions. The mask
     * already has subpixel interpolation, so avoid the grid-stair filter. */
    static void appendSampled(VectorEngine.Layer layer,List<VectorEngine.Point> p){appendSampled(layer,p,.29);}
    static void appendSampled(VectorEngine.Layer layer,List<VectorEngine.Point> p,double tolerance){
        int n=p.size(),start=0;
        if(n<3)return;
        if(n<=8){VectorEngine.appendContour(layer,p,false);return;}
        for(int i=1;i<n;i++)if(p.get(i).x<p.get(start).x||(p.get(i).x==p.get(start).x&&p.get(i).y<p.get(start).y))start=i;
        float[] x=new float[n+1],y=new float[n+1];double[] length=new double[n+1];
        TreeSet<Integer> anchors=new TreeSet<>();
        anchors.add(0);anchors.add(n);anchors.add(n/2);
        for(int i=0;i<=n;i++){
            VectorEngine.Point a=p.get((start+i)%n);x[i]=a.x;y[i]=a.y;
            if(i>0)length[i]=length[i-1]+Math.hypot(x[i]-x[i-1],y[i]-y[i-1]);
            if(i>0&&i<n&&i%384==0)anchors.add(i);
        }
        // Keep genuine corners supported by several pixels on either side.
        for(int i=1;i<n;i++){
            int a=(i+n-3)%n,b=(i+3)%n;
            double dx=x[i]-x[a],dy=y[i]-y[a],ex=x[b]-x[i],ey=y[b]-y[i];
            double den=Math.hypot(dx,dy)*Math.hypot(ex,ey);
            if(den>3&&((dx*ex+dy*ey)/den)<.12)anchors.add(i);
        }
        layer.commands.add('M',x[0],y[0]);int at=0;
        for(int end:anchors)if(end>at){fit(layer,x,y,length,at,end,tolerance,0);at=end;}
        layer.commands.add('Z');layer.contours++;
    }
    private static void fit(VectorEngine.Layer layer,float[] x,float[] y,double[] length,int lo,int hi,double tolerance,int depth){
        double ax=x[lo],ay=y[lo],bx=x[hi],by=y[hi],dx=bx-ax,dy=by-ay;
        double chord2=dx*dx+dy*dy,span=length[hi]-length[lo],maxLine=0;
        double tol2=tolerance*tolerance;
        for(int i=lo+1;i<hi;i++){
            double v=chord2>0?Math.max(0,Math.min(1,((x[i]-ax)*dx+(y[i]-ay)*dy)/chord2)):0;
            double ex=x[i]-(ax+v*dx),ey=y[i]-(ay+v*dy);
            maxLine=Math.max(maxLine,ex*ex+ey*ey);
        }
        if(hi-lo<=1||maxLine<=tol2||span<.001){
            layer.commands.add('L',x[hi],y[hi]);return;
        }
        if(depth>=18){for(int i=lo+1;i<=hi;i++)layer.commands.add('L',x[i],y[i]);return;}
        double den=0,cx=0,cy=0;
        for(int i=lo+1;i<hi;i++){
            double t=(length[i]-length[lo])/span,u=1-t,k=2*u*t;
            den+=k*k;cx+=k*(x[i]-u*u*ax-t*t*bx);cy+=k*(y[i]-u*u*ay-t*t*by);
        }
        if(den<1e-9){layer.commands.add('L',x[hi],y[hi]);return;}
        cx/=den;cy/=den;
        double worst=0;int split=(lo+hi)/2;
        for(int i=lo+1;i<hi;i++){
            double t=(length[i]-length[lo])/span,u=1-t,k=2*u*t;
            double ex=x[i]-(u*u*ax+k*cx+t*t*bx),ey=y[i]-(u*u*ay+k*cy+t*t*by);
            double e=ex*ex+ey*ey;
            if(e>worst){worst=e;split=i;}
        }
        if(worst<=tol2&&Math.hypot(cx-ax,cy-ay)<=span*1.5&&Math.hypot(cx-bx,cy-by)<=span*1.5){
            layer.commands.add('Q',(float)cx,(float)cy,x[hi],y[hi]);return;
        }
        int min=Math.max(1,(hi-lo)/10);
        split=Math.max(lo+min,Math.min(hi-min,split));
        fit(layer,x,y,length,lo,split,tolerance,depth+1);
        fit(layer,x,y,length,split,hi,tolerance,depth+1);
    }
}
