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
    private Button pick,trace,original,vector,svg,pdf,png,pdfOriginal,manual,finish,undo,redo,moveTool,splitTool,fillTool,outlineTool,transformTool,duplicateTool,deleteTool,upTool,downTool,hideTool,shapeTool,shapeShortcut;
    private TextView selectionLabel;
    private LinearLayout editorPanel;
    private final ArrayList<VectorEngine.Layer> cachedLayers=new ArrayList<>();
    private final ArrayDeque<ArrayList<VectorEngine.Layer>> past=new ArrayDeque<>(),future=new ArrayDeque<>();
    private int selected=-1;
    private boolean moveMode=false,hasTap=false;
    private float tapX,tapY,dragX,dragY;
    private EditText heightMm;
    private CheckBox lockRatio;
    private LinearLayout palette;
    private Preview preview;
    private EditText widthMm;
    private boolean showingVector, busy, drawing;
    private float zoom=1,panX=0,panY=0;
    private int manualColor=0xff141b2d;
    private static final int PICK=101, SVG=102, PDF=103, PNG=104, PDF_ORIGINAL=105;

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
        page.addView(label("Studio tracing & editor vektor · V4",12,MUTED));
        pick=action("Buka gambar JPG / PNG / WEBP");page.addView(pick);pick.setOnClickListener(v->confirmReplace(()->pickImage()));
        LinearLayout tabs=row(page);original=btn("Asli");vector=btn("Vektor");weight(tabs,original);weight(tabs,vector);
        original.setOnClickListener(v->{if(source!=null){drawing=false;draft.clear();showingVector=false;refresh();}});
        vector.setOnClickListener(v->{if(result!=null){drawing=false;draft.clear();showingVector=true;refresh();}});
        preview=new Preview();int available=(int)(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density*0.40f);
        page.addView(preview,new LinearLayout.LayoutParams(-1,dp(Math.max(245,Math.min(420,available)))));
        LinearLayout zoomRow=row(page);Button minus=btn("−"),plus=btn("+"),fit=btn("Pas layar");
        zoomLabel=label("100%",12,TEXT);zoomLabel.setGravity(Gravity.CENTER);
        weight(zoomRow,minus);weight(zoomRow,zoomLabel);weight(zoomRow,plus);weight(zoomRow,fit);
        minus.setOnClickListener(v->setZoom(zoom/1.3f));plus.setOnClickListener(v->setZoom(zoom*1.3f));fit.setOnClickListener(v->{resetZoom();refresh();});
        status=label("Buka gambar untuk memulai.",13,MUTED);status.setPadding(0,dp(4),0,dp(4));page.addView(status);
        editorPanel=new LinearLayout(this);editorPanel.setOrientation(LinearLayout.VERTICAL);page.addView(editorPanel);
        section(editorPanel,"Edit warna & grafik");
        selectionLabel=label("Ketuk hasil vektor untuk memilih kelompok warna.",12,MUTED);editorPanel.addView(selectionLabel);
        LinearLayout tools=row(editorPanel);moveTool=btn("Geser objek");splitTool=btn("Pisahkan bidang");shapeTool=btn("Tambah grafik");weight(tools,moveTool);weight(tools,splitTool);weight(tools,shapeTool);
        moveTool.setOnClickListener(v->{moveMode=!moveMode;refresh();});splitTool.setOnClickListener(v->isolate());shapeTool.setOnClickListener(v->addGraphic());
        LinearLayout colorTools=row(editorPanel);fillTool=btn("Warna isi");outlineTool=btn("Garis / alpha");transformTool=btn("Ukuran / putar");weight(colorTools,fillTool);weight(colorTools,outlineTool);weight(colorTools,transformTool);
        fillTool.setOnClickListener(v->editSelectedColor());outlineTool.setOnClickListener(v->editOutline());transformTool.setOnClickListener(v->transformDialog());
        LinearLayout actions=row(editorPanel);duplicateTool=btn("Duplikat");deleteTool=btn("Hapus");hideTool=btn("Sembunyikan");weight(actions,duplicateTool);weight(actions,deleteTool);weight(actions,hideTool);
        duplicateTool.setOnClickListener(v->duplicateSelected());deleteTool.setOnClickListener(v->deleteSelected());hideTool.setOnClickListener(v->{VectorEngine.Layer l=active();if(l!=null){VectorEngine.Layer q=VectorEdit.copy(l);q.visible=!q.visible;replaceSelected(q,q.visible?"Objek tampil.":"Objek tersembunyi.");}});
        LinearLayout stack=row(editorPanel);upTool=btn("Naik layer");downTool=btn("Turun layer");undo=btn("Undo");redo=btn("Redo");weight(stack,upTool);weight(stack,downTool);weight(stack,undo);weight(stack,redo);
        upTool.setOnClickListener(v->reorder(1));downTool.setOnClickListener(v->reorder(-1));undo.setOnClickListener(v->restoreHistory(false));redo.setOnClickListener(v->restoreHistory(true));
        section(page,"Konversi otomatis");
        mode=new Spinner(this);String[] modes={"Warna","Hitam putih"};
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,modes){
            @Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView t=(TextView)super.getView(pos,view,parent);t.setTextColor(TEXT);t.setPadding(dp(10),dp(12),0,dp(12));return t;}
            @Override public View getDropDownView(int pos,View view,android.view.ViewGroup parent){TextView t=(TextView)super.getDropDownView(pos,view,parent);t.setTextColor(0xff111827);return t;}
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);mode.setAdapter(adapter);mode.setBackgroundTintList(ColorStateList.valueOf(MUTED));page.addView(mode);
        colorsLabel=label("Jumlah warna: 128",13,TEXT);page.addView(colorsLabel);
        colors=new SeekBar(this);colors.setMax(254);colors.setProgress(126);page.addView(colors);
        LinearLayout presets=row(page);
        for(int n:new int[]{16,64,128,256}){
            Button b=btn(Integer.toString(n));weight(presets,b);b.setOnClickListener(v->{if(!busy)colors.setProgress(n-2);});
        }
        detailLabel=label("Detail: Maksimum (halus)",13,TEXT);page.addView(detailLabel);
        detail=new SeekBar(this);detail.setMax(3);detail.setProgress(3);page.addView(detail);
        colors.setOnSeekBarChangeListener(listener(()->colorsLabel.setText("Jumlah warna: "+(colors.getProgress()+2))));
        detail.setOnSeekBarChangeListener(listener(()->detailLabel.setText("Detail: "+new String[]{"Ringan","Seimbang","Tinggi (halus)","Maksimum (halus)"}[detail.getProgress()])));
        trace=action("Ubah menjadi vektor");page.addView(trace);trace.setOnClickListener(v->confirmReplace(()->startTrace()));
        section(page,"Palet warna / tracing manual");
        HorizontalScrollView sc=new HorizontalScrollView(this);palette=new LinearLayout(this);palette.setOrientation(LinearLayout.HORIZONTAL);sc.addView(palette);page.addView(sc);
        LinearLayout manualRow=row(page);manual=btn("Gambar manual");finish=btn("Tutup bentuk");weight(manualRow,manual);weight(manualRow,finish);shapeShortcut=btn("Tambah grafik");weight(manualRow,shapeShortcut);shapeShortcut.setOnClickListener(v->addGraphic());
        manual.setOnClickListener(v->chooseManualColor());
        finish.setOnClickListener(v->finishManual());
        page.addView(label("Pilih warna di palet, lalu gunakan toolbar Edit warna & grafik. Manual: ketuk titik dan Tutup bentuk.",11,MUTED));
        section(page,"Ekspor siap digunakan");
        LinearLayout sizeRow=row(page);sizeRow.addView(label("Lebar cetak (mm)  ",13,TEXT));
        widthMm=new EditText(this);widthMm.setSingleLine(true);widthMm.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);widthMm.setTextColor(TEXT);widthMm.setText("210");weight(sizeRow,widthMm);
        LinearLayout heightRow=row(page);heightRow.addView(label("Tinggi cetak (mm)  ",13,TEXT));heightMm=new EditText(this);heightMm.setSingleLine(true);heightMm.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);heightMm.setTextColor(TEXT);heightMm.setText("420");weight(heightRow,heightMm);
        lockRatio=new CheckBox(this);lockRatio.setText("Pertahankan proporsi gambar");lockRatio.setTextColor(TEXT);lockRatio.setChecked(true);page.addView(lockRatio);
        lockRatio.setOnCheckedChangeListener((b,locked)->{if(locked)updateHeight();heightMm.setEnabled(!locked&&!busy);});
        widthMm.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable s){updateHeight();}
        });
        LinearLayout ex=row(page);svg=action("SVG");pdf=action("PDF");png=btn("PNG");weight(ex,svg);weight(ex,pdf);weight(ex,png);
        svg.setOnClickListener(v->export(SVG,"image/svg+xml","JE-DESIGN-V4.svg"));
        pdf.setOnClickListener(v->export(PDF,"application/pdf","JE-DESIGN-V4.pdf"));
        png.setOnClickListener(v->export(PNG,"image/png","JE-DESIGN-V4.png"));
        pdfOriginal=btn("PDF gambar asli (raster)");page.addView(pdfOriginal);
        pdfOriginal.setOnClickListener(v->export(PDF_ORIGINAL,"application/pdf","JE-DESIGN-ASLI.pdf"));
        page.addView(label("SVG/PDF: kontur vektor. PDF gambar asli: mempertahankan gradasi raster sumber, bukan vektor. PNG: pratinjau. Proses lokal.",11,MUTED));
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
        colors.setEnabled(!busy);detail.setEnabled(!busy);mode.setEnabled(!busy);
        svg.setEnabled(hasResult&&!busy&&!drawing);pdf.setEnabled(hasResult&&!busy&&!drawing);png.setEnabled(hasResult&&!busy&&!drawing);pdfOriginal.setEnabled(has&&!busy&&!drawing);
        manual.setEnabled(has&&!busy);manual.setText(drawing?"Batal manual":"Gambar manual");
        finish.setEnabled(drawing&&draft.size()>=3);
        VectorEngine.Layer l=active();boolean canEdit=l!=null&&!busy&&!drawing;
        for(Button b:new Button[]{fillTool,outlineTool,transformTool,duplicateTool,deleteTool,hideTool})b.setEnabled(canEdit);
        moveTool.setEnabled(canEdit&&l.visible);moveTool.setText(moveMode?"Mode: Geser objek":"Geser objek");moveTool.setBackgroundTintList(ColorStateList.valueOf(moveMode?TEAL:PANEL));splitTool.setEnabled(canEdit&&hasTap&&l.contours>1);
        editorPanel.setVisibility(result!=null&&!drawing?View.VISIBLE:View.GONE);shapeShortcut.setVisibility(result==null?View.VISIBLE:View.GONE);shapeShortcut.setEnabled(has&&!busy&&!drawing);shapeTool.setEnabled(has&&!busy&&!drawing);upTool.setEnabled(canEdit&&selected<result.layers.size()-1);downTool.setEnabled(canEdit&&selected>0);
        undo.setEnabled(!busy&&!drawing&&!past.isEmpty());redo.setEnabled(!busy&&!drawing&&!future.isEmpty());hideTool.setText(l!=null&&!l.visible?"Tampilkan":"Sembunyikan");
        selectionLabel.setText(l==null?"Ketuk hasil vektor untuk memilih kelompok warna.":("Terpilih "+(selected+1)+" / "+result.layers.size()+" · "+VectorEngine.hex(l.color)+" · "+l.contours+" kontur"+(!l.visible?" (tersembunyi)":"")));
        widthMm.setEnabled(!busy);heightMm.setEnabled(!busy&&!lockRatio.isChecked());lockRatio.setEnabled(!busy);
        original.setBackgroundTintList(ColorStateList.valueOf(!showingVector?TEAL:PANEL));vector.setBackgroundTintList(ColorStateList.valueOf(showingVector?TEAL:PANEL));
        zoomLabel.setText(Math.round(zoom*100)+"%");preview.invalidate();
    }
    private void confirmReplace(Runnable action){
        if(result!=null&&(!past.isEmpty()||!future.isEmpty())){
            new AlertDialog.Builder(this).setTitle("Ganti hasil yang sedang diedit?").setMessage("Simpan SVG atau PDF dahulu jika perubahan ini masih diperlukan.").setNegativeButton("Batal",null).setPositiveButton("Lanjutkan",(d,w)->action.run()).show();
        }else action.run();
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
                int max=new int[]{600,1100,1700,2400}[d];
                float k=Math.min(1f,(float)max/Math.max(input.getWidth(),input.getHeight()));
                k=Math.min(k,(float)Math.sqrt(1800000.0/(input.getWidth()*(double)input.getHeight())));
                VectorEngine.Result computed=null;
                int usedW=0,usedH=0;boolean reduced=false;
                for(int attempt=0;attempt<3;attempt++){
                    int w=Math.max(1,Math.round(input.getWidth()*k)),h=Math.max(1,Math.round(input.getHeight()*k));
                    Bitmap work=Bitmap.createScaledBitmap(input,w,h,true);
                    try{
                        int[] pixels=new int[w*h];work.getPixels(pixels,0,w,0,0,w,h);
                        computed=VectorEngine.trace(pixels,w,h,n,d,bw);usedW=w;usedH=h;break;
                    }catch(IllegalArgumentException ex){
                        if(attempt==2||!String.valueOf(ex.getMessage()).contains("terlalu rumit"))throw ex;
                        k*=0.76f;reduced=true;
                    }finally{if(work!=input)work.recycle();}
                }
                if(computed==null)throw new IllegalStateException("Tidak ada hasil tracing");
                final VectorEngine.Result v=computed; final int fw=usedW,fh=usedH;final boolean adjusted=reduced;
                final ArrayList<Path> paths=new ArrayList<>(v.layers.size());
                for(VectorEngine.Layer l:v.layers)paths.add(makePath(l));
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    result=v;clearHistory();showingVector=true;draft.clear();busy=false;resetZoom();
                    rendered.clear();rendered.addAll(paths);cachedLayers.clear();cachedLayers.addAll(v.layers);renderPalette();updateHeight();
                    status.setText(v.layers.isEmpty()?"Tidak ada bidang warna. Coba gambar lain.":"Selesai: "+v.layers.size()+" warna · "+v.contourCount()+" kontur · "+fw+" × "+fh+" px"+(adjusted?" (ukuran diperkecil otomatis)":""));
                    refresh();
                });
            } catch(Exception | OutOfMemoryError e){runOnUiThread(()->{busy=false;status.setText("Konversi gagal. Coba detail lebih rendah. "+e.getMessage());refresh();});}
        }).start();
    }
    private Path makePath(VectorEngine.Layer l){
        Path p=new Path();p.setFillType(Path.FillType.EVEN_ODD);
        VectorEngine.Commands a=l.commands;
        for(int i=0;i<a.size();i++){
            char t=a.type(i);if(t=='Z'){p.close();continue;}
            float x=VectorEdit.x(l,a.value(i,0),a.value(i,1)),y=VectorEdit.y(l,a.value(i,0),a.value(i,1));
            if(t=='M')p.moveTo(x,y);else if(t=='L')p.lineTo(x,y);else if(t=='Q')p.quadTo(x,y,VectorEdit.x(l,a.value(i,2),a.value(i,3)),VectorEdit.y(l,a.value(i,2),a.value(i,3)));
        }return p;
    }
    private void rebuild(){
        ArrayList<Path> next=new ArrayList<>();
        if(result!=null)for(VectorEngine.Layer l:result.layers){
            Path p=null;
            for(int i=0;i<cachedLayers.size();i++){
                VectorEngine.Layer old=cachedLayers.get(i);
                if(old.commands==l.commands&&old.a==l.a&&old.b==l.b&&old.c==l.c&&old.d==l.d&&old.tx==l.tx&&old.ty==l.ty){p=rendered.get(i);break;}
            }
            next.add(p==null?makePath(l):p);
        }
        rendered.clear();rendered.addAll(next);cachedLayers.clear();if(result!=null)cachedLayers.addAll(result.layers);
        renderPalette();preview.invalidate();
    }
    private void renderPalette(){
        palette.removeAllViews();if(result==null)return;
        Button all=btn("Semua warna ("+result.layers.size()+")");palette.addView(all);
        all.setOnClickListener(v->{if(!busy&&!drawing)choosePalette();});
        for(int i=0;i<Math.min(result.layers.size(),12);i++){
            final VectorEngine.Layer l=result.layers.get(i);
            Button b=btn(VectorEngine.hex(l.color)+(l.visible?"":" ×"));b.setTextColor(Color.WHITE);
            b.setBackgroundTintList(ColorStateList.valueOf(l.color));
            if((VectorEngine.r(l.color)*299+VectorEngine.g(l.color)*587+VectorEngine.b(l.color)*114)>150000)b.setTextColor(Color.BLACK);
            palette.addView(b);b.setOnClickListener(v->{if(!busy&&!drawing&&result!=null){selected=result.layers.indexOf(l);hasTap=false;showingVector=true;refresh();editSelectedColor();}});
        }
    }
    private void choosePalette(){
        if(result==null||result.layers.isEmpty())return;
        String[] items=new String[result.layers.size()];
        for(int i=0;i<items.length;i++){VectorEngine.Layer l=result.layers.get(i);items[i]=(i+1)+". "+VectorEngine.hex(l.color)+(l.visible?"":" (tersembunyi)");}
        new AlertDialog.Builder(this).setTitle("Pilih kelompok warna / objek").setItems(items,(d,i)->{selected=i;hasTap=false;showingVector=true;refresh();}).setNegativeButton("Tutup",null).show();
    }
    private void history(){
        if(result==null)return;
        past.addLast(new ArrayList<>(result.layers));future.clear();
        while(past.size()>8)past.removeFirst();
        trimHistory();
    }
    private void trimHistory(){
        // Limit retained unique geometry; style and transform edits share path data.
        while(!past.isEmpty()&&historyBytes()>64L*1024*1024)past.removeFirst();
    }
    private long historyBytes(){
        IdentityHashMap<VectorEngine.Commands,Boolean> seen=new IdentityHashMap<>();long bytes=0;
        if(result!=null)for(VectorEngine.Layer l:result.layers)seen.put(l.commands,Boolean.TRUE);
        for(ArrayList<VectorEngine.Layer> list:past)for(VectorEngine.Layer l:list)if(seen.put(l.commands,Boolean.TRUE)==null)bytes+=l.commands.size()*34L;
        return bytes;
    }
    private void clearHistory(){past.clear();future.clear();selected=-1;hasTap=false;moveMode=false;}
    private void restoreHistory(boolean redo){
        if(result==null||busy||drawing)return;
        ArrayDeque<ArrayList<VectorEngine.Layer>> from=redo?future:past,to=redo?past:future;
        if(from.isEmpty())return;
        to.addLast(new ArrayList<>(result.layers));result.layers.clear();result.layers.addAll(from.removeLast());
        selected=-1;hasTap=false;moveMode=false;showingVector=true;rebuild();status.setText(redo?"Ulangi perubahan.":"Perubahan dibatalkan.");refresh();
    }
    private VectorEngine.Layer active(){return result!=null&&selected>=0&&selected<result.layers.size()?result.layers.get(selected):null;}
    private void changed(String msg){hasTap=false;showingVector=true;rebuild();trimHistory();status.setText(msg);refresh();}
    private void replaceSelected(VectorEngine.Layer l,String msg){if(active()==null)return;history();result.layers.set(selected,l);changed(msg);}
    private void selectAt(float x,float y){
        if(result==null)return;
        selected=-1;hasTap=false;
        for(int i=result.layers.size()-1;i>=0;i--)if(VectorEdit.hit(result.layers.get(i),x,y)){selected=i;tapX=x;tapY=y;hasTap=true;break;}
        status.setText(selected>=0?"Dipilih: kelompok "+(selected+1)+". Pisahkan bidang untuk mengedit bagian yang disentuh.":"Tidak ada bidang di titik ini.");
        refresh();
    }
    private void isolate(){
        VectorEngine.Layer l=active();if(l==null||!hasTap)return;
        VectorEngine.Layer[] pair=VectorEdit.split(l,tapX,tapY);
        if(pair==null){status.setText("Bidang ini sudah tunggal, atau tidak dapat dipisahkan secara aman.");return;}
        history();result.layers.set(selected,pair[0]);result.layers.add(selected+1,pair[1]);selected++;
        changed("Bidang dipisahkan. Kini dapat diwarnai atau dipindah sendiri.");
    }
    private interface ColorChoice{void apply(int color,boolean similar);}
    private void colorDialog(String title,int initial,boolean similarOption,ColorChoice action){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(4),dp(20),dp(12));
        View swatch=new View(this);swatch.setBackgroundColor(initial);panel.addView(swatch,new LinearLayout.LayoutParams(-1,dp(45)));
        EditText in=new EditText(this);in.setSingleLine(true);in.setText(VectorEngine.hex(initial));panel.addView(in);
        SeekBar[] sliders=new SeekBar[3];TextView[] names=new TextView[3];int[] values={Color.red(initial),Color.green(initial),Color.blue(initial)};
        final boolean[] syncing={false};String[] labels={"Merah","Hijau","Biru"};
        Runnable update=()->{int c=Color.rgb(sliders[0].getProgress(),sliders[1].getProgress(),sliders[2].getProgress());swatch.setBackgroundColor(c);for(int j=0;j<3;j++)names[j].setText(labels[j]+" "+sliders[j].getProgress());};
        for(int i=0;i<3;i++){
            names[i]=new TextView(this);names[i].setText(labels[i]+" "+values[i]);panel.addView(names[i]);
            sliders[i]=new SeekBar(this);sliders[i].setMax(255);sliders[i].setProgress(values[i]);panel.addView(sliders[i]);
        }
        for(SeekBar bar:sliders)bar.setOnSeekBarChangeListener(listener(()->{
            if(syncing[0])return;syncing[0]=true;in.setText(VectorEngine.hex(Color.rgb(sliders[0].getProgress(),sliders[1].getProgress(),sliders[2].getProgress())));update.run();syncing[0]=false;
        }));
        in.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable s){
                if(syncing[0]||!s.toString().trim().matches("#[0-9a-fA-F]{6}"))return;
                syncing[0]=true;int c=Color.parseColor(s.toString().trim());sliders[0].setProgress(Color.red(c));sliders[1].setProgress(Color.green(c));sliders[2].setProgress(Color.blue(c));update.run();syncing[0]=false;
            }
        });
        LinearLayout presets=new LinearLayout(this);panel.addView(presets);
        for(int c:new int[]{0xff000000,0xffffffff,0xffed1736,0xffffcc00,0xff00adef,0xff00a651,0xff8f35ed}){
            Button b=new Button(this);b.setContentDescription(VectorEngine.hex(c));b.setBackgroundTintList(ColorStateList.valueOf(c));weight(presets,b);b.setOnClickListener(v->in.setText(VectorEngine.hex(c)));
        }
        CheckBox similar=new CheckBox(this);similar.setText("Samakan juga warna yang mirip");if(similarOption)panel.addView(similar);
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Batal",null).setPositiveButton("Terapkan",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            String s=in.getText().toString().trim();if(!s.matches("#[0-9a-fA-F]{6}")){in.setError("Gunakan #RRGGBB");return;}
            action.apply(Color.parseColor(s),similarOption&&similar.isChecked());dialog.dismiss();
        }));dialog.show();
    }
    private void editSelectedColor(){
        VectorEngine.Layer l=active();if(l==null)return;int old=l.color;
        colorDialog("Warna isi",old,true,(color,similar)->{
            history();int n=0;
            for(int i=0;i<result.layers.size();i++){
                VectorEngine.Layer p=result.layers.get(i);
                if(i==selected||(similar&&VectorEngine.dist(old,p.color)<=4900)){
                    VectorEngine.Layer q=VectorEdit.copy(p);q.color=color;result.layers.set(i,q);n++;
                }
            }
            changed("Warna "+n+" kelompok/objek diperbarui.");
        });
    }
    private void editOutline(){
        VectorEngine.Layer l=active();if(l==null)return;
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(4),dp(20),dp(12));
        TextView opacity=new TextView(this),stroke=new TextView(this);panel.addView(opacity);
        SeekBar alpha=new SeekBar(this);alpha.setMax(100);alpha.setProgress(Math.round(l.alpha*100f/255));panel.addView(alpha);
        panel.addView(stroke);SeekBar width=new SeekBar(this);width.setMax(100);float maxStroke=Math.max(10,result.width*.035f);width.setProgress(Math.min(100,Math.round(l.outline/maxStroke*100)));panel.addView(width);
        Runnable update=()->{opacity.setText("Opasitas: "+alpha.getProgress()+"%");stroke.setText(String.format(Locale.US,"Garis tepi: %.1f px",width.getProgress()*maxStroke/100));};
        alpha.setOnSeekBarChangeListener(listener(update));width.setOnSeekBarChangeListener(listener(update));update.run();
        int[] color={l.outlineColor};Button choose=new Button(this);choose.setText("Warna garis: "+VectorEngine.hex(color[0]));panel.addView(choose);
        choose.setOnClickListener(v->colorDialog("Warna garis",color[0],false,(c,s)->{color[0]=c;choose.setText("Warna garis: "+VectorEngine.hex(c));}));
        new AlertDialog.Builder(this).setTitle("Garis tepi & transparansi").setView(panel).setNegativeButton("Batal",null).setPositiveButton("Terapkan",(d,w)->{
            VectorEngine.Layer q=VectorEdit.copy(l);q.alpha=Math.round(alpha.getProgress()*255f/100);q.outline=width.getProgress()*maxStroke/100;q.outlineColor=color[0];replaceSelected(q,"Garis tepi dan opasitas diperbarui.");
        }).show();
    }
    private EditText numeric(LinearLayout panel,String title,String value,boolean signed){
        TextView label=new TextView(this);label.setText(title);panel.addView(label);EditText input=new EditText(this);input.setSingleLine(true);input.setText(value);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|(signed?InputType.TYPE_NUMBER_FLAG_SIGNED:0));panel.addView(input);return input;
    }
    private float number(EditText f){return Float.parseFloat(f.getText().toString().trim().replace(',','.'));}
    private void transformDialog(){
        VectorEngine.Layer l=active();if(l==null)return;VectorEdit.Box box=VectorEdit.bounds(l);
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(4),dp(20),dp(12));
        EditText sx=numeric(panel,"Skala lebar (%)","100",false),sy=numeric(panel,"Skala tinggi (%)","100",false),rotate=numeric(panel,"Putar (derajat)","0",true);
        CheckBox flipX=new CheckBox(this),flipY=new CheckBox(this);flipX.setText("Balik horizontal");flipY.setText("Balik vertikal");panel.addView(flipX);panel.addView(flipY);
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Ukuran / rotasi").setView(scroll).setNegativeButton("Batal",null).setPositiveButton("Terapkan",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{float x=number(sx)/100,y=number(sy)/100,r=number(rotate);if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(r)||x<.05f||y<.05f||x>5||y>5||Math.abs(r)>3600)throw new IllegalArgumentException();
                VectorEngine.Layer q=VectorEdit.transform(l,x*(flipX.isChecked()?-1:1),y*(flipY.isChecked()?-1:1),r,box.cx(),box.cy());
                VectorEdit.Box after=VectorEdit.bounds(q);
                if(after.right-after.left>result.width*20f||after.bottom-after.top>result.height*20f||Math.abs(q.a*q.d-q.b*q.c)<1e-9)throw new IllegalArgumentException();
                replaceSelected(q,"Ukuran dan rotasi diterapkan.");dialog.dismiss();
            }catch(Exception e){sx.setError("Skala 5–500%; rotasi maksimum ±3600°");}
        }));dialog.show();
    }
    private void duplicateSelected(){VectorEngine.Layer l=active();if(l==null)return;history();float offset=Math.max(3,result.width*.02f);result.layers.add(selected+1,VectorEdit.move(l,offset,offset));selected++;changed("Objek diduplikat.");}
    private void deleteSelected(){if(active()==null)return;new AlertDialog.Builder(this).setTitle("Hapus kelompok / objek terpilih?").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->{history();result.layers.remove(selected);selected=-1;changed("Objek dihapus. Bisa dibatalkan.");}).show();}
    private void reorder(int dir){if(active()==null)return;int dest=selected+dir;if(dest<0||dest>=result.layers.size())return;history();Collections.swap(result.layers,selected,dest);selected=dest;changed(dir>0?"Objek naik satu lapisan.":"Objek turun satu lapisan.");}
    private void addGraphic(){
        new AlertDialog.Builder(this).setTitle("Tambah grafik vektor").setItems(new String[]{"Kotak","Elips / lingkaran","Garis lurus"},(d,i)->{
            colorDialog("Warna grafik",manualColor,false,(color,s)->{
                if(result==null)result=new VectorEngine.Result(source.getWidth(),source.getHeight());
                float w=result.width*.32f,h=Math.min(result.height*.25f,w*.68f);
                if(i==1)h=w;
                VectorEngine.Layer l=VectorEdit.shape(new String[]{"rect","ellipse","line"}[i],color,result.width*.5f,result.height*.5f,w,h);
                history();result.layers.add(l);selected=result.layers.size()-1;manualColor=color;changed("Grafik ditambahkan. Pilih Geser objek untuk memindahkannya.");
            });
        }).setNegativeButton("Batal",null).show();
    }
    private void chooseManualColor(){
        if(drawing){drawing=false;draft.clear();status.setText("Tracing manual dibatalkan.");refresh();return;}
        colorDialog("Warna bentuk manual",manualColor,false,(color,s)->{
            manualColor=color;if(result==null)result=new VectorEngine.Result(source.getWidth(),source.getHeight());
            drawing=true;showingVector=true;selected=-1;draft.clear();resetZoom();status.setText("Ketuk titik bentuk pada gambar asli. Minimal 3 titik, lalu Tutup bentuk.");refresh();
        });
    }
    private void finishManual(){
        if(!drawing||draft.size()<3)return;
        VectorEngine.Layer l=new VectorEngine.Layer(manualColor);VectorEngine.appendContour(l,draft,false);
        history();result.layers.add(l);selected=result.layers.size()-1;draft.clear();drawing=false;changed("Bentuk manual ditambahkan.");
    }
    private void drawVector(Canvas c){drawVector(c,false);}
    private void drawVector(Canvas c,boolean previewDrag){
        if(result==null)return;
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<result.layers.size();i++){
            VectorEngine.Layer l=result.layers.get(i);if(!l.visible||l.alpha==0)continue;
            Path path=rendered.get(i);boolean dragging=previewDrag&&i==selected&&(dragX!=0||dragY!=0);
            if(dragging){c.save();c.translate(dragX,dragY);}
            paint.setColor(l.color);paint.setAlpha(l.alpha);paint.setStyle(l.outline==0&&l.seamStroke>0?Paint.Style.FILL_AND_STROKE:Paint.Style.FILL);paint.setStrokeWidth(l.seamStroke);c.drawPath(path,paint);
            if(l.outline>0){paint.setColor(l.outlineColor);paint.setAlpha(l.alpha);paint.setStrokeWidth(l.outline);paint.setStyle(Paint.Style.STROKE);c.drawPath(path,paint);}
            if(dragging)c.restore();
        }
    }
    private void updateHeight(){
        if(heightMm==null||lockRatio==null||!lockRatio.isChecked())return;
        try{double w=Double.parseDouble(widthMm.getText().toString().replace(',','.'));double ratio=result!=null?(double)result.height/result.width:source!=null?(double)source.getHeight()/source.getWidth():2;double h=w*ratio;if(Double.isFinite(h))heightMm.setText(String.format(Locale.US,"%.2f",h));}catch(Exception ignored){}
    }
    private int docWidth=595,docHeight=842;
    private double exportMm=210,exportHeightMm=420;
    private void export(int request,String type,String name){
        if(busy||drawing||(request==PDF_ORIGINAL?source==null:result==null))return;
        try{
            double mm=Double.parseDouble(widthMm.getText().toString().trim().replace(',','.'));
            double h=lockRatio.isChecked()?mm*(request==PDF_ORIGINAL?(double)source.getHeight()/source.getWidth():(double)result.height/result.width):Double.parseDouble(heightMm.getText().toString().trim().replace(',','.'));if(!Double.isFinite(h)||!Double.isFinite(mm)||mm<1||mm>5000||h<1||h>5000)throw new IllegalArgumentException();
            exportMm=mm;exportHeightMm=h;docWidth=Math.max(1,(int)Math.round(mm/25.4*72));docHeight=Math.max(1,(int)Math.round(h/25.4*72));
        }catch(Exception e){widthMm.setError("Lebar dan tinggi harus 1–5000 mm");return;}
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(type);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,request);
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        try{
            if(req==PICK){
                Bitmap b=readImage(uri);if(b==null)throw new IOException("Format tidak bisa dibaca");
                source=b;result=null;clearHistory();draft.clear();showingVector=false;drawing=false;resetZoom();rebuild();updateHeight();
                status.setText("Gambar siap: "+b.getWidth()+" × "+b.getHeight()+" px");refresh();
            }else if((result!=null&&(req==SVG||req==PDF||req==PNG))||(source!=null&&req==PDF_ORIGINAL)){
                saveFile(uri,req);
            }
        }catch(Exception|OutOfMemoryError e){status.setText("Kesalahan file: "+e.getMessage());}
    }
    private void saveFile(Uri uri,int req){
        busy=true;status.setText("Sedang menyimpan file…");refresh();
        new Thread(()->{
            String message;
            try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                if(out==null)throw new IOException("Lokasi penyimpanan tidak dapat dibuka");
                if(req==SVG){
                    BufferedWriter writer=new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8),65536);
                    result.writeSvg(writer,exportMm,exportHeightMm);writer.flush();
                }else if(req==PDF||req==PDF_ORIGINAL){
                    PdfDocument doc=new PdfDocument();try{
                        PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(docWidth,docHeight,1).create());
                        Canvas c=page.getCanvas();c.save();
                        if(req==PDF_ORIGINAL){Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);c.drawBitmap(source,null,new RectF(0,0,docWidth,docHeight),p);}
                        else{c.scale((float)docWidth/result.width,(float)docHeight/result.height);drawVector(c);}
                        c.restore();doc.finishPage(page);doc.writeTo(out);
                    }finally{doc.close();}
                }else {
                    float k=2000f/Math.max(result.width,result.height);int w=Math.max(1,Math.round(result.width*k)),h=Math.max(1,Math.round(result.height*k));
                    Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);try{Canvas c=new Canvas(b);c.scale((float)w/result.width,(float)h/result.height);drawVector(c);if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("PNG gagal dibuat");}finally{b.recycle();}
                }
                message=(req==SVG?"SVG vektor":req==PDF?"PDF vektor":req==PDF_ORIGINAL?"PDF gambar asli (raster)":"PNG")+" berhasil disimpan.";
            }catch(Exception|OutOfMemoryError e){message="Gagal menyimpan: "+e.getMessage();}
            final String msg=message;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;status.setText(msg);refresh();});
        }).start();
    }
    private class Preview extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float x0,y0,scale=1,touchX,touchY,startX,startY;boolean moved,draggingObject;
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
            if(showingVector&&result!=null){if(!drawing){
                    drawVector(c,true);
                    VectorEngine.Layer l=active();
                    if(l!=null&&l.visible&&selected<rendered.size()){
                        RectF box=new RectF();rendered.get(selected).computeBounds(box,true);box.offset(dragX,dragY);
                        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f/scale);paint.setColor(0xff00ced1);c.drawRect(box,paint);paint.setStyle(Paint.Style.FILL);
                        if(hasTap){paint.setColor(0xff00ced1);c.drawCircle(tapX,tapY,4/scale,paint);}
                    }
                }else{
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
                case MotionEvent.ACTION_DOWN:
                    touchX=startX=x;touchY=startY=y;moved=false;dragX=dragY=0;
                    draggingObject=showingVector&&!drawing&&moveMode&&active()!=null&&active().visible;
                    if(drawing||zoom>1||draggingObject)getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    if(Math.abs(x-startX)+Math.abs(y-startY)>dp(3))moved=true;
                    if(draggingObject&&scale>0){dragX=(x-startX)/scale;dragY=(y-startY)/scale;invalidate();}
                    else if(!drawing&&zoom>1){panX+=x-touchX;panY+=y-touchY;touchX=x;touchY=y;invalidate();}
                    return true;
                case MotionEvent.ACTION_UP:
                    getParent().requestDisallowInterceptTouchEvent(false);
                    if(drawing&&!moved&&result!=null&&scale>0){float a=(x-x0)/scale,b=(y-y0)/scale;if(a>=0&&b>=0&&a<=result.width&&b<=result.height){draft.add(new VectorEngine.Point(a,b));refresh();}}
                    else if(draggingObject&&moved&&active()!=null){
                        float dx=dragX,dy=dragY;dragX=dragY=0;replaceSelected(VectorEdit.move(active(),dx,dy),"Objek dipindah.");
                    }else if(!moved&&showingVector&&result!=null&&scale>0&&!drawing){float a=(x-x0)/scale,b=(y-y0)/scale;if(a>=0&&b>=0&&a<=result.width&&b<=result.height)selectAt(a,b);}
                    dragX=dragY=0;draggingObject=false;performClick();return true;
                case MotionEvent.ACTION_CANCEL:dragX=dragY=0;draggingObject=false;invalidate();getParent().requestDisallowInterceptTouchEvent(false);return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
