package com.jedesign.vector;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

public class QualityTest {
    static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    static double error(int[] input,VectorEngine.Quantized q){
        long total=0;
        for(int c:input) total+=VectorEngine.dist(c,q.palette[q.lookup[VectorEngine.bin(c)]]);
        return Math.sqrt(total/(input.length*3.0));
    }
    static void drag(ProCanvas c,float x,float y,float ex,float ey){
        c.geometry();
        int ax=(int)Math.round(c.ox+c.sx*x),ay=(int)Math.round(c.oy+c.sy*y);
        int bx=(int)Math.round(c.ox+c.sx*ex),by=(int)Math.round(c.oy+c.sy*ey);
        long t=System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_PRESSED,t,InputEvent.BUTTON1_DOWN_MASK,ax,ay,1,false,MouseEvent.BUTTON1));
        c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_DRAGGED,t+1,InputEvent.BUTTON1_DOWN_MASK,bx,by,0,false,MouseEvent.NOBUTTON));
        c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_RELEASED,t+2,0,bx,by,1,false,MouseEvent.BUTTON1));
    }
    public static void main(String[] args)throws Exception{
        int w=256,h=240;
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        int[] pix=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)pix[y*w+x]=VectorEngine.rgb(x,y*255/(h-1),(x+y)/2);
        image.setRGB(0,0,w,h,pix,0,w);
        VectorEngine.Quantized low=VectorEngine.quantize(pix,64),high=VectorEngine.quantize(pix,512,VectorEngine.Profile.PHOTO);
        check(high.palette.length==512,"HD palette must reach 512");
        double a=error(pix,low),b=error(pix,high);
        check(b<a*.65,"HD palette approximation should improve");
        System.out.printf("Synthetic gradient RGB error: %.2f -> %.2f%n",a,b);
        VectorEngine.Result classic=ProDocument.trace(image,64,3,false),hd=ProDocument.trace(image,512,3,false,VectorEngine.Profile.PHOTO,false);
        check(hd.layers.size()>classic.layers.size(),"HD trace retains more color layers");
        check(!hd.svg(210).contains("<image"),"Export contains paths only");
        BufferedImage logo=new BufferedImage(180,90,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=logo.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,180,90);g.setColor(Color.BLACK);g.fillRect(5,5,170,3);g.fillRect(5,80,170,3);g.setColor(Color.RED);g.fillRect(40,20,40,50);g.dispose();
        VectorEngine.Result lr=ProDocument.trace(logo,16,3,false,VectorEngine.Profile.LOGO,false);
        check(lr.layers.size()==3&&lr.contourCount()>=4,"Logo retains flat colors and thin lines");
        int[] edge=new int[25];Arrays.fill(edge,0xff606060);
        edge[12]=0xff909090;edge[6]=0x00808080;int[] copy=edge.clone();
        int[] enhanced=ProDocument.sharpenPixels(edge,5,5);
        check(Arrays.equals(edge,copy)&&enhanced[6]==edge[6]&&enhanced[7]==edge[7],"Sharpen must not alter input or transparency edges");
        check(VectorEngine.r(enhanced[12])>VectorEngine.r(edge[12]),"Sharpen enhances edge contrast");
        File folder=args.length>0?new File(args[0]):Files.createTempDirectory("je-quality").toFile();folder.mkdirs();
        BufferedImage large=new BufferedImage(3200,1000,BufferedImage.TYPE_INT_ARGB);g=large.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,3200,1000);g.dispose();
        File src=new File(folder,"synthetic.png"),project=new File(folder,"hd.jevp");
        ImageIO.write(large,"PNG",src);BufferedImage imported=ProDocument.readImage(src);
        check(imported.getWidth()==3200&&imported.getHeight()==1000,"HD import larger than V1.1");
        ProDocument doc=ProDocument.fromImage(imported);ProDocument.saveProject(doc,project);
        check(ProDocument.openProject(project).source.getWidth()==3200,"HD project roundtrip");
        SwingUtilities.invokeAndWait(()->{
            ProApp.theme();ProApp app=new ProApp();ProCanvas c=app.canvas;c.setSize(900,600);c.fit();
            app.profile.setSelectedIndex(2);check(((Number)app.count.getValue()).intValue()==256&&app.enhance.isEnabled(),"Photo preset");
            app.count.setValue(512);app.profile.setSelectedIndex(0);check(((Number)app.count.getValue()).intValue()<=256,"Classic palette max");
            app.startShape(ProCanvas.Tool.RECT);drag(c,100,100,300,250);
            check(app.doc.result.layers.size()==1&&c.tool==ProCanvas.Tool.SELECT,"Draw rectangle");
            VectorEdit.Box old=VectorEdit.bounds(app.active());
            drag(c,old.right,old.bottom,old.right+100,old.bottom+100);
            VectorEdit.Box now=VectorEdit.bounds(app.active());
            check(now.area()>old.area()*1.8,"Resize handles transform rectangle");
            app.history(false);check(VectorEdit.bounds(app.doc.result.layers.get(0)).area()<now.area(),"Resize undo");
            app.history(true);check(VectorEdit.bounds(app.doc.result.layers.get(0)).area()>old.area()*1.8,"Resize redo");
            app.startShape(ProCanvas.Tool.ELLIPSE);drag(c,450,100,600,300);
            check(app.doc.result.layers.size()==2&&app.active().commands.size()>4,"Draw ellipse");
            app.startShape(ProCanvas.Tool.LINE);drag(c,650,150,850,350);
            check(app.doc.result.layers.size()==3&&VectorEdit.bounds(app.active()).area()>10000,"Draw diagonal line");
            c.setSharp(false);
        });
        System.out.println("PASS: 512-color HD, thin logo details, non-destructive edge sharpening, HD import/project, drag shapes and resize/undo/redo.");
    }
}
