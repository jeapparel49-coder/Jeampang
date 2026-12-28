package com.jedesign.vector;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.Random;
import javax.swing.*;

public class IllustrationTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static BufferedImage render(VectorEngine.Result r){BufferedImage b=new BufferedImage(r.width,r.height,BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();ProDocument.render(g,r);g.dispose();return b;}
    static double error(BufferedImage a,BufferedImage b){
        double sum=0;int n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++){int c=a.getRGB(x,y);if((c>>>24)<250)continue;sum+=VectorEngine.dist(c,b.getRGB(x,y));n+=3;}return Math.sqrt(sum/n);
    }
    public static void main(String[] args)throws Exception{
        BufferedImage art=new BufferedImage(360,300,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=art.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);g.fillRect(0,0,360,300);
        g.setColor(new Color(0xff162335));g.fill(new Ellipse2D.Double(36.4,27.7,288.2,242.4));
        g.setPaint(new GradientPaint(0,20,new Color(0xff3559a0),300,260,new Color(0xff162547)));g.fill(new Ellipse2D.Double(42,33,276,230));
        g.setColor(new Color(0xffffbd31));g.setStroke(new BasicStroke(5));g.draw(new Ellipse2D.Double(49.2,40.7,262.2,214.6));
        g.setColor(new Color(0xffde4b33));g.fill(new RoundRectangle2D.Double(80,85,200,126,38,38));
        g.setColor(new Color(0xffffe1aa));g.fill(new Ellipse2D.Double(102,102,62,53));g.fill(new Ellipse2D.Double(196,102,62,53));
        g.setColor(Color.BLACK);g.fill(new Ellipse2D.Double(117,113,26,29));g.fill(new Ellipse2D.Double(211,113,26,29));
        g.setColor(Color.WHITE);g.fill(new Ellipse2D.Double(123,118,9,9));g.fill(new Ellipse2D.Double(217,118,9,9));
        g.setStroke(new BasicStroke(1.7f));g.draw(new Line2D.Double(103,184,251,174));g.dispose();
        VectorEngine.Result old=ProDocument.trace(art,64,3,false,VectorEngine.Profile.PRECISION,false);
        VectorEngine.Result result=ProDocument.trace(art,64,3,false,VectorEngine.Profile.ILLUSTRATION,false);
        BufferedImage out=render(result);double eOld=error(art,render(old)),eNew=error(art,out);
        System.out.printf("Illustration synthetic RGB RMSE: %.3f -> %.3f%n",eOld,eNew);
        check(eNew<12,"Color fidelity");check(result.layers.size()<=64,"Color limit");
        int curves=0;for(VectorEngine.Layer l:result.layers)for(int i=0;i<l.commands.size();i++){if(l.commands.type(i)=='Q')curves++;check(l.commands.type(i)=='M'||l.commands.type(i)=='L'||l.commands.type(i)=='Q'||l.commands.type(i)=='Z',"Valid vector command");}
        check(curves>20,"Fitted curves created");check((out.getRGB(180,145)>>>24)>220,"Opaque shape");
        // A three-color junction and transparent hole: avoid open paths.
        BufferedImage alpha=new BufferedImage(80,80,BufferedImage.TYPE_INT_ARGB);g=alpha.createGraphics();
        g.setColor(Color.RED);g.fillRect(8,8,32,64);g.setColor(Color.GREEN);g.fillRect(40,8,32,32);g.setColor(Color.BLUE);g.fillRect(40,40,32,32);g.setComposite(AlphaComposite.Clear);g.fillRect(31,31,18,18);g.dispose();
        VectorEngine.Result ar=ProDocument.trace(alpha,8,3,false,VectorEngine.Profile.ILLUSTRATION,false);BufferedImage a=render(ar);
        check((a.getRGB(2,2)>>>24)==0&&(a.getRGB(40,40)>>>24)==0,"Transparent exterior and hole");
        check(VectorEngine.dist(a.getRGB(20,20),Color.RED.getRGB())<100&&VectorEngine.dist(a.getRGB(60,20),Color.GREEN.getRGB())<100,"Flat colors intact");
        // Near every possible ambiguous cell, including diagonals and alpha.
        Random random=new Random(834);int[] colors={0,0xff000000,0xffffffff,0xffed2024,0xff24a036,0xff225acc};
        for(int test=0;test<20;test++){int[] p=new int[49*38];for(int i=0;i<p.length;i++)p[i]=colors[random.nextInt(colors.length)];VectorEngine.Result r=VectorEngine.trace(p,49,38,6,3,false,VectorEngine.Profile.ILLUSTRATION);check(r.contourCount()>0,"Closed raster topology");}
        File dir=new File(args.length>0?args[0]:"illustration-test");dir.mkdirs();
        ProDocument d=ProDocument.fromImage(art);d.setTrace(result);
        ProDocument.saveProject(d,new File(dir,"illustration.jevp"));ProDocument read=ProDocument.openProject(new File(dir,"illustration.jevp"));
        check(read.result.contourCount()==result.contourCount(),"Project round trip");
        ProExport.svg(read,new File(dir,"illustration.svg"));ProExport.pdf(read,new File(dir,"illustration.pdf"));
        String svg=read.result.svg(210);check(svg.contains("q")&&!svg.contains("<image"),"True vector SVG");
        SwingUtilities.invokeAndWait(()->{ProApp app=new ProApp();check(app.profile.getSelectedIndex()==6&&app.detail.getSelectedIndex()==3,"Smart Restoration default");app.profile.setSelectedIndex(3);check(app.detail.getSelectedIndex()==3&&((Number)app.count.getValue()).intValue()==64,"Legacy precision retained");});
        System.out.println("PASS: illustration color fidelity, subpixel curves, junctions, transparency, randomized topology, UI, project/PDF/SVG.");
    }
}
