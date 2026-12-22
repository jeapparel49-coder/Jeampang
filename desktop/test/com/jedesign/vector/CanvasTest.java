package com.jedesign.vector;

import javax.swing.*;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Regression test for overlapping old frames on zoom, and asynchronous previews. */
public class CanvasTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void paint(ProCanvas c,BufferedImage b){
        Graphics2D g=b.createGraphics();
        try{g.setClip(0,0,b.getWidth(),b.getHeight());c.paintComponent(g);}finally{g.dispose();}
    }
    static void sameAsFresh(ProCanvas c,BufferedImage reused){
        paint(c,reused);
        BufferedImage fresh=new BufferedImage(reused.getWidth(),reused.getHeight(),BufferedImage.TYPE_INT_RGB);
        paint(c,fresh);
        int[] a=((DataBufferInt)reused.getRaster().getDataBuffer()).getData(),b=((DataBufferInt)fresh.getRaster().getDataBuffer()).getData();
        check(java.util.Arrays.equals(a,b),"Ghost pixels after redraw");
    }
    static void waitEdt(BooleanSupplier condition,String name)throws Exception{
        long deadline=System.nanoTime()+30_000_000_000L;
        while(System.nanoTime()<deadline){AtomicBoolean done=new AtomicBoolean();SwingUtilities.invokeAndWait(()->done.set(condition.getAsBoolean()));if(done.get())return;Thread.sleep(40);}
        throw new AssertionError("Timeout: "+name);
    }
    public static void main(String[] args)throws Exception{
        final ProApp[] ref=new ProApp[1];
        final BufferedImage[] reuse=new BufferedImage[1];
        SwingUtilities.invokeAndWait(()->{
            ProApp.theme();ProApp app=ref[0]=new ProApp();ProCanvas c=app.canvas;c.setSize(900,600);
            BufferedImage source=new BufferedImage(1600,900,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g=source.createGraphics();g.setPaint(new GradientPaint(0,0,Color.ORANGE,1600,900,Color.BLUE));g.fillRect(0,0,1600,900);g.dispose();
            // Reuse the real canvas backing image, just as when Windows repaints it.
            app.installDocument(ProDocument.fromImage(source),null,"Source");
            BufferedImage b=reuse[0]=new BufferedImage(900,600,BufferedImage.TYPE_INT_RGB);
            paint(c,b);
            for(int i=0;i<12;i++){
                c.zoomAt(i%2==0?3:.25,460,300);sameAsFresh(c,b);
            }
            c.panX=300;c.panY=130;c.viewChanged();sameAsFresh(c,b);
            c.fit();sameAsFresh(c,b);
            c.zoomAt(25,450,300);sameAsFresh(c,b);
            ProDocument complex=new ProDocument(1600,900);
            for(int k=0;k<96;k++){
                VectorEngine.Layer layer=new VectorEngine.Layer(0xff000000|((k*8389)&0xffffff));
                for(int i=0;i<100;i++){
                    float x=(k%12)*130+(i%10)*12,y=(k/12)*110+(i/10)*10;
                    VectorEngine.appendContour(layer,java.util.Arrays.asList(new VectorEngine.Point(x,y),new VectorEngine.Point(x+10,y),new VectorEngine.Point(x+10,y+8),new VectorEngine.Point(x,y+8)),false);
                }
                complex.result.layers.add(layer);
            }
            app.installDocument(complex,null,"Complex");check(!c.simple,"Complex scene uses asynchronous renderer");
        });
        waitEdt(()->ref[0].canvas.preview!=null&&!ref[0].canvas.rendering,"base preview");
        SwingUtilities.invokeAndWait(()->{
            ProCanvas c=ref[0].canvas;BufferedImage b=reuse[0];
            sameAsFresh(c,b);c.setSharp(true);
            for(int i=0;i<10;i++)c.zoomAt(1.1,450,300);
            check(c.sharpPreview==null,"Sharp view deferred during zoom");
            sameAsFresh(c,b);
        });
        waitEdt(()->{ProCanvas c=ref[0].canvas;return c.sharpPreview!=null&&c.sharpVersion==c.viewVersion;},"sharp preview");
        SwingUtilities.invokeAndWait(()->{
            ProApp app=ref[0];ProCanvas c=app.canvas;sameAsFresh(c,reuse[0]);
            c.setSharp(false);c.zoomAt(.2,450,300);sameAsFresh(c,reuse[0]);
            check(c.sharpPreview==null,"Off means off");
            // Coalesce a series of document changes; the final preview must be current.
            for(int i=0;i<4;i++){VectorEngine.Layer l=VectorEdit.copy(app.doc.result.layers.get(0));l.color=0xff004400+i;app.doc.result.layers.set(0,l);c.changed();}
        });
        waitEdt(()->{ProCanvas c=ref[0].canvas;return c.preview!=null&&c.job==null&&!c.rendering;},"coalesced preview");
        SwingUtilities.invokeAndWait(()->{
            sameAsFresh(ref[0].canvas,reuse[0]);ref[0].canvas.setSharp(false);
        });
        System.out.println("PASS: no ghost pixels at repeated zoom/pan; cropped high zoom; async base/sharp preview and coalesced editing.");
    }
}
