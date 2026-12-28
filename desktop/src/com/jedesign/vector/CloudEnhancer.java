package com.jedesign.vector;

import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.*;
import javax.net.ssl.HttpsURLConnection;

/** Opt-in Real-ESRGAN integration. No persistence of image, token or prediction ID. */
final class CloudEnhancer {
    static final String API="https://api.replicate.com/v1";
    static final int MAX_UPLOAD=700_000;
    static final int MAX_DOWNLOAD=96_000_000;
    interface Transport {
        String request(String method,String path,String token,String body)throws IOException;
        BufferedImage download(String url)throws IOException;
    }
    static BufferedImage enhance(BufferedImage original,ImageEnhancer.Settings s,String token)throws IOException,InterruptedException{
        return enhance(original,s,token,new Http(),2000);
    }
    static BufferedImage enhance(BufferedImage original,ImageEnhancer.Settings s,String token,Transport transport,long wait)throws IOException,InterruptedException{
        if(token==null||!token.matches("[A-Za-z0-9_\\-]{10,200}"))throw new IOException("Token API tidak valid.");
        if(s.scale()<2)throw new IOException("AI online memerlukan skala 2×, 4×, atau 8×.");
        ImageEnhancer.Size plan=ImageEnhancer.planned(original,s.scale());
        if(plan.width()!=(long)original.getWidth()*s.scale()||plan.height()!=(long)original.getHeight()*s.scale())throw new IOException("Hasil AI terlalu besar. Pilih skala lebih kecil.");
        BufferedImage base=ImageEnhancer.prepare(original,s);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        if(!ImageIO.write(base,"png",bytes))throw new IOException("Gagal menyiapkan PNG.");
        if(bytes.size()>MAX_UPLOAD)throw new IOException("PNG input AI melebihi 700 KB. Gunakan gambar lebih kecil atau mode offline; tidak ada upload.");
        String json="{\"version\":\"nightmareai/real-esrgan\",\"input\":{\"image\":\"data:image/png;base64,"+Base64.getEncoder().encodeToString(bytes.toByteArray())+"\",\"scale\":"+s.scale()+",\"face_enhance\":false}}";
        Map<String,Object> response=parse(transport.request("POST","/predictions",token,json));
        String id=string(response,"id");
        if(!id.matches("[A-Za-z0-9_-]{1,100}"))throw new IOException("Respons AI tidak valid.");
        for(int attempt=0;attempt<90;attempt++){
            String status=string(response,"status");
            if(status.equals("succeeded")){
                String url=string(response,"output");
                if(!allowedOutput(url))throw new IOException("URL hasil AI tidak valid.");
                BufferedImage result=transport.download(url);
                if(result.getWidth()!=plan.width()||result.getHeight()!=plan.height())throw new IOException("Resolusi hasil AI berbeda dari skala yang diminta.");
                result=ImageEnhancer.copy(result);
                // Preserve alpha locally rather than trusting a photo upscaler.
                int[] src=ImageEnhancer.data(base),dst=ImageEnhancer.data(result);
                boolean alpha=false;for(int c:src)if((c>>>24)<255){alpha=true;break;}
                if(alpha){
                    BufferedImage mask=ImageEnhancer.resize(base,result.getWidth(),result.getHeight());
                    int[] m=ImageEnhancer.data(mask);
                    for(int i=0;i<dst.length;i++)dst[i]=(dst[i]&0xffffff)|(m[i]&0xff000000);
                }
                return ImageEnhancer.sharpen(result,s.sharpness()/2);
            }
            if(status.equals("failed")||status.equals("canceled")||status.equals("aborted"))throw new IOException("AI tidak selesai ("+status+"). Periksa akun Replicate.");
            if(!status.equals("starting")&&!status.equals("processing"))throw new IOException("Status AI tidak dikenal.");
            Thread.sleep(wait);
            response=parse(transport.request("GET","/predictions/"+id,token,null));
        }
        throw new IOException("Waktu tunggu AI habis. Periksa prediksi pada akun Replicate sebelum mencoba lagi.");
    }
    static boolean allowedOutput(String s){
        try{URI u=URI.create(s);String h=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&h!=null&&(h.equals("replicate.delivery")||h.endsWith(".replicate.delivery"));}catch(Exception e){return false;}
    }
    static String string(Map<String,Object> m,String k)throws IOException{
        Object v=m.get(k);if(!(v instanceof String))throw new IOException("Respons API tidak memiliki "+k+".");return (String)v;
    }
    static final class Http implements Transport {
        HttpsURLConnection connect(String url)throws IOException{
            HttpsURLConnection c=(HttpsURLConnection)URI.create(url).toURL().openConnection();
            c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);return c;
        }
        public String request(String method,String path,String token,String body)throws IOException{
            HttpsURLConnection c=connect(API+path);
            try{
                c.setRequestMethod(method);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");
                if(body!=null){
                    byte[] b=body.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Cancel-After","3m");c.setFixedLengthStreamingMode(b.length);
                    try(OutputStream out=c.getOutputStream()){out.write(b);}
                }
                int status=c.getResponseCode();
                if(status<200||status>=300)throw new IOException("Replicate HTTP "+status+". Periksa token, saldo, atau jaringan.");
                try(InputStream in=c.getInputStream()){return new String(readLimit(in,2_000_000),StandardCharsets.UTF_8);}
            }finally{c.disconnect();}
        }
        public BufferedImage download(String url)throws IOException{
            for(int redirect=0;redirect<4;redirect++){
                if(!allowedOutput(url))throw new IOException("Host unduhan AI ditolak.");
                HttpsURLConnection c=connect(url);
                try{
                    int code=c.getResponseCode();
                    if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("Redirect kosong.");url=URI.create(url).resolve(loc).toString();continue;}
                    if(code!=200)throw new IOException("Unduhan hasil AI gagal: "+code);
                    long length=c.getContentLengthLong();if(length>MAX_DOWNLOAD)throw new IOException("Hasil AI terlalu besar.");
                    File temp=File.createTempFile("je-enhance-",".img");
                    try{
                        try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){
                            byte[] buf=new byte[65536];long size=0;int n;while((n=in.read(buf))!=-1){size+=n;if(size>MAX_DOWNLOAD)throw new IOException("Hasil AI terlalu besar.");out.write(buf,0,n);}
                        }
                        try(ImageInputStream in=ImageIO.createImageInputStream(temp)){return ImageEnhancer.read(in,ImageEnhancer.MAX_SIDE,ImageEnhancer.MAX_PIXELS).image();}
                    }finally{temp.delete();}
                }finally{c.disconnect();}
            }
            throw new IOException("Terlalu banyak redirect.");
        }
    }
    static byte[] readLimit(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Respons API terlalu besar.");out.write(buf,0,n);}return out.toByteArray();
    }
    // Small bounded JSON reader for API responses; no dependency/runtime module required.
    @SuppressWarnings("unchecked") static Map<String,Object> parse(String text)throws IOException{
        Json j=new Json(text);Object x=j.value(0);j.space();if(!(x instanceof Map)||j.i!=text.length())throw new IOException("Respons JSON tidak valid.");return (Map<String,Object>)x;
    }
    static final class Json {
        String s;int i;Json(String s){this.s=s;}
        void space(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        char peek()throws IOException{space();if(i>=s.length())throw new IOException("JSON terpotong.");return s.charAt(i);}
        boolean take(char c)throws IOException{if(peek()==c){i++;return true;}return false;}
        void need(char c)throws IOException{if(!take(c))throw new IOException("JSON tidak valid.");}
        String quoted()throws IOException{
            need('"');StringBuilder b=new StringBuilder();
            while(i<s.length()){
                char c=s.charAt(i++);if(c=='"')return b.toString();
                if(c=='\\'){
                    if(i>=s.length())throw new IOException("JSON terpotong.");
                    c=s.charAt(i++);switch(c){case '"':case '\\':case '/':b.append(c);break;case 'b':b.append('\b');break;case 'f':b.append('\f');break;case 'n':b.append('\n');break;case 'r':b.append('\r');break;case 't':b.append('\t');break;
                    case 'u':if(i+4>s.length())throw new IOException("Escape JSON tidak valid.");try{b.append((char)Integer.parseInt(s.substring(i,i+4),16));}catch(NumberFormatException e){throw new IOException("Escape JSON tidak valid.");}i+=4;break;default:throw new IOException("Escape JSON tidak valid.");}
                }else{if(c<32)throw new IOException("JSON tidak valid.");b.append(c);}
            }throw new IOException("JSON terpotong.");
        }
        Object value(int depth)throws IOException{
            if(depth>32)throw new IOException("JSON terlalu dalam.");char c=peek();
            if(c=='"')return quoted();
            if(c=='{'){i++;Map<String,Object> map=new HashMap<>();if(take('}'))return map;do{String k=quoted();need(':');map.put(k,value(depth+1));}while(take(','));need('}');return map;}
            if(c=='['){i++;ArrayList<Object> a=new ArrayList<>();if(take(']'))return a;do{a.add(value(depth+1));}while(take(','));need(']');return a;}
            int start=i;while(i<s.length()&&",]} \r\n\t".indexOf(s.charAt(i))<0)i++;
            String v=s.substring(start,i);
            if(v.equals("null"))return null;if(v.equals("true"))return Boolean.TRUE;if(v.equals("false"))return Boolean.FALSE;
            try{return Double.valueOf(v);}catch(NumberFormatException e){throw new IOException("JSON tidak valid.");}
        }
    }
}
