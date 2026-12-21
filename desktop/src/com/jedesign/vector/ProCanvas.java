package com.jedesign.vector;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

final class ProCanvas extends JComponent {
    final ProApp app;
    double zoom=1,panX=0,panY=0,sx=1,sy=1,ox,oy;
    boolean showOriginal=false,sharp=false,space=false,rendering=false;
    BufferedImage preview;
    int generation=0,previewW=0,previewH=0;
    SwingWorker<BufferedImage,Void> job;
    enum Tool{SELECT,PAN,NODES,POLYGON}
    Tool tool=Tool.SELECT;
    final ArrayList<VectorEngine.Point> draft=new ArrayList<>();
    private Point press,last;
    private boolean panDrag,objectDrag,moved;
    private float dragX,dragY;
    private int nodeCommand=-1,nodePair=-1;
    private float nodeX,nodeY;
    private final IdentityHashMap<VectorEngine.Layer,Path2D.Float> pathCache=new IdentityHashMap<>();

    ProCanvas(ProApp app){
        this.app=app;setOpaque(true);setBackground(new Color(0xff202a36));setFocusable(true);
        setPreferredSize(new Dimension(760,540));setToolTipText("Mouse wheel: zoom · middle mouse / Spasi: pan · klik objek: pilih");
        MouseAdapter mouse=new MouseAdapter(){
            public void mousePressed(MouseEvent e){begin(e);}
            public void mouseDragged(MouseEvent e){drag(e);}
            public void mouseReleased(MouseEvent e){end(e);}
            public void mouseWheelMoved(MouseWheelEvent e){zoomAt(Math.pow(1.15,-e.getPreciseWheelRotation()),e.getX(),e.getY());}
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
        addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){if(e.getKeyCode()==KeyEvent.VK_SPACE){space=true;setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
                if(e.getKeyCode()==KeyEvent.VK_ENTER&&tool==Tool.POLYGON)finishPolygon();
                if(e.getKeyCode()==KeyEvent.VK_ESCAPE){draft.clear();setTool(Tool.SELECT);app.setSelection(-1);}}
            public void keyReleased(KeyEvent e){if(e.getKeyCode()==KeyEvent.VK_SPACE){space=false;cursor();}}
        });
        addFocusListener(new FocusAdapter(){public void focusLost(FocusEvent e){space=false;cursor();}});
    }
    void cursor(){setCursor(Cursor.getPredefinedCursor(tool==Tool.PAN||space?Cursor.HAND_CURSOR:tool==Tool.POLYGON||tool==Tool.NODES?Cursor.CROSSHAIR_CURSOR:Cursor.DEFAULT_CURSOR));}
    void setTool(Tool t){
        if(t!=Tool.POLYGON)draft.clear();
        tool=t;cursor();app.toolChanged();repaint();
    }
    void fit(){zoom=1;panX=panY=0;app.updateZoom();repaint();}
    void displayMode(boolean original){showOriginal=original;repaint();}
    void zoomAt(double factor,double px,double py){
        geometry();double wx=(px-ox)/sx,wy=(py-oy)/sy;
        zoom=Math.max(.2,Math.min(30,zoom*factor));geometry();panX+=px-(ox+wx*sx);panY+=py-(oy+wy*sy);
        app.updateZoom();repaint();
    }
    void geometry(){
        ProDocument d=app.doc;double mm=Math.min(Math.max(1,getWidth()-62)/d.widthMm,Math.max(1,getHeight()-62)/d.heightMm)*zoom;
        sx=mm*d.widthMm/d.result.width;sy=mm*d.heightMm/d.result.height;
        ox=(getWidth()-d.result.width*sx)/2+panX;oy=(getHeight()-d.result.height*sy)/2+panY;
    }
    float wx(double x){return(float)((x-ox)/sx);}
    float wy(double y){return(float)((y-oy)/sy);}
    boolean inside(float x,float y){return x>=0&&x<=app.doc.result.width&&y>=0&&y<=app.doc.result.height;}
    Path2D.Float path(VectorEngine.Layer l){return pathCache.computeIfAbsent(l,ProDocument::path);}
    void changed(){
        int g=++generation;pathCache.keySet().retainAll(app.doc.result.layers);
        if(job!=null)job.cancel(true);
        VectorEngine.Result r=new VectorEngine.Result(app.doc.result.width,app.doc.result.height);r.layers.addAll(app.doc.result.layers);
        if(r.layers.isEmpty()){preview=null;rendering=false;repaint();return;}
        if(previewW!=r.width||previewH!=r.height)preview=null;
        rendering=true;
        job=new SwingWorker<>(){
            protected BufferedImage doInBackground(){
                float k=(float)Math.min(1,Math.min(2000.0/Math.max(r.width,r.height),Math.sqrt(2500000.0/((long)r.width*r.height))));
                int w=Math.max(1,Math.round(r.width*k)),h=Math.max(1,Math.round(r.height*k));
                BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);Graphics2D c=b.createGraphics();
                try{c.scale(w/(double)r.width,h/(double)r.height);c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    for(VectorEngine.Layer l:r.layers){if(isCancelled())return null;if(l.visible&&l.alpha>0)ProDocument.renderLayer(c,l,ProDocument.path(l));}
                }finally{c.dispose();}return b;
            }
            protected void done(){
                if(g!=generation)return;
                try{preview=get();previewW=r.width;previewH=r.height;}
                catch(Exception ex){preview=null;}rendering=false;repaint();
            }
        };job.execute();repaint();
    }
    @Override protected void paintComponent(Graphics gg){
        super.paintComponent(gg);Graphics2D g=(Graphics2D)gg.create();geometry();ProDocument d=app.doc;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double w=d.result.width*sx,h=d.result.height*sy;
        Rectangle2D sheet=new Rectangle2D.Double(ox,oy,w,h);
        g.setColor(new Color(0x66000000,true));g.fill(new Rectangle2D.Double(ox+5,oy+7,w,h));
        Shape oldClip=g.getClip();g.clip(sheet);
        Rectangle visible=g.getClipBounds();
        if(visible!=null){int tile=12;int x0=(int)Math.floor(visible.getMinX()/tile)*tile,y0=(int)Math.floor(visible.getMinY()/tile)*tile;
            for(int y=y0;y<visible.getMaxY();y+=tile)for(int x=x0;x<visible.getMaxX();x+=tile){
                g.setColor(((Math.floorDiv(x,tile)+Math.floorDiv(y,tile))&1)==0?Color.WHITE:new Color(0xffe9edf1));g.fillRect(x,y,tile,tile);
            }}
        Graphics2D c=(Graphics2D)g.create();c.translate(ox,oy);c.scale(sx,sy);
        if(showOriginal&&d.source!=null)c.drawImage(d.source,0,0,d.result.width,d.result.height,null);
        else if(d.result.layers.isEmpty()&&d.source!=null&&tool==Tool.POLYGON)c.drawImage(d.source,0,0,d.result.width,d.result.height,null);
        else if(sharp||d.result.layers.size()<24&&d.result.contourCount()<3000){
            for(VectorEngine.Layer l:d.result.layers)if(l.visible&&l.alpha>0)ProDocument.renderLayer(c,l,path(l));
        }else if(preview!=null)c.drawImage(preview,0,0,d.result.width,d.result.height,null);
        c.dispose();g.setClip(oldClip);g.setColor(new Color(0xff728195));g.draw(sheet);
        VectorEngine.Layer selected=app.active();
        if(!showOriginal&&selected!=null&&selected.visible){
            Rectangle2D b=path(selected).getBounds2D();g.setColor(new Color(0xff0db7d0));g.setStroke(new BasicStroke(1.35f,0,0,10,new float[]{5,4},0));
            Rectangle2D sel=new Rectangle2D.Double(ox+(b.getX()+dragX)*sx,oy+(b.getY()+dragY)*sy,b.getWidth()*sx,b.getHeight()*sy);g.draw(sel);
            g.setStroke(new BasicStroke(1));if(tool==Tool.NODES&&app.canNodes(selected)){
                VectorEngine.Commands a=selected.commands;
                for(int i=0;i<a.size();i++){char t=a.type(i);if(t=='Z')continue;
                    if(t=='Q'){
                        double cx=ox+VectorEdit.x(selected,a.value(i,0),a.value(i,1))*sx,cy=oy+VectorEdit.y(selected,a.value(i,0),a.value(i,1))*sy;
                        double ex=ox+VectorEdit.x(selected,a.value(i,2),a.value(i,3))*sx,ey=oy+VectorEdit.y(selected,a.value(i,2),a.value(i,3))*sy;
                        g.setColor(new Color(0xffe28731));g.draw(new Line2D.Double(cx,cy,ex,ey));
                    }
                    for(int p=0;p<(t=='Q'?4:2);p+=2){
                        double x=ox+VectorEdit.x(selected,a.value(i,p),a.value(i,p+1))*sx,y=oy+VectorEdit.y(selected,a.value(i,p),a.value(i,p+1))*sy;
                        if(i==nodeCommand&&p==nodePair&&moved){x=ox+nodeX*sx;y=oy+nodeY*sy;}
                        g.setColor(t=='Q'&&p==0?new Color(0xffffb347):Color.WHITE);g.fill(new Rectangle2D.Double(x-3,y-3,6,6));g.setColor(new Color(0xff007f95));g.draw(new Rectangle2D.Double(x-3,y-3,6,6));
                    }
                }
            }else{
                g.setColor(new Color(0xff0db7d0));for(double x:new double[]{sel.getMinX(),sel.getMaxX()})for(double y:new double[]{sel.getMinY(),sel.getMaxY()})g.fill(new Rectangle2D.Double(x-3,y-3,6,6));
            }
        }
        if(tool==Tool.POLYGON&&!draft.isEmpty()){
            g.setColor(new Color(0xff007e9f));g.setStroke(new BasicStroke(2));Path2D.Double p=new Path2D.Double();
            for(int i=0;i<draft.size();i++){VectorEngine.Point a=draft.get(i);double x=ox+a.x*sx,y=oy+a.y*sy;if(i==0)p.moveTo(x,y);else p.lineTo(x,y);g.fill(new Ellipse2D.Double(x-3,y-3,6,6));}g.draw(p);
        }
        if(d.result.layers.isEmpty()&&d.source==null){g.setColor(new Color(0xff526174));g.setFont(new Font("SansSerif",Font.PLAIN,14));String msg="Buka gambar atau tambahkan grafik";FontMetrics fm=g.getFontMetrics();g.drawString(msg,(float)(getWidth()-fm.stringWidth(msg))/2,(float)getHeight()/2);}
        if(rendering&&!showOriginal&&!sharp){g.setColor(new Color(0xffa8b6c6));g.setFont(new Font("SansSerif",Font.PLAIN,11));g.drawString("Memperbarui pratinjau…",12,getHeight()-14);}
        g.dispose();
    }
    private void begin(MouseEvent e){
        if(app.busy)return;requestFocusInWindow();geometry();press=last=e.getPoint();moved=false;dragX=dragY=0;nodeCommand=nodePair=-1;
        panDrag=space||tool==Tool.PAN||SwingUtilities.isMiddleMouseButton(e)||SwingUtilities.isRightMouseButton(e);
        objectDrag=false;if(panDrag)return;if(!SwingUtilities.isLeftMouseButton(e))return;
        float x=wx(e.getX()),y=wy(e.getY());
        if(tool==Tool.POLYGON)return;
        if(showOriginal)return;
        if(tool==Tool.NODES){
            VectorEngine.Layer l=app.active();if(l==null||!app.canNodes(l))return;
            double best=100;
            for(int i=0;i<l.commands.size();i++){char t=l.commands.type(i);if(t=='Z')continue;for(int p=0;p<(t=='Q'?4:2);p+=2){
                double hx=ox+VectorEdit.x(l,l.commands.value(i,p),l.commands.value(i,p+1))*sx,hy=oy+VectorEdit.y(l,l.commands.value(i,p),l.commands.value(i,p+1))*sy;
                double score=Point2D.distanceSq(hx,hy,e.getX(),e.getY());if(score<best){best=score;nodeCommand=i;nodePair=p;}
            }}return;
        }
        if(inside(x,y)){
            VectorEngine.Layer current=app.active();if(current!=null&&current.visible&&VectorEdit.hit(current,x,y)){app.tapX=x;app.tapY=y;app.hasTap=true;app.refreshInspector();}
            else app.selectAt(x,y);
            objectDrag=app.active()!=null;
        }else app.setSelection(-1);
    }
    private void drag(MouseEvent e){
        if(press==null||app.busy)return;
        if(press.distance(e.getPoint())>3)moved=true;
        if(panDrag){panX+=e.getX()-last.x;panY+=e.getY()-last.y;last=e.getPoint();repaint();return;}
        if(objectDrag&&moved){dragX=(float)((e.getX()-press.x)/sx);dragY=(float)((e.getY()-press.y)/sy);repaint();}
        if(tool==Tool.NODES&&nodeCommand>=0&&moved){nodeX=wx(e.getX());nodeY=wy(e.getY());repaint();}
    }
    private void end(MouseEvent e){
        if(press==null||app.busy)return;
        if(!panDrag&&SwingUtilities.isLeftMouseButton(e)){
            if(tool==Tool.POLYGON&&!moved){float x=wx(e.getX()),y=wy(e.getY());if(inside(x,y)&&draft.size()<10000){if(e.getClickCount()<2)draft.add(new VectorEngine.Point(x,y));else finishPolygon();repaint();}}
            else if(objectDrag&&moved&&app.active()!=null)app.replaceSelected(VectorEdit.move(app.active(),dragX,dragY),"Objek dipindahkan.");
            else if(tool==Tool.NODES&&nodeCommand>=0&&moved&&app.active()!=null)app.replaceSelected(ProDocument.node(app.active(),nodeCommand,nodePair,nodeX,nodeY),"Node diperbarui.");
        }
        dragX=dragY=0;nodeCommand=-1;press=null;objectDrag=panDrag=moved=false;repaint();
    }
    void finishPolygon(){if(draft.size()<3){app.status("Minimal tiga titik.");return;}
        VectorEngine.Layer l=new VectorEngine.Layer(app.newColor);VectorEngine.appendContour(l,new ArrayList<>(draft),false);draft.clear();app.addLayer(l,"Kurva manual ditambahkan.");setTool(Tool.SELECT);}
}
