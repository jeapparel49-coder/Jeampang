package com.jedesign.vector;
import java.util.ArrayList;
/** Continuous dark-ink field. A separate vector overlay follows ink contours
 * across adjacent color regions rather than letting junctions split the line. */
final class InkTrace {
    private static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
    static VectorEngine.Layer trace(int[] pix,int w,int h,int[] palette,int ink,int detail){
        return trace(pix,w,h,palette,ink,detail,false);
    }
    static VectorEngine.Layer trace(int[] pix,int w,int h,int[] palette,int ink,int detail,boolean smooth){
        int color=palette[ink];
        int gw=w+2,gh=h+2,cw=w+1,ch=h+1;
        float[] field=new float[gw*gh];java.util.Arrays.fill(field,-255);
        int[] alternative=null;
        if(palette.length>64){
            alternative=new int[32768];
            for(int k=0;k<alternative.length;k++){
                int c=VectorEngine.rgb(((k>>10)&31)*8+4,((k>>5)&31)*8+4,(k&31)*8+4),best=Integer.MAX_VALUE;
                for(int j=0;j<palette.length;j++)if(j!=ink){
                    int cost=VectorEngine.dist(c,palette[j]);if(cost<best){best=cost;alternative[k]=j;}
                }
            }
        }
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int p=pix[y*w+x],r=VectorEngine.r(p),g=VectorEngine.g(p),b=VectorEngine.b(p),lum=(3*r+6*g+b)/10;
            // Ink may be close in luminance to a colored fill. Compete
            // against every learned non-ink color, not just a brightness
            // cutoff. A soft signed distance permits subpixel intersections.
            int alt=Integer.MAX_VALUE;
            if(alternative!=null)alt=VectorEngine.dist(p,palette[alternative[VectorEngine.bin(p)]]);
            else for(int j=0;j<palette.length;j++)if(j!=ink)alt=Math.min(alt,VectorEngine.dist(p,palette[j]));
            float margin=(float)(Math.sqrt(alt)-Math.sqrt(VectorEngine.dist(p,color)));
            float v=(p>>>24)<32?-255:Math.min(Math.min(93-lum,112-Math.max(r,Math.max(g,b))),margin);
            field[(y+1)*gw+x+1]=v==0?.0001f:v;
        }
        // Reflect border samples across the threshold at the crop boundary.
        // A region meeting the crop edge closes exactly there.
        for(int x=1;x<w+1;x++){field[x]=-Math.max(.001f,Math.abs(field[gw+x]));field[(gh-1)*gw+x]=-Math.max(.001f,Math.abs(field[(gh-2)*gw+x]));}
        for(int y=1;y<h+1;y++){field[y*gw]=-Math.max(.001f,Math.abs(field[y*gw+1]));field[y*gw+gw-1]=-Math.max(.001f,Math.abs(field[y*gw+gw-2]));}
        byte[] visited=new byte[cw*ch];
        VectorEngine.Layer layer=new VectorEngine.Layer(color);
        layer.seamStroke=0;
        for(int y=0;y<ch;y++)for(int x=0;x<cw;x++){
            int k=y*gw+x,flags=flags(field,k,gw),cell=y*cw+x;
            for(int e=0;e<4;e++){
                if(!crosses(flags,e)||(visited[cell]&(1<<e))!=0)continue;
                ArrayList<VectorEngine.Point> ring=new ArrayList<>();
                int xx=x,yy=y,entry=e;
                do{
                    int ci=yy*cw+xx,at=yy*gw+xx,c=flags(field,at,gw);
                    int exit=ColorTrace.pair(c,entry,field[at]+field[at+1]+field[at+gw+1]+field[at+gw]>=0);
                    if(exit<0||(visited[ci]&(1<<entry))!=0)throw new IllegalStateException("Jalur warna tidak tertutup.");
                    visited[ci]|=(byte)((1<<entry)|(1<<exit));
                    ring.add(point(field,gw,xx,yy,entry,w,h));
                    xx+=DX[exit];yy+=DY[exit];entry=(exit+2)&3;
                    if(xx<0||xx>=cw||yy<0||yy>=ch||ring.size()>800000)throw new IllegalArgumentException("Area warna terlalu rumit. Pilih area yang lebih kecil.");
                }while(xx!=x||yy!=y||entry!=e);
                double area=0;for(int i=0;i<ring.size();i++){VectorEngine.Point a=ring.get(i),b=ring.get((i+1)%ring.size());area+=(double)a.x*b.y-(double)b.x*a.y;}
                if(ring.size()<3||Math.abs(area)<5.0)continue;
                if(smooth)SmoothTrace.append(layer,ring,new ArrayList<>(),detail);else SharedCurve.append(layer,ring,new ArrayList<>(),detail);
                if(layer.contours>120000||layer.commands.size()>1000000)throw new IllegalArgumentException("Warna terlalu rumit. Kurangi toleransi atau pilih area lebih kecil.");
            }
        }
        if(layer.commands.isEmpty())return null;
        return layer;
    }
    private static int flags(float[] f,int k,int gw){return (f[k]>=0?1:0)|(f[k+1]>=0?2:0)|(f[k+gw+1]>=0?4:0)|(f[k+gw]>=0?8:0);}
    private static boolean crosses(int flags,int edge){return ((flags>>edge)&1)!=((flags>>((edge+1)&3))&1);}
    private static VectorEngine.Point point(float[] f,int gw,int x,int y,int edge,int w,int h){
        int k=y*gw+x;
        int next=(edge+1)&3;
        int aoff=edge==0?0:edge==1?1:edge==2?gw+1:gw;
        int boff=next==0?0:next==1?1:next==2?gw+1:gw;
        float a=f[k+aoff],b=f[k+boff],t=a/(a-b);
        double xx=x-.5,yy=y-.5;
        switch(edge){case 0:xx+=t;break;case 1:xx+=1;yy+=t;break;case 2:xx+=1-t;yy+=1;break;case 3:yy+=1-t;break;default:throw new AssertionError();}
        return new VectorEngine.Point((float)Math.max(0,Math.min(w,xx)),(float)Math.max(0,Math.min(h,yy)));
    }
}
