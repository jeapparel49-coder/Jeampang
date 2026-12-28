package com.jedesign.vector;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import javax.swing.*;

public final class UltraTraceTest {
    static void require(boolean b,String what){if(!b)throw new AssertionError(what);}
    static VectorEngine.Result trace(BufferedImage b,int n){return ProDocument.trace(b,n,3,false,VectorEngine.Profile.ULTRA,false);}
    static int count(VectorEngine.Result r){int n=0;for(var l:r.layers)n+=l.commands.size();return n;}
    public static void main(String[] args)throws Exception{
        BufferedImage im=new BufferedImage(320,240,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,320,240);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.BLACK);g.fill(new Ellipse2D.Double(26,24,268,192));
        g.setColor(new Color(0xffeac52e));g.fill(new Ellipse2D.Double(32,30,256,180));
        g.setColor(new Color(0xffbe3128));g.fill(new RoundRectangle2D.Double(86,68,148,104,24,24));
        g.setColor(Color.WHITE);g.fill(new Ellipse2D.Double(100,93,55,46));g.fill(new Ellipse2D.Double(165,93,55,46));g.setColor(Color.BLACK);g.fill(new Ellipse2D.Double(116,103,26,26));g.fill(new Ellipse2D.Double(181,103,26,26));
        g.dispose();
        // Compression-like, near-tone source noise.
        Random rand=new Random(22);
        for(int y=0;y<240;y++)for(int x=0;x<320;x++){
            int c=im.getRGB(x,y);if(rand.nextInt(3)!=0)continue;
            int d=rand.nextInt(19)-9;
            im.setRGB(x,y,VectorEngine.rgb(clamp(VectorEngine.r(c)+d),clamp(VectorEngine.g(c)+d),clamp(VectorEngine.b(c)+d)));
        }
        var old=ProDocument.trace(im,32,3,false,VectorEngine.Profile.ILLUSTRATION,false);
        var r=trace(im,32);System.out.printf("Noisy illustration: commands %d -> %d%n",count(old),count(r));
        require(count(r)<count(old),"Reduced fragmentation");require(r.layers.size()<=32,"Palette max");
        BufferedImage b=IllustrationTest.render(r);require(IllustrationTest.error(im,b)<22,"Color deviation bounded");
        require(VectorEngine.dist(b.getRGB(15,15),Color.WHITE.getRGB())<1600,"White exterior");
        require(VectorEngine.dist(b.getRGB(130,115),Color.BLACK.getRGB())<1800,"Dark eye retained");
        require(r.svg(210).contains("q")&&!r.svg(210).contains("<image"),"True vector curves");
        // Transparent opening, small image, solid contrasting lines.
        BufferedImage hole=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);g=hole.createGraphics();
        g.setColor(Color.RED);g.fillRect(6,6,34,68);g.setColor(Color.BLUE);g.fillRect(40,6,34,68);g.setComposite(AlphaComposite.Clear);g.fillRect(32,32,16,16);g.dispose();
        var h=IllustrationTest.render(trace(hole,8));require((h.getRGB(2,2)>>>24)==0&&(h.getRGB(40,40)>>>24)==0,"Transparent hole");
        require((h.getRGB(39,15)>>>24)>235&&(h.getRGB(40,15)>>>24)>235,"No internal seam");
        BufferedImage pixel=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);pixel.setRGB(0,0,0xffbe3128);require(trace(pixel,8).contourCount()>0,"One pixel image");
        BufferedImage line=new BufferedImage(96,64,BufferedImage.TYPE_INT_ARGB);g=line.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,96,64);g.setColor(Color.BLACK);g.drawLine(4,32,90,32);g.dispose();
        require(VectorEngine.r(IllustrationTest.render(trace(line,8)).getRGB(45,32))<160,"Thin black line");
        for(int i=0;i<18;i++){
            int[] pixels=new int[36*41];int[] cs={0,0xff000000,0xffffffff,0xffbf2233,0xff18458b};
            for(int j=0;j<pixels.length;j++)pixels[j]=cs[rand.nextInt(cs.length)];
            require(VectorEngine.trace(pixels,36,41,5,3,false,VectorEngine.Profile.ULTRA).contourCount()>0,"Closed graph");
        }
        File dir=new File(args.length>0?args[0]:"ultra-test");dir.mkdirs();
        ProDocument d=ProDocument.fromImage(im);d.setTrace(r);ProDocument.saveProject(d,new File(dir,"ultra.jevp"));var re=ProDocument.openProject(new File(dir,"ultra.jevp"));
        require(count(re.result)==count(r),"Project roundtrip");ProExport.svg(re,new File(dir,"ultra.svg"));ProExport.pdf(re,new File(dir,"ultra.pdf"));
        SwingUtilities.invokeAndWait(()->{ProApp app=new ProApp();require(app.profile.getSelectedIndex()==5&&app.detail.getSelectedIndex()==3&&((Number)app.count.getValue()).intValue()==32,"Default");app.profile.setSelectedIndex(4);require(((Number)app.count.getValue()).intValue()==64,"V2.1 intact");});
        System.out.println("PASS: Ultra Precision, curves, noise reduction, holes, line, transparency, SVG/PDF and project.");
    }
    static int clamp(int x){return Math.max(0,Math.min(255,x));}
}
