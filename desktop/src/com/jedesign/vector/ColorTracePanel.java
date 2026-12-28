package com.jedesign.vector;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

/** Compact live color-mask preview; the actual trace uses source pixels,
 * not the thumbnail. It is also usable without creating a window in tests. */
final class ColorTracePanel extends JPanel {
    final BufferedImage source,thumbnail;
    final Rectangle crop;
    final JLabel originalPreview=new JLabel(),maskPreview=new JLabel(),colorLabel=new JLabel(),tolLabel=new JLabel();
    final JSlider tolerance=new JSlider(1,150,55);
    final JCheckBox clean=new JCheckBox("Kurangi bintik di bawah 2 px²",true);
    int picked;
    ColorTracePanel(BufferedImage source,Rectangle region){
        super(new BorderLayout(8,8));this.source=source;this.crop=new Rectangle(region);
        double scale=Math.min(1,Math.min(260.0/crop.width,220.0/crop.height));
        int w=Math.max(1,(int)Math.round(crop.width*scale)),h=Math.max(1,(int)Math.round(crop.height*scale));
        thumbnail=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)thumbnail.setRGB(x,y,source.getRGB(sx(x),sy(y)));
        picked=source.getRGB(crop.x+crop.width/2,crop.y+crop.height/2);
        JLabel instructions=ProApp.label("<html>Klik warna pada gambar kiri, misalnya kuning atau putih.<br>Sesuaikan toleransi hingga area yang ingin ditrace tampak utuh di kanan.</html>");
        add(instructions,BorderLayout.NORTH);
        JPanel views=new JPanel(new GridLayout(1,2,12,0));
        originalPreview.setHorizontalAlignment(SwingConstants.CENTER);originalPreview.setVerticalAlignment(SwingConstants.CENTER);
        maskPreview.setHorizontalAlignment(SwingConstants.CENTER);maskPreview.setVerticalAlignment(SwingConstants.CENTER);
        originalPreview.setOpaque(true);maskPreview.setOpaque(true);
        originalPreview.setBackground(ProApp.BG);maskPreview.setBackground(ProApp.BG);
        originalPreview.setPreferredSize(new Dimension(260,220));maskPreview.setPreferredSize(new Dimension(260,220));
        originalPreview.setIcon(new ImageIcon(thumbnail));
        originalPreview.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        JPanel a=new JPanel(new BorderLayout(0,4)),b=new JPanel(new BorderLayout(0,4));
        a.add(ProApp.label("Pilih warna sumber"),BorderLayout.NORTH);a.add(originalPreview);
        b.add(ProApp.label("Mask warna terpilih"),BorderLayout.NORTH);b.add(maskPreview);views.add(a);views.add(b);add(views);
        JPanel controls=ProApp.vertical();ProApp.block(controls,colorLabel);ProApp.block(controls,tolLabel);ProApp.block(controls,tolerance);ProApp.block(controls,clean);
        JLabel note=ProApp.muted("<html>Membuat satu layer vektor baru dengan latar transparan.<br>Layer lama tetap utuh; bisa Undo setelah menambah.</html>");ProApp.block(controls,note);add(controls,BorderLayout.SOUTH);
        originalPreview.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){
            int x=e.getX()-(originalPreview.getWidth()-thumbnail.getWidth())/2,y=e.getY()-(originalPreview.getHeight()-thumbnail.getHeight())/2;
            if(x>=0&&x<thumbnail.getWidth()&&y>=0&&y<thumbnail.getHeight())pickPixel(x,y);
        }});
        tolerance.addChangeListener(e->updatePreview());updatePreview();
    }
    int sx(int x){return crop.x+Math.min(crop.width-1,(int)((x+.5)*crop.width/thumbnail.getWidth()));}
    int sy(int y){return crop.y+Math.min(crop.height-1,(int)((y+.5)*crop.height/thumbnail.getHeight()));}
    void pickPixel(int x,int y){picked=source.getRGB(sx(x),sy(y));updatePreview();}
    void updatePreview(){
        BufferedImage mask=new BufferedImage(thumbnail.getWidth(),thumbnail.getHeight(),BufferedImage.TYPE_INT_RGB);
        int limit=tolerance.getValue(),match=0;
        for(int y=0;y<mask.getHeight();y++)for(int x=0;x<mask.getWidth();x++){
            boolean yes=ColorTrace.selected(thumbnail.getRGB(x,y),picked,limit);
            if(yes)match++;
            mask.setRGB(x,y,yes?picked:((x/8+y/8)%2==0?0xffc0c8ce:0xffe1e5e8));
        }
        colorLabel.setText("Warna: "+VectorEngine.hex(picked));colorLabel.setIcon(new ProApp.Swatch(picked,picked));
        tolLabel.setText("Toleransi "+limit+" · perkiraan area "+Math.round(100.0*match/(mask.getWidth()*mask.getHeight()))+"%");
        maskPreview.setIcon(new ImageIcon(mask));repaint();
    }
}
