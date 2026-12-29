package com.jedesign.vector;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.swing.SwingUtilities;
public final class FlowTraceTest {
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    static VectorEngine.Result trace(BufferedImage im,int n){return ProDocument.trace(im,n,3,false,VectorEngine.Profile.FLOW,false);}
    static BufferedImage render(VectorEngine.Result r,int w,int h){
        BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();
        g.scale(w/(double)r.width,h/(double)r.height);ProDocument.render(g,r);g.dispose();return b;
    }
    static void fringe(){
        int w=64,h=64;int[] ids=new int[w*h],rgb=new int[w*h];
        int[] pal={0xff202020,0xff888888,0xfff4f4f4};
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int c=x<30?0:x==30?1:2;
            if(x>=40&&x<=52&&y>=20&&y<=42)c=1;
            if(x==57&&y>=12&&y<=52)c=1;
            ids[y*w+x]=c;rgb[y*w+x]=pal[c];
        }
        int[] result=FlowTrace.flatten(ids,rgb,pal,w,h,3);
        int removed=0;for(int y=6;y<h-6;y++)if(result[y*w+30]!=1)removed++;
        check(removed>=45,"False intermediate edge ribbon reduced");
        check(result[30*w+46]==1,"Broad gray fill retained");
        check(result[30*w+57]==1,"Legitimate gray line on white retained");
        check(ids[30*w+30]==1,"Input labels unchanged");
    }
    public static void main(String[] a)throws Exception{
        fringe();
        BufferedImage im=new BufferedImage(120,100,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.BLACK);g.fill(new Ellipse2D.Double(8,12,104,76));
        g.setColor(new Color(0xffeac52e));g.fill(new Ellipse2D.Double(12,16,96,68));
        g.setColor(new Color(0xff15274e));g.fillRect(24,42,25,22);
        g.setColor(Color.RED);g.fillRect(71,42,25,22);
        g.setComposite(AlphaComposite.Clear);g.fillRect(54,44,12,12);g.dispose();
        int[] original=im.getRGB(0,0,120,100,null,0,120);
        var r=trace(im,16);check(r.width==360&&r.height==300,"Reconstruction grid");
        check(Arrays.equals(original,im.getRGB(0,0,120,100,null,0,120)),"Source unchanged");
        BufferedImage b=render(r,120,100);check((b.getRGB(3,3)>>>24)==0&&(b.getRGB(60,50)>>>24)==0,"Transparent opening");
        check(VectorEngine.dist(b.getRGB(34,50),0xff15274e)<2500,"Saturated navy retained");
        check(VectorEngine.dist(b.getRGB(82,50),0xffff0000)<2500,"Red fill retained");
        check(VectorEngine.dist(b.getRGB(60,14),Color.BLACK.getRGB())<3500,"Dark outline retained");
        check(r.svg(210).contains("q")&&!r.svg(210).contains("<image"),"Curves, not embedded raster");
        check(IllustrationTest.error(im,b)<24,"Color error bounded");
        // Dark neutral shades and colored shadows must not compete for a single slot.
        BufferedImage neutrals=new BufferedImage(180,60,BufferedImage.TYPE_INT_ARGB);
        int[] shades={0xff141314,0xff2c2c2b,0xff5b5b5c,0xff29351e,0xff252643,0xff553823};
        Graphics2D ng=neutrals.createGraphics();
        for(int j=0;j<shades.length;j++){ng.setColor(new Color(shades[j]));ng.fillRect(j*30,0,30,60);}ng.dispose();
        var nr=render(trace(neutrals,16),180,60);
        for(int j=0;j<shades.length;j++)check(VectorEngine.dist(nr.getRGB(j*30+15,30),shades[j])<400,"Neutral/color distinction "+j);
        check(trace(new BufferedImage(10,10,BufferedImage.TYPE_INT_ARGB),32).contourCount()==0,"Transparent source");
        var single=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);single.setRGB(0,0,0xffd52e2e);
        check(trace(single,8).contourCount()>0,"One pixel source");
        var line=new BufferedImage(96,64,BufferedImage.TYPE_INT_ARGB);g=line.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,96,64);g.setColor(Color.BLACK);g.drawLine(4,32,90,32);g.dispose();
        check(VectorEngine.r(render(trace(line,2),96,64).getRGB(45,32))<160,"Thin line retained");
        // V2.3 regression: dark green, brown and navy were mistaken for
        // black ink by both the palette and the overlaid contour.
        BufferedImage cloth=new BufferedImage(150,90,BufferedImage.TYPE_INT_ARGB);
        g=cloth.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,150,90);
        g.setColor(new Color(0xff1b1915));g.fillRect(6,6,138,78);
        int[] darkColors={0xff6b4225,0xff53422a,0xff28351e,0xff272743};
        for(int j=0;j<4;j++){g.setColor(new Color(darkColors[j]));g.fillRect(10+j*34,12,30,66);}
        g.dispose();
        BufferedImage c=render(trace(cloth,32),150,90);
        for(int j=0;j<4;j++)check(VectorEngine.dist(c.getRGB(25+j*34,45),darkColors[j])<350,"Dark fill "+j+" preserved");
        check(VectorEngine.dist(c.getRGB(8,45),0xff1b1915)<350,"Ink outline preserved");
        BufferedImage noisy=new BufferedImage(150,150,BufferedImage.TYPE_INT_ARGB);
        java.util.Random random=new java.util.Random(2468);
        for(int y=0;y<150;y++)for(int x=0;x<150;x++){
            double rad=Math.hypot(x-75,y-75);
            int base=rad<44?0xff2b528e:rad<50?0xff181819:0xfff9f9f9;
            int v=random.nextInt(25)-12;
            int r0=Math.max(0,Math.min(255,VectorEngine.r(base)+v)),g0=Math.max(0,Math.min(255,VectorEngine.g(base)+v)),b0=Math.max(0,Math.min(255,VectorEngine.b(base)+v));
            noisy.setRGB(x,y,VectorEngine.rgb(r0,g0,b0));
        }
        var previous=ProDocument.trace(noisy,32,3,false,VectorEngine.Profile.STUDIO,false);
        var improved=trace(noisy,32);
        check(improved.contourCount()<=previous.contourCount(),"Noisy logo contour reduction");
        BufferedImage nr2=render(improved,150,150);
        check(VectorEngine.dist(nr2.getRGB(75,75),0xff2b528e)<800,"Noisy fill preserved");
        check(VectorEngine.dist(nr2.getRGB(75,28),0xff181819)<1200,"Thin outline preserved");
        check(VectorEngine.dist(nr2.getRGB(20,20),0xfff9f9f9)<800,"White background preserved");
        System.out.println("Noisy logo contours: "+previous.contourCount()+" -> "+improved.contourCount());
        File dir=new File(a.length>0?a[0]:"flow-test");dir.mkdirs();
        ProDocument d=ProDocument.fromImage(im);double width=d.widthMm,height=d.heightMm;d.setTrace(r);
        check(d.widthMm==width&&d.heightMm==height,"No print size changes");
        File f=new File(dir,"flow.jevp");ProDocument.saveProject(d,f);var reopened=ProDocument.openProject(f);
        check(reopened.result.width==360&&reopened.source.getWidth()==120&&UltraTraceTest.count(reopened.result)==UltraTraceTest.count(r),"Roundtrip");
        ProExport.svg(reopened,new File(dir,"flow.svg"));ProExport.pdf(reopened,new File(dir,"flow.pdf"));
        SwingUtilities.invokeAndWait(()->{ProApp p=new ProApp();check(p.profile.getSelectedIndex()==9&&p.detail.getSelectedIndex()==3&&((Number)p.count.getValue()).intValue()==32,"Default");p.profile.setSelectedIndex(8);check(((Number)p.count.getValue()).intValue()==32&&p.detail.getSelectedIndex()==3,"V2.5 retained");p.profile.setSelectedIndex(7);check(((Number)p.count.getValue()).intValue()==32&&p.detail.getSelectedIndex()==3,"V2.4 retained");p.profile.setSelectedIndex(6);check(((Number)p.count.getValue()).intValue()==32&&p.detail.getSelectedIndex()==3,"V2.3.1 retained");p.profile.setSelectedIndex(5);check(((Number)p.count.getValue()).intValue()==32&&p.detail.getSelectedIndex()==3,"Ultra mode retained");});
        System.out.println("PASS: Contour Flow, fine grid, true curves, colors, transparency, thin line, project, SVG/PDF, UI.");
    }
}
