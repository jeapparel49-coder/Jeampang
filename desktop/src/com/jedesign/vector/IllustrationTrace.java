package com.jedesign.vector;

import java.util.*;

/** Multicolor illustration tracing: spatially regularized color regions and
 * shared subpixel boundaries. No embedded raster image or network service. */
final class IllustrationTrace {
    static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
    static int[] smooth(int[] source,int w,int h){
        int[] dst=source.clone();
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int i=y*w+x,c=source[i];if((c>>>24)<245)continue;
            int r=VectorEngine.r(c)*4,g=VectorEngine.g(c)*4,b=VectorEngine.b(c)*4,n=4;
            for(int yy=-1;yy<=1;yy++)for(int xx=-1;xx<=1;xx++){
                if(xx==0&&yy==0)continue;int p=source[i+yy*w+xx];if((p>>>24)<245||VectorEngine.dist(c,p)>1100)continue;
                r+=VectorEngine.r(p);g+=VectorEngine.g(p);b+=VectorEngine.b(p);n++;
            }
            dst[i]=VectorEngine.rgb((r+n/2)/n,(g+n/2)/n,(b+n/2)/n);
        }return dst;
    }
    // Spatial energy discourages one-pixel shade islands while keeping strong
    // contrast lines. Candidates are limited to labels already nearby.
    static int[] regularize(int[] input,int[] pixels,int w,int h,int[] palette,int detail){
        int[] ids=input,choices=new int[9],votes=new int[9];
        int penalty=new int[]{650,460,300,210}[detail];
        for(int pass=0;pass<2;pass++){
            int[] out=ids.clone();
            for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
                int k=y*w+x,cur=ids[k];if(cur<0)continue;
                if(ids[k-1]==cur&&ids[k+1]==cur&&ids[k-w]==cur&&ids[k+w]==cur)continue;
                int n=1;choices[0]=cur;votes[0]=0;
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                    if(dx==0&&dy==0)continue;int v=ids[k+dy*w+dx];if(v<0)continue;
                    int p=0;while(p<n&&choices[p]!=v)p++;if(p==n){choices[n]=v;votes[n++]=0;}
                    votes[p]+=dx==0||dy==0?2:1;
                }
                int best=cur,bestCost=VectorEngine.dist(pixels[k],palette[cur])-penalty*votes[0];
                for(int p=1;p<n;p++){
                    int v=choices[p];if(votes[p]<3||VectorEngine.dist(palette[cur],palette[v])>7200)continue;
                    int cost=VectorEngine.dist(pixels[k],palette[v])-penalty*votes[p];
                    if(cost+80<bestCost){best=v;bestCost=cost;}
                }out[k]=best;
            }
            ids=out;
        }return ids;
    }
    static VectorEngine.Result trace(int[] pixels,int w,int h,int colors,int detail){
        int[] filtered=smooth(pixels,w,h);
        VectorEngine.Quantized q=VectorEngine.quantize(filtered,colors,VectorEngine.Profile.PHOTO);
        VectorEngine.Result out=new VectorEngine.Result(w,h);
        int[] pal=q.palette;if(pal.length==0)return out;
        int[] ids=new int[pixels.length];
        for(int i=0;i<ids.length;i++)ids[i]=(pixels[i]>>>24)<32?-1:q.lookup[VectorEngine.bin(filtered[i])];
        if(pal.length>2){
            ids=regularize(ids,filtered,w,h,pal,detail);
            ids=VectorEngine.mergeTiny(ids,w,h,pal,detail,0,VectorEngine.Profile.ILLUSTRATION);
        }
        int gw=w+2,gh=h+2,cw=w+1,ch=h+1;
        int[] grid=new int[gw*gh];Arrays.fill(grid,-1);
        int[] rgb=new int[gw*gh];
        for(int y=0;y<h;y++){System.arraycopy(ids,y*w,grid,(y+1)*gw+1,w);System.arraycopy(pixels,y*w,rgb,(y+1)*gw+1,w);}
        int[] seen=new int[cw*ch];
        VectorEngine.Layer[] layers=new VectorEngine.Layer[pal.length];
        // Slight seam overlap hides multi-color junction gaps without the
        // old 1-pixel stroke overpainting fine detail.
        for(int i=0;i<pal.length;i++){layers[i]=new VectorEngine.Layer(pal[i]);layers[i].seamStroke=.40f;}
        int total=0,contours=0;
        for(int y=0;y<ch;y++)for(int x=0;x<cw;x++){
            int at=y*gw+x,cell=y*cw+x;
            for(int slot=0;slot<4;slot++){
                int c=grid[at+offset(slot,gw)];if(c<0)continue;
                int flags=flags(grid,at,gw,c);if(flags==15||Integer.numberOfTrailingZeros(flags)!=slot)continue;
                for(int entry=0;entry<4;entry++){
                    if(!crosses(flags,entry)||(seen[cell]&(1<<(4*slot+entry)))!=0)continue;
                    ArrayList<VectorEngine.Point> ring=new ArrayList<>();int xx=x,yy=y,e=entry;
                    do{
                        int k=yy*gw+xx,ci=yy*cw+xx,f=flags(grid,k,gw,c),s=Integer.numberOfTrailingZeros(f);
                        int exit=ColorTrace.pair(f,e,center(grid,rgb,k,gw,pal,c,f));
                        if(exit<0||s>3||(seen[ci]&(1<<(4*s+e)))!=0)throw new IllegalStateException("Kontur ilustrasi tidak tertutup.");
                        seen[ci]|=(1<<(4*s+e))|(1<<(4*s+exit));
                        ring.add(point(grid,rgb,gw,xx,yy,e,pal,w,h));
                        if(junction(grid,k,gw)){
                            ring.add(new VectorEngine.Point(Math.max(0,Math.min(w,xx)),Math.max(0,Math.min(h,yy))));
                        }
                        xx+=DX[exit];yy+=DY[exit];e=(exit+2)&3;
                        if(xx<0||yy<0||xx>=cw||yy>=ch||ring.size()>500000)throw new IllegalArgumentException("Gambar terlalu rumit. Kurangi detail atau jumlah warna.");
                    }while(xx!=x||yy!=y||e!=entry);
                    if(ring.size()<3)continue;
                    double area=0;for(int i=0;i<ring.size();i++){var a=ring.get(i);var b=ring.get((i+1)%ring.size());area+=(double)a.x*b.y-(double)b.x*a.y;}
                    if(Math.abs(area)<.12)continue;
                    int before=layers[c].commands.size();
                    PrecisionCurve.appendSampled(layers[c],ring,new double[]{.9,.68,.53,.41}[detail]);
                    total+=layers[c].commands.size()-before;
                    if(++contours>130000||total>1000000)throw new IllegalArgumentException("Gambar terlalu rumit. Kurangi detail atau jumlah warna.");
                }
            }
        }
        for(VectorEngine.Layer l:layers)if(!l.commands.isEmpty())out.layers.add(l);
        return out;
    }
    static int offset(int corner,int gw){return corner==0?0:corner==1?1:corner==2?gw+1:gw;}
    static int flags(int[] grid,int at,int gw,int c){
        return (grid[at]==c?1:0)|(grid[at+1]==c?2:0)|(grid[at+gw+1]==c?4:0)|(grid[at+gw]==c?8:0);
    }
    static boolean crosses(int f,int edge){return ((f>>edge)&1)!=((f>>((edge+1)&3))&1);}
    static boolean junction(int[] grid,int k,int gw){
        int a=grid[k],b=grid[k+1],c=grid[k+gw+1],d=grid[k+gw];
        int n=1+(b!=a?1:0)+(c!=a&&c!=b?1:0)+(d!=a&&d!=b&&d!=c?1:0);
        return n>=3;
    }
    static boolean center(int[] grid,int[] rgb,int k,int gw,int[] pal,int c,int f){
        if(f!=5&&f!=10)return false;
        int other=grid[k+offset(f==5?1:0,gw)],other2=grid[k+offset(f==5?3:2,gw)];
        if(other!=other2)return false; // Multi-label junction.
        if(other<0)return true;
        int rr=0,gg=0,bb=0;
        for(int j=0;j<4;j++){int p=rgb[k+offset(j,gw)];rr+=VectorEngine.r(p);gg+=VectorEngine.g(p);bb+=VectorEngine.b(p);}
        int avg=VectorEngine.rgb(rr/4,gg/4,bb/4),a=VectorEngine.dist(avg,pal[c]),b=VectorEngine.dist(avg,pal[other]);
        return a<b||(a==b&&c<other);
    }
    // Both adjoining color regions use exactly the same edge intersection.
    static VectorEngine.Point point(int[] grid,int[] rgb,int gw,int x,int y,int edge,int[] pal,int w,int h){
        int at=y*gw+x,ai=at+offset(edge,gw),bi=at+offset((edge+1)&3,gw),a=grid[ai],b=grid[bi];
        double t=.5;
        if(a>=0&&b>=0&&a!=b){
            int s0=VectorEngine.dist(rgb[ai],pal[b])-VectorEngine.dist(rgb[ai],pal[a]);
            int s1=VectorEngine.dist(rgb[bi],pal[a])-VectorEngine.dist(rgb[bi],pal[b]);
            if(s0>0&&s1>0)t=Math.max(.20,Math.min(.80,s0/(double)(s0+s1)));
        }
        double xx=x-.5,yy=y-.5;
        switch(edge){case 0:xx+=t;break;case 1:xx+=1;yy+=t;break;case 2:xx+=1-t;yy+=1;break;case 3:yy+=1-t;break;}
        return new VectorEngine.Point((float)Math.max(0,Math.min(w,xx)),(float)Math.max(0,Math.min(h,yy)));
    }
}
