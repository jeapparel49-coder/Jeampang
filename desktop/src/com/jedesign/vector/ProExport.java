package com.jedesign.vector;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import javax.imageio.ImageIO;

/** Independent RGB SVG/PDF/EPS writers. No raster embedding in vector exports. */
final class ProExport {
    static String f(double value){if(!Double.isFinite(value))throw new IllegalArgumentException("Koordinat tidak valid.");long n=Math.round(value*1000);return n==0?"0":java.math.BigDecimal.valueOf(n,3).stripTrailingZeros().toPlainString();}
    static String precision(double v){return java.math.BigDecimal.valueOf(v).setScale(9,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
    static String color(int c){return VectorEngine.hex(c);}
    static String rgb(int c){return f(VectorEngine.r(c)/255.0)+" "+f(VectorEngine.g(c)/255.0)+" "+f(VectorEngine.b(c)/255.0);}
    static float outline(VectorEngine.Layer l){return l.outline>0?l.outline:(l.gradient?0:l.seamStroke);}
    static int strokeColor(VectorEngine.Layer l){return l.outline>0?l.outlineColor:l.color;}
    static boolean eligible(VectorEngine.Layer l){return l.visible&&l.alpha>0&&!l.commands.isEmpty();}
    static void svg(ProDocument d,File file)throws IOException{
        ProDocument.atomic(file,tmp->{
            try(BufferedWriter out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tmp),StandardCharsets.UTF_8),65536)){
                out.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.1\" width=\""+f(d.widthMm)+"mm\" height=\""+f(d.heightMm)+"mm\" viewBox=\"0 0 "+d.result.width+" "+d.result.height+"\" preserveAspectRatio=\"none\">\n");
                out.write("<defs>\n");
                for(int i=0;i<d.result.layers.size();i++){VectorEngine.Layer l=d.result.layers.get(i);if(!eligible(l)||!l.gradient)continue;
                    Rectangle2D b=ProDocument.path(l).getBounds2D();double x2=l.gradientVertical?b.getX():b.getMaxX(),y2=l.gradientVertical?b.getMaxY():b.getY();
                    out.write("<linearGradient id=\"g"+i+"\" gradientUnits=\"userSpaceOnUse\" x1=\""+f(b.getX())+"\" y1=\""+f(b.getY())+"\" x2=\""+f(x2)+"\" y2=\""+f(y2)+"\"><stop offset=\"0\" stop-color=\""+color(l.color)+"\"/><stop offset=\"1\" stop-color=\""+color(l.gradientColor)+"\"/></linearGradient>\n");
                }
                out.write("</defs>\n");
                for(int i=0;i<d.result.layers.size();i++){
                    VectorEngine.Layer l=d.result.layers.get(i);if(!eligible(l))continue;
                    out.write("<path id=\"obj-"+(i+1)+"\" fill=\""+(l.gradient?"url(#g"+i+")":color(l.color))+"\" fill-rule=\"evenodd\"");
                    if(l.alpha<255)out.write(" fill-opacity=\""+f(l.alpha/255.0)+"\" stroke-opacity=\""+f(l.alpha/255.0)+"\"");
                    if(outline(l)>0)out.write(" stroke=\""+color(strokeColor(l))+"\" stroke-width=\""+f(outline(l))+"\" stroke-linecap=\"round\" stroke-linejoin=\"round\"");
                    out.write(" d=\"");
                    VectorEngine.Commands c=l.commands;
                    for(int j=0;j<c.size();j++){char t=c.type(j);out.write(t);if(t=='Z')continue;
                        for(int k=0;k<(t=='Q'?4:2);k+=2){float x=c.value(j,k),y=c.value(j,k+1);out.write(f(VectorEdit.x(l,x,y)));out.write(' ');out.write(f(VectorEdit.y(l,x,y)));out.write(' ');}
                    }
                    out.write("\"/>\n");
                }out.write("</svg>\n");
            }
        });
    }
    /** Emit paths using cubic Béziers for PDF or PostScript. */
    static void path(Writer out,VectorEngine.Layer l,boolean eps)throws IOException{
        VectorEngine.Commands c=l.commands;double x=0,y=0,sx=0,sy=0;
        for(int j=0;j<c.size();j++){
            char t=c.type(j);if(t=='Z'){out.write(eps?"closepath\n":"h\n");x=sx;y=sy;continue;}
            double ax=VectorEdit.x(l,c.value(j,0),c.value(j,1)),ay=VectorEdit.y(l,c.value(j,0),c.value(j,1));
            if(t=='M'){out.write(f(ax)+" "+f(ay)+(eps?" moveto\n":" m\n"));x=sx=ax;y=sy=ay;}
            else if(t=='L'){out.write(f(ax)+" "+f(ay)+(eps?" lineto\n":" l\n"));x=ax;y=ay;}
            else if(t=='Q'){
                double bx=VectorEdit.x(l,c.value(j,2),c.value(j,3)),by=VectorEdit.y(l,c.value(j,2),c.value(j,3));
                out.write(f(x+2*(ax-x)/3)+" "+f(y+2*(ay-y)/3)+" "+f(bx+2*(ax-bx)/3)+" "+f(by+2*(ay-by)/3)+" "+f(bx)+" "+f(by)+(eps?" curveto\n":" c\n"));x=bx;y=by;
            }
        }
    }
    static byte[] ascii(String s){return s.getBytes(StandardCharsets.US_ASCII);}
    static final class Pdf {
        final ArrayList<byte[]> objects=new ArrayList<>();
        int reserve(){objects.add(null);return objects.size();}
        int add(String s){int id=reserve();set(id,s);return id;}
        void set(int id,String s){objects.set(id-1,ascii(s));}
        int stream(byte[] data)throws IOException{
            ByteArrayOutputStream b=new ByteArrayOutputStream();b.write(ascii("<< /Length "+data.length+" /Filter /FlateDecode >>\nstream\n"));b.write(data);b.write(ascii("\nendstream"));
            int id=reserve();objects.set(id-1,b.toByteArray());return id;
        }
        void write(File file,int root)throws IOException{
            try(BufferedOutputStream raw=new BufferedOutputStream(new FileOutputStream(file))){
                byte[] head="%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n".getBytes(StandardCharsets.ISO_8859_1);
                raw.write(head);long count=head.length;long[] offsets=new long[objects.size()+1];
                for(int i=0;i<objects.size();i++){
                    byte[] obj=objects.get(i);if(obj==null)throw new IOException("Objek PDF belum lengkap.");
                    offsets[i+1]=count;byte[] pre=ascii((i+1)+" 0 obj\n"),post=ascii("\nendobj\n");raw.write(pre);raw.write(obj);raw.write(post);count+=pre.length+obj.length+post.length;
                }
                raw.write(ascii("xref\n0 "+offsets.length+"\n0000000000 65535 f \n"));
                for(int i=1;i<offsets.length;i++)raw.write(ascii(String.format(Locale.US,"%010d 00000 n \n",offsets[i])));
                raw.write(ascii("trailer\n<< /Size "+offsets.length+" /Root "+root+" 0 R >>\nstartxref\n"+count+"\n%%EOF\n"));
            }
        }
    }
    static void pdf(ProDocument d,File file)throws IOException{
        ProDocument.atomic(file,tmp->{
            Pdf pdf=new Pdf();int catalog=pdf.reserve(),pages=pdf.reserve(),page=pdf.reserve();
            double w=d.widthMm*72/25.4,h=d.heightMm*72/25.4;
            StringBuilder alphaRes=new StringBuilder(),shadeRes=new StringBuilder();
            HashMap<Integer,Integer> alphas=new HashMap<>();
            ByteArrayOutputStream compressed=new ByteArrayOutputStream();
            try(Writer out=new BufferedWriter(new OutputStreamWriter(new DeflaterOutputStream(compressed),StandardCharsets.US_ASCII),65536)){
                out.write("q\n"+precision(w/d.result.width)+" 0 0 "+precision(-h/d.result.height)+" 0 "+f(h)+" cm\n0 0 "+d.result.width+" "+d.result.height+" re W n\n1 J 1 j\n");
                for(int i=0;i<d.result.layers.size();i++){
                    VectorEngine.Layer l=d.result.layers.get(i);if(!eligible(l))continue;
                    out.write("q\n");
                    if(l.alpha<255){if(!alphas.containsKey(l.alpha)){int a=pdf.add("<< /Type /ExtGState /ca "+f(l.alpha/255.0)+" /CA "+f(l.alpha/255.0)+" >>");alphas.put(l.alpha,a);alphaRes.append("/A").append(l.alpha).append(' ').append(a).append(" 0 R ");}out.write("/A"+l.alpha+" gs\n");}
                    float stroke=outline(l);
                    if(l.gradient){
                        Rectangle2D b=ProDocument.path(l).getBounds2D();double x2=l.gradientVertical?b.getX():b.getMaxX(),y2=l.gradientVertical?b.getMaxY():b.getY();
                        if(x2!=b.getX()||y2!=b.getY()){
                            int sh=pdf.add("<< /ShadingType 2 /ColorSpace /DeviceRGB /Coords ["+f(b.getX())+" "+f(b.getY())+" "+f(x2)+" "+f(y2)+"] /Function << /FunctionType 2 /Domain [0 1] /C0 ["+rgb(l.color)+"] /C1 ["+rgb(l.gradientColor)+"] /N 1 >> /Extend [true true] >>");
                            shadeRes.append("/S").append(i).append(' ').append(sh).append(" 0 R ");
                            out.write("q\n");path(out,l,false);out.write("W* n\n/S"+i+" sh\nQ\n");
                        }else{out.write(rgb(l.color)+" rg\n");path(out,l,false);out.write("f*\n");}
                        if(stroke>0){out.write(rgb(strokeColor(l))+" RG\n"+f(stroke)+" w\n");path(out,l,false);out.write("S\n");}
                    }else{
                        out.write(rgb(l.color)+" rg\n");
                        if(stroke>0)out.write(rgb(strokeColor(l))+" RG\n"+f(stroke)+" w\n");
                        path(out,l,false);out.write(stroke>0?"B*\n":"f*\n");
                    }
                    out.write("Q\n");
                }out.write("Q\n");
            }
            int content=pdf.stream(compressed.toByteArray());
            pdf.set(catalog,"<< /Type /Catalog /Pages "+pages+" 0 R >>");
            pdf.set(pages,"<< /Type /Pages /Count 1 /Kids ["+page+" 0 R] >>");
            pdf.set(page,"<< /Type /Page /Parent "+pages+" 0 R /MediaBox [0 0 "+f(w)+" "+f(h)+"] /Resources << /ExtGState << "+alphaRes+" >> /Shading << "+shadeRes+" >> >> /Contents "+content+" 0 R >>");
            pdf.write(tmp,catalog);
        });
    }
    static void eps(ProDocument d,File file)throws IOException{
        for(VectorEngine.Layer l:d.result.layers)if(eligible(l)&&(l.gradient||l.alpha<255))throw new IOException("EPS versi ini hanya untuk warna solid tanpa transparansi. Gunakan PDF atau SVG untuk gradasi/transparansi.");
        ProDocument.atomic(file,tmp->{
            try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tmp),StandardCharsets.US_ASCII),65536)){
                double w=d.widthMm*72/25.4,h=d.heightMm*72/25.4;
                out.write("%!PS-Adobe-3.0 EPSF-3.0\n%%Creator: JE DESIGN VECTOR PRO\n%%BoundingBox: 0 0 "+(int)Math.ceil(w)+" "+(int)Math.ceil(h)+"\n%%HiResBoundingBox: 0 0 "+f(w)+" "+f(h)+"\n%%LanguageLevel: 2\n%%EndComments\ngsave\n0 "+f(h)+" translate\n"+precision(w/d.result.width)+" "+precision(-h/d.result.height)+" scale\nnewpath 0 0 moveto "+d.result.width+" 0 lineto "+d.result.width+" "+d.result.height+" lineto 0 "+d.result.height+" lineto closepath clip newpath\n1 setlinecap 1 setlinejoin\n");
                for(VectorEngine.Layer l:d.result.layers){if(!eligible(l))continue;out.write("newpath\n");path(out,l,true);
                    float stroke=outline(l);if(stroke>0)out.write("gsave\n");out.write(rgb(l.color)+" setrgbcolor eofill\n");
                    if(stroke>0)out.write("grestore\n"+rgb(strokeColor(l))+" setrgbcolor "+f(stroke)+" setlinewidth stroke\n");
                }out.write("grestore\nshowpage\n%%EOF\n");
            }
        });
    }
    static void png(ProDocument d,File file,int dpi)throws IOException{
        long w=Math.max(1,Math.round(d.widthMm*dpi/25.4)),h=Math.max(1,Math.round(d.heightMm*dpi/25.4));
        if(w>16000||h>16000||w*h>35_000_000L)throw new IOException("PNG terlalu besar. Kurangi DPI atau gunakan PDF/SVG vektor.");
        ProDocument.atomic(file,tmp->{
            BufferedImage b=new BufferedImage((int)w,(int)h,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g=b.createGraphics();try{g.scale(w/(double)d.result.width,h/(double)d.result.height);ProDocument.render(g,d.result);}finally{g.dispose();}
            if(!ImageIO.write(b,"png",tmp))throw new IOException("PNG tidak dapat disimpan.");
        });
    }
}
