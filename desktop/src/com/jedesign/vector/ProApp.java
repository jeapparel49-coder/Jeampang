package com.jedesign.vector;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class ProApp extends JPanel {
    static final Color BG=new Color(0xff18222e),PANEL=new Color(0xff202e3d),FIELD=new Color(0xff2b3c4d),TEXT=new Color(0xffedf5fa),MUTED=new Color(0xffafbfcd),TEAL=new Color(0xff007e90),LINE=new Color(0xff384a5c);
    JFrame frame;
    ProDocument doc=new ProDocument(1000,700);
    File projectFile;
    int originalFileWidth,originalFileHeight;
    final JLabel sourceInfo=muted("Belum ada gambar");
    ProCanvas canvas;
    boolean busy=false,hasTap=false,updatingList=false;
    float tapX,tapY;
    int selected=-1,newColor=0xff15a8c1;
    final JLabel status=new JLabel("Siap. Buka gambar atau buat grafik baru."),zoomLabel=new JLabel("100%"),summary=new JLabel("Tidak ada objek terpilih"),mediaLabel=new JLabel("210 × 147 mm");
    final JLabel traceInfo=new JLabel("Belum dikonversi");
    VectorEngine.Result lastTraceResult;
    String lastTraceName;
    final JProgressBar progress=new JProgressBar();
    final JLabel paletteHint=muted("0 = otomatis (Logo HD)");
    final JSpinner count=new JSpinner(new SpinnerNumberModel(32,2,256,1));
    final JComboBox<String> detail=new JComboBox<>(new String[]{"Ringan","Seimbang","Tinggi","Maksimum"});
    final JComboBox<String> profile=new JComboBox<>(new String[]{"Standar (ringan)","Logo / teks tajam","Foto HD","Kurva presisi","Ilustrasi / kartun HD","Ultra Precision (logo/kartun)","Smart Restoration (low-res)","Studio Precision (low-res)","Smooth Curve (low-res)","Contour Flow (logo/kartun)","Logo HD (High Resolution)"});
    final JCheckBox mono=new JCheckBox("Hitam putih"),sharp=new JCheckBox("Vektor tajam otomatis",true),enhance=new JCheckBox("Pertegas tepi foto",true);
    final JToggleButton select=new JToggleButton("Pilih / geser"),pan=new JToggleButton("Pan"),nodes=new JToggleButton("Node"),polygon=new JToggleButton("Kurva manual"),rect=new JToggleButton("Kotak"),ellipse=new JToggleButton("Elips"),line=new JToggleButton("Garis");
    final JToggleButton original=new JToggleButton("Asli"),vector=new JToggleButton("Vektor",true);
    final DefaultListModel<VectorEngine.Layer> layerModel=new DefaultListModel<>();
    final JList<VectorEngine.Layer> layers=new JList<>(layerModel);
    JButton fillButton,styleButton,splitButton,transformButton,textEditButton,deleteButton,duplicateButton,hideButton,upButton,downButton,cmykButton,undoButton,redoButton,traceButton,colorTraceButton;
    final ArrayList<AbstractButton> workButtons=new ArrayList<>();

    public ProApp(){
        super(new BorderLayout(0,0));setBackground(BG);doc.heightMm=147;
        profile.setSelectedIndex(9);detail.setSelectedIndex(3);
        if(count.getEditor() instanceof JSpinner.DefaultEditor){JTextField tf=((JSpinner.DefaultEditor)count.getEditor()).getTextField();tf.setBackground(FIELD);tf.setForeground(TEXT);tf.setCaretColor(TEXT);}
        canvas=new ProCanvas(this);canvas.sharp=true;
        add(header(),BorderLayout.NORTH);
        JPanel content=new JPanel(new BorderLayout(1,0));content.setBackground(LINE);
        content.add(left(),BorderLayout.WEST);content.add(workspace(),BorderLayout.CENTER);content.add(right(),BorderLayout.EAST);
        add(content,BorderLayout.CENTER);add(footer(),BorderLayout.SOUTH);
        setupKeys();refreshAll(false);
    }
    static void theme(){
        UIManager.put("Panel.background",PANEL);UIManager.put("Label.foreground",TEXT);UIManager.put("Button.background",FIELD);UIManager.put("Button.foreground",TEXT);
        UIManager.put("ToggleButton.background",FIELD);UIManager.put("ToggleButton.foreground",TEXT);UIManager.put("ToggleButton.select",TEAL);
        UIManager.put("CheckBox.background",PANEL);UIManager.put("CheckBox.foreground",TEXT);UIManager.put("ComboBox.background",FIELD);UIManager.put("ComboBox.foreground",TEXT);
        UIManager.put("TextField.background",FIELD);UIManager.put("TextField.foreground",TEXT);UIManager.put("TextField.caretForeground",TEXT);
        UIManager.put("TextArea.background",FIELD);UIManager.put("TextArea.foreground",TEXT);UIManager.put("TextArea.caretForeground",TEXT);
        UIManager.put("List.background",PANEL);UIManager.put("List.foreground",TEXT);UIManager.put("List.selectionBackground",TEAL);UIManager.put("List.selectionForeground",Color.WHITE);
        UIManager.put("OptionPane.background",PANEL);UIManager.put("OptionPane.messageForeground",TEXT);UIManager.put("ScrollPane.background",PANEL);
        UIManager.put("MenuBar.background",BG);UIManager.put("Menu.foreground",TEXT);UIManager.put("MenuItem.foreground",TEXT);UIManager.put("MenuItem.background",PANEL);
        UIManager.put("Slider.background",PANEL);UIManager.put("Slider.foreground",TEXT);UIManager.put("TitledBorder.titleColor",TEXT);
        UIManager.put("Button.font",new Font("SansSerif",Font.PLAIN,13));UIManager.put("Label.font",new Font("SansSerif",Font.PLAIN,13));
    }
    static JPanel vertical(){JPanel p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setBackground(PANEL);return p;}
    static JPanel row(){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,5,3));p.setBackground(PANEL);return p;}
    static JLabel label(String s){JLabel l=new JLabel(s);l.setForeground(TEXT);return l;}
    static JLabel muted(String s){JLabel l=new JLabel(s);l.setForeground(MUTED);l.setFont(new Font("SansSerif",Font.PLAIN,12));return l;}
    static void section(JPanel p,String name){p.add(Box.createVerticalStrut(9));JLabel l=label(name);l.setFont(l.getFont().deriveFont(Font.BOLD,13f));l.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(l);p.add(Box.createVerticalStrut(4));}
    static void block(JPanel p,JComponent c){c.setAlignmentX(Component.LEFT_ALIGNMENT);Dimension d=c.getPreferredSize();c.setMaximumSize(new Dimension(Integer.MAX_VALUE,Math.max(27,d.height)));p.add(c);p.add(Box.createVerticalStrut(4));}
    JButton button(String name,Runnable action){JButton b=new JButton(name);b.setFocusPainted(false);b.setMargin(new Insets(4,9,4,9));b.addActionListener(e->{if(!busy)action.run();});workButtons.add(b);return b;}
    JButton primary(String name,Runnable action){JButton b=button(name,action);b.setBackground(TEAL);b.setForeground(Color.WHITE);return b;}
    static JPanel divide(JComponent... c){JPanel p=new JPanel(new GridLayout(1,c.length,4,0));p.setBackground(PANEL);for(JComponent x:c)p.add(x);return p;}
    JPanel header(){
        JPanel p=new JPanel(new BorderLayout());p.setBackground(BG);p.setBorder(new EmptyBorder(9,14,9,12));
        JPanel branding=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));branding.setOpaque(false);
        JLabel mark=new JLabel("JE");mark.setOpaque(true);mark.setBackground(TEAL);mark.setForeground(Color.WHITE);mark.setHorizontalAlignment(SwingConstants.CENTER);mark.setPreferredSize(new Dimension(37,37));mark.setFont(new Font("SansSerif",Font.BOLD,19));branding.add(mark);
        JPanel names=vertical();names.setOpaque(false);JLabel title=label("DESIGN VECTOR PRO");title.setFont(new Font("SansSerif",Font.BOLD,17));names.add(title);names.add(muted("Desktop · Windows Edition 2.7.1"));branding.add(names);p.add(branding,BorderLayout.WEST);
        JPanel actions=row();actions.setOpaque(false);
        actions.add(button("Baru",()->newDocument()));actions.add(primary("Enhancer",()->new EnhancerWindow(this).setVisible(true)));actions.add(primary("Buka gambar",()->openImage()));actions.add(button("Buka proyek",()->openProject()));actions.add(button("Simpan",()->save(false)));actions.add(primary("Ekspor",()->export()));p.add(actions,BorderLayout.EAST);
        return p;
    }
    JPanel left(){
        JPanel outer=new JPanel(new BorderLayout());outer.setBackground(PANEL);outer.setPreferredSize(new Dimension(235,500));
        JPanel p=vertical();p.setBorder(new EmptyBorder(12,13,13,13));
        JLabel title=label("KONVERSI GAMBAR");title.setFont(title.getFont().deriveFont(Font.BOLD,15f));p.add(title);
        section(p,"Mode tracing");block(p,profile);
        profile.addActionListener(e->applyTraceProfile());
        section(p,"Palet warna");block(p,count);block(p,paletteHint);paletteHint.setVisible(false);
        JPanel presets=new JPanel(new GridLayout(1,4,3,0));presets.setBackground(PANEL);
        for(int n:new int[]{64,128,256,512}){JButton b=button(""+n,()->{if(n==512&&profile.getSelectedIndex()!=2)profile.setSelectedIndex(2);count.setValue(n);});b.setMargin(new Insets(3,3,3,3));presets.add(b);}block(p,presets);
        section(p,"Detail tracing");block(p,detail);block(p,mono);block(p,enhance);
        enhance.setEnabled(false);
        mono.addActionListener(e->enhance.setEnabled(!busy&&!mono.isSelected()&&profile.getSelectedIndex()==2));
        traceButton=primary("Ubah menjadi vektor",()->trace());block(p,traceButton);
        traceInfo.setForeground(MUTED);traceInfo.setFont(new Font("SansSerif",Font.PLAIN,11));block(p,traceInfo);sourceInfo.setPreferredSize(new Dimension(205,48));block(p,sourceInfo);
        colorTraceButton=button("Trace satu warna (area)",()->startColorTrace());block(p,colorTraceButton);
        section(p,"Grafik & teks");
        block(p,button("Tambah kotak / elips / garis",()->shapeDialog()));
        block(p,button("Tambah teks",()->textDialog(false)));
        block(p,button("Tracing manual (titik)",()->startPolygon()));
        block(p,button("Selesai bentuk manual",()->canvas.finishPolygon()));
        section(p,"Ukuran cetak");
        block(p,mediaLabel);block(p,button("Atur lebar × tinggi (mm)",()->printDialog()));
        section(p,"Riwayat");
        undoButton=button("Undo",()->history(false));redoButton=button("Redo",()->history(true));block(p,divide(undoButton,redoButton));
        p.add(Box.createVerticalGlue());
        JLabel help=muted("<html>Ctrl+Z / Ctrl+Y · Undo/Redo<br>Ctrl+D · duplikat<br>Scroll · zoom<br>Spasi / tombol tengah · geser kanvas</html>");help.setAlignmentX(Component.LEFT_ALIGNMENT);p.add(help);
        JScrollPane sc=new JScrollPane(p);sc.setBorder(null);sc.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);outer.add(sc);return outer;
    }
    void applyTraceProfile(){
        int i=profile.getSelectedIndex();
        SpinnerNumberModel m=(SpinnerNumberModel)count.getModel();
        m.setMinimum(i==10?0:2);m.setMaximum(i==2?512:256);count.setValue(i==10?0:i==2?256:i>=5?32:64);
        paletteHint.setVisible(i==10);
        if(i==10)mono.setSelected(false);mono.setEnabled(!busy&&i!=10);
        detail.setSelectedIndex(i==2||i==3||i==4||i>=5?3:i==1?2:1);
        enhance.setEnabled(!busy&&i==2&&!mono.isSelected());
        status(i==10?"Logo HD: buka gambar asli kapan saja; 0 = otomatis, hingga 8 MP. Khusus logo warna solid.":i==9?"Contour Flow: bersihkan warna transisi pada tepi; gunakan Smooth Curve untuk detail warna halus.":i==8?"Smooth Curve: kurangi bercak dan perhalus kurva ilustrasi; gunakan Studio untuk detail warna lebih tinggi.":i==7?"Studio Precision: palet abu-abu gelap terpisah, kurva lebih halus; buka sumber asli.":i==6?"Smart Restoration: gambar kecil, rekonstruksi batas warna dan tinta; detail asli bisa berubah.":i==5?"Ultra Precision: bersihkan warna transisi, kurva bersama; warna halus dapat berubah.":i==4?"Ilustrasi / kartun HD: batas subpiksel dan warna halus untuk gambar bergaris.":i==3?"Kurva presisi: tepi logo/teks lebih bersih; warna gradasi bisa berubah.":i==2?"Foto HD: lebih banyak warna dan detail; bisa lebih lama.":i==1?"Logo / teks: pertahankan sudut dan detail kecil.":"Standar: cepat dan ringan.");
    }
    JPanel workspace(){
        JPanel p=new JPanel(new BorderLayout());p.setBackground(BG);
        JPanel tools=new JPanel(new GridLayout(3,1));tools.setBackground(BG);tools.setBorder(new EmptyBorder(4,5,4,5));
        JPanel left=row(),shapes=row();left.setOpaque(false);shapes.setOpaque(false);ButtonGroup group=new ButtonGroup();for(JToggleButton b:new JToggleButton[]{select,pan,nodes,polygon,rect,ellipse,line}){group.add(b);(b==rect||b==ellipse||b==line?shapes:left).add(b);b.setFocusPainted(false);b.setMargin(new Insets(4,8,4,8));}
        select.setSelected(true);select.addActionListener(e->canvas.setTool(ProCanvas.Tool.SELECT));pan.addActionListener(e->canvas.setTool(ProCanvas.Tool.PAN));nodes.addActionListener(e->startNodes());polygon.addActionListener(e->startPolygon());
        rect.addActionListener(e->startShape(ProCanvas.Tool.RECT));ellipse.addActionListener(e->startShape(ProCanvas.Tool.ELLIPSE));line.addActionListener(e->startShape(ProCanvas.Tool.LINE));
        tools.add(left);tools.add(shapes);
        JPanel right=row();right.setOpaque(false);ButtonGroup view=new ButtonGroup();view.add(original);view.add(vector);right.add(original);right.add(vector);
        original.addActionListener(e->{if(doc.source!=null)canvas.displayMode(true);else {vector.setSelected(true);status("Tidak ada gambar sumber.");}});vector.addActionListener(e->canvas.displayMode(false));
        right.add(button("−",()->canvas.zoomAt(1/1.25,canvas.getWidth()/2.,canvas.getHeight()/2.)));right.add(zoomLabel);right.add(button("+",()->canvas.zoomAt(1.25,canvas.getWidth()/2.,canvas.getHeight()/2.)));right.add(button("Pas",()->canvas.fit()));
        tools.add(right);
        p.add(tools,BorderLayout.NORTH);p.add(canvas,BorderLayout.CENTER);
        JPanel lower=row();lower.setBackground(BG);sharp.addActionListener(e->{canvas.setSharp(sharp.isSelected());});
        lower.add(sharp);lower.add(muted("Tajam setelah zoom berhenti"));p.add(lower,BorderLayout.SOUTH);return p;
    }
    JPanel right(){
        JPanel outer=new JPanel(new BorderLayout(0,0));outer.setPreferredSize(new Dimension(282,500));outer.setBackground(PANEL);
        JPanel inspect=vertical();inspect.setBorder(new EmptyBorder(12,12,8,12));
        JLabel title=label("PROPERTI OBJEK");title.setFont(title.getFont().deriveFont(Font.BOLD,15f));inspect.add(title);inspect.add(Box.createVerticalStrut(8));block(inspect,summary);
        fillButton=button("Warna isi",()->fill());cmykButton=button("CMYK → RGB",()->cmyk());block(inspect,divide(fillButton,cmykButton));
        styleButton=button("Gradasi / garis / transparansi",()->styleDialog());block(inspect,styleButton);
        splitButton=button("Pisahkan bidang terpilih",()->split());block(inspect,splitButton);
        transformButton=button("Ukuran / rotasi / balik",()->transform());block(inspect,transformButton);
        textEditButton=button("Edit teks terpilih",()->textDialog(true));block(inspect,textEditButton);
        duplicateButton=button("Duplikat",()->duplicate());deleteButton=button("Hapus",()->delete());block(inspect,divide(duplicateButton,deleteButton));
        hideButton=button("Sembunyikan",()->toggleVisible());block(inspect,hideButton);
        upButton=button("Naik layer",()->reorder(1));downButton=button("Turun layer",()->reorder(-1));block(inspect,divide(upButton,downButton));
        JScrollPane insScroll=new JScrollPane(inspect);insScroll.setBorder(null);insScroll.setPreferredSize(new Dimension(282,392));insScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);outer.add(insScroll,BorderLayout.NORTH);
        // The layer list stretches vertically and can scroll independently.
        JPanel listPanel=new JPanel(new BorderLayout());listPanel.setBackground(PANEL);listPanel.setBorder(new EmptyBorder(5,12,10,12));
        JLabel title2=label("LAYER / OBJEK");title2.setFont(title2.getFont().deriveFont(Font.BOLD,14f));listPanel.add(title2,BorderLayout.NORTH);
        layers.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);layers.setFixedCellHeight(30);layers.setCellRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> list,Object obj,int index,boolean sel,boolean focus){
                JLabel c=(JLabel)super.getListCellRendererComponent(list,obj,index,sel,focus);VectorEngine.Layer l=(VectorEngine.Layer)obj;
                c.setText((l.visible?"":"◌ ")+(index+1)+"   "+(l.textSpec==null?VectorEngine.hex(l.color)+" · "+l.contours+" kontur":"Teks: "+l.textSpec.text.replace('\n',' ')));
                c.setIcon(new Swatch(l.color,l.gradient?l.gradientColor:l.color));c.setBorder(new EmptyBorder(3,4,3,4));return c;
            }
        });
        layers.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&!updatingList&&!busy){selected=layers.getSelectedIndex();hasTap=false;canvas.displayMode(false);vector.setSelected(true);refreshInspector();canvas.repaint();}});
        JScrollPane scroll=new JScrollPane(layers);scroll.setBorder(new LineBorder(LINE));listPanel.add(scroll);outer.add(listPanel,BorderLayout.CENTER);
        return outer;
    }
    JPanel footer(){
        JPanel p=new JPanel(new BorderLayout(8,0));p.setBackground(BG);p.setBorder(new EmptyBorder(7,12,7,12));status.setForeground(MUTED);p.add(status,BorderLayout.CENTER);progress.setPreferredSize(new Dimension(140,13));progress.setVisible(false);p.add(progress,BorderLayout.EAST);return p;
    }
    static class Swatch implements Icon{
        final int c1,c2;Swatch(int a,int b){c1=a;c2=b;}
        public int getIconWidth(){return 20;}public int getIconHeight(){return 15;}
        public void paintIcon(Component c,Graphics gg,int x,int y){Graphics2D g=(Graphics2D)gg.create();g.setPaint(new GradientPaint(x,y,ProDocument.awt(c1),x+20,y,ProDocument.awt(c2)));g.fillRoundRect(x,y+1,20,14,4,4);g.setColor(new Color(0xff6d8392));g.drawRoundRect(x,y+1,19,13,4,4);g.dispose();}
    }
    void setupKeys(){
        key("control O","open",()->openImage());key("control shift O","openproject",()->openProject());key("control S","save",()->save(false));key("control shift S","saveas",()->save(true));
        key("control Z","undo",()->history(false));key("control Y","redo",()->history(true));key("control shift Z","redo2",()->history(true));key("control D","duplicate",()->duplicate());key("DELETE","delete",()->delete());key("F","fit",()->canvas.fit());
    }
    void key(String stroke,String name,Runnable r){getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke),name);getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent e){if(!busy)r.run();}});}
    void status(String s){status.setText(s);}
    void updateZoom(){zoomLabel.setText(Math.round(canvas.zoom*100)+"%");}
    void toolChanged(){
        select.setSelected(canvas.tool==ProCanvas.Tool.SELECT);pan.setSelected(canvas.tool==ProCanvas.Tool.PAN);nodes.setSelected(canvas.tool==ProCanvas.Tool.NODES);polygon.setSelected(canvas.tool==ProCanvas.Tool.POLYGON);rect.setSelected(canvas.tool==ProCanvas.Tool.RECT);ellipse.setSelected(canvas.tool==ProCanvas.Tool.ELLIPSE);line.setSelected(canvas.tool==ProCanvas.Tool.LINE);
    }
    VectorEngine.Layer active(){return selected>=0&&selected<doc.result.layers.size()?doc.result.layers.get(selected):null;}
    void setSelection(int i){
        selected=i>=0&&i<doc.result.layers.size()?i:-1;hasTap=false;updatingList=true;
        layers.setSelectedIndex(selected);if(selected>=0)layers.ensureIndexIsVisible(selected);updatingList=false;
        refreshInspector();canvas.repaint();
    }
    void selectAt(float x,float y){
        int sel=-1;
        for(int i=doc.result.layers.size()-1;i>=0;i--)if(VectorEdit.hit(doc.result.layers.get(i),x,y)){sel=i;break;}
        setSelection(sel);if(sel>=0){hasTap=true;tapX=x;tapY=y;refreshInspector();}
        status(sel<0?"Tidak ada bidang di titik ini.":"Kelompok "+(sel+1)+" dipilih. Gunakan Pisahkan bidang untuk memilih bagian yang disentuh.");
    }
    void refreshInspector(){
        VectorEngine.Layer l=active();boolean yes=l!=null&&!busy;
        summary.setText(l==null?"Tidak ada objek terpilih":(l.textSpec!=null?"Teks":"Objek "+(selected+1))+" · "+l.contours+" kontur"+(l.visible?"":" (tersembunyi)"));
        for(JButton b:new JButton[]{fillButton,cmykButton,styleButton,transformButton,duplicateButton,deleteButton,hideButton})b.setEnabled(yes);
        splitButton.setEnabled(yes&&hasTap&&l.contours>1&&l.textSpec==null);
        textEditButton.setEnabled(yes&&l.textSpec!=null);upButton.setEnabled(yes&&selected<doc.result.layers.size()-1);downButton.setEnabled(yes&&selected>0);
        hideButton.setText(l!=null&&!l.visible?"Tampilkan":"Sembunyikan");
        fillButton.setIcon(l!=null?new Swatch(l.color,l.color):null);
        traceButton.setEnabled(!busy&&doc.source!=null);colorTraceButton.setEnabled(!busy&&doc.source!=null);undoButton.setEnabled(!busy&&!doc.undo.isEmpty());redoButton.setEnabled(!busy&&!doc.redo.isEmpty());
    }
    void refreshAll(boolean geometryChanged){
        updatingList=true;layerModel.clear();for(VectorEngine.Layer l:doc.result.layers)layerModel.addElement(l);
        if(selected>=doc.result.layers.size())selected=-1;layers.setSelectedIndex(selected);if(selected>=0)layers.ensureIndexIsVisible(selected);updatingList=false;
        mediaLabel.setText(ProExport.f(doc.widthMm)+" × "+ProExport.f(doc.heightMm)+" mm");original.setEnabled(doc.source!=null&&!busy);vector.setEnabled(!busy);
        traceInfo.setText(doc.result.layers.isEmpty()?"Belum dikonversi":doc.result==lastTraceResult?"Hasil utama: "+lastTraceName:"Hasil: objek vektor");
        if(doc.source==null)sourceInfo.setText("Belum ada gambar");
        else {
            String nativeSize=originalFileWidth>0?"File: "+originalFileWidth+" × "+originalFileHeight+" px<br>":"Sumber dokumen<br>";
            String grid=doc.result==lastTraceResult?"<br>Kisi: "+doc.result.width+" × "+doc.result.height+" px":"";
            sourceInfo.setText("<html>"+nativeSize+"Impor: "+doc.source.getWidth()+" × "+doc.source.getHeight()+" px"+grid+"</html>");
        }
        refreshInspector();updateZoom();
        if(frame!=null)frame.setTitle("JE DESIGN VECTOR PRO 2.7.1 — "+(projectFile!=null?projectFile.getName():"Proyek baru")+(doc.dirty?" *":""));
        if(geometryChanged)canvas.changed();else canvas.repaint();
    }
    void changed(String msg){hasTap=false;canvas.showOriginal=false;vector.setSelected(true);doc.dirty=true;status(msg);refreshAll(true);}
    void replaceSelected(VectorEngine.Layer l,String msg){if(active()==null||busy)return;doc.checkpoint();doc.result.layers.set(selected,l);changed(msg);}
    void addLayer(VectorEngine.Layer l,String msg){if(busy)return;if(doc.result.layers.size()>=4096){status("Batas jumlah layer tercapai.");return;}doc.checkpoint();doc.result.layers.add(l);selected=doc.result.layers.size()-1;changed(msg);}
    void history(boolean forward){if(busy||(forward?doc.redo.isEmpty():doc.undo.isEmpty()))return;doc.restore(forward);selected=-1;hasTap=false;canvas.setTool(ProCanvas.Tool.SELECT);changed(forward?"Redo.":"Undo.");}
    void setBusy(boolean b){
        busy=b;for(AbstractButton x:workButtons)x.setEnabled(!b);
        count.setEnabled(!b);detail.setEnabled(!b);profile.setEnabled(!b);mono.setEnabled(!b&&profile.getSelectedIndex()!=10);enhance.setEnabled(!b&&profile.getSelectedIndex()==2&&!mono.isSelected());layers.setEnabled(!b);original.setEnabled(!b&&doc.source!=null);vector.setEnabled(!b);
        for(JToggleButton x:new JToggleButton[]{select,pan,nodes,polygon,rect,ellipse,line})x.setEnabled(!b);
        progress.setVisible(b);progress.setIndeterminate(b);refreshInspector();
    }
    <T> void async(String message,Callable<T> action,Consumer<T> onSuccess){
        if(busy)return;setBusy(true);status(message);
        new SwingWorker<T,Void>(){
            protected T doInBackground()throws Exception{return action.call();}
            protected void done(){setBusy(false);try{onSuccess.accept(get());}catch(Exception ex){Throwable cause=ex.getCause()==null?ex:ex.getCause();error(cause.getMessage()==null?cause.toString():cause.getMessage());}}
        }.execute();
    }
    void error(String message){status("Gagal: "+message);JOptionPane.showMessageDialog(this,message,"JE DESIGN VECTOR PRO",JOptionPane.ERROR_MESSAGE);}
    boolean confirmDiscard(){return !doc.dirty||JOptionPane.showConfirmDialog(this,"Ada perubahan yang belum disimpan. Simpan proyek dahulu jika masih diperlukan. Lanjut tanpa menyimpan?","Perubahan belum disimpan",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION;}
    JFileChooser chooser(String description,String... ext){JFileChooser f=new JFileChooser();f.setFileFilter(new FileNameExtensionFilter(description,ext));return f;}
    File savePath(String ext,String suggestion,String description){
        JFileChooser f=chooser(description,ext);f.setSelectedFile(new File(suggestion+"."+ext));
        if(f.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return null;
        File file=f.getSelectedFile();if(!file.getName().toLowerCase(Locale.ROOT).endsWith("."+ext))file=new File(file.getPath()+"."+ext);
        if(file.exists()&&JOptionPane.showConfirmDialog(this,"Ganti file yang sudah ada?\n"+file.getName(),"Konfirmasi",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return null;return file;
    }
    void installDocument(ProDocument d,File f,String message){installDocument(d,f,message,0,0);}
    void installDocument(ProDocument d,File f,String message,int nativeW,int nativeH){
        originalFileWidth=nativeW;originalFileHeight=nativeH;
        doc=d;lastTraceResult=null;lastTraceName=null;projectFile=f;selected=-1;hasTap=false;canvas.preview=null;canvas.setTool(ProCanvas.Tool.SELECT);canvas.showOriginal=d.source!=null&&d.result.layers.isEmpty();
        original.setSelected(canvas.showOriginal);vector.setSelected(!canvas.showOriginal);canvas.fit();status(message);refreshAll(true);
    }
    void newDocument(){if(!confirmDiscard())return;ProDocument d=new ProDocument(1000,700);d.heightMm=147;installDocument(d,null,"Dokumen kosong siap.");}
    void openImage(){
        if(!confirmDiscard())return;JFileChooser f=chooser("Gambar (PNG, JPG, BMP)","png","jpg","jpeg","bmp","gif");
        if(f.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;File file=f.getSelectedFile();
        openImageFile(file);
    }
    // Every normal file import keeps the bounded HD source, independent of the
    // selected tracing profile. Old modes still enforce their own grid caps.
    void openImageFile(File file){
        if(busy)return;
        async("Membaca gambar (hingga 8 MP)…",()->ProDocument.readImageData(file,true),data->{
            BufferedImage b=data.image();
            installDocument(ProDocument.fromImage(b),null,"File "+data.originalWidth()+" × "+data.originalHeight()+" px; impor "+b.getWidth()+" × "+b.getHeight()+" px. Pilih mode, lalu konversi.",data.originalWidth(),data.originalHeight());
        });
    }
    void openProject(){
        if(!confirmDiscard())return;JFileChooser f=chooser("Proyek JE Vector PRO","jevp");if(f.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;File file=f.getSelectedFile();
        async("Membuka proyek…",()->ProDocument.openProject(file),p->installDocument(p,file,"Proyek dibuka. "+p.result.layers.size()+" objek."));
    }
    void save(boolean choose){
        if(busy)return;File f=projectFile!=null&&!choose?projectFile:savePath("jevp","JE-DESIGN-PRO","Proyek JE Vector PRO");if(f==null)return;
        long n=0;for(VectorEngine.Layer l:doc.result.layers)n+=l.commands.size();
        if(n>ProDocument.MAX_COMMANDS){error("Proyek terlalu kompleks. Kurangi objek duplikat sebelum menyimpan.");return;}
        async("Menyimpan proyek…",()->{ProDocument.saveProject(doc,f);return f;},file->{projectFile=file;doc.dirty=false;status("Proyek tersimpan: "+file.getName());refreshAll(false);});
    }
    void trace(){
        if(doc.source==null||busy)return;
        if(!doc.result.layers.isEmpty()&&JOptionPane.showConfirmDialog(this,"Konversi ulang mengganti objek saat ini. Bisa Undo bila diperlukan.","Konversi ulang",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        final VectorEngine.Profile mode=VectorEngine.Profile.values()[profile.getSelectedIndex()];
        final String modeName=String.valueOf(profile.getSelectedItem());
        final int n=Math.min((Integer)count.getValue(),mode==VectorEngine.Profile.PHOTO?512:256),d=detail.getSelectedIndex();boolean bw=mono.isSelected(),edge=enhance.isSelected();BufferedImage source=doc.source;
        async("Menelusuri kontur "+profile.getSelectedItem()+"…",()->ProDocument.trace(source,n,d,bw,mode,edge),r->{doc.setTrace(r);lastTraceResult=r;lastTraceName=modeName;selected=-1;canvas.setTool(ProCanvas.Tool.SELECT);canvas.fit();changed("Konversi "+modeName+" selesai · "+r.layers.size()+" warna · "+r.contourCount()+" kontur · "+r.width+" × "+r.height+" px"+((mode==VectorEngine.Profile.RESTORE||mode==VectorEngine.Profile.STUDIO||mode==VectorEngine.Profile.SMOOTH||mode==VectorEngine.Profile.FLOW||mode==VectorEngine.Profile.LOGO_HD)&&!bw?" (kisi tracing; sumber "+source.getWidth()+" × "+source.getHeight()+")":r.width<source.getWidth()||r.height<source.getHeight()?" (resolusi tracing disesuaikan)":""));});
    }
    void startColorTrace(){
        if(doc.source==null||busy)return;
        setSelection(-1);canvas.displayMode(true);original.setSelected(true);
        canvas.setTool(ProCanvas.Tool.COLOR_REGION);
        status("Seret kotak mengelilingi teks atau logo pada gambar asli. Esc batal.");
        canvas.requestFocusInWindow();
    }
    void colorRegion(float x,float y,float ex,float ey){
        if(doc.source==null||busy)return;
        BufferedImage source=doc.source;int dw=doc.result.width,dh=doc.result.height;
        Rectangle crop=ColorTrace.sourceRegion(source,dw,dh,x,y,ex,ey);
        if(crop.width<2||crop.height<2){status("Area terlalu kecil. Seret kotak yang lebih besar.");return;}
        ColorTracePanel editor=new ColorTracePanel(source,crop);
        if(JOptionPane.showConfirmDialog(this,editor,"Trace satu warna",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION){status("Trace warna dibatalkan.");return;}
        final int rgb=editor.picked,tolerance=editor.tolerance.getValue();final boolean clean=editor.clean.isSelected();
        long old=0;for(VectorEngine.Layer l:doc.result.layers)old+=l.commands.size();final long existing=old;
        async("Membentuk kurva warna "+VectorEngine.hex(rgb)+"…",()->ColorTrace.trace(source,crop,rgb,tolerance,clean,dw,dh),layer->{
            if(layer==null){status("Tidak ada kontur warna. Pilih ulang area atau toleransi.");return;}
            if(existing+layer.commands.size()>ProDocument.MAX_COMMANDS){status("Layer terlalu rumit. Pilih area yang lebih kecil.");return;}
            canvas.setTool(ProCanvas.Tool.SELECT);
            addLayer(layer,"Layer warna "+VectorEngine.hex(rgb)+" ditambah · "+layer.contours+" kontur. Layer lama tetap.");
        });
    }
    void split(){VectorEngine.Layer l=active();if(l==null||!hasTap)return;
        final float x=tapX,y=tapY;
        async("Memisahkan bidang…",()->VectorEdit.split(l,x,y),parts->{
            if(parts==null){status("Bidang sudah tunggal atau tidak bisa dipisah secara aman.");return;}
            doc.checkpoint();doc.result.layers.set(selected,parts[0]);doc.result.layers.add(++selected,parts[1]);changed("Bidang dipisahkan; lubang ikut dipertahankan.");
        });
    }
    void fill(){
        VectorEngine.Layer l=active();if(l==null)return;Color color=JColorChooser.showDialog(this,"Warna isi RGB",ProDocument.awt(l.color));if(color==null)return;
        VectorEngine.Layer q=VectorEdit.copy(l);q.color=color.getRGB();replaceSelected(q,"Warna isi diperbarui.");
    }
    static JPanel form(){return new JPanel(new GridLayout(0,2,8,7));}
    static JTextField field(String value){return new JTextField(value,12);}
    static void addField(JPanel p,String label,JComponent value){p.add(label(label));p.add(value);}
    static double value(JTextField f){double d=Double.parseDouble(f.getText().trim().replace(',','.'));if(!Double.isFinite(d))throw new IllegalArgumentException("Angka tidak valid.");return d;}
    static JButton colorButton(String name,int[] rgb,Component parent){
        JButton b=new JButton(name);b.setIcon(new Swatch(rgb[0],rgb[0]));b.addActionListener(e->{Color c=JColorChooser.showDialog(parent,name,ProDocument.awt(rgb[0]));if(c!=null){rgb[0]=c.getRGB();b.setIcon(new Swatch(rgb[0],rgb[0]));}});return b;
    }
    void cmyk(){
        VectorEngine.Layer l=active();if(l==null)return;JPanel p=form();JTextField c=field("0"),m=field("0"),y=field("0"),k=field("0");addField(p,"Cyan 0–100%",c);addField(p,"Magenta 0–100%",m);addField(p,"Yellow 0–100%",y);addField(p,"Black 0–100%",k);
        JPanel box=new JPanel(new BorderLayout(0,6));box.add(p);box.add(muted("Konversi sederhana ke RGB; bukan ICC/CMYK cetak terkalibrasi."),BorderLayout.SOUTH);
        if(JOptionPane.showConfirmDialog(this,box,"Masukkan warna CMYK",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{double a=value(c)/100,b=value(m)/100,cc=value(y)/100,dd=value(k)/100;for(double n:new double[]{a,b,cc,dd})if(n<0||n>1)throw new IllegalArgumentException("Nilai CMYK 0–100.");
            VectorEngine.Layer q=VectorEdit.copy(l);q.color=VectorEngine.rgb((int)Math.round(255*(1-a)*(1-dd)),(int)Math.round(255*(1-b)*(1-dd)),(int)Math.round(255*(1-cc)*(1-dd)));replaceSelected(q,"Warna CMYK dikonversi ke RGB.");
        }catch(Exception e){error(e.getMessage());}
    }
    void styleDialog(){
        VectorEngine.Layer l=active();if(l==null)return;JPanel p=form();JCheckBox gradient=new JCheckBox("Gunakan gradasi",l.gradient);JComboBox<String> dir=new JComboBox<>(new String[]{"Horizontal","Vertikal"});dir.setSelectedIndex(l.gradientVertical?1:0);
        int[] col={l.gradientColor},edge={l.outlineColor};JTextField alpha=field(""+Math.round(l.alpha*100f/255)),outline=field(ProExport.f(l.outline));
        addField(p,"Isi gradasi",gradient);addField(p,"Warna ujung",colorButton("Pilih warna",col,this));addField(p,"Arah",dir);
        addField(p,"Opasitas (%)",alpha);addField(p,"Garis tepi (unit gambar)",outline);addField(p,"Warna garis",colorButton("Pilih garis",edge,this));
        if(JOptionPane.showConfirmDialog(this,p,"Gradasi, garis dan opasitas",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{double a=value(alpha),o=value(outline);if(a<0||a>100||o<0||o>500)throw new IllegalArgumentException("Opasitas 0–100; garis 0–500.");
            VectorEngine.Layer q=VectorEdit.copy(l);q.gradient=gradient.isSelected();q.gradientVertical=dir.getSelectedIndex()==1;q.gradientColor=col[0];q.alpha=(int)Math.round(a*255/100);q.outline=(float)o;q.outlineColor=edge[0];replaceSelected(q,"Gaya objek diperbarui.");
        }catch(Exception e){error(e.getMessage());}
    }
    void transform(){
        VectorEngine.Layer l=active();if(l==null)return;JPanel p=form();JTextField sx=field("100"),sy=field("100"),r=field("0");JCheckBox fx=new JCheckBox("Ya"),fy=new JCheckBox("Ya");
        addField(p,"Skala lebar (%)",sx);addField(p,"Skala tinggi (%)",sy);addField(p,"Putar (°)",r);addField(p,"Balik horizontal",fx);addField(p,"Balik vertikal",fy);
        if(JOptionPane.showConfirmDialog(this,p,"Transformasi objek",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{float x=(float)value(sx)/100,y=(float)value(sy)/100,rot=(float)value(r);if(x<.05||x>5||y<.05||y>5||Math.abs(rot)>3600)throw new IllegalArgumentException("Skala 5–500%, putar ±3600°.");
            VectorEdit.Box b=VectorEdit.bounds(l);VectorEngine.Layer q=VectorEdit.transform(l,fx.isSelected()?-x:x,fy.isSelected()?-y:y,rot,b.cx(),b.cy());VectorEdit.Box after=VectorEdit.bounds(q);
            if(after.right-after.left>doc.result.width*20||after.bottom-after.top>doc.result.height*20||Math.abs(q.a*q.d-q.b*q.c)<1e-9)throw new IllegalArgumentException("Objek melebihi batas transformasi.");replaceSelected(q,"Transformasi diterapkan.");
        }catch(Exception e){error(e.getMessage());}
    }
    void duplicate(){if(active()==null||busy)return;VectorEngine.Layer l=active();if(doc.result.layers.size()>=4096){status("Batas jumlah layer tercapai.");return;}
        doc.checkpoint();doc.result.layers.add(++selected,VectorEdit.move(l,doc.result.width*.02f,doc.result.height*.02f));changed("Objek diduplikat.");}
    void delete(){if(active()==null||busy)return;
        if(JOptionPane.showConfirmDialog(this,"Hapus objek terpilih? Bisa Undo.","Hapus objek",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        doc.checkpoint();doc.result.layers.remove(selected);selected=-1;changed("Objek dihapus.");}
    void toggleVisible(){VectorEngine.Layer l=active();if(l==null)return;VectorEngine.Layer q=VectorEdit.copy(l);q.visible=!q.visible;replaceSelected(q,q.visible?"Objek ditampilkan.":"Objek disembunyikan.");}
    void reorder(int dir){if(active()==null)return;int dest=selected+dir;if(dest<0||dest>=doc.result.layers.size())return;doc.checkpoint();Collections.swap(doc.result.layers,selected,dest);selected=dest;changed("Urutan layer diperbarui.");}
    void startShape(ProCanvas.Tool tool){
        if(busy)return;
        canvas.displayMode(false);vector.setSelected(true);setSelection(-1);canvas.setTool(tool);
        status("Klik dan seret pada kanvas untuk menggambar. Esc batal.");
        canvas.requestFocusInWindow();
    }
    void startPolygon(){if(busy)return;canvas.setTool(ProCanvas.Tool.POLYGON);if(doc.source!=null){canvas.showOriginal=true;original.setSelected(true);}status("Klik titik mengikuti bentuk; tekan Enter atau Selesai bentuk manual. Esc batal.");canvas.requestFocusInWindow();}
    boolean canNodes(VectorEngine.Layer l){return l!=null&&l.visible&&l.textSpec==null&&l.commands.size()<=1500;}
    void startNodes(){
        VectorEngine.Layer l=active();if(l==null){status("Pilih objek dahulu.");canvas.setTool(ProCanvas.Tool.SELECT);return;}
        if(l.textSpec!=null&&l.commands.size()<=1500){
            if(JOptionPane.showConfirmDialog(this,"Ubah teks ini menjadi kurva agar node bisa diedit? Teks tidak lagi bisa diketik ulang, kecuali Undo.","Teks menjadi kurva",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION){canvas.setTool(ProCanvas.Tool.SELECT);return;}
            VectorEngine.Layer q=VectorEdit.copy(l);q.textSpec=null;replaceSelected(q,"Teks diubah menjadi kurva.");l=active();
        }
        if(!canNodes(l)){status("Pisahkan bidang lebih kecil terlebih dahulu (maksimum 1.500 perintah jalur untuk edit node).");canvas.setTool(ProCanvas.Tool.SELECT);return;}
        canvas.showOriginal=false;vector.setSelected(true);canvas.setTool(ProCanvas.Tool.NODES);status("Seret titik putih (node) atau oranye (kontrol kurva).");canvas.requestFocusInWindow();
    }
    void shapeDialog(){
        JPanel p=form();JComboBox<String> kind=new JComboBox<>(new String[]{"Kotak","Elips / lingkaran","Garis lurus"});
        JTextField w=field(ProExport.f(doc.widthMm*.3)),h=field(ProExport.f(doc.heightMm*.25));int[] color={newColor};addField(p,"Jenis bentuk",kind);addField(p,"Lebar (mm)",w);addField(p,"Tinggi / tebal garis (mm)",h);addField(p,"Warna",colorButton("Pilih warna",color,this));
        kind.addActionListener(e->{if(kind.getSelectedIndex()==2)h.setText("1");else h.setText(ProExport.f(doc.heightMm*.25));});
        if(JOptionPane.showConfirmDialog(this,p,"Tambah grafik",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{double width=value(w),height=value(h);if(width<=0||height<=0||width>5000||height>5000)throw new IllegalArgumentException("Ukuran bentuk 0–5000 mm.");
            float dw=(float)(width/doc.widthMm*doc.result.width),dh=(float)(height/doc.heightMm*doc.result.height);
            VectorEngine.Layer l=VectorEdit.shape(new String[]{"rect","ellipse","rect"}[kind.getSelectedIndex()],color[0],doc.result.width/2f,doc.result.height/2f,dw,dh);newColor=color[0];addLayer(l,"Grafik ditambahkan.");canvas.setTool(ProCanvas.Tool.SELECT);
        }catch(Exception e){error(e.getMessage());}
    }
    void textDialog(boolean edit){
        VectorEngine.Layer old=edit?active():null;if(edit&&(old==null||old.textSpec==null))return;
        ProDocument.TextSpec previous=old==null?null:old.textSpec;
        JTextArea text=new JTextArea(previous==null?"Teks baru":previous.text,4,28);text.setLineWrap(true);
        JComboBox<String> font=new JComboBox<>(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());font.setEditable(true);font.setSelectedItem(previous==null?"SansSerif":previous.font);
        JTextField size=field(previous==null?"12":ProExport.f(previous.size*doc.heightMm/doc.result.height));
        JCheckBox bold=new JCheckBox("Tebal",previous!=null&&(previous.style&Font.BOLD)!=0),italic=new JCheckBox("Miring",previous!=null&&(previous.style&Font.ITALIC)!=0);
        int[] col={old==null?newColor:old.color};JPanel p=form();addField(p,"Font",font);addField(p,"Ukuran em (mm)",size);addField(p,"Tebal",bold);addField(p,"Miring",italic);addField(p,"Warna",colorButton("Pilih warna",col,this));
        JPanel box=new JPanel(new BorderLayout(0,8));box.add(new JScrollPane(text),BorderLayout.NORTH);box.add(p);
        if(JOptionPane.showConfirmDialog(this,box,edit?"Edit teks":"Tambah teks",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{double mm=value(size);String value=text.getText();if(value.trim().isEmpty()||value.length()>4096||mm<.1||mm>1000)throw new IllegalArgumentException("Teks tidak boleh kosong, maks. 4096 karakter, ukuran 0,1–1000 mm.");
            float world=(float)(mm/doc.heightMm*doc.result.height);if(world>10000)throw new IllegalArgumentException("Font terlalu besar.");
            ProDocument.TextSpec spec=new ProDocument.TextSpec(value,String.valueOf(font.getEditor().getItem()),(bold.isSelected()?Font.BOLD:0)|(italic.isSelected()?Font.ITALIC:0),world);
            VectorEngine.Layer l=edit?ProDocument.editText(old,spec):ProDocument.textLayer(spec,col[0]);l.color=col[0];
            if(edit)replaceSelected(l,"Teks diperbarui.");else{VectorEdit.Box b=VectorEdit.bounds(l);l=VectorEdit.move(l,doc.result.width*.5f-b.cx(),doc.result.height*.5f-b.cy());addLayer(l,"Teks ditambahkan. Edit ulang melalui Edit teks terpilih.");}canvas.setTool(ProCanvas.Tool.SELECT);
        }catch(Exception e){error(e.getMessage());}
    }
    void printDialog(){
        JPanel p=form();JTextField w=field(ProExport.f(doc.widthMm)),h=field(ProExport.f(doc.heightMm));addField(p,"Lebar (mm)",w);addField(p,"Tinggi (mm)",h);
        JPanel box=new JPanel(new BorderLayout(0,8));box.add(p);box.add(muted("Contoh spanduk 110 × 222 cm: isi 1100 × 2220 mm. Rasio berbeda akan meregangkan desain."),BorderLayout.SOUTH);
        if(JOptionPane.showConfirmDialog(this,box,"Ukuran media cetak",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        try{doc.setPrint(value(w),value(h));canvas.fit();changed("Ukuran cetak diperbarui.");}catch(Exception e){error(e.getMessage());}
    }
    void export(){
        if(doc.result.layers.isEmpty()){status("Belum ada objek vektor.");return;}
        String[] formats={"PDF vektor","SVG vektor","PNG raster","EPS solid"};
        int choice=JOptionPane.showOptionDialog(this,"Pilih format. PDF/SVG menyimpan kurva RGB; PNG berbasis piksel.","Ekspor desain",JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,formats,formats[0]);if(choice<0)return;
        String ext=new String[]{"pdf","svg","png","eps"}[choice];int dpi=150;
        if(choice==2){String s=JOptionPane.showInputDialog(this,"DPI PNG (misalnya 72, 150, 300):","150");if(s==null)return;try{dpi=Integer.parseInt(s.trim());if(dpi<1||dpi>1200)throw new NumberFormatException();}catch(Exception e){error("DPI 1–1200.");return;}}
        File f=savePath(ext,"JE-DESIGN-PRO",formats[choice]);if(f==null)return;final int resolution=dpi;
        async("Mengekspor "+ext.toUpperCase(Locale.ROOT)+"…",()->{switch(choice){case 0:ProExport.pdf(doc,f);break;case 1:ProExport.svg(doc,f);break;case 2:ProExport.png(doc,f,resolution);break;case 3:ProExport.eps(doc,f);break;}return f;},file->status("Ekspor berhasil: "+file.getName()));
    }
    public static void main(String[] args){
        SwingUtilities.invokeLater(()->{
            theme();ProApp app=new ProApp();JFrame frame=new JFrame("JE DESIGN VECTOR PRO");app.frame=frame;
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(app.busy){app.status("Tunggu operasi selesai.");return;}if(app.confirmDiscard())frame.dispose();}});
            frame.setContentPane(app);frame.setMinimumSize(new Dimension(1050,660));frame.setSize(1360,800);frame.setLocationRelativeTo(null);frame.setExtendedState(JFrame.MAXIMIZED_BOTH);frame.setVisible(true);app.refreshAll(false);
        });
    }
}
