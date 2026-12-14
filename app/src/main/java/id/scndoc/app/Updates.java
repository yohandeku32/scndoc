package id.scndoc.app;

import android.app.*;
import android.view.*;
import android.widget.*;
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
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable pending;
    private boolean installing;
    private File ready;
    private boolean manualRequested;
    void close(){
        main.removeCallbacksAndMessages(null);pending=null;
        io.shutdownNow();
    }
    void resume(){
        if(installing){installing=false;return;}
        if(pending!=null){present();return;}
        check(false);
    }
    void present(){
        if(pending==null||host.isDestroyed()||host.isFinishing())return;
        main.removeCallbacks(retry);
        if(!visible()||host.busy){
            if(!host.isStoppedForUpdate())main.postDelayed(retry,300);
            return;
        }
        Runnable task=pending;pending=null;task.run();
    }
    private final Runnable retry=this::present;
    private void whenReady(Runnable task){
        host.runOnUiThread(()->{pending=task;present();});
    }
    private String mb(long bytes){
        return String.format(java.util.Locale.forLanguageTag("id-ID"),"%.1f MB",bytes/1000000d);
    }
    private Dialog card(LinearLayout content){
        Dialog dialog=new Dialog(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(host);
        content.setPadding(host.dp(22),host.dp(22),host.dp(22),host.dp(18));
        scroll.addView(content,-1,-2);
        dialog.setContentView(scroll);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(host.shape(android.graphics.Color.WHITE,26));
        window.setDimAmount(.38f);
        dialog.show();
        window.setLayout(Math.min(host.dp(410),host.getWindow().getDecorView().getWidth()-host.dp(36)),-2);
        return dialog;
    }
    private TextView heading(LinearLayout panel,String title){
        TextView text=host.text(title,22,host.ink);
        text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        text.setLetterSpacing(-.025f);panel.addView(text,-1,-2);return text;
    }
    private void offer(String version,String changes,String url,long length,String digest,PackageInfo local,int code){
        LinearLayout body=host.column();
        heading(body,"scndoc "+version+" tersedia");
        TextView detail=host.text("Versi saat ini "+local.versionName+"   ·   "+mb(length),14,host.secondary);
        detail.setPadding(0,host.dp(7),0,host.dp(18));body.addView(detail,-1,-2);
        if(!changes.isEmpty()){
            TextView notes=host.text(changes.trim(),15,host.ink);
            notes.setLineSpacing(host.dp(3),1);notes.setPadding(0,0,0,host.dp(18));
            body.addView(notes,-1,-2);
        }
        LinearLayout buttons=host.line(body);
        Dialog dialog=card(body);
        host.cell(buttons,host.button("Nanti",false,dialog::dismiss),48,1);
        host.cell(buttons,host.button("Unduh",true,()->{
            dialog.dismiss();download(url,length,digest,local,code);
        }),48,1.3f);
    }
    private void install(){
        try{
            Uri uri=FileProvider.getUriForFile(host,"id.scndoc.app.updates",ready);
            installing=true;
            host.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){installing=false;host.toast("Tidak dapat membuka pemasang Android");}
    }
    private void complete(File target){
        ready=target;
        if(host.getPackageManager().canRequestPackageInstalls()){install();return;}
        new AlertDialog.Builder(host).setTitle("Izinkan instalasi")
            .setMessage("Aktifkan izin instalasi untuk scndoc di pengaturan Android, lalu kembali untuk melanjutkan.")
            .setNegativeButton("Nanti",null)
            .setPositiveButton("Buka pengaturan",(d,i)->{
                try{
                    host.startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+host.getPackageName())),701);
                }catch(Exception e){install();}
            }).show();
    }
    void permissionResult(){
        if(ready!=null&&ready.exists()&&host.getPackageManager().canRequestPackageInstalls())install();
        else host.toast("Instalasi belum diizinkan");
    }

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
        if(manual)manualRequested=true;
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
                    if(c.getResponseCode()==404){finish("Belum ada rilis stabil" );return;}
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
                    whenReady(()->{
                        running=false;manualRequested=false;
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
                    finish("Versi "+local.versionName+" sudah terbaru");return;
                }
                JSONArray files=release.getJSONArray("assets");
                String url=RELEASE+tag+"/scndoc.apk";
                for(int i=0;i<files.length();i++){
                    JSONObject file=files.getJSONObject(i);
                    if(!url.equals(file.optString("browser_download_url")))continue;
                    long length=file.getLong("size");
                    String digest=file.optString("digest");
                    whenReady(()->{
                        running=false;manualRequested=false;
                        String version=tag.substring(1,tag.lastIndexOf('-'));
                        offer(version,changes,url,length,digest,local,code);
                    });
                    return;
                }
                finish("APK belum tersedia");
            }catch(Exception e){finish("Tidak bisa memeriksa pembaruan. Coba lagi nanti.");}
        });
    }
    private void finish(String message){
        host.runOnUiThread(()->{running=false;if(manualRequested&&!host.isDestroyed())host.toast(message);manualRequested=false;});
    }
    private void download(String url,long length,String digest,PackageInfo local,int code){
        running=true;
        LinearLayout body=host.column();
        TextView status=heading(body,"Mengunduh pembaruan");
        TextView detail=host.text("0%   ·   0 MB / "+mb(length),15,host.secondary);
        body.addView(detail,-1,host.dp(44));
        ProgressBar progress=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(host.teal));
        progress.setMax(100);
        body.addView(progress,-1,host.dp(16));
        Dialog dialog=card(body);
        dialog.setCanceledOnTouchOutside(false);
        Button stop=host.button("Batalkan unduhan",false,dialog::dismiss);
        body.addView(stop,-1,host.dp(52));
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
                        long received=total;
                        if(percent!=previous)host.runOnUiThread(()->{
                            if(cancelled.get())return;
                            progress.setProgress(percent);
                            detail.setText(percent+"%   ·   "+mb(received)+" / "+mb(length));
                            if(percent==100)status.setText("Memeriksa APK…");
                        });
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
                    whenReady(()->complete(target));
                });
            }catch(Exception e){
                target.delete();
                host.runOnUiThread(()->{
                    running=false;
                    if(cancelled.get()||host.isDestroyed())return;
                    dialog.dismiss();
                    if(e instanceof SecurityException)host.toast("Tanda tangan APK berbeda. Instalasi dihentikan.");
                    else whenReady(()->new AlertDialog.Builder(host).setTitle("Pembaruan gagal")
                        .setMessage("Unduhan terputus atau APK tidak valid.")
                        .setNegativeButton("Tutup",null).setPositiveButton("Coba lagi",(d,i)->check(true)).show());
                });
            }
        });
    }
}
