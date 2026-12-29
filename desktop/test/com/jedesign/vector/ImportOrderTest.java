package com.jedesign.vector;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class ImportOrderTest {
    static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    static void idle(ProApp app)throws Exception{
        for(int i=0;i<800;i++){
            boolean[] busy={true};
            SwingUtilities.invokeAndWait(()->busy[0]=app.busy);
            if(!busy[0])return;
            Thread.sleep(25);
        }
        throw new AssertionError("Editor import/trace timed out");
    }
    public static void main(String[] args)throws Exception{
        File dir=new File(args.length==0?"import-order-test":args[0]);dir.mkdirs();
        File file=new File(dir,"order-test.png");
        BufferedImage image=new BufferedImage(4800,1100,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();g.setColor(new Color(0xff3e4095));g.fillRoundRect(20,20,4720,1000,120,120);g.dispose();
        ImageIO.write(image,"png",file);image.flush();
        ProApp[] holder=new ProApp[1];
        SwingUtilities.invokeAndWait(()->{holder[0]=new ProApp();check(holder[0].profile.getSelectedIndex()==9,"Start in old mode");holder[0].openImageFile(file);});
        ProApp app=holder[0];idle(app);
        SwingUtilities.invokeAndWait(()->{
            check(app.doc.source.getWidth()==4800&&app.doc.source.getHeight()==1100,"HD source even when old profile was selected during import");
            check(app.sourceInfo.getText().contains("File: 4800 × 1100")&&app.sourceInfo.getText().contains("Impor: 4800 × 1100"),"Input sizes shown");
            app.profile.setSelectedIndex(10);app.trace();
        });
        idle(app);
        SwingUtilities.invokeAndWait(()->{
            check(app.doc.result.width==4800&&app.doc.result.height==1100,"HD trace after changing mode");
            check(app.sourceInfo.getText().contains("Kisi: 4800 × 1100"),"Actual output grid shown");
            app.installDocument(new ProDocument(1000,700),null,"New");
            check(app.originalFileWidth==0&&app.sourceInfo.getText().equals("Belum ada gambar"),"Reset size info");
        });
        SwingUtilities.invokeAndWait(()->{app.profile.setSelectedIndex(10);app.openImageFile(file);});
        idle(app);
        SwingUtilities.invokeAndWait(()->{
            check(app.doc.source.getWidth()==4800&&app.originalFileWidth==4800,"HD source when mode selected first");
            app.installDocument(ProDocument.fromImage(new BufferedImage(24,20,BufferedImage.TYPE_INT_ARGB)),null,"Embedded");
            check(app.originalFileWidth==0&&app.sourceInfo.getText().contains("Sumber dokumen"),"No invented original size for embedded source");
        });
        System.out.println("PASS: actual editor import in either order, high-resolution trace and accurate persistent size labels.");
    }
}
