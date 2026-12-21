package com.jedesign.vector;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private ImageView preview;
    private TextView status;
    private Bitmap source;
    private String svgResult = "";
    private SeekBar colorsBar, detailBar;
    private Spinner modeSpinner;
    private Button exportButton;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private void buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16),dp(18),dp(16),dp(12));
        page.setBackgroundColor(Color.rgb(11,16,32));
        setContentView(page);

        TextView title=text("JE DESIGN VECTOR",23,Color.WHITE); title.setGravity(Gravity.CENTER);
        title.setTypeface(null,1); page.addView(title);
        TextView subtitle=text("Konversi gambar menjadi SVG • Android",12,0xffa8b5cf);
        subtitle.setGravity(Gravity.CENTER); page.addView(subtitle);

        Button pick=new Button(this); pick.setText("PILIH GAMBAR DARI GALERI"); page.addView(pick);
        pick.setOnClickListener(v -> {
            Intent i=new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*");
            startActivityForResult(Intent.createChooser(i,"Pilih gambar"),101);
        });

        preview=new ImageView(this);
        preview.setBackgroundColor(Color.rgb(235,239,246));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,0,1);
        pp.setMargins(0,dp(10),0,dp(10)); page.addView(preview,pp);

        TextView modeLabel=text("Mode konversi",14,Color.WHITE); page.addView(modeLabel);
        modeSpinner=new Spinner(this);
        String[] modes={"Warna (logo & ilustrasi)","Hitam putih (logo sederhana)"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,modes);
        modeSpinner.setAdapter(adapter); page.addView(modeSpinner);

        colorsBar=new SeekBar(this); colorsBar.setMax(14); colorsBar.setProgress(6);
        page.addView(text("Jumlah warna (2–16)",13,0xffd5def0)); page.addView(colorsBar);
        detailBar=new SeekBar(this); detailBar.setMax(3); detailBar.setProgress(1);
        page.addView(text("Detail tracing (lebih tinggi = lebih banyak bentuk)",13,0xffd5def0)); page.addView(detailBar);

        Button convert=new Button(this); convert.setText("UBAH KE VEKTOR"); page.addView(convert);
        exportButton=new Button(this); exportButton.setText("UNDUH SVG"); exportButton.setEnabled(false); page.addView(exportButton);
        status=text("Pilih gambar PNG, JPG, atau WEBP untuk memulai.",12,0xffa8b5cf);
        status.setPadding(0,dp(8),0,0); page.addView(status);

        convert.setOnClickListener(v -> {
            if(source==null){ status.setText("Pilih gambar terlebih dahulu."); return; }
            convert.setEnabled(false); status.setText("Sedang mengubah gambar menjadi SVG…");
            new Thread(() -> {
                try {
                    String result=trace(source, colorsBar.getProgress()+2, detailBar.getProgress()+1, modeSpinner.getSelectedItemPosition()==1);
                    runOnUiThread(() -> {
                        svgResult=result; exportButton.setEnabled(true);
                        status.setText("Konversi selesai. File SVG siap diekspor dan dibuka di CorelDRAW.");
                        convert.setEnabled(true);
                        // Render preview of SVG via a generated bitmap is intentionally omitted;
                        // source preview remains visible and SVG is saved in the export action.
                    });
                } catch(Exception e) {
                    runOnUiThread(() -> { status.setText("Konversi gagal: "+e.getMessage()); convert.setEnabled(true); });
                }
            }).start();
        });
        exportButton.setOnClickListener(v -> {
            if(svgResult.isEmpty()) return;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/svg+xml");
            i.putExtra(Intent.EXTRA_TITLE,"je-design-vector.svg");
            startActivityForResult(i,102);
        });
    }

    @Override protected void onActivityResult(int req,int res,Intent data) {
        super.onActivityResult(req,res,data);
        if(res!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        try {
            if(req==101) {
                InputStream in=getContentResolver().openInputStream(uri);
                BitmapFactory.Options opt=new BitmapFactory.Options(); opt.inJustDecodeBounds=true;
                BitmapFactory.decodeStream(in,null,opt); if(in!=null)in.close();
                int sample=1; while(opt.outWidth/sample>2400 || opt.outHeight/sample>2400) sample*=2;
                BitmapFactory.Options real=new BitmapFactory.Options(); real.inSampleSize=sample;
                in=getContentResolver().openInputStream(uri); source=BitmapFactory.decodeStream(in,null,real); if(in!=null)in.close();
                if(source==null) throw new IOException("Format gambar tidak dapat dibaca.");
                preview.setImageBitmap(source); svgResult=""; exportButton.setEnabled(false);
                status.setText("Gambar berhasil dibuka: "+source.getWidth()+" × "+source.getHeight()+" px");
            } else if(req==102) {
                OutputStream out=getContentResolver().openOutputStream(uri);
                if(out==null) throw new IOException("Tidak dapat membuka lokasi penyimpanan.");
                out.write(svgResult.getBytes(StandardCharsets.UTF_8)); out.close();
                status.setText("SVG berhasil disimpan.");
            }
        } catch(Exception e) { status.setText("Kesalahan file: "+e.getMessage()); }
    }

    private static class Run {
        int color,x,w,y,h;
        Run(int c,int xx,int ww,int yy,int hh){color=c;x=xx;w=ww;y=yy;h=hh;}
    }
    private String trace(Bitmap original,int colorCount,int detail,boolean mono) {
        int maxW=650, ow=original.getWidth(), oh=original.getHeight();
        float scale=Math.min(1f,(float)maxW/ow);
        int w=Math.max(1,Math.round(ow*scale)), h=Math.max(1,Math.round(oh*scale));
        Bitmap b=Bitmap.createScaledBitmap(original,w,h,true);
        int[] pix=new int[w*h]; b.getPixels(pix,0,w,0,0,w,h);
        int[] palette=new int[mono?2:colorCount];
        if(mono){palette[0]=Color.BLACK;palette[1]=Color.WHITE;}
        else {
            // Stable quantized RGB palette sampled from image, with frequent colors preferred.
            HashMap<Integer,Integer> hist=new HashMap<>();
            for(int c:pix){if(Color.alpha(c)<30)continue;int q=((Color.red(c)/32)<<16)|((Color.green(c)/32)<<8)|(Color.blue(c)/32);hist.put(q,hist.getOrDefault(q,0)+1);}
            ArrayList<Map.Entry<Integer,Integer>> entries=new ArrayList<>(hist.entrySet());
            entries.sort((a,z)->Integer.compare(z.getValue(),a.getValue()));
            for(int i=0;i<palette.length;i++){
                if(i<entries.size()){int q=entries.get(i).getKey();palette[i]=Color.rgb(((q>>16)&255)*32+16,((q>>8)&255)*32+16,(q&255)*32+16);}
                else palette[i]=Color.WHITE;
            }
        }
        int[] ids=new int[pix.length];
        for(int i=0;i<pix.length;i++){
            int c=pix[i]; if(Color.alpha(c)<30){ids[i]=-1;continue;}
            if(mono){int yv=(int)(.299*Color.red(c)+.587*Color.green(c)+.114*Color.blue(c));ids[i]=yv<128?0:1;}
            else ids[i]=nearest(c,palette);
        }
        int step=detail==1?4:(detail==2?2:1);
        HashMap<String,Run> active=new HashMap<>(); ArrayList<Run> finished=new ArrayList<>();
        for(int y=0;y<h;y+=step){
            ArrayList<Run> runs=new ArrayList<>(); int x=0;
            while(x<w){
                int id=ids[y*w+x]; if(id<0){x+=step;continue;}
                int x0=x; x+=step;
                while(x<w && ids[y*w+x]==id)x+=step;
                runs.add(new Run(id,x0,Math.min(w,x)-x0,y,step));
            }
            HashMap<String,Run> next=new HashMap<>();
            for(Run r:runs){
                String key=r.color+":"+r.x+":"+r.w; Run old=active.get(key);
                if(old!=null){old.h+=step;next.put(key,old);}else next.put(key,r);
            }
            for(Map.Entry<String,Run> e:active.entrySet())if(!next.containsKey(e.getKey()))finished.add(e.getValue());
            active=next;
        }
        finished.addAll(active.values());
        int outW=2000,outH=Math.max(1,Math.round((float)outW*h/w));
        StringBuilder sb=new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(outW).append("\" height=\"").append(outH).append("\" viewBox=\"0 0 ").append(outW).append(" ").append(outH).append("\">");
        for(Run r:finished){
            int c=palette[r.color]; String hex=String.format(Locale.US,"#%02X%02X%02X",Color.red(c),Color.green(c),Color.blue(c));
            sb.append("<rect x=\"").append(r.x*outW/w).append("\" y=\"").append(r.y*outH/h)
              .append("\" width=\"").append(Math.max(1,r.w*outW/w)).append("\" height=\"").append(Math.max(1,r.h*outH/h))
              .append("\" fill=\"").append(hex).append("\"/>");
        }
        sb.append("</svg>"); return sb.toString();
    }
    private int nearest(int c,int[] p){
        int best=0;long bd=Long.MAX_VALUE;
        for(int i=0;i<p.length;i++){
            long dr=Color.red(c)-Color.red(p[i]),dg=Color.green(c)-Color.green(p[i]),db=Color.blue(c)-Color.blue(p[i]);
            long d=dr*dr+dg*dg+db*db;if(d<bd){bd=d;best=i;}
        } return best;
    }
}
