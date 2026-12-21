package com.jedesign.vector;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.xml.parsers.DocumentBuilderFactory;

public class ProTest {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void layout(Container c){c.doLayout();for(Component x:c.getComponents())if(x instanceof Container)layout((Container)x);}
    public static void main(String[] args)throws Exception{
        File temp=Files.createTempDirectory("je-pro-test").toFile();
        File out=args.length>0?new File(args[0]):temp;out.mkdirs();
        int[] pixels=new int[64*96];for(int y=0;y<96;y++)for(int x=0;x<64;x++)pixels[y*64+x]=(x<32?0xffff3333:0xff18b9f2);
        BufferedImage src=new BufferedImage(64,96,BufferedImage.TYPE_INT_ARGB);src.setRGB(0,0,64,96,pixels,0,64);
        ProDocument d=ProDocument.fromImage(src);d.setTrace(ProDocument.trace(src,16,3,false));check(d.result.layers.size()==2,"Trace two colors");
        d.setPrint(1100,2220);VectorEngine.Layer rect=VectorEdit.shape("rect",0xff0650c0,28,40,35,30);rect.gradient=true;rect.gradientColor=0xffeaffff;rect.alpha=195;rect.outline=1;rect.outlineColor=0xff151515;
        d.checkpoint();d.result.layers.add(rect);check(VectorEdit.hit(rect,28,40),"Hit rectangle");
        VectorEngine.Layer moved=VectorEdit.move(rect,4,5);check(VectorEdit.hit(moved,32,45),"Move");
        VectorEngine.Layer node=ProDocument.node(moved,1,0,50,20);check(node.commands!=moved.commands,"Node copy");
        d.result.layers.set(2,node);d.restore(false);check(d.result.layers.size()==2,"Undo add");d.restore(true);check(d.result.layers.size()==3,"Redo add");
        VectorEngine.Layer text=ProDocument.textLayer(new ProDocument.TextSpec("JE Vector PRO","SansSerif",Font.BOLD,14),0xff001122);
        text=VectorEdit.move(text,2,25);d.result.layers.add(text);
        VectorEngine.Layer text2=ProDocument.editText(text,new ProDocument.TextSpec("JE EDIT","SansSerif",Font.BOLD,14));d.result.layers.add(text2);
        check(text2.textSpec.text.equals("JE EDIT")&&text2.tx==text.tx,"Editable text");
        File project=new File(out,"test.jevp");ProDocument.saveProject(d,project);ProDocument read=ProDocument.openProject(project);
        check(read.result.layers.size()==5&&read.source!=null&&read.widthMm==1100&&read.heightMm==2220&&read.result.layers.get(2).gradient&&read.result.layers.get(4).textSpec.text.equals("JE EDIT"),"Project round trip");
        ProExport.svg(read,new File(out,"test.svg"));DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(out,"test.svg"));check(Files.readString(new File(out,"test.svg").toPath()).contains("<linearGradient"),"Gradient SVG");
        ProExport.pdf(read,new File(out,"test.pdf"));byte[] pdf=Files.readAllBytes(new File(out,"test.pdf").toPath());String textPdf=new String(pdf,java.nio.charset.StandardCharsets.ISO_8859_1);
        check(textPdf.contains("/ShadingType 2")&&textPdf.contains("/ExtGState")&&!textPdf.contains("/Subtype /Image"),"PDF shading and alpha are vector");
        ProExport.png(read,new File(out,"test.png"),15);check(ImageIO.read(new File(out,"test.png")).getWidth()==650,"PNG print resolution");
        boolean rejected=false;try{ProExport.eps(read,new File(out,"not-created.eps"));}catch(IOException ex){rejected=true;}check(rejected,"EPS refuses alpha/gradient");
        ProDocument flat=new ProDocument(100,100);flat.result.layers.add(VectorEdit.shape("ellipse",0xff2222ee,50,50,50,50));ProExport.eps(flat,new File(out,"test.eps"));
        // Construct and render UI on EDT in headless environment, exercising refresh and layout.
        SwingUtilities.invokeAndWait(()->{try{
            ProApp.theme();ProApp app=new ProApp();app.setSize(1366,768);
            app.doc=flat;app.doc.dirty=false;app.setSelection(0);app.refreshAll(false);
            layout(app);BufferedImage image=new BufferedImage(1366,768,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();app.printAll(g);g.dispose();ImageIO.write(image,"png",new File(out,"ui.png"));
            check(app.canvas.getWidth()>400&&app.canvas.getHeight()>300,"Desktop canvas layout");check(app.fillButton.isEnabled(),"Inspector state");
            app.doc.checkpoint();app.doc.result.layers.add(VectorEdit.shape("rect",0xffeebb00,25,25,20,20));app.selected=1;app.refreshAll(false);app.history(false);check(app.doc.result.layers.size()==1,"UI undo");
        }catch(Exception ex){throw new RuntimeException(ex);}});
        System.out.println("PASS: tracing, edit, undo/redo, editable text, project roundtrip, SVG, vector PDF shading, PNG, EPS validation, headless desktop UI.");
        if(args.length==0){for(File f:temp.listFiles())f.delete();temp.delete();}
    }
}
