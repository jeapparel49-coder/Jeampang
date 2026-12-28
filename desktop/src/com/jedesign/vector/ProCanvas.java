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
    volatile int generation=0,viewVersion=0;
    int previewW=0,previewH=0,sharpVersion=-1;
    boolean basePending=false,sharpPending=false,simple=true;
    BufferedImage sharpPreview;
    SwingWorker<BufferedImage,Void> job;
    final javax.swing.Timer sharpTimer;
    private static final TexturePaint CHECKER=checker();
    private static TexturePaint checker(){
        BufferedImage b=new BufferedImage(24,24,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=b.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,24,24);
        g.setColor(new Color(0xffe9edf1));g.fillRect(12,0,12,12);g.fillRect(0,12,12,12);g.dispose();
        return new TexturePaint(b,new Rectangle(0,0,24,24));
    }
    enum Tool{SELECT,PAN,NODES,POLYGON,RECT,ELLIPSE,LINE,COLOR_REGION}
    Tool tool=Tool.SELECT;
    final ArrayList<VectorEngine.Point> draft=new ArrayList<>();
    private Point press,last;
    private boolean panDrag,objectDrag,moved,resizeDrag,shapeDrag;
    private float anchorX,anchorY,handleX,handleY,resizeX=1,resizeY=1,shapeX,shapeY,shapeEndX,shapeEndY;
    private float dragX,dragY;
    private int nodeCommand=-1,nodePair=-1;
    private float nodeX,nodeY;
    private final IdentityHashMap<VectorEngine.Layer,Path2D.Float> pathCache=new IdentityHashMap<>();
    private VectorEngine.Layer boundsLayer;
    private Rectangle2D boundsCache;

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
        sharpTimer=new javax.swing.Timer(380,e->{if(sharp&&!showOriginal&&!simple){sharpPending=true;startRender();}});
        sharpTimer.setRepeats(false);
        addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){viewChanged();}});
        addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){if(e.getKeyCode()==KeyEvent.VK_SPACE){space=true;setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
                if(e.getKeyCode()==KeyEvent.VK_ENTER&&tool==Tool.POLYGON)finishPolygon();
                if(e.getKeyCode()==KeyEvent.VK_ESCAPE){draft.clear();setTool(Tool.SELECT);app.setSelection(-1);}}
            public void keyReleased(KeyEvent e){if(e.getKeyCode()==KeyEvent.VK_SPACE){space=false;cursor();}}
        });
        addFocusListener(new FocusAdapter(){public void focusLost(FocusEvent e){space=false;cursor();}});
    }
    void cursor(){setCursor(Cursor.getPredefinedCursor(tool==Tool.PAN||space?Cursor.HAND_CURSOR:tool==Tool.POLYGON||tool==Tool.NODES||isShape()||tool==Tool.COLOR_REGION?Cursor.CROSSHAIR_CURSOR:Cursor.DEFAULT_CURSOR));}
    boolean isShape(){return tool==Tool.RECT||tool==Tool.ELLIPSE||tool==Tool.LINE;}
    void setTool(Tool t){
        if(t!=Tool.POLYGON)draft.clear();
        if(tool!=t){press=null;resizeDrag=shapeDrag=objectDrag=panDrag=false;dragX=dragY=0;nodeCommand=-1;}
        tool=t;cursor();app.toolChanged();repaint();
    }
    void fit(){zoom=1;panX=panY=0;app.updateZoom();viewChanged();}
    void displayMode(boolean original){if(showOriginal!=original){showOriginal=original;viewChanged();}else repaint();}
    void setSharp(boolean value){sharp=value;viewChanged();}
    void viewChanged(){
        viewVersion++;sharpPreview=null;sharpVersion=-1;sharpPending=false;sharpTimer.stop();
        if(sharp&&!showOriginal&&!simple)sharpTimer.restart();repaint();
    }
    void zoomAt(double factor,double px,double py){
        geometry();double wx=(px-ox)/sx,wy=(py-oy)/sy;
        zoom=Math.max(.2,Math.min(30,zoom*factor));geometry();panX+=px-(ox+wx*sx);panY+=py-(oy+wy*sy);
        app.updateZoom();viewChanged();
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
    private Rectangle2D selectionBounds(VectorEngine.Layer l){
        if(boundsLayer!=l){
            VectorEdit.Box b=VectorEdit.bounds(l);
            boundsCache=new Rectangle2D.Float(b.left,b.top,Math.max(0,b.right-b.left),Math.max(0,b.bottom-b.top));
            boundsLayer=l;
        }
        return boundsCache;
    }
    void changed(){
        generation++;pathCache.clear();boundsLayer=null;boundsCache=null;
        VectorEngine.Result r=app.doc.result;
        long commands=0;for(VectorEngine.Layer l:r.layers)if(l.visible)commands+=l.commands.size();
        simple=r.layers.size()<=24&&commands<=3000;
        if(simple||previewW!=r.width||previewH!=r.height)preview=null;
        basePending=!simple;rendering=basePending;
        viewChanged();startRender();
    }
    // Only one expensive preview renderer at a time. Rapid edits invalidate the
    // old snapshot; intermediate requests are coalesced to the latest document.
    private void startRender(){
        if(job!=null)return;
        final boolean base=basePending;
        if(!base&&(!sharpPending||!sharp||showOriginal||simple))return;
        if(base)basePending=false;else sharpPending=false;
        final int g=generation,v=viewVersion;
        VectorEngine.Result r=new VectorEngine.Result(app.doc.result.width,app.doc.result.height);r.layers.addAll(app.doc.result.layers);
        geometry();final double x=ox,y=oy,scaleX=sx,scaleY=sy;
        final int cw=Math.max(1,getWidth()),ch=Math.max(1,getHeight());
        GraphicsConfiguration gc=getGraphicsConfiguration();
        AffineTransform device=gc==null?new AffineTransform():gc.getDefaultTransform();
        double pw=base?r.width:cw*Math.max(1,device.getScaleX());
        double ph=base?r.height:ch*Math.max(1,device.getScaleY());
        // Render the viewport at physical screen resolution on HiDPI Windows.
        // Retain bounded buffers so panning never allocates a huge zoom bitmap.
        double limit=Math.min(1,Math.min((base?1600.0:4096.0)/Math.max(pw,ph),Math.sqrt((base?1600000.0:6000000.0)/(pw*ph))));
        final int w=Math.max(1,(int)Math.round(pw*limit)),h=Math.max(1,(int)Math.round(ph*limit));
        job=new SwingWorker<>() {
            protected BufferedImage doInBackground(){
                BufferedImage b=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D c=b.createGraphics();
                try{
                    if(base)c.scale(w/(double)r.width,h/(double)r.height);
                    else{c.scale(w/(double)cw,h/(double)ch);c.translate(x,y);c.scale(scaleX,scaleY);}
                    c.clip(new Rectangle2D.Double(0,0,r.width,r.height));
                    c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    for(VectorEngine.Layer l:r.layers){
                        if(g!=generation||(!base&&v!=viewVersion))return null;
                        if(l.visible&&l.alpha>0)ProDocument.renderLayer(c,l,ProDocument.path(l));
                    }
                }finally{c.dispose();}
                return b;
            }
            protected void done(){
                job=null;
                try{
                    BufferedImage b=get();
                    if(b!=null&&g==generation){
                        if(base){preview=b;previewW=r.width;previewH=r.height;}
                        else if(v==viewVersion&&sharp&&!showOriginal){sharpPreview=b;sharpVersion=v;}
                    }
                }catch(Exception ex){if(g==generation)app.status("Pratinjau gagal; coba mode cepat.");}
                if(base&&g==generation)rendering=false;
                repaint();startRender();
            }
        };job.execute();
    }
    // Restrict transformed raster work to source pixels actually visible on the
    // screen, plus a one-pixel interpolation margin. No giant zoom bitmap.
    private static void drawVisible(Graphics2D g,BufferedImage b,double x,double y,double w,double h){
        Rectangle clip=g.getClipBounds();if(clip==null||w<=0||h<=0)return;
        double ax=w/b.getWidth(),ay=h/b.getHeight();
        int x0=Math.max(0,(int)Math.floor((clip.getMinX()-x)/ax)-1),y0=Math.max(0,(int)Math.floor((clip.getMinY()-y)/ay)-1);
        int x1=Math.min(b.getWidth(),(int)Math.ceil((clip.getMaxX()-x)/ax)+1),y1=Math.min(b.getHeight(),(int)Math.ceil((clip.getMaxY()-y)/ay)+1);
        if(x1<=x0||y1<=y0)return;
        BufferedImage crop=x0==0&&y0==0&&x1==b.getWidth()&&y1==b.getHeight()?b:b.getSubimage(x0,y0,x1-x0,y1-y0);
        AffineTransform t=AffineTransform.getTranslateInstance(x+x0*ax,y+y0*ay);t.scale(ax,ay);
        g.drawImage(crop,t,null);
    }
    @Override protected void paintComponent(Graphics gg){
        super.paintComponent(gg);Graphics2D g=(Graphics2D)gg.create();
        // JComponent has no UI delegate to erase its background. Explicitly
        // clear every clipped paint, otherwise old zoom/pan frames remain.
        g.setColor(getBackground());g.fillRect(0,0,getWidth(),getHeight());
        geometry();ProDocument d=app.doc;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double w=d.result.width*sx,h=d.result.height*sy;
        Rectangle2D sheet=new Rectangle2D.Double(ox,oy,w,h);
        g.setColor(new Color(0x66000000,true));g.fill(new Rectangle2D.Double(ox+5,oy+7,w,h));
        Shape oldClip=g.getClip();g.clip(sheet);
        g.setPaint(CHECKER);g.fill(sheet);
        if(showOriginal&&d.source!=null)drawVisible(g,d.source,ox,oy,w,h);
        else if(d.result.layers.isEmpty()&&d.source!=null&&tool==Tool.POLYGON)drawVisible(g,d.source,ox,oy,w,h);
        else if(simple){
            Graphics2D c=(Graphics2D)g.create();c.translate(ox,oy);c.scale(sx,sy);
            for(VectorEngine.Layer l:d.result.layers)if(l.visible&&l.alpha>0)ProDocument.renderLayer(c,l,path(l));
            c.dispose();
        }else if(sharpPreview!=null&&sharpVersion==viewVersion)g.drawImage(sharpPreview,0,0,getWidth(),getHeight(),null);
        else if(preview!=null)drawVisible(g,preview,ox,oy,w,h);
        g.setClip(oldClip);g.setColor(new Color(0xff728195));g.draw(sheet);
        VectorEngine.Layer selected=app.active();
        if(!showOriginal&&selected!=null&&selected.visible){
            Rectangle2D b=selectionBounds(selected);g.setColor(new Color(0xff0db7d0));g.setStroke(new BasicStroke(1.35f,0,0,10,new float[]{5,4},0));
            Rectangle2D sel=resizeDrag?new Rectangle2D.Double(ox+(anchorX+(b.getX()-anchorX)*resizeX)*sx,oy+(anchorY+(b.getY()-anchorY)*resizeY)*sy,b.getWidth()*sx*resizeX,b.getHeight()*sy*resizeY):
                new Rectangle2D.Double(ox+(b.getX()+dragX)*sx,oy+(b.getY()+dragY)*sy,b.getWidth()*sx,b.getHeight()*sy);
            g.draw(sel);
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
        if(shapeDrag&&moved){
            double x=ox+shapeX*sx,y=oy+shapeY*sy,ex=ox+shapeEndX*sx,ey=oy+shapeEndY*sy;
            g.setColor(new Color(0xff007e9f));g.setStroke(new BasicStroke(2));
            if(tool==Tool.LINE)g.draw(new Line2D.Double(x,y,ex,ey));
            else {
                double left=Math.min(x,ex),top=Math.min(y,ey),ww=Math.abs(x-ex),hh=Math.abs(y-ey);
                Shape shape=tool==Tool.ELLIPSE?new Ellipse2D.Double(left,top,ww,hh):new Rectangle2D.Double(left,top,ww,hh);
                if(tool==Tool.COLOR_REGION){
                    g.setColor(new Color(0x3300bbd0,true));g.fill(shape);g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,10,new float[]{5,4},0));
                }
                g.draw(shape);
            }
        }
        if(tool==Tool.POLYGON&&!draft.isEmpty()){
            g.setColor(new Color(0xff007e9f));g.setStroke(new BasicStroke(2));Path2D.Double p=new Path2D.Double();
            for(int i=0;i<draft.size();i++){VectorEngine.Point a=draft.get(i);double x=ox+a.x*sx,y=oy+a.y*sy;if(i==0)p.moveTo(x,y);else p.lineTo(x,y);g.fill(new Ellipse2D.Double(x-3,y-3,6,6));}g.draw(p);
        }
        if(d.result.layers.isEmpty()&&d.source==null){g.setColor(new Color(0xff526174));g.setFont(new Font("SansSerif",Font.PLAIN,14));String msg="Buka gambar atau tambahkan grafik";FontMetrics fm=g.getFontMetrics();g.drawString(msg,(float)(getWidth()-fm.stringWidth(msg))/2,(float)getHeight()/2);}
        if(showOriginal&&d.source!=null||!d.result.layers.isEmpty()){
            String quality=showOriginal?"Asli · raster":simple||sharpPreview!=null&&sharpVersion==viewVersion?"Vektor · tajam":sharp?"Vektor · pratinjau cepat, tunggu tajam…":"Vektor · pratinjau cepat";
            g.setFont(new Font("SansSerif",Font.PLAIN,11));int tw=g.getFontMetrics().stringWidth(quality);
            g.setColor(new Color(0xd8202a36,true));g.fillRoundRect(7,getHeight()-30,tw+14,22,8,8);
            g.setColor(new Color(0xffe6f0fb));g.drawString(quality,14,getHeight()-15);
        }
        g.dispose();
    }
    private void begin(MouseEvent e){
        if(app.busy)return;requestFocusInWindow();geometry();press=last=e.getPoint();moved=false;dragX=dragY=0;nodeCommand=nodePair=-1;
        panDrag=space||tool==Tool.PAN||SwingUtilities.isMiddleMouseButton(e)||SwingUtilities.isRightMouseButton(e);
        objectDrag=resizeDrag=shapeDrag=false;resizeX=resizeY=1;if(panDrag)return;if(!SwingUtilities.isLeftMouseButton(e))return;
        float x=wx(e.getX()),y=wy(e.getY());
        if(tool==Tool.POLYGON)return;
        if(isShape()||tool==Tool.COLOR_REGION){if(inside(x,y)){shapeDrag=true;shapeX=shapeEndX=x;shapeY=shapeEndY=y;}return;}
        if(showOriginal)return;
        if(tool==Tool.SELECT&&app.active()!=null&&app.active().visible){
            Rectangle2D b=selectionBounds(app.active());
            if(b.getWidth()>0.001&&b.getHeight()>0.001){
                for(double hx:new double[]{b.getMinX(),b.getMaxX()})for(double hy:new double[]{b.getMinY(),b.getMaxY()}){
                    if(Point2D.distanceSq(ox+hx*sx,oy+hy*sy,e.getX(),e.getY())<=64){
                        handleX=(float)hx;handleY=(float)hy;
                        anchorX=(float)(hx==b.getMinX()?b.getMaxX():b.getMinX());anchorY=(float)(hy==b.getMinY()?b.getMaxY():b.getMinY());
                        resizeDrag=true;return;
                    }
                }
            }
        }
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
        if(panDrag){panX+=e.getX()-last.x;panY+=e.getY()-last.y;last=e.getPoint();viewChanged();return;}
        if(resizeDrag&&moved){updateResize(e);repaint();return;}
        if(shapeDrag&&moved){updateShape(e);repaint();return;}
        if(objectDrag&&moved){dragX=(float)((e.getX()-press.x)/sx);dragY=(float)((e.getY()-press.y)/sy);repaint();}
        if(tool==Tool.NODES&&nodeCommand>=0&&moved){nodeX=wx(e.getX());nodeY=wy(e.getY());repaint();}
    }
    private void updateResize(MouseEvent e){
        resizeX=Math.max(.05f,Math.min(5f,(wx(e.getX())-anchorX)/(handleX-anchorX)));
        resizeY=Math.max(.05f,Math.min(5f,(wy(e.getY())-anchorY)/(handleY-anchorY)));
        if(e.isShiftDown()){float k=Math.max(resizeX,resizeY);resizeX=resizeY=k;}
    }
    private void updateShape(MouseEvent e){
        shapeEndX=Math.max(0,Math.min(app.doc.result.width,wx(e.getX())));
        shapeEndY=Math.max(0,Math.min(app.doc.result.height,wy(e.getY())));
    }
    private void finishShape(MouseEvent e){
        updateShape(e);float dx=shapeEndX-shapeX,dy=shapeEndY-shapeY,cx=(shapeEndX+shapeX)/2,cy=(shapeEndY+shapeY)/2;
        if(tool==Tool.COLOR_REGION){
            float x=shapeX,y=shapeY,ex=shapeEndX,ey=shapeEndY;
            setTool(Tool.SELECT);
            app.colorRegion(x,y,ex,ey);
            return;
        }
        if(tool==Tool.LINE){
            float length=(float)Math.hypot(dx,dy);if(length<=.001f)return;
            float thickness=Math.max(.001f,(float)(app.doc.result.height/app.doc.heightMm));
            VectorEngine.Layer l=VectorEdit.shape("rect",app.newColor,cx,cy,length,thickness);
            app.addLayer(VectorEdit.transform(l,1,1,(float)Math.toDegrees(Math.atan2(dy,dx)),cx,cy),"Garis ditambahkan.");
        }else{
            if(Math.abs(dx)<=.001f||Math.abs(dy)<=.001f)return;
            app.addLayer(VectorEdit.shape(tool==Tool.ELLIPSE?"ellipse":"rect",app.newColor,cx,cy,Math.abs(dx),Math.abs(dy)),"Grafik ditambahkan.");
        }
        setTool(Tool.SELECT);
    }
    private void end(MouseEvent e){
        if(press==null||app.busy)return;
        if(!panDrag&&SwingUtilities.isLeftMouseButton(e)){
            if(resizeDrag&&moved&&app.active()!=null){
                updateResize(e);VectorEngine.Layer q=VectorEdit.transform(app.active(),resizeX,resizeY,0,anchorX,anchorY);
                VectorEdit.Box b=VectorEdit.bounds(q);
                if(b.right-b.left<=app.doc.result.width*20f&&b.bottom-b.top<=app.doc.result.height*20f)
                    app.replaceSelected(q,"Ukuran objek diperbarui.");
                else app.status("Ukuran objek melebihi batas.");
            }else if(shapeDrag&&moved)finishShape(e);
            else if(tool==Tool.POLYGON&&!moved){float x=wx(e.getX()),y=wy(e.getY());if(inside(x,y)&&draft.size()<10000){if(e.getClickCount()<2)draft.add(new VectorEngine.Point(x,y));else finishPolygon();repaint();}}
            else if(objectDrag&&moved&&app.active()!=null)app.replaceSelected(VectorEdit.move(app.active(),dragX,dragY),"Objek dipindahkan.");
            else if(tool==Tool.NODES&&nodeCommand>=0&&moved&&app.active()!=null)app.replaceSelected(ProDocument.node(app.active(),nodeCommand,nodePair,nodeX,nodeY),"Node diperbarui.");
        }
        dragX=dragY=0;nodeCommand=-1;press=null;objectDrag=panDrag=resizeDrag=shapeDrag=moved=false;repaint();
    }
    void finishPolygon(){if(draft.size()<3){app.status("Minimal tiga titik.");return;}
        VectorEngine.Layer l=new VectorEngine.Layer(app.newColor);VectorEngine.appendContour(l,new ArrayList<>(draft),false);draft.clear();app.addLayer(l,"Kurva manual ditambahkan.");setTool(Tool.SELECT);}
}
