package com.jedesign.vector;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG=0xff0c1422, PANEL=0xff19283c, TEXT=0xfff5f8fd, MUTED=0xffadc1d9, TEAL=0xff007f80;
    private Bitmap source;
    private VectorEngine.Result result;
    private final ArrayList<Path> rendered=new ArrayList<>();
    private final ArrayList<VectorEngine.Point> draft=new ArrayList<>();
    private TextView status,colorsLabel,detailLabel,zoomLabel;
    private Spinner mode;
    private SeekBar colors,detail;
    private Button pick,trace,original,vector,svg,pdf,png,manual,finish,undo;
    private LinearLayout palette;
    private Preview preview;
    private EditText widthMm;
    private boolean showingVector, busy, drawing;
    private float zoom=1,panX=0,panY=0;
    private int manualColor=0xff141b2d;
    private static final int PICK=101, SVG=102, PDF=103, PNG=104;

    @Override public void onCreate(Bundle state){super.onCreate(state);buildUi();}
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private void bold(TextView t){t.setTypeface(null,Typeface.BOLD);}
    private Button btn(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(TEXT);b.setTextSize(13);b.setBackgroundTintList(ColorStateList.valueOf(PANEL));return b;}
    private Button action(String s){Button b=btn(s);b.setBackgroundTintList(ColorStateList.valueOf(TEAL));return b;}
    private LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
    private void weight(LinearLayout row,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),0,dp(2),0);row.addView(v,p);}
    private void section(LinearLayout page,String title){TextView t=label(title,14,TEXT);bold(t);t.setPadding(0,dp(12),0,dp(4));page.addView(t);}
    private void buildUi(){
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(12),dp(12),dp(12),dp(24));scroll.addView(page);setContentView(scroll);
        TextView title=label("JE DESIGN VECTOR",24,TEXT);bold(title);page.addView(title);
        page.addView(label("Studio tracing kontur · V2",12,MUTED));
        pick=action("Buka gambar JPG / PNG / WEBP");page.addView(pick);pick.setOnClickListener(v->pickImage());
        LinearLayout tabs=row(page);original=btn("Asli");vector=btn("Vektor");weight(tabs,original);weight(tabs,vector);
        original.setOnClickListener(v->{if(source!=null){drawing=false;draft.clear();showingVector=false;resetZoom();refresh();}});
        vector.setOnClickListener(v->{if(result!=null){drawing=false;draft.clear();showingVector=true;resetZoom();refresh();}});
        preview=new Preview();int available=(int)(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density*0.40f);
        page.addView(preview,new LinearLayout.LayoutParams(-1,dp(Math.max(245,Math.min(420,available)))));
        LinearLayout zoomRow=row(page);Button minus=btn("−"),plus=btn("+"),fit=btn("Pas layar");
        zoomLabel=label("100%",12,TEXT);zoomLabel.setGravity(Gravity.CENTER);
        weight(zoomRow,minus);weight(zoomRow,zoomLabel);weight(zoomRow,plus);weight(zoomRow,fit);
        minus.setOnClickListener(v->setZoom(zoom/1.3f));plus.setOnClickListener(v->setZoom(zoom*1.3f));fit.setOnClickListener(v->{resetZoom();refresh();});
        status=label("Buka gambar untuk memulai.",13,MUTED);status.setPadding(0,dp(4),0,dp(4));page.addView(status);
        section(page,"Konversi otomatis");
        mode=new Spinner(this);String[] modes={"Warna","Hitam putih"};
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,modes){
            @Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView t=(TextView)super.getView(pos,view,parent);t.setTextColor(TEXT);t.setPadding(dp(10),dp(12),0,dp(12));return t;}
            @Override public View getDropDownView(int pos,View view,android.view.ViewGroup parent){TextView t=(TextView)super.getDropDownView(pos,view,parent);t.setTextColor(0xff111827);return t;}
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);mode.setAdapter(adapter);mode.setBackgroundTintList(ColorStateList.valueOf(MUTED));page.addView(mode);
        colorsLabel=label("Jumlah warna: 8",13,TEXT);page.addView(colorsLabel);
        colors=new SeekBar(this);colors.setMax(30);colors.setProgress(6);page.addView(colors);
        detailLabel=label("Detail: Seimbang",13,TEXT);page.addView(detailLabel);
        detail=new SeekBar(this);detail.setMax(3);detail.setProgress(1);page.addView(detail);
        colors.setOnSeekBarChangeListener(listener(()->colorsLabel.setText("Jumlah warna: "+(colors.getProgress()+2))));
        detail.setOnSeekBarChangeListener(listener(()->detailLabel.setText("Detail: "+new String[]{"Ringan","Seimbang","Tinggi","Maksimum"}[detail.getProgress()])));
        trace=action("Ubah menjadi vektor");page.addView(trace);trace.setOnClickListener(v->startTrace());
        section(page,"Edit warna / tracing manual");
        HorizontalScrollView sc=new HorizontalScrollView(this);palette=new LinearLayout(this);palette.setOrientation(LinearLayout.HORIZONTAL);sc.addView(palette);page.addView(sc);
        LinearLayout manualRow=row(page);manual=btn("Gambar manual");finish=btn("Tutup bentuk");undo=btn("Hapus manual");weight(manualRow,manual);weight(manualRow,finish);weight(manualRow,undo);
        manual.setOnClickListener(v->chooseManualColor());
        finish.setOnClickListener(v->finishManual());
        undo.setOnClickListener(v->undoManual());
        page.addView(label("Ketuk warna untuk mengubah/menyembunyikan. Manual: ketuk titik mengikuti bentuk, lalu Tutup bentuk.",11,MUTED));
        section(page,"Ekspor siap digunakan");
        LinearLayout sizeRow=row(page);sizeRow.addView(label("Lebar cetak (mm)  ",13,TEXT));
        widthMm=new EditText(this);widthMm.setSingleLine(true);widthMm.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);widthMm.setTextColor(TEXT);widthMm.setText("210");weight(sizeRow,widthMm);
        LinearLayout ex=row(page);svg=action("SVG");pdf=action("PDF");png=btn("PNG");weight(ex,svg);weight(ex,pdf);weight(ex,png);
        svg.setOnClickListener(v->export(SVG,"image/svg+xml","JE-DESIGN-V2.svg"));
        pdf.setOnClickListener(v->export(PDF,"application/pdf","JE-DESIGN-V2.pdf"));
        png.setOnClickListener(v->export(PNG,"image/png","JE-DESIGN-V2.png"));
        page.addView(label("SVG/PDF: kontur vektor · PNG: pratinjau gambar. Proses dilakukan di perangkat.",11,MUTED));
        refresh();
    }
    private SeekBar.OnSeekBarChangeListener listener(Runnable r){return new SeekBar.OnSeekBarChangeListener(){
        public void onProgressChanged(SeekBar s,int p,boolean user){r.run();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
    };}
    private void resetZoom(){zoom=1;panX=panY=0;}
    private void setZoom(float z){zoom=Math.max(1,Math.min(8,z));if(zoom==1)panX=panY=0;refresh();}
    private void refresh(){
        boolean has=source!=null,hasResult=result!=null&&!result.layers.isEmpty();
        pick.setEnabled(!busy);trace.setEnabled(has&&!busy&&!drawing);original.setEnabled(has&&!busy);vector.setEnabled(hasResult&&!busy);
        svg.setEnabled(hasResult&&!busy&&!drawing);pdf.setEnabled(hasResult&&!busy&&!drawing);png.setEnabled(hasResult&&!busy&&!drawing);
        manual.setEnabled(has&&!busy);manual.setText(drawing?"Batal manual":"Gambar manual");
        finish.setEnabled(drawing&&draft.size()>=3);undo.setEnabled(!busy&&!drawing&&hasManual());
        original.setBackgroundTintList(ColorStateList.valueOf(!showingVector?TEAL:PANEL));vector.setBackgroundTintList(ColorStateList.valueOf(showingVector?TEAL:PANEL));
        zoomLabel.setText(Math.round(zoom*100)+"%");preview.invalidate();
    }
    private void pickImage(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);}
    private Bitmap readImage(Uri uri)throws IOException{
        if(Build.VERSION.SDK_INT>=28){
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,s)->{
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();float k=Math.min(1f,2400f/Math.max(w,h));
                decoder.setTargetSize(Math.max(1,Math.round(w*k)),Math.max(1,Math.round(h*k)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>2400)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
        try(InputStream in=getContentResolver().openInputStream(uri)){Bitmap b=BitmapFactory.decodeStream(in,null,o);if(b==null)throw new IOException("Gambar tidak dapat dibaca");return b;}
    }
    private void startTrace(){
        final Bitmap input=source;if(input==null||busy)return;
        final int n=colors.getProgress()+2,d=detail.getProgress();final boolean bw=mode.getSelectedItemPosition()==1;
        busy=true;status.setText("Sedang menelusuri kontur…");refresh();
        new Thread(()->{
            try {
                int max=new int[]{340,600,850,1100}[d];float k=Math.min(1f,(float)max/Math.max(input.getWidth(),input.getHeight()));
                int w=Math.max(1,Math.round(input.getWidth()*k)),h=Math.max(1,Math.round(input.getHeight()*k));
                Bitmap work=Bitmap.createScaledBitmap(input,w,h,true);int[] pixels=new int[w*h];work.getPixels(pixels,0,w,0,0,w,h);if(work!=input)work.recycle();
                VectorEngine.Result v=VectorEngine.trace(pixels,w,h,n,d,bw);
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    result=v;manualLayers.clear();showingVector=true;busy=false;resetZoom();rebuild();
                    status.setText(v.layers.isEmpty()?"Tidak ada bidang warna. Coba gambar lain.":"Selesai: "+v.layers.size()+" bidang warna · "+v.contourCount()+" kontur.");
                    refresh();
                });
            } catch(Exception | OutOfMemoryError e){runOnUiThread(()->{busy=false;status.setText("Konversi gagal. Coba detail lebih rendah. "+e.getMessage());refresh();});}
        }).start();
    }
    private Path makePath(VectorEngine.Layer l){
        Path p=new Path();p.setFillType(Path.FillType.EVEN_ODD);
        for(VectorEngine.Command c:l.commands){
            float[] a=c.p;switch(c.type){case 'M':p.moveTo(a[0],a[1]);break;case 'L':p.lineTo(a[0],a[1]);break;case 'Q':p.quadTo(a[0],a[1],a[2],a[3]);break;case 'Z':p.close();break;}
        }return p;
    }
    private void rebuild(){
        rendered.clear();palette.removeAllViews();
        if(result==null)return;
        for(VectorEngine.Layer l:result.layers){
            rendered.add(makePath(l));
            Button b=btn(VectorEngine.hex(l.color)+(l.visible?"":" ×"));b.setTextColor(Color.WHITE);
            b.setBackgroundTintList(ColorStateList.valueOf(l.color));
            if((VectorEngine.r(l.color)*299+VectorEngine.g(l.color)*587+VectorEngine.b(l.color)*114)>150000)b.setTextColor(Color.BLACK);
            palette.addView(b);b.setOnClickListener(v->{if(!busy&&!drawing)editColor(l);});
        }
        preview.invalidate();
    }
    private EditText hexInput(int color){EditText input=new EditText(this);input.setSingleLine(true);input.setText(VectorEngine.hex(color));input.setSelectAllOnFocus(true);return input;}
    private void editColor(VectorEngine.Layer l){
        EditText in=hexInput(l.color);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Ubah warna (kode HEX)").setView(in).setNegativeButton("Batal",null)
            .setNeutralButton(l.visible?"Sembunyikan":"Tampilkan",(d,w)->{l.visible=!l.visible;rebuild();refresh();})
            .setPositiveButton("Terapkan",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{String s=in.getText().toString().trim();if(!s.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException();l.color=Color.parseColor(s);rebuild();refresh();dialog.dismiss();}
            catch(Exception e){in.setError("Gunakan format #RRGGBB");}
        }));dialog.show();
    }
    private final ArrayList<VectorEngine.Layer> manualLayers=new ArrayList<>();
    private boolean hasManual(){return !manualLayers.isEmpty();}
    private void chooseManualColor(){
        if(drawing){drawing=false;draft.clear();status.setText("Tracing manual dibatalkan.");refresh();return;}
        EditText in=hexInput(manualColor);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Warna bentuk manual").setView(in).setNegativeButton("Batal",null).setPositiveButton("Mulai",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{String s=in.getText().toString().trim();if(!s.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException();manualColor=Color.parseColor(s);}
            catch(Exception e){in.setError("Gunakan #RRGGBB");return;}
            if(result==null)result=new VectorEngine.Result(source.getWidth(),source.getHeight());
            drawing=true;showingVector=true;draft.clear();resetZoom();status.setText("Ketuk titik bentuk pada gambar asli. Minimal 3 titik, lalu Tutup bentuk.");rebuild();refresh();dialog.dismiss();
        }));dialog.show();
    }
    private void finishManual(){
        if(!drawing||draft.size()<3)return;
        VectorEngine.Layer l=new VectorEngine.Layer(manualColor);
        VectorEngine.appendContour(l,draft,false);result.layers.add(l);manualLayers.add(l);draft.clear();drawing=false;
        status.setText("Bentuk manual ditambahkan.");rebuild();refresh();
    }
    private void undoManual(){if(hasManual()){result.layers.remove(manualLayers.remove(manualLayers.size()-1));status.setText("Bentuk manual terakhir dihapus.");rebuild();refresh();}}
    private void drawVector(Canvas c){
        if(result==null)return;
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<result.layers.size();i++){VectorEngine.Layer l=result.layers.get(i);if(!l.visible)continue;paint.setColor(l.color);c.drawPath(rendered.get(i),paint);}
    }
    private int docWidth=595,docHeight=842;
    private double exportMm=210;
    private void export(int request,String type,String name){
        if(result==null||busy||drawing)return;
        try{
            double mm=Double.parseDouble(widthMm.getText().toString().trim().replace(',','.'));
            double h=mm*result.height/result.width;if(!Double.isFinite(mm)||mm<1||mm>5000||h<1||h>5000)throw new IllegalArgumentException();
            exportMm=mm;docWidth=Math.max(1,(int)Math.round(mm/25.4*72));docHeight=Math.max(1,(int)Math.round(h/25.4*72));
        }catch(Exception e){widthMm.setError("Lebar dan tinggi harus 1–5000 mm");return;}
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(type);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,request);
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        try{
            if(req==PICK){
                Bitmap b=readImage(uri);if(b==null)throw new IOException("Format tidak bisa dibaca");
                source=b;result=null;manualLayers.clear();draft.clear();showingVector=false;drawing=false;resetZoom();rebuild();
                status.setText("Gambar siap: "+b.getWidth()+" × "+b.getHeight()+" px");refresh();
            }else if(result!=null&&(req==SVG||req==PDF||req==PNG)){
                try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                    if(out==null)throw new IOException("Lokasi penyimpanan tidak dapat dibuka");
                    if(req==SVG)out.write(result.svg(exportMm).getBytes(StandardCharsets.UTF_8));
                    else if(req==PDF){
                        PdfDocument doc=new PdfDocument();try{
                            PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(docWidth,docHeight,1).create());
                            Canvas c=page.getCanvas();c.save();c.scale((float)docWidth/result.width,(float)docHeight/result.height);drawVector(c);c.restore();doc.finishPage(page);doc.writeTo(out);
                        }finally{doc.close();}
                    }else {
                        float k=2000f/Math.max(result.width,result.height);int w=Math.max(1,Math.round(result.width*k)),h=Math.max(1,Math.round(result.height*k));
                        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);try{Canvas c=new Canvas(b);c.scale((float)w/result.width,(float)h/result.height);drawVector(c);if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG gagal dibuat");}finally{b.recycle();}
                    }
                }
                status.setText((req==SVG?"SVG vektor":req==PDF?"PDF vektor":"PNG")+" berhasil disimpan.");
            }
        }catch(Exception|OutOfMemoryError e){status.setText("Kesalahan file: "+e.getMessage());}
    }
    private class Preview extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float x0,y0,scale=1,touchX,touchY;boolean moved;
        Preview(){super(MainActivity.this);setFocusable(true);setContentDescription("Area kerja gambar dan vektor");}
        @Override protected void onDraw(Canvas c){
            c.drawColor(0xffe4eaf2);
            if(source==null){paint.setColor(0xff536178);paint.setTextSize(dp(14));paint.setTextAlign(Paint.Align.CENTER);c.drawText("Buka gambar dari galeri",getWidth()/2f,getHeight()/2f,paint);return;}
            int w=showingVector&&result!=null?result.width:source.getWidth(),h=showingVector&&result!=null?result.height:source.getHeight();
            scale=Math.min((float)getWidth()/w,(float)getHeight()/h)*zoom;
            x0=(getWidth()-w*scale)/2+panX;y0=(getHeight()-h*scale)/2+panY;
            c.save();c.translate(x0,y0);c.scale(scale,scale);c.clipRect(0,0,w,h);
            int tile=Math.max(8,Math.round(14/scale));
            for(int y=0;y<h;y+=tile)for(int x=0;x<w;x+=tile){paint.setColor(((x/tile+y/tile)&1)==0?0xffffffff:0xffd6dce4);c.drawRect(x,y,Math.min(x+tile,w),Math.min(y+tile,h),paint);}
            if(!showingVector||drawing){paint.setColor(Color.WHITE);c.drawBitmap(source,null,new RectF(0,0,w,h),paint);}
            if(showingVector&&result!=null){if(!drawing)drawVector(c);else{
                paint.setStyle(Paint.Style.STROKE);paint.setColor(0xff00a6a6);paint.setStrokeWidth(2/scale);
                Path line=new Path();for(int i=0;i<draft.size();i++){VectorEngine.Point p=draft.get(i);if(i==0)line.moveTo(p.x,p.y);else line.lineTo(p.x,p.y);}c.drawPath(line,paint);
                paint.setStyle(Paint.Style.FILL);for(VectorEngine.Point p:draft)c.drawCircle(p.x,p.y,4/scale,paint);
            }}
            c.restore();
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if(source==null||busy)return false;
            float x=e.getX(),y=e.getY();
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:touchX=x;touchY=y;moved=false;if(drawing||zoom>1)getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:if(Math.abs(x-touchX)+Math.abs(y-touchY)>dp(3))moved=true;if(!drawing&&zoom>1){panX+=x-touchX;panY+=y-touchY;touchX=x;touchY=y;invalidate();}return true;
                case MotionEvent.ACTION_UP:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(drawing&&!moved&&result!=null&&scale>0){float a=(x-x0)/scale,b=(y-y0)/scale;if(a>=0&&b>=0&&a<=result.width&&b<=result.height){draft.add(new VectorEngine.Point(a,b));refresh();}}
                    performClick();return true;
                case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
