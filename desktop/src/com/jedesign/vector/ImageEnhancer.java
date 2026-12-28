package com.jedesign.vector;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.*;

/** CPU-only raster enhancement. Bounded independently of vector tracing. */
final class ImageEnhancer {
    static final int INPUT_SIDE=4096, INPUT_PIXELS=8_000_000, MAX_SIDE=8192, MAX_PIXELS=24_000_000;
    record Size(int width,int height) {
        long pixels(){return (long)width*height;}
        public String toString(){return width+" × "+height+" px";}
    }
    record Loaded(BufferedImage image,int originalWidth,int originalHeight) {}
    record Settings(int scale,int noise,int sharpness,boolean remove,int background,int tolerance) {}
    static Size fit(int w,int h,double factor,int side,int cap){
        if(w<1||h<1||!Double.isFinite(factor)||factor<=0)throw new IllegalArgumentException("Ukuran tidak valid.");
        double k=Math.min(factor,Math.min(side/(double)Math.max(w,h),Math.sqrt(cap/(double)((long)w*h))));
        return new Size(Math.max(1,(int)Math.floor(w*k+1e-8)),Math.max(1,(int)Math.floor(h*k+1e-8)));
    }
    static Size planned(BufferedImage b,int scale){return fit(b.getWidth(),b.getHeight(),scale,MAX_SIDE,MAX_PIXELS);}
    static Loaded read(File file)throws IOException{
        try(ImageInputStream in=ImageIO.createImageInputStream(file)){
            if(in==null)throw new IOException("File tidak bisa dibuka.");
            return read(in,INPUT_SIDE,INPUT_PIXELS);
        }
    }
    static Loaded read(ImageInputStream in,int side,int cap)throws IOException{
        Iterator<ImageReader> it=ImageIO.getImageReaders(in);
        if(!it.hasNext())throw new IOException("Format gambar tidak didukung.");
        ImageReader r=it.next();
        try{
            r.setInput(in,true,true);int w=r.getWidth(0),h=r.getHeight(0);
            if(w<1||h<1||w>100000||h>100000)throw new IOException("Dimensi gambar tidak valid.");
            Size bound=fit(w,h,1,side,cap);
            int sub=Math.max(1,(int)Math.ceil(Math.max(w/(double)bound.width,h/(double)bound.height)));
            ImageReadParam p=r.getDefaultReadParam();p.setSourceSubsampling(sub,sub,0,0);
            BufferedImage b=r.read(0,p);
            if(b==null)throw new IOException("Tidak dapat membaca gambar.");
            // Do not manufacture detail lost to decoder subsampling.
            Size actual=fit(b.getWidth(),b.getHeight(),1,side,cap);
            return new Loaded(resize(b,actual.width,actual.height),w,h);
        }finally{r.dispose();}
    }
    static BufferedImage resize(BufferedImage b,int w,int h){
        if(b.getWidth()==w&&b.getHeight()==h&&b.getType()==BufferedImage.TYPE_INT_ARGB)return b;
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=out.createGraphics();g.setComposite(AlphaComposite.Src);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
        g.drawImage(b,0,0,w,h,null);g.dispose();return out;
    }
    static int[] data(BufferedImage b){return ((DataBufferInt)b.getRaster().getDataBuffer()).getData();}
    static BufferedImage copy(BufferedImage b){
        BufferedImage r=new BufferedImage(b.getWidth(),b.getHeight(),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=r.createGraphics();g.setComposite(AlphaComposite.Src);g.drawImage(b,0,0,null);g.dispose();return r;
    }
    static int r(int p){return (p>>>16)&255;}static int g(int p){return (p>>>8)&255;}static int b(int p){return p&255;}
    static int clamp(int p){return Math.max(0,Math.min(255,p));}
    static int rgb(int a,int r,int g,int b){return (a<<24)|(clamp(r)<<16)|(clamp(g)<<8)|clamp(b);}
    static int dist(int p,int q){int dr=r(p)-r(q),dg=g(p)-g(q),db=b(p)-b(q);return dr*dr+dg*dg+db*db;}
    static BufferedImage enhance(BufferedImage original,Settings s){
        if(s.scale!=1&&s.scale!=2&&s.scale!=4&&s.scale!=8)throw new IllegalArgumentException("Skala harus 1, 2, 4, atau 8.");
        BufferedImage base=prepare(original,s);
        Size target=planned(base,s.scale);
        if(s.scale>1&&s.sharpness>0)base=sharpen(base,s.sharpness*2/3);
        BufferedImage out=resize(base,target.width,target.height);
        return sharpen(out,s.scale>1?s.sharpness/2:s.sharpness);
    }
    static BufferedImage prepare(BufferedImage original,Settings s){
        BufferedImage base=copy(original);
        if(s.remove)removeBackground(base,s.background,s.tolerance);
        if(s.noise>0)base=denoise(base,s.noise);
        return base;
    }
    // Flood only from border. Interior matching colors not connected remain intact.
    static void removeBackground(BufferedImage image,int color,int tolerance){
        int w=image.getWidth(),h=image.getHeight(),n=w*h;int[] p=data(image);
        boolean[] removed=new boolean[n];int[] queue=new int[n];int tail=0,head=0;
        int limit=3*tolerance*tolerance;
        for(int x=0;x<w;x++){tail=seed(p,removed,queue,tail,x,color,limit);tail=seed(p,removed,queue,tail,(h-1)*w+x,color,limit);}
        for(int y=0;y<h;y++){tail=seed(p,removed,queue,tail,y*w,color,limit);tail=seed(p,removed,queue,tail,y*w+w-1,color,limit);}
        while(head<tail){
            int i=queue[head++],x=i%w;
            if(x>0)tail=seed(p,removed,queue,tail,i-1,color,limit);
            if(x<w-1)tail=seed(p,removed,queue,tail,i+1,color,limit);
            if(i>=w)tail=seed(p,removed,queue,tail,i-w,color,limit);
            if(i<n-w)tail=seed(p,removed,queue,tail,i+w,color,limit);
        }
        // Color decontamination on a narrow edge band, preserving interior detail.
        for(int i=0;i<n;i++){
            if(removed[i]){p[i]=0;continue;}
            int x=i%w,c=p[i];
            if((x>0&&removed[i-1])||(x<w-1&&removed[i+1])||(i>=w&&removed[i-w])||(i<n-w&&removed[i+w])){
                double d=Math.sqrt(dist(c,color)/3.0);
                double fade=Math.max(0,Math.min(1,(d-tolerance)/24.0));
                if(fade<1&&fade>0){
                    int a=(int)Math.round((c>>>24)*fade);
                    p[i]=rgb(a,(int)Math.round((r(c)-(1-fade)*r(color))/fade),(int)Math.round((g(c)-(1-fade)*g(color))/fade),(int)Math.round((b(c)-(1-fade)*b(color))/fade));
                }
            }
        }
    }
    static int seed(int[] p,boolean[] seen,int[] q,int t,int i,int color,int limit){
        if(!seen[i]&&((p[i]>>>24)==0||dist(p[i],color)<=limit)){seen[i]=true;q[t++]=i;}return t;
    }
    // Edge-aware smoothing: nearby similar colors only, never across alpha boundaries.
    static BufferedImage denoise(BufferedImage image,int level){
        int w=image.getWidth(),h=image.getHeight(),limit=3*(level==1?18*18:34*34);
        BufferedImage out=copy(image);int[] p=data(image),q=data(out);
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int i=y*w+x,c=p[i],a=c>>>24;if(a<245)continue;
            int rr=r(c)*4,gg=g(c)*4,bb=b(c)*4,count=4;
            for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                if(dx==0&&dy==0)continue;int v=p[i+dy*w+dx];
                if((v>>>24)<245||dist(c,v)>limit)continue;
                rr+=r(v);gg+=g(v);bb+=b(v);count++;
            }
            q[i]=rgb(a,(rr+count/2)/count,(gg+count/2)/count,(bb+count/2)/count);
        }
        return out;
    }
    // Channel-wise bounded unsharp mask. Limit overshoot and preserve transparent edges.
    static BufferedImage sharpen(BufferedImage image,int strength){
        if(strength<=0)return image;
        int w=image.getWidth(),h=image.getHeight();int[] p=data(image);
        BufferedImage out=copy(image);int[] q=data(out);
        double amount=strength/65.0;
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int i=y*w+x,c=p[i],a=c>>>24;if(a<240)continue;
            int l=p[i-1],rr=p[i+1],u=p[i-w],d=p[i+w];
            if((l>>>24)<240||(rr>>>24)<240||(u>>>24)<240||(d>>>24)<240)continue;
            q[i]=rgb(a,sharpChannel(r(c),r(l),r(rr),r(u),r(d),amount),sharpChannel(g(c),g(l),g(rr),g(u),g(d),amount),sharpChannel(b(c),b(l),b(rr),b(u),b(d),amount));
        }
        return out;
    }
    static int sharpChannel(int c,int l,int r,int u,int d,double amount){
        int lo=Math.min(c,Math.min(Math.min(l,r),Math.min(u,d))),hi=Math.max(c,Math.max(Math.max(l,r),Math.max(u,d)));
        int delta=(int)Math.round((c-(l+r+u+d)/4.0)*amount);
        if(hi-lo<4)return c;
        return clamp(Math.max(lo-6,Math.min(hi+6,c+Math.max(-32,Math.min(32,delta)))));
    }
    static Size printSize(double cm,int dpi,BufferedImage b){
        if(!Double.isFinite(cm)||cm<=0||dpi<1||dpi>600)throw new IllegalArgumentException("Ukuran cetak tidak valid.");
        double w=cm*dpi/2.54,h=w*b.getHeight()/b.getWidth();
        if(!Double.isFinite(w)||!Double.isFinite(h)||w>MAX_SIDE+.49||h>MAX_SIDE+.49)throw new IllegalArgumentException("Ukuran melebihi batas 8192 px. Kurangi lebar atau DPI.");
        Size s=new Size(Math.max(1,(int)Math.round(w)),Math.max(1,(int)Math.round(h)));
        if(s.pixels()>MAX_PIXELS)throw new IllegalArgumentException("Ukuran melebihi 24 megapiksel. Kurangi lebar atau DPI.");
        return s;
    }
    static void png(BufferedImage b,File target,int dpi)throws IOException{
        ProDocument.atomic(target,tmp->{
            Iterator<ImageWriter> writers=ImageIO.getImageWritersByFormatName("png");
            if(!writers.hasNext())throw new IOException("PNG writer tidak tersedia.");
            ImageWriter writer=writers.next();
            try(ImageOutputStream out=ImageIO.createImageOutputStream(tmp)){
                writer.setOutput(out);ImageWriteParam param=writer.getDefaultWriteParam();
                IIOMetadata meta=writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(b),param);
                IIOMetadataNode root=new IIOMetadataNode("javax_imageio_png_1.0");
                IIOMetadataNode phys=new IIOMetadataNode("pHYs");String ppm=Long.toString(Math.round(dpi/0.0254));
                phys.setAttribute("pixelsPerUnitXAxis",ppm);phys.setAttribute("pixelsPerUnitYAxis",ppm);phys.setAttribute("unitSpecifier","meter");root.appendChild(phys);
                meta.mergeTree("javax_imageio_png_1.0",root);
                writer.write(null,new IIOImage(b,null,meta),param);
            }finally{writer.dispose();}
        });
    }
}
