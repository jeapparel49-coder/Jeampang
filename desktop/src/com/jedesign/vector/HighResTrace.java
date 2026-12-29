package com.jedesign.vector;

import java.util.*;

/** Flat-ink logo tracing: learn colors from opaque interiors instead of
 * anti-alias ribbons, reconstruct the alpha boundary at 50% coverage,
 * remove only very small raster fragments, then fit shared smooth paths. */
final class HighResTrace {
    static int[] palette(int[] pix,int w,int h,int requested){
        int[] hist=new int[32768];long[] rr=new long[32768],gg=new long[32768],bb=new long[32768];
        int total=0;
        for(int y=1;y<h-1;y+=2)for(int x=1;x<w-1;x+=2){
            int i=y*w+x,c=pix[i];
            if((c>>>24)<245)continue;
            if((pix[i-1]>>>24)<245||(pix[i+1]>>>24)<245||(pix[i-w]>>>24)<245||(pix[i+w]>>>24)<245)continue;
            if(VectorEngine.dist(c,pix[i-1])>256||VectorEngine.dist(c,pix[i+1])>256||VectorEngine.dist(c,pix[i-w])>256||VectorEngine.dist(c,pix[i+w])>256)continue;
            int k=VectorEngine.bin(c);hist[k]++;rr[k]+=VectorEngine.r(c);gg[k]+=VectorEngine.g(c);bb[k]+=VectorEngine.b(c);total++;
        }
        if(total<8){
            int[] pal=VectorEngine.quantize(pix,requested==0?4:requested,VectorEngine.Profile.PHOTO).palette;
            return requested==1&&pal.length>1?Arrays.copyOf(pal,1):pal;
        }
        Integer[] keys=new Integer[32768];int n=0;
        for(int k=0;k<hist.length;k++)if(hist[k]>0)keys[n++]=k;
        Arrays.sort(keys,0,n,(a,b)->Integer.compare(hist[b],hist[a]));
        int[] cols=new int[n],weights=new int[n];
        for(int j=0;j<n;j++){int k=keys[j],v=VectorEngine.rgb((int)Math.round(rr[k]/(double)hist[k]),(int)Math.round(gg[k]/(double)hist[k]),(int)Math.round(bb[k]/(double)hist[k]));cols[j]=v;weights[j]=hist[k];}
        if(requested==1)return new int[]{cols[0]};
        if(requested>0){
            int[] sample=new int[total];int pos=0;
            for(int j=0;j<n;j++){Arrays.fill(sample,pos,pos+weights[j],cols[j]);pos+=weights[j];}
            return VectorEngine.quantize(sample,requested,VectorEngine.Profile.PHOTO).palette;
        }
        ArrayList<Integer> result=new ArrayList<>();
        boolean[] covered=new boolean[n];int remain=total;
        // Select stable peaks, each absorbing bins only within a small color distance.
        for(int j=0;j<n&&result.size()<32;j++){
            if(covered[j])continue;
            if(!result.isEmpty()&&(remain<total*.008||weights[j]<Math.max(2,total*.0008)))break;
            int c=cols[j];long r=0,g=0,b=0,m=0;
            for(int k=j;k<n;k++)if(!covered[k]&&VectorEngine.dist(c,cols[k])<=625){
                int z=weights[k];covered[k]=true;remain-=z;m+=z;r+=(long)z*VectorEngine.r(cols[k]);g+=(long)z*VectorEngine.g(cols[k]);b+=(long)z*VectorEngine.b(cols[k]);
            }
            if(m>0)result.add(VectorEngine.rgb((int)Math.round(r/(double)m),(int)Math.round(g/(double)m),(int)Math.round(b/(double)m)));
        }
        return result.stream().mapToInt(Integer::intValue).toArray();
    }
    static int[] cleanup(int[] labels,int w,int h,int colors,int cap){
        int[] out=labels.clone(),queue=new int[labels.length],votes=new int[colors+1],touched=new int[colors+1];boolean[] seen=new boolean[labels.length];
        for(int i=0;i<labels.length;i++){
            if(seen[i])continue;int c=labels[i],head=0,tail=1,n=0;queue[0]=i;seen[i]=true;boolean border=false;
            while(head<tail){
                int k=queue[head++],x=k%w,y=k/w;
                if(x==0||x==w-1||y==0||y==h-1)border=true;
                for(int d=0;d<4;d++){
                    int j=d==0?(x==0?-1:k-1):d==1?(x==w-1?-1:k+1):d==2?k-w:k+w;
                    if(j<0||j>=labels.length)continue;
                    int v=labels[j];if(v==c){if(!seen[j]){seen[j]=true;queue[tail++]=j;}}
                    else if(tail<=cap){int z=v+1;if(votes[z]++==0)touched[n++]=z;}
                }
            }
            if(tail<=cap&&!border&&n>0){
                int best=-1,max=0;for(int j=0;j<n;j++){int z=touched[j];if(votes[z]>max){best=z-1;max=votes[z];}}
                for(int j=0;j<tail;j++)out[queue[j]]=best;
            }
            for(int j=0;j<n;j++)votes[touched[j]]=0;
        }
        return out;
    }
    static VectorEngine.Result trace(int[] pix,int w,int h,int requested,int detail){
        int[] pal=palette(pix,w,h,requested);
        if(pal.length==0)return new VectorEngine.Result(w,h);
        int[] ids=new int[pix.length];
        int[] lut=new int[32768];Arrays.fill(lut,-1);
        for(int i=0;i<ids.length;i++){
            int c=pix[i];if((c>>>24)<128){ids[i]=-1;continue;}
            int k=VectorEngine.bin(c);
            // For a small palette use exact RGB rather than quantized bin centers.
            if(pal.length<=8)ids[i]=VectorEngine.nearest(c,pal,VectorEngine.Profile.PHOTO);
            else {if(lut[k]<0)lut[k]=VectorEngine.nearest(VectorEngine.rgb(((k>>10)&31)*8+4,((k>>5)&31)*8+4,(k&31)*8+4),pal,VectorEngine.Profile.PHOTO);ids[i]=lut[k];}
        }
        int cap=Math.max(1,Math.min(24,(int)((long)w*h/400000)))*(detail==3?1:2);
        ids=cleanup(ids,w,h,pal.length,cap);
        return UltraTrace.traceLabels(pix,ids,pal,w,h,detail,.25f,true,true,true);
    }
}
