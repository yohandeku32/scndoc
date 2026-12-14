package id.scndoc.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.SystemClock;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.concurrent.*;

final class Updates {
    private final MainActivity host;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private long next;
    private boolean running;
    private static final String REPO="yohandeku32/scndoc";
    private static final String RELEASE="https://github.com/"+REPO+"/releases/download/";
    Updates(MainActivity host){this.host=host;}
    void close(){io.shutdownNow();}
    private boolean visible(){
        return !host.isFinishing()&&!host.isDestroyed()&&host.hasWindowFocus();
    }
    private HttpURLConnection connect(String url)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent","scndoc-Android");
        c.setUseCaches(false);
        return c;
    }
    void history(){
        StringBuilder body=new StringBuilder();
        try{
            String[] files=host.getAssets().list("changes");
            if(files==null)throw new IOException();
            java.util.Arrays.sort(files,(a,b)->{
                String[] x=a.replace(".txt","").split("[.]"),y=b.replace(".txt","").split("[.]");
                for(int i=0;i<Math.min(x.length,y.length);i++){
                    int cmp=Integer.compare(Integer.parseInt(y[i]),Integer.parseInt(x[i]));
                    if(cmp!=0)return cmp;
                }
                return y.length-x.length;
            });
            for(String file:files){
                body.append("scndoc ").append(file.replace(".txt","")).append("\n\n");
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(host.getAssets().open("changes/"+file),"UTF-8"))){
                    String line;
                    while((line=reader.readLine())!=null)body.append(line).append('\n');
                }
                body.append('\n');
            }
        }catch(IOException | NumberFormatException e){host.toast("Riwayat versi tidak tersedia");return;}
        new AlertDialog.Builder(host).setTitle("Riwayat versi").setMessage(body.toString().trim())
            .setPositiveButton("Tutup",null).show();
    }
    void check(boolean manual){
        if(running){if(manual)host.toast("Pemeriksaan sedang berjalan");return;}
        if(!manual&&SystemClock.elapsedRealtime()<next)return;
        running=true;next=SystemClock.elapsedRealtime()+60000;
        if(manual)host.toast("Memeriksa versi…");
        io.execute(()->{
            try{
                PackageInfo local=host.getPackageManager().getPackageInfo(host.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
                HttpURLConnection c=connect("https://api.github.com/repos/"+REPO+"/releases/latest");
                JSONObject release;
                try{
                    if(c.getResponseCode()==404){finish(manual?"Belum ada rilis stabil":null);return;}
                    if(c.getResponseCode()!=200)throw new IOException();
                    try(BufferedReader reader=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
                        StringBuilder json=new StringBuilder();String line;
                        while((line=reader.readLine())!=null)json.append(line);
                        release=new JSONObject(json.toString());
                    }
                }finally{c.disconnect();}
                String tag=release.getString("tag_name");
                int code=UpdateVersion.code(tag);
                String notes=release.isNull("body")?"":release.optString("body","").trim();
                final String changes=notes.isEmpty()?"":"\n\nYang baru\n\n"+notes;
                if(code>=local.getLongVersionCode()&&(host.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0){
                    host.runOnUiThread(()->{
                        running=false;
                        if(!visible()||host.busy){next=0;return;}
                        new AlertDialog.Builder(host).setTitle("Versi stabil tersedia")
                            .setMessage("Ini versi debug. Ekspor semua dokumen ke luar aplikasi sebelum beralih ke versi stabil karena tanda tangan berbeda."+changes)
                            .setPositiveButton("Lihat rilis",(d,i)->{
                                try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+REPO+"/releases/latest")));}
                                catch(Exception e){host.toast("Buka GitHub Releases scndoc");}
                            }).setNegativeButton("Nanti",null).show();
                    });
                    return;
                }
                if(code<=local.getLongVersionCode()||release.optBoolean("prerelease")||release.optBoolean("draft")){
                    finish(manual?"Versi "+local.versionName+" sudah terbaru":null);return;
                }
                JSONArray files=release.getJSONArray("assets");
                String url=RELEASE+tag+"/scndoc.apk";
                for(int i=0;i<files.length();i++){
                    JSONObject file=files.getJSONObject(i);
                    if(!url.equals(file.optString("browser_download_url")))continue;
                    long length=file.getLong("size");
                    String digest=file.optString("digest");
                    host.runOnUiThread(()->{
                        running=false;
                        if(!visible()||host.busy){next=0;return;}
                        String version=tag.substring(1,tag.lastIndexOf('-'));
                        new AlertDialog.Builder(host).setTitle("scndoc "+version+" tersedia")
                            .setMessage("Versi saat ini "+local.versionName+" · Unduhan "+((length+1048575)/1048576)+" MB"+changes)
                            .setNegativeButton("Nanti",null)
                            .setPositiveButton("Unduh",(d,j)->download(url,length,digest,local,code)).show();
                    });
                    return;
                }
                finish(manual?"APK belum tersedia":null);
            }catch(Exception e){finish(manual?"Tidak bisa memeriksa pembaruan. Coba lagi nanti.":null);}
        });
    }
    private void finish(String message){
        host.runOnUiThread(()->{running=false;if(message!=null&&visible())host.toast(message);});
    }
    private void download(String url,long length,String digest,PackageInfo local,int code){
        running=true;
        android.widget.ProgressBar progress=new android.widget.ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Mengunduh pembaruan").setView(progress)
            .setNegativeButton("Batal",null).show();
        java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        dialog.setOnDismissListener(d->cancelled.set(true));
        io.execute(()->{
            File dir=new File(host.getCacheDir(),"updates");dir.mkdirs();
            File target=new File(dir,"scndoc.apk");
            try{
                if(length<=0||length>250L*1024*1024)throw new IOException();
                MessageDigest hash=MessageDigest.getInstance("SHA-256");
                HttpURLConnection c=connect(url);
                long total=0;int previous=-1;
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(target)){
                    byte[] buffer=new byte[65536];int count;
                    while((count=in.read(buffer))!=-1){
                        if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException();
                        total+=count;if(total>length)throw new IOException();
                        hash.update(buffer,0,count);out.write(buffer,0,count);
                        int percent=(int)(total*100/length);
                        if(percent!=previous)host.runOnUiThread(()->progress.setProgress(percent));
                        previous=percent;
                    }
                }finally{c.disconnect();}
                StringBuilder hex=new StringBuilder("sha256:");
                for(byte b:hash.digest())hex.append(String.format("%02x",b&255));
                if(total!=length||(digest.startsWith("sha256:")&&!hex.toString().equals(digest)))throw new IOException();
                PackageInfo apk=host.getPackageManager().getPackageArchiveInfo(target.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
                if(apk==null||!local.packageName.equals(apk.packageName)||apk.getLongVersionCode()!=code)throw new IOException();
                if(apk.signingInfo==null||local.signingInfo==null||
                    !java.util.Arrays.equals(local.signingInfo.getApkContentsSigners(),apk.signingInfo.getApkContentsSigners()))
                    throw new SecurityException();
                host.runOnUiThread(()->{
                    running=false;
                    if(cancelled.get()||host.isDestroyed())return;
                    dialog.dismiss();
                    try{
                        Uri uri=FileProvider.getUriForFile(host,"id.scndoc.app.updates",target);
                        host.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    }catch(Exception e){host.toast("Tidak dapat membuka pemasang Android");}
                });
            }catch(Exception e){
                target.delete();
                host.runOnUiThread(()->{
                    running=false;
                    if(cancelled.get()||host.isDestroyed())return;
                    dialog.dismiss();
                    host.toast(e instanceof SecurityException?"Tanda tangan APK berbeda. Instalasi dihentikan.":"Unduhan gagal diverifikasi. Coba lagi.");
                });
            }
        });
    }
}
