package com.jedesign.vector;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public class PrecisionTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static VectorEngine.Layer color(VectorEngine.Result r,int wanted){
        VectorEngine.Layer best=null;int d=Integer.MAX_VALUE;
        for(VectorEngine.Layer l:r.layers){int a=VectorEngine.dist(l.color,wanted);if(a<d){best=l;d=a;}}
        if(best==null)throw new AssertionError("No layers");return best;
    }
    static double circleError(VectorEngine.Layer l,double cx,double cy,double radius){
        PathIterator it=ProDocument.path(l).getPathIterator(null,.03);
        double[] p=new double[6];double x=0,y=0,sx=0,sy=0,sum=0;int count=0;
        for(;!it.isDone();it.next()){
            int kind=it.currentSegment(p);
            if(kind==PathIterator.SEG_MOVETO){x=sx=p[0];y=sy=p[1];continue;}
            double ex=kind==PathIterator.SEG_CLOSE?sx:p[0],ey=kind==PathIterator.SEG_CLOSE?sy:p[1];
            int steps=Math.max(1,(int)Math.ceil(Math.hypot(ex-x,ey-y)*4));
            for(int i=1;i<=steps;i++){double nx=x+(ex-x)*i/steps,ny=y+(ey-y)*i/steps,e=Math.hypot(nx-cx,ny-cy)-radius;sum+=e*e;count++;}
            x=ex;y=ey;
        }
        return Math.sqrt(sum/count);
    }
    static VectorEngine.Result trace(BufferedImage b,VectorEngine.Profile mode){
        return ProDocument.trace(b,2,3,false,mode,false);
    }
    public static void main(String[] args)throws Exception{
        int w=200,h=200;double cx=100.3,cy=99.6,r=72.3;
        BufferedImage circle=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)circle.setRGB(x,y,Math.hypot(x+.5-cx,y+.5-cy)<r?0xff000000:0xffffffff);
        VectorEngine.Layer previous=color(trace(circle,VectorEngine.Profile.LOGO),0xff000000);
        VectorEngine.Layer improved=color(trace(circle,VectorEngine.Profile.PRECISION),0xff000000);
        double a=circleError(previous,cx,cy,r),b=circleError(improved,cx,cy,r);
        System.out.printf("Circle boundary RMS error (source pixels): %.4f -> %.4f; commands: %d -> %d%n",a,b,previous.commands.size(),improved.commands.size());
        check(b<a*.82,"Precision reduces curved-edge error");
        check(improved.commands.size()<previous.commands.size()*.75,"Precision reduces stair-step nodes");
        boolean q=false;for(int i=0;i<improved.commands.size();i++)q|=improved.commands.type(i)=='Q';check(q,"Real fitted quadratic segments");
        int[] ids=new int[225],pal={0xff000000,0xff7f7f7f,0xffffffff};
        for(int y=0;y<15;y++)for(int x=0;x<15;x++)ids[y*15+x]=x<7?0:x==7?1:2;
        int[] cleaned=PrecisionCurve.flattenEdges(ids,15,15,pal);
        check(ids[7*15+7]==1&&cleaned[7*15+7]!=1,"Remove intermediate edge band without modifying input");
        BufferedImage logo=new BufferedImage(220,180,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=logo.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,220,180);g.setColor(Color.BLACK);g.fillRect(20,20,110,90);g.setColor(Color.WHITE);g.fillRect(45,45,50,45);g.setColor(Color.BLACK);g.fillRect(12,140,190,1);g.dispose();
        VectorEngine.Layer ink=color(trace(logo,VectorEngine.Profile.PRECISION),0xff000000);
        Path2D path=ProDocument.path(ink);
        check(path.contains(30,30)&&!path.contains(60,60)&&path.contains(100,140.5)&&!path.contains(100,139.2),"Corner, interior hole and thin detail");
        check(path.contains(20.1,20.1)&&!path.contains(19.9,19.9),"Square corners preserved");
        SwingUtilities.invokeAndWait(()->{ProApp app=new ProApp();app.profile.setSelectedIndex(3);
            check(app.detail.getSelectedIndex()==3&&((Number)app.count.getValue()).intValue()==64,"Precision preset");});
        File dir=args.length>0?new File(args[0]):java.nio.file.Files.createTempDirectory("je-precision").toFile();dir.mkdirs();
        ProDocument d=ProDocument.fromImage(circle);d.setTrace(trace(circle,VectorEngine.Profile.PRECISION));
        ProDocument.saveProject(d,new File(dir,"precision.jevp"));d=ProDocument.openProject(new File(dir,"precision.jevp"));
        ProExport.svg(d,new File(dir,"precision.svg"));ProExport.pdf(d,new File(dir,"precision.pdf"));
        check(d.result.svg(210).contains("q")&&!d.result.svg(210).contains("<image"),"Pure vector curved export");
        System.out.println("PASS: precise curves, preserved right angles and thin details, holes, UI preset, project/PDF/SVG.");
    }
}
