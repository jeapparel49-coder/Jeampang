package com.jedesign.vector;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import javax.imageio.stream.*;
import org.w3c.dom.*;

public class EnhancerTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        File dir=new File(args.length>0?args[0]:"enhancer-test");dir.mkdirs();
        BufferedImage src=new BufferedImage(80,50,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=src.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,80,50);g.setColor(new Color(0xff004f9e));g.fillRect(10,8,60,34);g.setColor(Color.WHITE);g.fillRect(25,18,12,12);g.dispose();
        int old=src.getRGB(0,0);
        ImageEnhancer.Settings settings=new ImageEnhancer.Settings(4,1,70,true,Color.WHITE.getRGB(),18);
        BufferedImage out=ImageEnhancer.enhance(src,settings);
        check(out.getWidth()==320&&out.getHeight()==200,"4x size");
        check(src.getRGB(0,0)==old,"source unchanged");
        check(out.getRGB(0,0)>>>24==0,"border removed");
        check(out.getRGB(120,92)==0xffffffff,"enclosed white kept");
        check(out.getRGB(72,60)>>>24==255,"foreground kept");
        ImageEnhancer.Size cap=ImageEnhancer.fit(4000,4000,8,8192,24_000_000);
        check(cap.pixels()<=24_000_000&&cap.width()<=8192,"bounds");
        ImageEnhancer.Size print=ImageEnhancer.printSize(10.16,300,out);check(print.width()==1200&&print.height()==750,"cm conversion");
        boolean rejected=false;try{ImageEnhancer.printSize(200,600,out);}catch(IllegalArgumentException e){rejected=true;}check(rejected,"oversize print rejected");
        File png=new File(dir,"transparent-300dpi.png");ImageEnhancer.png(out,png,300);
        BufferedImage reread=ImageIO.read(png);check(reread.getRGB(0,0)>>>24==0,"PNG alpha");
        try(ImageInputStream in=ImageIO.createImageInputStream(png)){
            ImageReader r=ImageIO.getImageReaders(in).next();r.setInput(in);Node meta=r.getImageMetadata(0).getAsTree("javax_imageio_png_1.0");boolean found=false;
            for(Node n=meta.getFirstChild();n!=null;n=n.getNextSibling())if(n.getNodeName().equals("pHYs")){
                check(n.getAttributes().getNamedItem("pixelsPerUnitXAxis").getNodeValue().equals("11811"),"DPI x");
                check(n.getAttributes().getNamedItem("pixelsPerUnitYAxis").getNodeValue().equals("11811"),"DPI y");
                check(n.getAttributes().getNamedItem("unitSpecifier").getNodeValue().equals("meter"),"DPI unit");found=true;
            }
            check(found,"DPI metadata missing");r.dispose();
        }
        BufferedImage noisy=new BufferedImage(10,10,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<10;y++)for(int x=0;x<10;x++)noisy.setRGB(x,y,0xff646464);
        noisy.setRGB(5,5,0xff747474);BufferedImage smooth=ImageEnhancer.denoise(noisy,2);check(ImageEnhancer.r(smooth.getRGB(5,5))<116,"noise reduced");
        BufferedImage blur=new BufferedImage(5,5,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<5;y++)for(int x=0;x<5;x++){int v=new int[]{30,40,100,210,220}[x];blur.setRGB(x,y,ImageEnhancer.rgb(255,v,v,v));}
        BufferedImage sharp=ImageEnhancer.sharpen(blur,80);check(ImageEnhancer.r(sharp.getRGB(3,2))-ImageEnhancer.r(sharp.getRGB(2,2))>110,"edge contrast increases");
        // Simulated Replicate responses; no requests or billing in these tests.
        final int[] calls={0};
        CloudEnhancer.Transport mock=new CloudEnhancer.Transport(){
            public String request(String method,String path,String token,String body){
                calls[0]++;
                if(method.equals("POST")){check(path.equals("/predictions")&&body.contains("nightmareai/real-esrgan")&&body.contains("data:image/png;base64,")&&body.contains("\"scale\":4"),"AI request");return "{\"id\":\"test_1\",\"status\":\"starting\",\"output\":null}";}
                check(path.equals("/predictions/test_1"),"poll path");
                return "{\"id\":\"test_1\",\"status\":\"succeeded\",\"output\":\"https://replicate.delivery/example.png\"}";
            }
            public BufferedImage download(String url){check(CloudEnhancer.allowedOutput(url),"AI output host");BufferedImage b=new BufferedImage(320,200,BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();g.setColor(Color.RED);g.fillRect(0,0,320,200);g.dispose();return b;}
        };
        BufferedImage ai=CloudEnhancer.enhance(src,settings,"r8_fake_token_for_test",mock,0);
        check(ai.getWidth()==320&&ai.getRGB(0,0)>>>24==0&&calls[0]==2,"AI alpha and polling");
        check(!CloudEnhancer.allowedOutput("https://replicate.delivery.evil.com/file")&&!CloudEnhancer.allowedOutput("http://replicate.delivery/file"),"output host restriction");
        // Invalid token: no network call.
        try{CloudEnhancer.enhance(src,settings,"",mock,0);throw new AssertionError("token accepted");}catch(IOException expected){}
        check(calls[0]==2,"invalid token made request");
        System.out.println("Enhancer tests OK — 4x, alpha, noise, sharpness, memory cap, DPI, print size, simulated AI.");
    }
}
