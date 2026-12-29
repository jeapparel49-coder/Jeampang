package com.jedesign.vector;

import java.util.*;

/** Clean-ink illustration tracing with stable palette and shared curves.
 * Optional stylizing mode; no embedded raster or network service. */
final class UltraTrace {
    static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
    // Edge-aware denoising: average only colors close to the central sample.
    static int[] smooth(int[] input,int w,int h){
        int[] src=input;
        for(int pass=0;pass<2;pass++){
            int[] dst=src.clone();
            for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
                int i=y*w+x,c=src[i];if((c>>>24)<245)continue;
                int r=0,g=0,b=0,n=0;
                for(int yy=-2;yy<=2;yy++)for(int xx=-2;xx<=2;xx++){
                    int p=src[i+yy*w+xx],d=VectorEngine.dist(c,p);
                    if((p>>>24)<245||d>=4200)continue;
                    int wt=(3-Math.abs(xx))*(3-Math.abs(yy))*(1+(4200-d)/500);
                    r+=wt*VectorEngine.r(p);g+=wt*VectorEngine.g(p);b+=wt*VectorEngine.b(p);n+=wt;
                }
                dst[i]=VectorEngine.rgb((r+n/2)/n,(g+n/2)/n,(b+n/2)/n);
            }
            src=dst;
        }
        return src;
    }
    // Train on regions of stable color, rather than using scarce palette
    // slots to reproduce fringe colors on compressed or antialiased edges.
    static VectorEngine.Quantized palette(int[] filtered,int w,int h,int colors){
        int[] sample=new int[filtered.length];int n=0;
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int i=y*w+x,c=filtered[i];if((c>>>24)<32)continue;
            int d=Math.max(Math.max(VectorEngine.dist(c,filtered[i-1]),VectorEngine.dist(c,filtered[i+1])),Math.max(VectorEngine.dist(c,filtered[i-w]),VectorEngine.dist(c,filtered[i+w])));
            if(d<1000||((x*31+y*17)&7)==0)sample[n++]=c;
        }
        if(n<Math.max(1,Math.min(500,filtered.length/5)))return VectorEngine.quantize(filtered,colors,VectorEngine.Profile.PHOTO);
        VectorEngine.Quantized base=VectorEngine.quantize(Arrays.copyOf(sample,n),colors,VectorEngine.Profile.PHOTO);
        // Build lookup for all bins, including colors omitted from training.
        // Merge close ink tones, so compression color variations don't become
        // microscopic separate shapes along a dark outline. Keep colored navy
        // and purple inks distinct; pale neutral inks are also consolidated.
        ArrayList<Integer> stable=new ArrayList<>();
        int dark=-1,light=-1,min=Integer.MAX_VALUE,max=-1;
        for(int c:base.palette){
            int r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c),lum=(3*r+6*g+b)/10;
            int darkDist=VectorEngine.dist(c,0xff201e1e);
            if(lum<72&&b<r+16&&b<g+24&&darkDist<min){dark=c;min=darkDist;}
            if(Math.min(r,Math.min(g,b))>=224&&Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<14&&lum>max){light=c;max=lum;}
        }
        for(int c:base.palette){
            int r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c),lum=(3*r+6*g+b)/10;
            if(lum<72&&b<r+16&&b<g+24)c=dark;
            if(Math.min(r,Math.min(g,b))>=224&&Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<14)c=light;
            boolean match=false;for(int d:stable)if(VectorEngine.dist(c,d)<160){match=true;break;}
            if(!match)stable.add(c);
        }
        int[] pal=stable.stream().mapToInt(Integer::intValue).toArray();
        int[] lut=new int[32768];for(int i=0;i<lut.length;i++){
            int c=VectorEngine.rgb(((i>>10)&31)*8+4,((i>>5)&31)*8+4,(i&31)*8+4);
            lut[i]=VectorEngine.nearest(c,pal,VectorEngine.Profile.PHOTO);
        }
        return new VectorEngine.Quantized(pal,lut);
    }
    static int[] clean(int[] ids,int[] pixels,int w,int h,int[] pal,int detail){
        int[] choices=new int[25],votes=new int[25];
        int penalty=new int[]{1200,950,730,520}[detail];
        for(int pass=0;pass<3;pass++){
            int[] out=ids.clone();
            for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
                int k=y*w+x,cur=ids[k];if(cur<0)continue;
                if(ids[k-1]==cur&&ids[k+1]==cur&&ids[k-w]==cur&&ids[k+w]==cur)continue;
                int n=1;choices[0]=cur;votes[0]=0;
                for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){
                    int v=ids[k+dy*w+dx];if(v<0||(dx==0&&dy==0))continue;
                    int q=0;while(q<n&&choices[q]!=v)q++;if(q==n){choices[n]=v;votes[n++]=0;}
                    votes[q]+=(3-Math.abs(dx))*(3-Math.abs(dy));
                }
                int best=cur,bestCost=VectorEngine.dist(pixels[k],pal[cur])-penalty*votes[0]/4;
                for(int q=1;q<n;q++){
                    int v=choices[q];if(votes[q]<8)continue;
                    int cost=VectorEngine.dist(pixels[k],pal[v])-penalty*votes[q]/4;
                    if(cost+80<bestCost){best=v;bestCost=cost;}
                }out[k]=best;
            }ids=out;
        }
        return ids;
    }
    // Reassign untrusted thin fringe bands to nearby stable ink regions.
    // Strong dark strokes keep a seed even when they are only a pixel wide.
    static int[] consolidate(int[] ids,int[] pixels,int w,int h,int[] pal,int detail){
        boolean[] core=new boolean[ids.length];
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int k=y*w+x,c=ids[k];if(c<0)continue;
            int n=0,ax=0,ay=0;
            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)if(ids[k+dy*w+dx]==c){n++;ax+=dx;ay+=dy;}
            int col=pal[c],lum=(3*VectorEngine.r(col)+6*VectorEngine.g(col)+VectorEngine.b(col))/10;
            core[k]=n>=7||(n>=4&&Math.abs(ax)<=1&&Math.abs(ay)<=1&&lum<65);
        }
        int[] out=ids.clone();
        for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
            int k=y*w+x,c=ids[k];if(c<0||core[k])continue;
            int best=c;double score=Double.POSITIVE_INFINITY;
            int rad=4;
            for(int dy=-rad;dy<=rad;dy++)for(int dx=-rad;dx<=rad;dx++){
                int xx=x+dx,yy=y+dy;if(xx<0||xx>=w||yy<0||yy>=h)continue;
                int q=yy*w+xx;if(!core[q])continue;
                int v=ids[q];if(v<0)continue;
                double s=VectorEngine.dist(pixels[k],pal[v])+260*(dx*dx+dy*dy);
                if(s<score){score=s;best=v;}
            }
            // Do not erase an unsupported high-contrast detail.
            if(best!=c&&VectorEngine.dist(pixels[k],pal[best])<12500)out[k]=best;
        }return out;
    }
    static VectorEngine.Result trace(int[] pixels,int w,int h,int colors,int detail){
        int[] filtered=smooth(pixels,w,h);
        VectorEngine.Quantized q=palette(filtered,w,h,colors);
        VectorEngine.Result out=new VectorEngine.Result(w,h);
        int[] pal=q.palette;if(pal.length==0)return out;
        int[] ids=new int[pixels.length];
        for(int i=0;i<ids.length;i++)ids[i]=(pixels[i]>>>24)<32?-1:q.lookup[VectorEngine.bin(filtered[i])];
        if(pal.length>2){
            ids=consolidate(ids,filtered,w,h,pal,detail);
            ids=clean(ids,filtered,w,h,pal,detail);
            ids=consolidate(ids,filtered,w,h,pal,detail);
            ids=VectorEngine.mergeTiny(ids,w,h,pal,detail,0,VectorEngine.Profile.ULTRA);
            ids=VectorEngine.mergeTiny(ids,w,h,pal,detail,1,VectorEngine.Profile.ULTRA);
        }
        return traceLabels(pixels,ids,pal,w,h,detail,.35f);
    }
    static VectorEngine.Result traceLabels(int[] pixels,int[] ids,int[] pal,int w,int h,int detail,float seam){
        return traceLabels(pixels,ids,pal,w,h,detail,seam,false);
    }
    static VectorEngine.Result traceLabels(int[] pixels,int[] ids,int[] pal,int w,int h,int detail,float seam,boolean studio){
        return traceLabels(pixels,ids,pal,w,h,detail,seam,studio,false);
    }
    static VectorEngine.Result traceLabels(int[] pixels,int[] ids,int[] pal,int w,int h,int detail,float seam,boolean studio,boolean smooth){
        return traceLabels(pixels,ids,pal,w,h,detail,seam,studio,smooth,false);
    }
    static VectorEngine.Result traceLabels(int[] pixels,int[] ids,int[] pal,int w,int h,int detail,float seam,boolean studio,boolean smooth,boolean alphaAware){
        VectorEngine.Result out=new VectorEngine.Result(w,h);
        int gw=w+2,gh=h+2,cw=w+1,ch=h+1;
        int[] grid=new int[gw*gh];Arrays.fill(grid,-1);
        int[] rgb=new int[gw*gh];
        for(int y=0;y<h;y++){System.arraycopy(ids,y*w,grid,(y+1)*gw+1,w);System.arraycopy(pixels,y*w,rgb,(y+1)*gw+1,w);}
        int[] seen=new int[cw*ch];
        VectorEngine.Layer[] layers=new VectorEngine.Layer[pal.length];
        // Slight seam overlap hides multi-color junction gaps without the
        // old 1-pixel stroke overpainting fine detail.
        for(int i=0;i<pal.length;i++){layers[i]=new VectorEngine.Layer(pal[i]);layers[i].seamStroke=seam;}
        int total=0,contours=0;
        for(int y=0;y<ch;y++)for(int x=0;x<cw;x++){
            int at=y*gw+x,cell=y*cw+x;
            for(int slot=0;slot<4;slot++){
                int c=grid[at+offset(slot,gw)];if(c<0)continue;
                int flags=flags(grid,at,gw,c);if(flags==15||Integer.numberOfTrailingZeros(flags)!=slot)continue;
                for(int entry=0;entry<4;entry++){
                    if(!crosses(flags,entry)||(seen[cell]&(1<<(4*slot+entry)))!=0)continue;
                    ArrayList<VectorEngine.Point> ring=new ArrayList<>();ArrayList<Integer> joins=new ArrayList<>();int xx=x,yy=y,e=entry;
                    do{
                        int k=yy*gw+xx,ci=yy*cw+xx,f=flags(grid,k,gw,c),s=Integer.numberOfTrailingZeros(f);
                        int exit=ColorTrace.pair(f,e,center(grid,rgb,k,gw,pal,c,f));
                        if(exit<0||s>3||(seen[ci]&(1<<(4*s+e)))!=0)throw new IllegalStateException("Kontur ilustrasi tidak tertutup.");
                        seen[ci]|=(1<<(4*s+e))|(1<<(4*s+exit));
                        ring.add(point(grid,rgb,gw,xx,yy,e,pal,w,h,alphaAware));
                        if(junction(grid,k,gw)){
                            joins.add(ring.size());ring.add(new VectorEngine.Point(Math.max(0,Math.min(w,xx)),Math.max(0,Math.min(h,yy))));
                        }
                        xx+=DX[exit];yy+=DY[exit];e=(exit+2)&3;
                        if(xx<0||yy<0||xx>=cw||yy>=ch||ring.size()>500000)throw new IllegalArgumentException("Gambar terlalu rumit. Kurangi detail atau jumlah warna.");
                    }while(xx!=x||yy!=y||e!=entry);
                    if(ring.size()<3)continue;
                    double area=0;for(int i=0;i<ring.size();i++){var a=ring.get(i);var b=ring.get((i+1)%ring.size());area+=(double)a.x*b.y-(double)b.x*a.y;}
                    if(Math.abs(area)<.12)continue;
                    int before=layers[c].commands.size();
                    if(smooth)SmoothTrace.append(layers[c],ring,joins,detail);else SharedCurve.append(layers[c],ring,joins,detail,studio);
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
    static VectorEngine.Point point(int[] grid,int[] rgb,int gw,int x,int y,int edge,int[] pal,int w,int h){return point(grid,rgb,gw,x,y,edge,pal,w,h,false);}
    static VectorEngine.Point point(int[] grid,int[] rgb,int gw,int x,int y,int edge,int[] pal,int w,int h,boolean alphaAware){
        int at=y*gw+x,ai=at+offset(edge,gw),bi=at+offset((edge+1)&3,gw),a=grid[ai],b=grid[bi];
        double t=.5;
        if(alphaAware&&((a<0)!=(b<0))){
            int aa=rgb[ai]>>>24,bb=rgb[bi]>>>24;
            if((aa>=128)!=(bb>=128))t=Math.max(.05,Math.min(.95,(128-aa)/(double)(bb-aa)));
        }
        if(a>=0&&b>=0&&a!=b){
            int s0=VectorEngine.dist(rgb[ai],pal[b])-VectorEngine.dist(rgb[ai],pal[a]);
            int s1=VectorEngine.dist(rgb[bi],pal[a])-VectorEngine.dist(rgb[bi],pal[b]);
            if(s0>0&&s1>0)t=Math.max(alphaAware?.05:.20,Math.min(alphaAware?.95:.80,s0/(double)(s0+s1)));
        }
        double xx=x-.5,yy=y-.5;
        switch(edge){case 0:xx+=t;break;case 1:xx+=1;yy+=t;break;case 2:xx+=1-t;yy+=1;break;case 3:yy+=1-t;break;}
        return new VectorEngine.Point((float)Math.max(0,Math.min(w,xx)),(float)Math.max(0,Math.min(h,yy)));
    }
}
