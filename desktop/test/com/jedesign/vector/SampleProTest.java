package com.jedesign.vector;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
public class SampleProTest {
 public static void main(String[] args)throws Exception{
  if(args.length!=2)return;
  File folder=new File(args[1]);folder.mkdirs();
  BufferedImage image=ProDocument.readImage(new File(args[0]));
  ProDocument d=ProDocument.fromImage(image);
  long t=System.nanoTime();d.setTrace(ProDocument.trace(image,256,3,false));d.setPrint(1100,2220);
  System.out.printf("Complex trace %d layers, %d contours, %.2f s%n",d.result.layers.size(),d.result.contourCount(),(System.nanoTime()-t)/1e9);
  ProDocument.saveProject(d,new File(folder,"sample.jevp"));
  d=ProDocument.openProject(new File(folder,"sample.jevp"));
  ProExport.pdf(d,new File(folder,"sample.pdf"));ProExport.svg(d,new File(folder,"sample.svg"));
  System.out.println("Complex project saved/reopened and exported: "+d.result.layers.size()+" layers.");
 }
}
