package com.jedesign.vector;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.Arrays;

public final class HighResTraceTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static BufferedImage render(VectorEngine.Result r,int w,int h){
        BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=b.createGraphics();g.scale(w/(double)r.width,h/(double)r.height);ProDocument.render(g,r);g.dispose();return b;
    }
    static VectorEngine.Result trace(BufferedImage im,int colors){return ProDocument.trace(im,colors,3,false,VectorEngine.Profile.LOGO_HD,false);}
    static void near(BufferedImage b,int x,int y,int c){check((b.getRGB(x,y)>>>24)>240&&VectorEngine.dist(b.getRGB(x,y),c)<600,"Color at "+x+","+y);}
    public static void main(String[] args)throws Exception{
        File dir=new File(args.length==0?"logo-hd-test":args[0]);dir.mkdirs();
        BufferedImage im=new BufferedImage(280,160,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int ink=0xff373435,red=0xffed3237,blue=0xff3e4095,white=0xfffefefe;
        g.setColor(new Color(ink));g.fill(new RoundRectangle2D.Double(9.3,11.4,261,137,39,39));
        g.setColor(new Color(white));g.fill(new RoundRectangle2D.Double(16,18,248,124,32,32));
        g.setColor(new Color(red));g.fill(new Ellipse2D.Double(28.4,31.2,97.2,98.1));
        g.setColor(new Color(blue));g.fillRect(144,35,95,90);
        g.setComposite(AlphaComposite.Clear);g.fill(new Ellipse2D.Double(56,60,40,40));g.dispose();
        int[] original=im.getRGB(0,0,280,160,null,0,280);
        var r=trace(im,0);
        check(Arrays.equals(original,im.getRGB(0,0,280,160,null,0,280)),"Source unchanged");
        check(r.layers.size()==4,"Auto palette learns four stable inks");
        check(trace(im,4).layers.size()==4,"Manual palette");
        check(trace(im,1).layers.size()==1,"Single color");
        BufferedImage b=render(r,280,160);near(b,40,80,red);near(b,170,50,blue);near(b,133,60,white);near(b,140,14,ink);
        check((b.getRGB(0,0)>>>24)==0&&(b.getRGB(76,80)>>>24)==0,"Transparent background and counter explicitly retained");
        check(r.svg(210).contains("q")&&!r.svg(210).contains("<image"),"Curves only");check(r.contourCount()<30,"Few clean paths");
        BufferedImage line=new BufferedImage(120,80,BufferedImage.TYPE_INT_ARGB);
        g=line.createGraphics();g.setColor(Color.BLACK);g.drawLine(8,39,110,39);g.dispose();
        check((render(trace(line,0),120,80).getRGB(60,39)>>>24)>100,"Long thin ink retained");
        check(trace(new BufferedImage(15,15,BufferedImage.TYPE_INT_ARGB),0).contourCount()==0,"Empty alpha");
        // Alpha edge interpolation uses coverage, not RGB noise or a pixel-stair threshold.
        int[] grid={0,-1,0,-1},rgb={0xc8373435,0x40373435,0xc8373435,0x40373435};
        VectorEngine.Point pt=UltraTrace.point(grid,rgb,2,0,0,0,new int[]{ink},100,100,true);
        check(Math.abs(pt.x-Math.max(0,(128-200)/(double)(64-200)-.5))<.001,"Alpha interpolation");
        // Tiny clutter can disappear, while substantial holes and disconnected details stay.
        int[] ids=new int[40*40];Arrays.fill(ids,0);ids[8*40+8]=1;for(int y=16;y<21;y++)for(int x=16;x<21;x++)ids[y*40+x]=-1;
        int[] cleaned=HighResTrace.cleanup(ids,40,40,2,4);
        check(cleaned[8*40+8]==0&&cleaned[18*40+18]==-1,"Micro fragments only; real opening retained");
        // High-res import and project roundtrip without exceeding the explicit cap.
        BufferedImage large=new BufferedImage(4800,1100,BufferedImage.TYPE_INT_ARGB);
        g=large.createGraphics();g.setColor(new Color(blue));g.fillRoundRect(30,40,4700,1000,90,90);g.dispose();
        File src=new File(dir,"large.png");ImageIO.write(large,"png",src);
        BufferedImage old=ProDocument.readImage(src),hd=ProDocument.readImage(src,true);
        check(old.getWidth()<=4096&&hd.getWidth()==4800&&hd.getHeight()==1100,"Separate high-resolution import");
        var high=trace(hd,0);check(high.width==4800&&high.height==1100,"HD grid above old limit");
        ProDocument doc=ProDocument.fromImage(hd);double printWidth=doc.widthMm,printHeight=doc.heightMm;doc.setTrace(high);
        check(doc.widthMm==printWidth&&doc.heightMm==printHeight,"Print size retained");
        File project=new File(dir,"high.jevp");ProDocument.saveProject(doc,project);
        ProDocument reopened=ProDocument.openProject(project);
        check(reopened.source.getWidth()==4800&&reopened.result.width==4800&&reopened.result.contourCount()==high.contourCount(),"High-res project roundtrip");
        ProExport.pdf(reopened,new File(dir,"high.pdf"));ProExport.svg(reopened,new File(dir,"high.svg"));
        SwingUtilities.invokeAndWait(()->{
            ProApp app=new ProApp();check(app.profile.getSelectedIndex()==9,"Old illustration default retained");
            app.profile.setSelectedIndex(10);check(((Number)app.count.getValue()).intValue()==0&&app.detail.getSelectedIndex()==3&&!app.mono.isEnabled(),"Auto logo preset");
            app.profile.setSelectedIndex(9);check(((Number)app.count.getValue()).intValue()==32&&app.mono.isEnabled(),"Previous modes retained");
        });
        System.out.println("PASS: Logo HD, auto/manual palette, alpha, holes, thin line, micro cleanup, high-res import/project/PDF/SVG, UI.");
    }
}
