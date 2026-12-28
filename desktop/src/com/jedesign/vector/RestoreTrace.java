package com.jedesign.vector;

import java.util.*;

/** Reconstruct color-region boundaries in a continuous label field before path
 * fitting. This is geometry reconstruction, not invented photographic detail.
 * It does not send source images off the computer. */
final class RestoreTrace {
    static final int MAX_GRID=3_200_000;
    static VectorEngine.Result trace(int[] input,int w,int h,int colors,int detail){
        // Use a finer grid only for genuinely small sources. Do not
        // multiply already-large images or exceed the existing memory cap.
        double scale=Math.max(1,Math.min(3.0,Math.min(Math.sqrt(MAX_GRID/(double)((long)w*h)),4096.0/Math.max(w,h))));
        int ow=Math.max(w,(int)Math.floor(w*scale)),oh=Math.max(h,(int)Math.floor(h*scale));
        if(ow==w&&oh==h)return UltraTrace.trace(input,w,h,colors,detail);
        int[] filtered=UltraTrace.smooth(input,w,h);
        VectorEngine.Quantized q=UltraTrace.palette(filtered,w,h,colors);
        int[] pal=q.palette.clone();
        if(pal.length==0)return new VectorEngine.Result(ow,oh);
        int ink=-1,min=Integer.MAX_VALUE;
        for(int j=0;j<pal.length;j++){int c=pal[j],d=VectorEngine.dist(c,0xff201d1c);if(d<min){min=d;ink=j;}}
        // Anchor the shared dark ink to actual very dark source samples;
        // a palette trained on the interior can otherwise stain a thin
        // black outline with nearby yellow or red interpolation colors.
        if(min<2200&&pal.length>2){
            long rr=0,gg=0,bb=0,n=0;
            for(int c:input){
                int r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c);
                if((c>>>24)>=245&&Math.max(r,Math.max(g,b))<72&&b<r+10&&b<g+14){rr+=r;gg+=g;bb+=b;n++;}
            }
            if(n>=4)pal[ink]=VectorEngine.rgb((int)(rr/n),(int)(gg/n),(int)(bb/n));
        }
        // Reconstructed intermediate colors can fall outside the original
        // histogram, so populate every bin even for tiny input images.
        int[] lookup=new int[32768];
        for(int i=0;i<lookup.length;i++){
            int c=VectorEngine.rgb(((i>>10)&31)*8+4,((i>>5)&31)*8+4,(i&31)*8+4);
            lookup[i]=VectorEngine.nearest(c,pal,VectorEngine.Profile.PHOTO);
        }
        java.awt.image.BufferedImage src=new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        src.setRGB(0,0,w,h,input,0,w);
        java.awt.image.BufferedImage dest=ProDocument.scale(src,ow,oh);
        int[] rgb=dest.getRGB(0,0,ow,oh,null,0,ow),labels=new int[rgb.length];
        for(int i=0;i<labels.length;i++){
            int c=rgb[i];if((c>>>24)<32){labels[i]=-1;continue;}
            int r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c),lum=(3*r+6*g+b)/10;
            boolean dark=min<2200&&lum<86&&Math.max(r,Math.max(g,b))<118&&b<r+10&&b<g+14;
            labels[i]=dark?ink:lookup[VectorEngine.bin(c)];
        }
        if(pal.length>2){
            labels=fringe(labels,rgb,pal,ow,oh,ink);
            labels=UltraTrace.clean(labels,rgb,ow,oh,pal,detail);
            labels=fringe(labels,rgb,pal,ow,oh,ink);
            labels=VectorEngine.mergeTiny(labels,ow,oh,pal,detail,0,VectorEngine.Profile.RESTORE);
        }
        VectorEngine.Result result=UltraTrace.traceLabels(rgb,labels,pal,ow,oh,detail,.4f);
        if(min<1800&&pal.length>2){
            VectorEngine.Layer line=InkTrace.trace(rgb,ow,oh,pal[ink],detail);
            if(line!=null)result.layers.add(line);
        }
        return result;
    }
    // Stable cores require a wider region on the reconstructed grid.
    // Remove narrow intermediate color ribbons, not contrasting solid ink.
    static int[] fringe(int[] ids,int[] rgb,int[] pal,int w,int h,int ink){
        boolean[] core=new boolean[ids.length];int[] out=ids.clone();
        for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
            int k=y*w+x,c=ids[k];if(c<0)continue;
            if(c==ink){core[k]=true;continue;}
            int count=0;
            for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++)if(ids[k+dy*w+dx]==c)count++;
            core[k]=count>=19;
        }
        for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
            int k=y*w+x,c=ids[k];if(c<0||core[k])continue;
            int best=c;double cost=Double.POSITIVE_INFINITY;
            for(int dy=-6;dy<=6;dy++)for(int dx=-6;dx<=6;dx++){
                int xx=x+dx,yy=y+dy;if(xx<0||yy<0||xx>=w||yy>=h)continue;
                int pos=yy*w+xx;if(!core[pos])continue;
                int v=ids[pos];if(v<0)continue;
                double score=VectorEngine.dist(rgb[k],pal[v])+130*(dx*dx+dy*dy);
                if(score<cost){cost=score;best=v;}
            }
            if(best!=c&&VectorEngine.dist(rgb[k],pal[best])<18000)out[k]=best;
        }
        return out;
    }
}
