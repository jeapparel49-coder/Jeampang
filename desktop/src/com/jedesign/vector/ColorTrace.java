package com.jedesign.vector;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

/** Local, single-color tracing. Marching squares interpolate the intersection
 * inside each source pixel cell: no pixel stair is copied to the final path. */
final class ColorTrace {
    private static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
    static Rectangle sourceRegion(BufferedImage source,int dw,int dh,float x,float y,float ex,float ey){
        int sw=source.getWidth(),sh=source.getHeight();
        int x0=Math.max(0,Math.min(sw,(int)Math.floor(Math.min(x,ex)*sw/dw)));
        int x1=Math.max(0,Math.min(sw,(int)Math.ceil(Math.max(x,ex)*sw/dw)));
        int y0=Math.max(0,Math.min(sh,(int)Math.floor(Math.min(y,ey)*sh/dh)));
        int y1=Math.max(0,Math.min(sh,(int)Math.ceil(Math.max(y,ey)*sh/dh)));
        return new Rectangle(x0,y0,x1-x0,y1-y0);
    }
    static float score(int pixel,int color,int tolerance){
        if((pixel>>>24)<32)return -255;
        return (float)(tolerance-Math.sqrt(VectorEngine.dist(pixel,color)/3.0));
    }
    static boolean selected(int pixel,int color,int tolerance){return score(pixel,color,tolerance)>=0;}
    static VectorEngine.Layer trace(BufferedImage source,Rectangle crop,int color,int tolerance,boolean reduceSpecks,int dw,int dh){
        if(crop.width<2||crop.height<2||crop.x<0||crop.y<0||crop.x+crop.width>source.getWidth()||crop.y+crop.height>source.getHeight()||(long)crop.width*crop.height>ProDocument.LOGO_HD_PIXELS+8192)
            throw new IllegalArgumentException("Area tracing tidak valid.");
        if(tolerance<1||tolerance>255||dw<1||dh<1)throw new IllegalArgumentException("Pengaturan tracing tidak valid.");
        int w=crop.width,h=crop.height,gw=w+2,gh=h+2,cw=w+1,ch=h+1;
        int[] pix=source.getRGB(crop.x,crop.y,w,h,null,0,w);
        float[] field=new float[gw*gh];
        java.util.Arrays.fill(field,-255);
        // Avoid exactly-zero samples: ties belong inside the mask.
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            float v=score(pix[y*w+x],color,tolerance);
            field[(y+1)*gw+x+1]=v==0?.0001f:v;
        }
        // Reflect border samples across the threshold at the crop boundary.
        // A region meeting the crop edge closes exactly there.
        for(int x=1;x<w+1;x++){field[x]=-Math.max(.001f,Math.abs(field[gw+x]));field[(gh-1)*gw+x]=-Math.max(.001f,Math.abs(field[(gh-2)*gw+x]));}
        for(int y=1;y<h+1;y++){field[y*gw]=-Math.max(.001f,Math.abs(field[y*gw+1]));field[y*gw+gw-1]=-Math.max(.001f,Math.abs(field[y*gw+gw-2]));}
        byte[] visited=new byte[cw*ch];
        VectorEngine.Layer layer=new VectorEngine.Layer(0xff000000|color&0xffffff);
        layer.seamStroke=0;
        for(int y=0;y<ch;y++)for(int x=0;x<cw;x++){
            int k=y*gw+x,flags=flags(field,k,gw),cell=y*cw+x;
            for(int e=0;e<4;e++){
                if(!crosses(flags,e)||(visited[cell]&(1<<e))!=0)continue;
                ArrayList<VectorEngine.Point> ring=new ArrayList<>();
                int xx=x,yy=y,entry=e;
                do{
                    int ci=yy*cw+xx,at=yy*gw+xx,c=flags(field,at,gw);
                    int exit=pair(c,entry,field[at]+field[at+1]+field[at+gw+1]+field[at+gw]>=0);
                    if(exit<0||(visited[ci]&(1<<entry))!=0)throw new IllegalStateException("Jalur warna tidak tertutup.");
                    visited[ci]|=(byte)((1<<entry)|(1<<exit));
                    ring.add(point(field,gw,xx,yy,entry,w,h));
                    xx+=DX[exit];yy+=DY[exit];entry=(exit+2)&3;
                    if(xx<0||xx>=cw||yy<0||yy>=ch||ring.size()>800000)throw new IllegalArgumentException("Area warna terlalu rumit. Pilih area yang lebih kecil.");
                }while(xx!=x||yy!=y||entry!=e);
                double area=0;for(int i=0;i<ring.size();i++){VectorEngine.Point a=ring.get(i),b=ring.get((i+1)%ring.size());area+=(double)a.x*b.y-(double)b.x*a.y;}
                if(ring.size()<3||Math.abs(area)<(reduceSpecks?4.0:.05))continue;
                PrecisionCurve.appendSampled(layer,ring);
                if(layer.contours>120000||layer.commands.size()>1000000)throw new IllegalArgumentException("Warna terlalu rumit. Kurangi toleransi atau pilih area lebih kecil.");
            }
        }
        if(layer.commands.isEmpty())return null;
        // Position the isolated paths in the existing document, including
        // when the main vector used downsampled tracing dimensions.
        layer.a=dw/(float)source.getWidth();layer.d=dh/(float)source.getHeight();
        layer.tx=crop.x*layer.a;layer.ty=crop.y*layer.d;
        return layer;
    }
    private static int flags(float[] f,int k,int gw){return (f[k]>=0?1:0)|(f[k+1]>=0?2:0)|(f[k+gw+1]>=0?4:0)|(f[k+gw]>=0?8:0);}
    private static boolean crosses(int flags,int edge){return ((flags>>edge)&1)!=((flags>>((edge+1)&3))&1);}
    static int pair(int flags,int edge,boolean center){
        if(!crosses(flags,edge))return -1;
        if(flags==5||flags==10){
            boolean tr=flags==5?center:!center;
            return tr?edge^1:3-edge;
        }
        for(int i=0;i<4;i++)if(i!=edge&&crosses(flags,i))return i;
        return -1;
    }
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
