package com.jedesign.vector;

/** Removes spurious JPEG / antialias transition colors only where two
 * coherent color regions explain a locally narrow band as a blend. */
final class FlowTrace {
    static int[] flatten(int[] ids,int[] rgb,int[] pal,int w,int h,int detail){
        final int rad=5;
        int[] out=ids.clone(),counts=new int[pal.length],sx=new int[pal.length],sy=new int[pal.length],seen=new int[121];
        for(int y=rad;y<h-rad;y++)for(int x=rad;x<w-rad;x++){
            int i=y*w+x,c=ids[i];if(c<0)continue;
            if(ids[i-1]==c&&ids[i+1]==c&&ids[i-w]==c&&ids[i+w]==c)continue;
            int n=0;
            for(int dy=-rad;dy<=rad;dy++)for(int dx=-rad;dx<=rad;dx++){
                int v=ids[i+dy*w+dx];if(v<0)continue;
                if(counts[v]++==0)seen[n++]=v;
                sx[v]+=dx;sy[v]+=dy;
            }
            int best=c;double score=Double.MAX_VALUE;
            // Thin intermediate ribbons are not supported as broad local fills.
            if(counts[c]<=28+2*(3-Math.max(0,Math.min(3,detail)))){
                int color=pal[c],cr=VectorEngine.r(color),cg=VectorEngine.g(color),cb=VectorEngine.b(color);
                int pc=rgb[i],pr=VectorEngine.r(pc),pg=VectorEngine.g(pc),pb=VectorEngine.b(pc);
                for(int j=0;j<n;j++){
                    int a=seen[j];if(a==c||counts[a]<13)continue;
                    for(int k=j+1;k<n;k++){
                        int b=seen[k];if(b==c||counts[b]<13||counts[a]+counts[b]<56)continue;
                        // Both region centroids must be on opposing sides.
                        if((long)sx[a]*sx[b]+(long)sy[a]*sy[b]>=0)continue;
                        int ar=VectorEngine.r(pal[a]),ag=VectorEngine.g(pal[a]),ab=VectorEngine.b(pal[a]);
                        int dr=VectorEngine.r(pal[b])-ar,dg=VectorEngine.g(pal[b])-ag,db=VectorEngine.b(pal[b])-ab;
                        int span=dr*dr+dg*dg+db*db;if(span<12000)continue;
                        double t=((cr-ar)*dr+(cg-ag)*dg+(cb-ab)*db)/(double)span;
                        if(t<.045||t>.955)continue;
                        double er=cr-ar-t*dr,eg=cg-ag-t*dg,eb=cb-ab-t*db;
                        double res=er*er+eg*eg+eb*eb;
                        if(res>Math.min(1350,span*.045))continue;
                        double pt=((pr-ar)*dr+(pg-ag)*dg+(pb-ab)*db)/(double)span;
                        double rr=pr-ar-pt*dr,rg=pg-ag-pt*dg,rb=pb-ab-pt*db;
                        if(rr*rr+rg*rg+rb*rb>2600||pt<-.06||pt>1.06)continue;
                        double val=(res+80)/(counts[a]+counts[b]);
                        if(val<score){score=val;best=pt<.5?a:b;}
                    }
                }
            }
            out[i]=best;
            for(int j=0;j<n;j++){int v=seen[j];counts[v]=sx[v]=sy[v]=0;}
        }
        return out;
    }
}
