package com.jedesign.vector;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentListener;
import javax.swing.event.DocumentEvent;

/** Separate raster workspace; expensive operations run off the Swing event thread. */
final class EnhancerWindow extends JDialog {
    final ProApp app;
    BufferedImage original,result;
    String sourceName="JE-ENHANCED";
    int background=0xffffffff;
    double zoom=1,panX=0,panY=0;
    boolean busy,stale;
    final ArrayList<JComponent> controls=new ArrayList<>();
    final JComboBox<String> scale=new JComboBox<>(new String[]{"1× (asli)","2×","4×","8×"});
    final JComboBox<String> noise=new JComboBox<>(new String[]{"Mati","Ringan","Kuat"});
    final JSlider sharpness=new JSlider(0,100,60),tolerance=new JSlider(0,100,22);
    final JCheckBox remove=new JCheckBox("Hapus latar warna yang terhubung ke tepi");
    final JComboBox<Integer> dpi=new JComboBox<>(new Integer[]{150,300,600});
    final JTextField cm=new JTextField();
    final JLabel status=ProApp.muted("Buka gambar untuk memulai."),sourceInfo=ProApp.muted("Belum ada gambar"),resultInfo=ProApp.muted("Belum diproses"),printInfo=ProApp.muted("—"),planInfo=ProApp.muted("—"),sample=ProApp.muted("Warna latar");
    final Preview before=new Preview(false),after=new Preview(true);
    final JButton open,offline,cloud,export,trace,pick;
    final JProgressBar progress=new JProgressBar();

    EnhancerWindow(ProApp app){
        super(app.frame,"JE DESIGN VECTOR PRO — Image Enhancer 2.0",true);this.app=app;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(!busy)dispose();}});
        JPanel root=new JPanel(new BorderLayout(8,8));root.setBackground(ProApp.BG);root.setBorder(new EmptyBorder(12,12,10,12));setContentPane(root);
        JPanel top=ProApp.row();top.setOpaque(false);
        JLabel title=ProApp.label("IMAGE ENHANCER");title.setFont(title.getFont().deriveFont(Font.BOLD,18f));top.add(title);
        open=button("Buka gambar asli",this::openImage);top.add(open);
        top.add(button("−",()->changeZoom(1/1.35)));top.add(button("+",()->changeZoom(1.35)));top.add(button("Pas",()->{zoom=1;panX=panY=0;repaintPreviews();}));
        top.add(ProApp.muted("Zoom bersama · seret untuk geser · klik kiri untuk warna latar"));root.add(top,BorderLayout.NORTH);
        JPanel compare=new JPanel(new GridLayout(1,2,8,0));compare.setOpaque(false);
        compare.add(previewPanel("SEBELUM",sourceInfo,before));compare.add(previewPanel("SESUDAH",resultInfo,after));root.add(compare,BorderLayout.CENTER);
        JPanel p=ProApp.vertical();p.setBorder(new EmptyBorder(10,12,10,12));
        ProApp.section(p,"Perbaikan gambar");
        scale.setSelectedIndex(1);noise.setSelectedIndex(1);dpi.setSelectedItem(300);
        block(p,ProApp.label("Perbesar"));block(p,scale);block(p,planInfo);
        block(p,ProApp.label("Kurangi noise"));block(p,noise);
        block(p,ProApp.label("Ketajaman"));sharpness.setMajorTickSpacing(50);sharpness.setPaintLabels(true);block(p,sharpness);
        ProApp.section(p,"Background transparan");
        remove.setText("Hapus latar sederhana");block(p,remove);
        pick=button("Pilih warna…",()->{Color c=JColorChooser.showDialog(this,"Warna latar",new Color(background,true));if(c!=null){background=c.getRGB();changed();}});block(p,pick);
        sample.setOpaque(true);block(p,sample);
        block(p,ProApp.label("Toleransi warna"));block(p,tolerance);
        block(p,ProApp.muted("<html>Hanya warna yang tersambung ke tepi. Klik warna pada gambar kiri.</html>"));
        offline=button("Proses offline (gratis)",()->process(false));offline.setBackground(ProApp.TEAL);offline.setForeground(Color.WHITE);block(p,offline);
        cloud=button("AI online (opsional)",()->process(true));block(p,cloud);
        block(p,ProApp.muted("<html>Offline tidak mengunggah data. AI online memerlukan token Replicate dan dapat berbayar.</html>"));
        ProApp.section(p,"Ukuran & ekspor PNG");
        block(p,ProApp.label("DPI"));block(p,dpi);
        block(p,ProApp.label("Lebar cetak (cm, opsional)"));cm.setToolTipText("Kosong = gunakan jumlah piksel hasil; tinggi mengikuti rasio gambar.");block(p,cm);
        block(p,printInfo);
        export=button("Simpan PNG transparan",this::export);export.setBackground(ProApp.TEAL);export.setForeground(Color.WHITE);block(p,export);
        trace=button("Gunakan untuk tracing vektor",this::useForTracing);block(p,trace);
        p.add(Box.createVerticalGlue());
        JScrollPane scroll=new JScrollPane(p);scroll.setBorder(null);scroll.setPreferredSize(new Dimension(285,550));scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);root.add(scroll,BorderLayout.EAST);
        JPanel foot=new JPanel(new BorderLayout(8,0));foot.setOpaque(false);foot.add(status,BorderLayout.CENTER);progress.setPreferredSize(new Dimension(125,16));progress.setVisible(false);foot.add(progress,BorderLayout.EAST);root.add(foot,BorderLayout.SOUTH);
        scale.addActionListener(e->changed());noise.addActionListener(e->changed());sharpness.addChangeListener(e->{if(!sharpness.getValueIsAdjusting())changed();});remove.addActionListener(e->changed());tolerance.addChangeListener(e->{if(!tolerance.getValueIsAdjusting())changed();});
        dpi.addActionListener(e->refresh());cm.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){refresh();}public void removeUpdate(DocumentEvent e){refresh();}public void changedUpdate(DocumentEvent e){refresh();}});
        if(app.doc.source!=null){original=app.doc.source;background=original.getRGB(0,0);sourceInfo.setText(original.getWidth()+" × "+original.getHeight()+" px (sumber editor)");status.setText("Sumber editor dipakai. Buka gambar asli untuk membaca resolusi lebih tinggi.");}
        refresh();setMinimumSize(new Dimension(960,580));setSize(1200,755);
        Dimension screen=Toolkit.getDefaultToolkit().getScreenSize();setSize(Math.min(getWidth(),screen.width-30),Math.min(getHeight(),screen.height-65));setLocationRelativeTo(app.frame);
    }
    JPanel previewPanel(String title,JLabel info,Preview preview){
        JPanel p=new JPanel(new BorderLayout(0,4));p.setBackground(ProApp.PANEL);p.setBorder(new EmptyBorder(8,8,8,8));
        JLabel heading=ProApp.label(title);heading.setFont(heading.getFont().deriveFont(Font.BOLD,14f));p.add(heading,BorderLayout.NORTH);p.add(preview,BorderLayout.CENTER);p.add(info,BorderLayout.SOUTH);return p;
    }
    JButton button(String title,Runnable action){JButton b=new JButton(title);b.addActionListener(e->{if(!busy)action.run();});controls.add(b);return b;}
    void block(JPanel p,JComponent c){ProApp.block(p,c);controls.add(c);}
    int factor(){return new int[]{1,2,4,8}[scale.getSelectedIndex()];}
    int selectedDpi(){return (Integer)dpi.getSelectedItem();}
    ImageEnhancer.Settings settings(){return new ImageEnhancer.Settings(factor(),noise.getSelectedIndex(),sharpness.getValue(),remove.isSelected(),background,tolerance.getValue());}
    void changeZoom(double ratio){zoom=Math.max(1,Math.min(12,zoom*ratio));if(zoom==1)panX=panY=0;repaintPreviews();}
    void repaintPreviews(){before.repaint();after.repaint();}
    void changed(){
        if(result!=null){stale=true;resultInfo.setText("Hasil lama — proses ulang untuk menerapkan perubahan");}
        refresh();
    }
    void refresh(){
        for(JComponent c:controls)c.setEnabled(!busy);
        offline.setEnabled(!busy&&original!=null);cloud.setEnabled(!busy&&original!=null&&factor()>1);
        pick.setEnabled(!busy&&original!=null);tolerance.setEnabled(!busy&&remove.isSelected());
        sample.setBackground(new Color(background|0xff000000));sample.setForeground((ImageEnhancer.r(background)+ImageEnhancer.g(background)+ImageEnhancer.b(background)>380)?Color.BLACK:Color.WHITE);
        sample.setText(String.format("  #%06X (latar)",background&0xffffff));
        if(original!=null){ImageEnhancer.Size s=ImageEnhancer.planned(original,factor());boolean cap=s.width()!=(long)original.getWidth()*factor()||s.height()!=(long)original.getHeight()*factor();planInfo.setText("<html>"+s+(cap?"<br>Skala dibatasi memori":"")+"</html>");}
        else planInfo.setText("—");
        boolean valid=result!=null&&!stale;
        if(valid)try{
            ImageEnhancer.Size s=exportSize();double w=s.width()*2.54/selectedDpi(),h=s.height()*2.54/selectedDpi();
            printInfo.setText(String.format(Locale.ROOT,"<html>%s<br>%.2f × %.2f cm @ %d DPI%s</html>",s,w,h,selectedDpi(),s.width()!=result.getWidth()?"<br>Ukuran piksel diubah":""));
        }catch(Exception e){valid=false;printInfo.setText("<html>"+e.getMessage()+"</html>");}
        else printInfo.setText("—");
        export.setEnabled(!busy&&valid);trace.setEnabled(!busy&&valid);progress.setVisible(busy);progress.setIndeterminate(busy);
    }
    ImageEnhancer.Size exportSize(){
        String w=cm.getText().strip().replace(',','.');
        if(w.isEmpty())return new ImageEnhancer.Size(result.getWidth(),result.getHeight());
        try{return ImageEnhancer.printSize(Double.parseDouble(w),selectedDpi(),result);}
        catch(NumberFormatException e){throw new IllegalArgumentException("Lebar cm harus berupa angka.");}
    }
    <T> void worker(String message,Callable<T> run,Consumer<T> done){
        busy=true;status.setText(message);refresh();
        new SwingWorker<T,Void>(){
            protected T doInBackground()throws Exception{return run.call();}
            protected void done(){busy=false;try{done.accept(get());}catch(Exception e){Throwable c=e.getCause()==null?e:e.getCause();String m=c.getMessage()==null?"Operasi gagal":c.getMessage();status.setText("Gagal: "+m);JOptionPane.showMessageDialog(EnhancerWindow.this,m,"Image Enhancer",JOptionPane.ERROR_MESSAGE);}finally{refresh();}}
        }.execute();
    }
    void openImage(){
        JFileChooser f=app.chooser("Gambar PNG, JPG, BMP","png","jpg","jpeg","bmp","gif");
        if(f.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;File file=f.getSelectedFile();
        worker("Membaca gambar asli…",()->ImageEnhancer.read(file),loaded->{
            original=loaded.image();result=null;stale=false;zoom=1;panX=panY=0;sourceName=file.getName().replaceFirst("\\.[^.]+$","");
            background=original.getRGB(0,0);sourceInfo.setText(original.getWidth()+" × "+original.getHeight()+" px");resultInfo.setText("Belum diproses");cm.setText("");
            boolean limited=original.getWidth()!=loaded.originalWidth()||original.getHeight()!=loaded.originalHeight();
            status.setText(limited?"Sumber "+loaded.originalWidth()+" × "+loaded.originalHeight()+" px dibatasi saat dibaca.":"Gambar asli siap. Atur perbaikan, lalu proses.");repaintPreviews();
        });
    }
    void process(boolean online){
        if(original==null)return;ImageEnhancer.Settings s=settings();BufferedImage source=original;String token="";
        if(online){
            int answer=JOptionPane.showConfirmDialog(this,"AI Real-ESRGAN melalui layanan Replicate.\nGambar yang diproses akan dikirim ke Replicate; bukan ke GitHub.\nLayanan dapat mengenakan biaya dan menyimpan data sesuai kebijakannya.\nInput PNG dibatasi 700 KB; jangan gunakan gambar rahasia.\nToken hanya digunakan untuk permintaan ini, tidak disimpan. Lanjut?","Persetujuan upload AI",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE);
            if(answer!=JOptionPane.YES_OPTION)return;
            JPasswordField field=new JPasswordField(28);
            if(JOptionPane.showConfirmDialog(this,field,"Masukkan token API Replicate",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
            char[] chars=field.getPassword();token=new String(chars).trim();Arrays.fill(chars,'\0');field.setText("");
            if(token.isEmpty())return;
        }
        final String key=token;
        worker(online?"AI online: menyiapkan gambar / menunggu hasil…":"Memproses di komputer…",()->online?CloudEnhancer.enhance(source,s,key):ImageEnhancer.enhance(source,s),out->{
            result=out;stale=false;cm.setText("");resultInfo.setText(result.getWidth()+" × "+result.getHeight()+" px · "+(online?"AI Real-ESRGAN":"Offline"));
            status.setText("Selesai. Periksa sebelum/sesudah, lalu ekspor PNG atau tracing.");repaintPreviews();
        });
    }
    void export(){
        ImageEnhancer.Size size=exportSize();int resolution=selectedDpi();
        JFileChooser chooser=app.chooser("PNG transparan","png");chooser.setSelectedFile(new File(sourceName+"-ENHANCED.png"));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File chosen=chooser.getSelectedFile();
        final File f=chosen.getName().toLowerCase(Locale.ROOT).endsWith(".png")?chosen:new File(chosen.getPath()+".png");
        if(f.exists()&&JOptionPane.showConfirmDialog(this,"Ganti file "+f.getName()+"?","Konfirmasi",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        BufferedImage b=result;
        worker("Menyimpan PNG…",()->{BufferedImage resized=ImageEnhancer.resize(b,size.width(),size.height());ImageEnhancer.png(resized,f,resolution);return f;},file->status.setText("PNG tersimpan: "+file.getName()+" · "+size+" @ "+resolution+" DPI"));
    }
    void useForTracing(){
        if(app.doc.dirty&&JOptionPane.showConfirmDialog(this,"Proyek vektor saat ini belum disimpan. Lanjut tanpa menyimpan?","Perubahan belum disimpan",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;ImageEnhancer.Size size=exportSize();
        double wm=size.width()*25.4/selectedDpi(),hm=size.height()*25.4/selectedDpi();
        if(wm<1||hm<1||wm>5000||hm>5000){JOptionPane.showMessageDialog(this,"Ukuran proyek vektor harus 1–5000 mm. Sesuaikan DPI/lebar.");return;}
        if(JOptionPane.showConfirmDialog(this,"Hasil raster akan menjadi sumber dokumen vektor baru.\nTracing dibatasi 4 MP agar tetap ringan; PNG resolusi penuh tidak berubah.\nKlik Ubah menjadi vektor setelah kembali ke editor.","Gunakan hasil untuk tracing",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        BufferedImage b=result;ImageEnhancer.Size fit=ImageEnhancer.fit(b.getWidth(),b.getHeight(),1,ProDocument.MAX_SIDE,ProDocument.MAX_PIXELS);
        worker("Menyiapkan sumber tracing…",()->ImageEnhancer.resize(b,fit.width(),fit.height()),img->{
            ProDocument d=ProDocument.fromImage(img);d.widthMm=wm;d.heightMm=hm;d.dirty=true;
            app.installDocument(d,null,"Hasil Enhancer siap untuk tracing: "+fit+". PNG penuh tetap terpisah.");dispose();
        });
    }
    final class Preview extends JPanel {
        final boolean processed;int dx,dy,dw,dh;
        Preview(boolean processed){
            this.processed=processed;setBackground(ProApp.BG);
            addMouseWheelListener(e->{if(!busy)changeZoom(Math.pow(1.22,-e.getWheelRotation()));});
            MouseAdapter mouse=new MouseAdapter(){
                int lastX,lastY,startX,startY;boolean moved;
                public void mousePressed(MouseEvent e){lastX=startX=e.getX();lastY=startY=e.getY();moved=false;}
                public void mouseDragged(MouseEvent e){
                    if(busy||dw<=0||dh<=0)return;
                    if(Math.abs(e.getX()-startX)+Math.abs(e.getY()-startY)>4)moved=true;
                    if(moved&&zoom>1){
                        double mx=Math.max(0,(dw-getWidth())/(2.0*dw)),my=Math.max(0,(dh-getHeight())/(2.0*dh));
                        panX=Math.max(-mx,Math.min(mx,panX+(e.getX()-lastX)/(double)dw));
                        panY=Math.max(-my,Math.min(my,panY+(e.getY()-lastY)/(double)dh));repaintPreviews();
                    }
                    lastX=e.getX();lastY=e.getY();
                }
                public void mouseReleased(MouseEvent e){
                    if(moved||busy||processed||original==null||dw<=0||dh<=0||e.getX()<dx||e.getY()<dy||e.getX()>=dx+dw||e.getY()>=dy+dh)return;
                    int x=(int)((e.getX()-dx)*(double)original.getWidth()/dw),y=(int)((e.getY()-dy)*(double)original.getHeight()/dh);
                    background=original.getRGB(x,y);remove.setSelected(true);changed();status.setText("Warna latar dipilih. Proses ulang untuk melihat transparansi.");
                }
            };addMouseListener(mouse);addMouseMotionListener(mouse);
        }
        protected void paintComponent(Graphics gg){
            super.paintComponent(gg);BufferedImage b=processed?result:original;Graphics2D g=(Graphics2D)gg.create();
            if(b==null){g.setColor(ProApp.MUTED);String note=processed?"Belum ada hasil":"Buka gambar asli";g.drawString(note,Math.max(6,(getWidth()-g.getFontMetrics().stringWidth(note))/2),getHeight()/2);g.dispose();return;}
            double k=Math.min(getWidth()/(double)b.getWidth(),getHeight()/(double)b.getHeight())*zoom;
            dw=Math.max(1,(int)Math.round(b.getWidth()*k));dh=Math.max(1,(int)Math.round(b.getHeight()*k));dx=(getWidth()-dw)/2+(int)Math.round(Math.max(-Math.max(0,(dw-getWidth())/(2.0*dw)),Math.min(Math.max(0,(dw-getWidth())/(2.0*dw)),panX))*dw);dy=(getHeight()-dh)/2+(int)Math.round(Math.max(-Math.max(0,(dh-getHeight())/(2.0*dh)),Math.min(Math.max(0,(dh-getHeight())/(2.0*dh)),panY))*dh);
            Rectangle area=new Rectangle(dx,dy,dw,dh).intersection(new Rectangle(0,0,getWidth(),getHeight()));
            for(int y=area.y;y<area.y+area.height;y+=12)for(int x=area.x;x<area.x+area.width;x+=12){g.setColor(((x-area.x)/12+(y-area.y)/12)%2==0?new Color(0xffe7e7e7):new Color(0xffbfc3c5));g.fillRect(x,y,Math.min(12,area.x+area.width-x),Math.min(12,area.y+area.height-y));}
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,k>1?RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR:RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(b,dx,dy,dw,dh,null);g.dispose();
        }
    }
}
