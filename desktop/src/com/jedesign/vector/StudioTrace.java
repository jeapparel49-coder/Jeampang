package com.jedesign.vector;
import java.util.*;
import java.awt.image.BufferedImage;

/** Color-aware reconstruction for low-resolution illustration: a bounded
 * fine grid, neutral-tone palette reserves, shared curve borders. */
final class StudioTrace {
    static int light(int c){return (3*VectorEngine.r(c)+6*VectorEngine.g(c)+VectorEngine.b(c))/10;}
    static int chroma(int c){int r=VectorEngine.r(c),g=VectorEngine.g(c),b=VectorEngine.b(c);return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));}
    static int distance(int a,int b){
        int r=VectorEngine.r(a)-VectorEngine.r(b),g=VectorEngine.g(a)-VectorEngine.g(b),c=VectorEngine.b(a)-VectorEngine.b(b);
        int v=(2*r*r+4*g*g+3*c*c)/3;
        if(light(a)<125&&light(b)<145){
            int u=r-g,w=g-c;
            v+=(u*u+w*w);
        }
        return v;
    }
    static int nearest(int c,int[] pal){
        int best=0,score=Integer.MAX_VALUE;
        for(int j=0;j<pal.length;j++){int d=distance(c,pal[j]);if(d<score){best=j;score=d;}}
        return best;
    }
    static int tone(int c){
        int l=light(c);
        if(chroma(c)>16||l>=120)return -1;
        return l<38?0:l<66?1:2;
    }
    static int[] palette(int[] pix,int w,int h,int colors){
        // Small or two-color pictures use the requested palette, no reserves.
        if(colors<8)return VectorEngine.quantize(pix,colors,VectorEngine.Profile.PHOTO).palette;
        int[] stable=new int[pix.length],counts=new int[3];int n=0;
        long[] rr=new long[3],gg=new long[3],bb=new long[3];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*w+x,c=pix[i];if((c>>>24)<32)continue;
            int t=tone(c);
            if(t>=0){counts[t]++;rr[t]+=VectorEngine.r(c);gg[t]+=VectorEngine.g(c);bb[t]+=VectorEngine.b(c);}
            boolean core=x==0||y==0||x==w-1||y==h-1||
                Math.max(Math.max(VectorEngine.dist(c,pix[i-1]),VectorEngine.dist(c,pix[i+1])),Math.max(VectorEngine.dist(c,pix[i-w]),VectorEngine.dist(c,pix[i+w])))<1000;
            if(core||((x*31+y*17)&7)==0)stable[n++]=c;
        }
        boolean[] reserve=new boolean[3];int slots=0;
        int threshold=Math.max(6,pix.length/4000);
        for(int j=0;j<3;j++)if(counts[j]>=threshold){reserve[j]=true;slots++;}
        int k=0;for(int j=0;j<n;j++){int t=tone(stable[j]);if(t<0||!reserve[t])stable[k++]=stable[j];}
        if(k<Math.max(1,n/10))return VectorEngine.quantize(pix,colors,VectorEngine.Profile.PHOTO).palette;
        int[] pal=VectorEngine.quantize(Arrays.copyOf(stable,k),colors-slots,VectorEngine.Profile.PHOTO).palette;
        int[] full=Arrays.copyOf(pal,pal.length+slots);int at=pal.length;
        for(int j=0;j<3;j++)if(reserve[j])full[at++]=VectorEngine.rgb((int)(rr[j]/counts[j]),(int)(gg[j]/counts[j]),(int)(bb[j]/counts[j]));
        return full;
    }
    static VectorEngine.Result trace(int[] input,int w,int h,int colors,int detail){
        return trace(input,w,h,colors,detail,false);
    }
    static VectorEngine.Result trace(int[] input,int w,int h,int colors,int detail,boolean smoothMode){
        return trace(input,w,h,colors,detail,smoothMode,false);
    }
    static VectorEngine.Result trace(int[] input,int w,int h,int colors,int detail,boolean smoothMode,boolean flow){
        double scale=Math.max(1,Math.min(3,Math.min(Math.sqrt(3_200_000.0/((long)w*h)),4096.0/Math.max(w,h))));
        int ow=Math.max(w,(int)Math.floor(w*scale)),oh=Math.max(h,(int)Math.floor(h*scale));
        if(ow==w&&oh==h)return UltraTrace.trace(input,w,h,colors,detail);
        int[] smooth=UltraTrace.smooth(input,w,h),pal=palette(smooth,w,h,colors);
        if(pal.length==0)return new VectorEngine.Result(ow,oh);
        BufferedImage src=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);src.setRGB(0,0,w,h,smoothMode?SmoothTrace.blend(input,smooth):input,0,w);
        BufferedImage dst=ProDocument.scale(src,ow,oh);int[] rgb=dst.getRGB(0,0,ow,oh,null,0,ow);
        int[] lut=new int[32768];
        for(int k=0;k<lut.length;k++)lut[k]=nearest(VectorEngine.rgb(((k>>10)&31)*8+4,((k>>5)&31)*8+4,(k&31)*8+4),pal);
        int[] ids=new int[rgb.length];
        for(int i=0;i<ids.length;i++)ids[i]=(rgb[i]>>>24)<32?-1:lut[VectorEngine.bin(rgb[i])];
        int ink=nearest(0xff141414,pal);
        if(pal.length>2){
            ids=RestoreTrace.fringe(ids,rgb,pal,ow,oh,light(pal[ink])<45&&chroma(pal[ink])<20?ink:-1);
            ids=UltraTrace.clean(ids,rgb,ow,oh,pal,detail);
            ids=RestoreTrace.fringe(ids,rgb,pal,ow,oh,light(pal[ink])<45&&chroma(pal[ink])<20?ink:-1);
            ids=VectorEngine.mergeTiny(ids,ow,oh,pal,detail,0,VectorEngine.Profile.RESTORE);
            if(flow)ids=FlowTrace.flatten(ids,rgb,pal,ow,oh,detail);
            if(smoothMode){ids=SmoothTrace.clean(ids,rgb,pal,ow,oh,detail);ids=SmoothTrace.merge(ids,rgb,pal,ow,oh,detail);ids=SmoothTrace.clean(ids,rgb,pal,ow,oh,detail);ids=SmoothTrace.merge(ids,rgb,pal,ow,oh,detail);}
            if(flow){ids=FlowTrace.flatten(ids,rgb,pal,ow,oh,detail);ids=SmoothTrace.merge(ids,rgb,pal,ow,oh,detail);}
        }
        VectorEngine.Result result=UltraTrace.traceLabels(rgb,ids,pal,ow,oh,detail,.6f,true,smoothMode);
        if(pal.length>2&&light(pal[ink])<45&&chroma(pal[ink])<20){
            VectorEngine.Layer line=InkTrace.trace(rgb,ow,oh,pal,ink,detail,smoothMode);
            if(line!=null)result.layers.add(line);
        }
        return result;
    }
}
