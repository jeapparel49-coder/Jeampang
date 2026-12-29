package com.jedesign.vector;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;

/** The desktop model uses the same compact paths as Android. Style edits share geometry. */
final class ProDocument {
    static final int MAX_SIDE=4096, MAX_PIXELS=4000000, MAX_COMMANDS=2000000;
    static final int CLASSIC_PIXELS=1800000, HD_PIXELS=3200000, LOGO_HD_PIXELS=8000000, LOGO_HD_SIDE=8192;
    static final class TextSpec {
        final String text,font;final int style;final float size;
        TextSpec(String text,String font,int style,float size){this.text=text;this.font=font;this.style=style;this.size=size;}
    }
    static final class State {
        final VectorEngine.Result result;
        final ArrayList<VectorEngine.Layer> layers;
        final double widthMm,heightMm;
        State(ProDocument d){result=d.result;layers=new ArrayList<>(d.result.layers);widthMm=d.widthMm;heightMm=d.heightMm;}
    }
    VectorEngine.Result result;
    BufferedImage source;
    double widthMm=210,heightMm=297;
    boolean dirty;
    final ArrayDeque<State> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    ProDocument(int w,int h){result=new VectorEngine.Result(w,h);}
    static ProDocument fromImage(BufferedImage b){
        ProDocument d=new ProDocument(b.getWidth(),b.getHeight());d.source=b;d.heightMm=d.widthMm*b.getHeight()/b.getWidth();return d;
    }
    static BufferedImage readImage(File file)throws IOException{return readImage(file,false);}
    static BufferedImage readImage(File file,boolean logoHD)throws IOException{return readImageData(file,logoHD).image();}
    record ImageImport(BufferedImage image,int originalWidth,int originalHeight){}
    static ImageImport readImageData(File file,boolean logoHD)throws IOException{
        try(ImageInputStream stream=ImageIO.createImageInputStream(file)){
            if(stream==null)throw new IOException("File gambar tidak dapat dibuka.");
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())throw new IOException("Format belum didukung; gunakan PNG, JPG atau BMP.");
            ImageReader reader=readers.next();
            try{reader.setInput(stream,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);
                if(w<1||h<1||w>100000||h>100000)throw new IOException("Ukuran gambar tidak valid.");
                float k=(float)Math.min(1,Math.min((logoHD?LOGO_HD_SIDE:MAX_SIDE)/(double)Math.max(w,h),Math.sqrt((logoHD?LOGO_HD_PIXELS:MAX_PIXELS)/(double)((long)w*h))));
                int sub=Math.max(1,Math.max((int)Math.floor(1/k),(int)Math.ceil(Math.sqrt((long)w*h/(logoHD?16000000.0:8000000.0)))));
                ImageReadParam p=reader.getDefaultReadParam();p.setSourceSubsampling(sub,sub,0,0);
                BufferedImage b=reader.read(0,p);
                if(b==null)throw new IOException("Gambar tidak dapat dibaca.");
                int tw=Math.max(1,Math.round(w*k)),th=Math.max(1,Math.round(h*k));
                return new ImageImport(scale(b,tw,th),w,h);
            }finally{reader.dispose();}
        }
    }
    static BufferedImage scale(BufferedImage b,int w,int h){
        if(b.getWidth()==w&&b.getHeight()==h&&b.getType()==BufferedImage.TYPE_INT_ARGB)return b;
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(b,0,0,w,h,null);g.dispose();return out;
    }
    static VectorEngine.Result trace(BufferedImage input,int colors,int detail,boolean mono){
        return trace(input,colors,detail,mono,VectorEngine.Profile.CLASSIC,false);
    }
    static VectorEngine.Result trace(BufferedImage input,int colors,int detail,boolean mono,VectorEngine.Profile profile,boolean sharpen){
        int max=profile==VectorEngine.Profile.LOGO_HD?new int[]{1600,3000,5000,8192}[detail]:profile==VectorEngine.Profile.CLASSIC?new int[]{600,1100,1700,2400}[detail]:new int[]{800,1500,2400,4096}[detail];
        int cap=profile==VectorEngine.Profile.LOGO_HD?LOGO_HD_PIXELS:profile==VectorEngine.Profile.CLASSIC?CLASSIC_PIXELS:HD_PIXELS;
        float k=(float)Math.min(1,Math.min(max/(double)Math.max(input.getWidth(),input.getHeight()),Math.sqrt(cap/(double)((long)input.getWidth()*input.getHeight()))));
        for(int attempt=0;attempt<4;attempt++){
            int w=Math.max(1,Math.round(input.getWidth()*k)),h=Math.max(1,Math.round(input.getHeight()*k));
            BufferedImage img=scale(input,w,h);
            int[] pix=img.getRGB(0,0,w,h,null,0,w);
            if(sharpen&&profile==VectorEngine.Profile.PHOTO&&!mono)pix=sharpenPixels(pix,w,h);
            try{return VectorEngine.trace(pix,w,h,colors,detail,mono,profile);}
            catch(IllegalArgumentException e){if(attempt==3||!String.valueOf(e.getMessage()).contains("terlalu rumit"))throw e;k*=.76f;}
        }
        throw new IllegalStateException();
    }
    // Mild luminance sharpening with a limited correction. No fictitious
    // details; preserve alpha edges and avoid modifying the original image.
    static int[] sharpenPixels(int[] pix,int w,int h){
        int[] out=pix.clone();
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            int i=y*w+x,c=pix[i],a=c>>>24;if(a<240)continue;
            int l=pix[i-1],r=pix[i+1],u=pix[i-w],d=pix[i+w];
            if((l>>>24)<240||(r>>>24)<240||(u>>>24)<240||(d>>>24)<240)continue;
            int delta=luma(c)-(luma(l)+luma(r)+luma(u)+luma(d)+2)/4;
            if(Math.abs(delta)<4)continue;
            int n=Math.max(-24,Math.min(24,Math.round(delta*.6f)));
            out[i]=(a<<24)|(clamp(VectorEngine.r(c)+n)<<16)|(clamp(VectorEngine.g(c)+n)<<8)|clamp(VectorEngine.b(c)+n);
        }
        return out;
    }
    private static int luma(int c){return (77*VectorEngine.r(c)+150*VectorEngine.g(c)+29*VectorEngine.b(c)+128)>>8;}
    private static int clamp(int a){return Math.max(0,Math.min(255,a));}
    void checkpoint(){
        undo.addLast(new State(this));redo.clear();dirty=true;
        while(undo.size()>20)undo.removeFirst();
        // Geometry shared by style changes; bound retained unique path-command storage.
        while(undo.size()>1&&historyBytes()>96L*1024*1024)undo.removeFirst();
    }
    private long historyBytes(){
        IdentityHashMap<VectorEngine.Commands,Boolean> seen=new IdentityHashMap<>();
        for(VectorEngine.Layer l:result.layers)seen.put(l.commands,true);
        long count=0;for(State s:undo)for(VectorEngine.Layer l:s.layers)if(seen.put(l.commands,true)==null)count+=34L*l.commands.size();return count;
    }
    void restore(boolean forward){
        ArrayDeque<State> from=forward?redo:undo,to=forward?undo:redo;if(from.isEmpty())return;
        to.addLast(new State(this));State s=from.removeLast();result=s.result;result.layers.clear();result.layers.addAll(s.layers);widthMm=s.widthMm;heightMm=s.heightMm;dirty=true;
    }
    void setTrace(VectorEngine.Result r){
        checkpoint();result=r;
    }
    void setPrint(double w,double h){if(!Double.isFinite(w)||!Double.isFinite(h)||w<1||h<1||w>5000||h>5000)throw new IllegalArgumentException("Dimensi cetak harus 1–5000 mm.");checkpoint();widthMm=w;heightMm=h;}
    static Path2D.Float path(VectorEngine.Layer l){
        Path2D.Float p=new Path2D.Float(Path2D.WIND_EVEN_ODD);VectorEngine.Commands c=l.commands;
        for(int i=0;i<c.size();i++){char t=c.type(i);if(t=='Z'){p.closePath();continue;}
            float a=c.value(i,0),b=c.value(i,1);float x=VectorEdit.x(l,a,b),y=VectorEdit.y(l,a,b);
            if(t=='M')p.moveTo(x,y);else if(t=='L')p.lineTo(x,y);else if(t=='Q')p.quadTo(x,y,VectorEdit.x(l,c.value(i,2),c.value(i,3)),VectorEdit.y(l,c.value(i,2),c.value(i,3)));
        }return p;
    }
    static int[] gradientColors(VectorEngine.Layer l){return new int[]{l.color,l.gradientColor};}
    static Color awt(int rgb){return new Color(rgb&0xffffff);}
    static Paint fillPaint(VectorEngine.Layer l,Rectangle2D bounds){
        if(!l.gradient)return awt(l.color);
        float x1=(float)bounds.getX(),y1=(float)bounds.getY();
        float x2=l.gradientVertical?x1:(float)bounds.getMaxX(),y2=l.gradientVertical?(float)bounds.getMaxY():y1;
        if(x1==x2&&y1==y2)return awt(l.color);
        return new GradientPaint(x1,y1,awt(l.color),x2,y2,awt(l.gradientColor));
    }
    static void renderLayer(Graphics2D g,VectorEngine.Layer l,Shape path){
        if(!l.visible||l.alpha==0)return;
        Composite saved=g.getComposite();g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,l.alpha/255f));
        Rectangle2D bounds=path.getBounds2D();g.setPaint(fillPaint(l,bounds));g.fill(path);
        float stroke=l.outline>0?l.outline:(l.gradient?0:l.seamStroke);
        if(stroke>0){g.setPaint(l.outline>0?awt(l.outlineColor):fillPaint(l,bounds));g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(path);}
        g.setComposite(saved);
    }
    static void render(Graphics2D g,VectorEngine.Result r){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(VectorEngine.Layer l:r.layers)if(l.visible&&l.alpha>0)renderLayer(g,l,path(l));
    }
    static VectorEngine.Layer textLayer(TextSpec spec,int color){
        Font font=new Font(spec.font,spec.style,1).deriveFont(spec.size);
        FontRenderContext frc=new FontRenderContext(new AffineTransform(),true,true);
        VectorEngine.Layer l=new VectorEngine.Layer(color);l.textSpec=spec;
        float baseline=font.getLineMetrics("Ag",frc).getAscent();
        float lineHeight=font.getLineMetrics("Ag",frc).getHeight();
        for(String line:spec.text.split("\\R",-1)){
            if(!line.isEmpty()){
                Shape outline=new java.awt.font.TextLayout(line,font,frc).getOutline(AffineTransform.getTranslateInstance(0,baseline));
                appendShape(l,outline);
            }
            baseline+=lineHeight;
        }
        if(l.commands.isEmpty())throw new IllegalArgumentException("Teks kosong.");
        return l;
    }
    /** AWT fonts may include cubic curves; approximate each by four quadratic pieces. */
    static void appendShape(VectorEngine.Layer l,Shape shape){
        PathIterator it=shape.getPathIterator(null);float[] a=new float[6];float x=0,y=0;
        while(!it.isDone()){
            switch(it.currentSegment(a)){
                case PathIterator.SEG_MOVETO:l.commands.add('M',a[0],a[1]);x=a[0];y=a[1];break;
                case PathIterator.SEG_LINETO:l.commands.add('L',a[0],a[1]);x=a[0];y=a[1];break;
                case PathIterator.SEG_QUADTO:l.commands.add('Q',a[0],a[1],a[2],a[3]);x=a[2];y=a[3];break;
                case PathIterator.SEG_CUBICTO:
                    float px=x,py=y;
                    for(int j=1;j<=4;j++){
                        float t=j/4f,m=(j-.5f)/4f,ex=cubic(x,a[0],a[2],a[4],t),ey=cubic(y,a[1],a[3],a[5],t);
                        float mx=cubic(x,a[0],a[2],a[4],m),my=cubic(y,a[1],a[3],a[5],m);
                        l.commands.add('Q',2*mx-(px+ex)/2,2*my-(py+ey)/2,ex,ey);px=ex;py=ey;
                    }
                    x=a[4];y=a[5];break;
                case PathIterator.SEG_CLOSE:l.commands.add('Z');l.contours++;break;
            }it.next();
        }
    }
    static float cubic(float a,float b,float c,float d,float t){float u=1-t;return u*u*u*a+3*u*u*t*b+3*u*t*t*c+t*t*t*d;}
    static VectorEngine.Layer editText(VectorEngine.Layer old,TextSpec spec){
        VectorEngine.Layer newText=textLayer(spec,old.color);
        VectorEngine.Layer updated=VectorEdit.style(old,newText.commands,newText.contours);updated.textSpec=spec;return updated;
    }
    /** Move the chosen endpoint or quadratic control in document coordinates. */
    static VectorEngine.Layer node(VectorEngine.Layer l,int command,int pair,float worldX,float worldY){
        float[] local=VectorEdit.local(l,worldX,worldY);if(local==null)throw new IllegalArgumentException("Transformasi tidak valid.");
        VectorEngine.Commands out=new VectorEngine.Commands();
        for(int i=0;i<l.commands.size();i++){char t=l.commands.type(i);if(t=='Z'){out.add(t);continue;}
            float[] vals=t=='Q'?new float[]{l.commands.value(i,0),l.commands.value(i,1),l.commands.value(i,2),l.commands.value(i,3)}:new float[]{l.commands.value(i,0),l.commands.value(i,1)};
            if(i==command&&pair>=0&&pair+1<vals.length){vals[pair]=local[0];vals[pair+1]=local[1];}
            out.add(t,vals);
        }
        VectorEngine.Layer q=VectorEdit.style(l,out,l.contours);q.textSpec=null;return q;
    }
    static void saveProject(ProDocument d,File file)throws IOException{
        atomic(file,tmp->{
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(tmp))))){
                out.writeUTF("JE-VECTOR-PRO-1");out.writeInt(d.result.width);out.writeInt(d.result.height);out.writeDouble(d.widthMm);out.writeDouble(d.heightMm);
                out.writeBoolean(d.source!=null);if(d.source!=null){
                    ByteArrayOutputStream b=new ByteArrayOutputStream();
                    if(!ImageIO.write(d.source,"png",b))throw new IOException("Gagal menyimpan sumber.");
                    byte[] data=b.toByteArray();if(data.length>40*1024*1024)throw new IOException("Gambar sumber terlalu besar untuk proyek.");out.writeInt(data.length);out.write(data);
                }
                out.writeInt(d.result.layers.size());
                for(VectorEngine.Layer l:d.result.layers){
                    out.writeInt(l.color);out.writeBoolean(l.visible);out.writeInt(l.alpha);out.writeFloat(l.seamStroke);out.writeFloat(l.outline);out.writeInt(l.outlineColor);
                    out.writeFloat(l.a);out.writeFloat(l.b);out.writeFloat(l.c);out.writeFloat(l.d);out.writeFloat(l.tx);out.writeFloat(l.ty);
                    out.writeBoolean(l.gradient);out.writeInt(l.gradientColor);out.writeBoolean(l.gradientVertical);
                    out.writeBoolean(l.textSpec!=null);if(l.textSpec!=null){out.writeUTF(l.textSpec.text);out.writeUTF(l.textSpec.font);out.writeInt(l.textSpec.style);out.writeFloat(l.textSpec.size);}
                    out.writeInt(l.commands.size());
                    for(int i=0;i<l.commands.size();i++){char t=l.commands.type(i);out.writeByte(t);for(int k=0;k<(t=='Q'?4:t=='Z'?0:2);k++)out.writeFloat(l.commands.value(i,k));}
                }
            }
        });
    }
    static ProDocument openProject(File file)throws IOException{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(file))))){
            if(!"JE-VECTOR-PRO-1".equals(in.readUTF()))throw new IOException("Bukan proyek JE VECTOR PRO yang didukung.");
            int w=in.readInt(),h=in.readInt();if(w<1||h<1||w>10000||h>10000)throw new IOException("Dimensi proyek tidak sah.");
            ProDocument d=new ProDocument(w,h);d.widthMm=in.readDouble();d.heightMm=in.readDouble();
            if(!Double.isFinite(d.widthMm)||!Double.isFinite(d.heightMm)||d.widthMm<1||d.widthMm>5000||d.heightMm<1||d.heightMm>5000)throw new IOException("Ukuran cetak tidak valid.");
            if(in.readBoolean()){
                int n=in.readInt();if(n<1||n>40*1024*1024)throw new IOException("Gambar sumber terlalu besar.");
                byte[] data=new byte[n];in.readFully(data);
                try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(data))){
                    Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new IOException("Sumber proyek rusak.");
                    ImageReader reader=readers.next();try{reader.setInput(stream,true,true);int sw=reader.getWidth(0),sh=reader.getHeight(0);if(sw<1||sh<1||sw>LOGO_HD_SIDE||sh>LOGO_HD_SIDE||(long)sw*sh>LOGO_HD_PIXELS+LOGO_HD_SIDE)throw new IOException("Sumber proyek terlalu besar.");d.source=reader.read(0);}finally{reader.dispose();}
                }
            }
            int count=in.readInt();if(count<0||count>4096)throw new IOException("Jumlah layer terlalu besar.");long commands=0;
            for(int i=0;i<count;i++){
                VectorEngine.Layer l=new VectorEngine.Layer(in.readInt());l.visible=in.readBoolean();l.alpha=in.readInt();if(l.alpha<0||l.alpha>255)throw new IOException("Opasitas rusak.");
                l.seamStroke=finite(in.readFloat());l.outline=finite(in.readFloat());l.outlineColor=in.readInt();if(l.seamStroke<0||l.outline<0)throw new IOException("Lebar garis rusak.");
                l.a=finite(in.readFloat());l.b=finite(in.readFloat());l.c=finite(in.readFloat());l.d=finite(in.readFloat());l.tx=finite(in.readFloat());l.ty=finite(in.readFloat());
                l.gradient=in.readBoolean();l.gradientColor=in.readInt();l.gradientVertical=in.readBoolean();
                if(in.readBoolean()){String text=in.readUTF(),font=in.readUTF();int style=in.readInt();float size=finite(in.readFloat());if(text.length()>4096||size<=0||size>10000)throw new IOException("Teks proyek rusak.");l.textSpec=new TextSpec(text,font,style,size);}
                int n=in.readInt();if(n<0||(commands+=n)>MAX_COMMANDS)throw new IOException("Proyek terlalu kompleks.");boolean open=false;
                for(int j=0;j<n;j++){char t=(char)in.readUnsignedByte();if(t=='M'){if(open)throw new IOException("Jalur tidak tertutup.");open=true;}else if(t=='Z'){if(!open)throw new IOException("Jalur rusak.");open=false;l.contours++;}else if((t!='L'&&t!='Q')||!open)throw new IOException("Perintah jalur rusak.");
                    float[] p=new float[t=='Q'?4:t=='Z'?0:2];for(int k=0;k<p.length;k++)p[k]=finite(in.readFloat());l.commands.add(t,p);
                }
                if(open)throw new IOException("Jalur tidak tertutup.");d.result.layers.add(l);
            }if(in.read()!=-1)throw new IOException("Data tambahan dalam proyek.");return d;
        }
    }
    private static float finite(float n)throws IOException{if(!Float.isFinite(n)||Math.abs(n)>1e8f)throw new IOException("Koordinat proyek rusak.");return n;}
    interface WriterAction{void write(File f)throws IOException;}
    static void atomic(File target,WriterAction action)throws IOException{
        File abs=target.getAbsoluteFile();File folder=abs.getParentFile();
        File tmp=File.createTempFile(".je-vector-",".tmp",folder);
        try{action.write(tmp);try{Files.move(tmp.toPath(),abs.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp.toPath(),abs.toPath(),StandardCopyOption.REPLACE_EXISTING);}}
        finally{if(tmp.exists())tmp.delete();}
    }
}
