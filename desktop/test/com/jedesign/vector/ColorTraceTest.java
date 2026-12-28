package com.jedesign.vector;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import javax.swing.*;

public class ColorTraceTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static final int WHITE=0xffffffff,BLUE=0xff1436b5,YELLOW=0xffffe000;
    static int blend(int a,int b,double t){
        int r=(int)Math.round(VectorEngine.r(a)*(1-t)+VectorEngine.r(b)*t),g=(int)Math.round(VectorEngine.g(a)*(1-t)+VectorEngine.g(b)*t),bl=(int)Math.round(VectorEngine.b(a)*(1-t)+VectorEngine.b(b)*t);
        return VectorEngine.rgb(r,g,bl);
    }
    static BufferedImage sample(){
        BufferedImage image=new BufferedImage(320,240,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<240;y++)for(int x=0;x<320;x++){
            int n=0;for(int sy=0;sy<8;sy++)for(int sx=0;sx<8;sx++){
                double d2=Math.hypot(x+(sx+.5)/8-154.35,y+(sy+.5)/8-116.65);
                if(d2<=70.2&&d2>=27.25)n++;
            }
            image.setRGB(x,y,blend(BLUE,WHITE,n/64.));
        }
        Graphics2D g=image.createGraphics();g.setColor(new Color(YELLOW));g.fillRect(5,25,25,180);g.dispose();return image;
    }
    public static void main(String[] args)throws Exception{
        BufferedImage b=sample();Rectangle crop=new Rectangle(70,30,180,180);
        VectorEngine.Layer l=ColorTrace.trace(b,crop,WHITE,81,true,320,240);
        check(l!=null&&l.contours==2,"Ring and hole isolated");
        check(l.seamStroke==0&&l.commands.size()<150,"Single solid curve without seam stroke");
        Path2D shape=ProDocument.path(l);
        check(shape.contains(154.35,60)&&!shape.contains(154.35,116.65)&&!shape.contains(10,100),"Preserve hole and exclude other colors");
        VectorEdit.Box bounds=VectorEdit.bounds(l);
        check(Math.abs(bounds.left-(154.35-70.2))<1&&Math.abs(bounds.top-(116.65-70.2))<1,"Subpixel boundary close to source shape");
        check(bounds.right<226&&bounds.bottom<188,"No overshoot outside source shape");
        VectorEngine.Layer scaled=ColorTrace.trace(b,crop,WHITE,81,true,160,120);
        check(VectorEdit.hit(scaled,77,30)&&!VectorEdit.hit(scaled,77,58),"Correct source-to-document mapping");
        Rectangle mapped=ColorTrace.sourceRegion(b,160,120,35,15,125,105);
        check(mapped.equals(crop),"Area mapped through canvas coordinates");
        check(ColorTrace.trace(b,crop,0xfffc0000,3,true,320,240)==null,"Empty color safely returns no layer");
        // All marching-square cell configurations and saddle topology.
        for(int flags=0;flags<16;flags++)for(int e=0;e<4;e++)for(boolean center:new boolean[]{true,false}){
            int next=ColorTrace.pair(flags,e,center);if(next>=0)check(ColorTrace.pair(flags,next,center)==e&&next!=e,"Edge pairing symmetric");
        }
        BufferedImage full=new BufferedImage(20,20,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<20;y++)for(int x=0;x<20;x++)full.setRGB(x,y,WHITE);
        check(ColorTrace.trace(full,new Rectangle(0,0,20,20),WHITE,20,true,20,20).contours==1,"Mask at crop borders closes");
        full.setRGB(10,10,0);VectorEngine.Layer noNoise=ColorTrace.trace(full,new Rectangle(0,0,20,20),WHITE,20,false,20,20);
        check(noNoise!=null&&!VectorEdit.hit(noNoise,10.5f,10.5f),"Transparency respected without speck filter");
        final ProDocument doc=ProDocument.fromImage(b);
        VectorEngine.Layer base=VectorEdit.shape("rect",BLUE,160,120,320,240);
        doc.result.layers.add(base);
        SwingUtilities.invokeAndWait(()->{
            ProApp.theme();ProApp app=new ProApp();
            check(app.profile.getSelectedIndex()==6&&app.detail.getSelectedIndex()==3,"Smart Restoration default");
            app.installDocument(doc,null,"Test");
            check(app.colorTraceButton.isEnabled(),"Single color available");
            ColorTracePanel panel=new ColorTracePanel(b,crop);panel.pickPixel(85,25);
            check(panel.maskPreview.getIcon()!=null,"Mask preview generated");panel.tolerance.setValue(81);
            app.startColorTrace();check(app.canvas.showOriginal&&app.canvas.tool==ProCanvas.Tool.COLOR_REGION,"Color area tool displays source");
            app.canvas.setTool(ProCanvas.Tool.SELECT);
            app.addLayer(l,"Test layer");check(doc.result.layers.size()==2&&doc.result.layers.get(0)==base,"Existing vector unchanged");
            app.history(false);check(doc.result.layers.size()==1&&doc.result.layers.get(0)==base,"Undo color layer");
            app.history(true);check(doc.result.layers.size()==2,"Redo color layer");
            app.canvas.setSharp(false);
        });
        File dir=args.length>0?new File(args[0]):java.nio.file.Files.createTempDirectory("je-color-test").toFile();dir.mkdirs();
        ProDocument.saveProject(doc,new File(dir,"color.jevp"));ProDocument reloaded=ProDocument.openProject(new File(dir,"color.jevp"));
        check(reloaded.result.layers.size()==2&&VectorEdit.hit(reloaded.result.layers.get(1),154,60),"Saved project preserves new paths");
        ProExport.pdf(reloaded,new File(dir,"color.pdf"));ProExport.svg(reloaded,new File(dir,"color.svg"));
        String svg=java.nio.file.Files.readString(new File(dir,"color.svg").toPath());check(!svg.contains("<image"),"Vector-only SVG output");
        System.out.printf("PASS: subpixel mask, color and crop isolation, holes, transparent edges, UI/undo/project and vector export; %d path commands for ring.%n",l.commands.size());
    }
}
