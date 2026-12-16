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
        if(current!=null){current.cancelled.set(true);current.dialog.dismiss();}
        io.shutdownNow();
    }
    void resume(){
        if(current!=null&&current.dialog.isShowing())return;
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
        return String.format(Lang.locale(),"%.1f MB",bytes/1000000d);
    }
    private final class UpdateCard {
        final Dialog dialog=new Dialog(host);
        final LinearLayout body=host.column();
        final TextView state=host.text("",14,host.ink);
        final TextView percent=host.text("0%",15,host.teal);
        final TextView bytes=host.text("",13,host.secondary);
        final LinearLayout actions=new LinearLayout(host);
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        final long size;
        final Runnable start;
        final ProgressBar bar=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
        int dp(int n){return host.dp(n);}
        void gap(LinearLayout parent,int n){parent.addView(new Space(host),-1,dp(n));}
        void controls(String left,String right,Runnable task){
            actions.removeAllViews();
            Button later=host.button(left,false,dialog::dismiss);
            host.clickable(later,dialog::dismiss,host.soft,26);
            actions.addView(later,new LinearLayout.LayoutParams(0,dp(50),1));
            if(right!=null){
                actions.addView(new Space(host),dp(10),1);
                Button go=host.button(right,true,task);
                host.clickable(go,task,host.teal,26);
                actions.addView(go,new LinearLayout.LayoutParams(0,dp(50),1.5f));
            }
        }
        UpdateCard(String version,String notes,long length,Runnable action){
            size=length;start=action;
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setOnDismissListener(d->cancelled.set(true));
            body.setBackground(host.shape(host.surface,30));
            body.setClipToOutline(true);
            LinearLayout top=host.column();
            top.setPadding(dp(22),dp(22),dp(22),dp(16));
            LinearLayout label=host.line(top);
            ImageView mark=host.icon(R.drawable.ic_scan,host.teal);
            mark.setBackground(host.shape(host.soft,13));label.addView(mark,dp(38),dp(38));
            TextView brand=host.text(host.getString(R.string.scndoc_name),19,host.ink);
            brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            brand.setLetterSpacing(-.04f);brand.setPadding(dp(10),0,0,0);
            label.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
            TextView badge=host.text("v"+version,13,host.teal);
            badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(11),dp(5),dp(11),dp(5));
            badge.setBackground(host.shape(host.soft,18));label.addView(badge,-2,-2);
            gap(top,18);
            TextView title=host.text(Lang.text(R.string.ui_what_s_new),24,host.ink);
            title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            title.setLetterSpacing(-.035f);top.addView(title,-1,-2);
            gap(top,4);
            if(notes.isEmpty())notes=Lang.text(R.string.ui_a_scndoc_update_is_ready_to_download);
            for(String line:notes.split("\\r?\\n")){
                String note=line.trim().replaceFirst("^[•*-]\\s+","").trim();
                if(note.isEmpty())continue;
                LinearLayout row=host.line(top);
                row.setGravity(Gravity.TOP);row.setPadding(0,dp(9),0,0);
                View dot=new View(host);dot.setBackground(host.shape(host.teal,4));
                LinearLayout.LayoutParams pad=new LinearLayout.LayoutParams(dp(6),dp(6));
                pad.setMargins(dp(2),dp(8),dp(11),0);row.addView(dot,pad);
                TextView info=host.text(note,15,host.secondary);
                info.setLineSpacing(dp(3),1);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            }
            ScrollView scroll=new ScrollView(host);
            scroll.addView(top,-1,-2);
            body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
            LinearLayout bottom=host.column();
            bottom.setBackgroundColor(host.surface);
            bottom.setPadding(dp(22),dp(17),dp(22),dp(20));
            body.addView(bottom,-1,-2);
            LinearLayout status=host.line(bottom);
            state.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
            percent.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            status.addView(state,new LinearLayout.LayoutParams(0,-2,1));status.addView(percent,-2,-2);
            gap(bottom,11);
            android.graphics.drawable.GradientDrawable track=host.shape(host.lineColor,8);
            android.graphics.drawable.ScaleDrawable fill=new android.graphics.drawable.ScaleDrawable(
                host.shape(host.teal,8),Gravity.LEFT,1f,-1f);
            android.graphics.drawable.LayerDrawable layers=new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{track,fill});
            layers.setId(0,android.R.id.background);layers.setId(1,android.R.id.progress);
            bar.setProgressDrawable(layers);bar.setMax(100);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(host.teal));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(host.lineColor));
            bar.setPadding(0,0,0,0);
            bottom.addView(bar,-1,dp(8));gap(bottom,8);bottom.addView(bytes,-1,-2);
            gap(bottom,14);bottom.addView(actions,-1,-2);
            update(0,0);state.setText(Lang.text(R.string.ui_ready_to_download));
            controls(Lang.text(R.string.ui_later),Lang.text(R.string.ui_download),this::begin);
            dialog.setContentView(body);
            Window window=dialog.getWindow();
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            window.setDimAmount(.42f);
            dialog.show();
            View decor=host.getWindow().getDecorView();
            int width=Math.min(dp(410),decor.getWidth()-dp(34));
            int maxHeight=(int)(decor.getHeight()*.85f);
            body.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxHeight,View.MeasureSpec.AT_MOST));
            window.setLayout(width,body.getMeasuredHeight());
        }
        void begin(){
            dialog.setCanceledOnTouchOutside(false);
            update(0,0);
            controls(Lang.text(R.string.ui_cancel_download),null,null);
            start.run();
        }
        void update(int n,long count){
            state.setText(n==100?Lang.text(R.string.ui_verifying_apk):Lang.text(R.string.ui_downloading));
            percent.setText(n+"%");
            bar.setProgress(n,true);
            bytes.setText(mb(count)+Lang.text(R.string.ui_of)+mb(size));
        }
        void failed(boolean signature){
            state.setText(signature?Lang.text(R.string.ui_apk_rejected):Lang.text(R.string.ui_download_failed));
            bytes.setText(signature?Lang.text(R.string.ui_apk_signature_mismatch):Lang.text(R.string.ui_check_your_connection_and_try_again));
            controls(Lang.text(R.string.ui_close),signature?null:Lang.text(R.string.ui_retry),this::begin);
        }
    }
    private UpdateCard current;
    private void offer(String version,String notes,String url,long length,String digest,PackageInfo local,int code){
        current=new UpdateCard(version,notes,length,()->download(current,url,length,digest,local,code));
    }
    private void install(){
        try{
            Uri uri=FileProvider.getUriForFile(host,"id.scndoc.app.updates",ready);
            installing=true;
            host.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){installing=false;host.toast(Lang.text(R.string.ui_could_not_open_android_installer));}
    }
    private void complete(File target,UpdateCard card){
        ready=target;
        card.state.setText(Lang.text(R.string.ui_ready_to_install));
        if(host.getPackageManager().canRequestPackageInstalls()){
            card.dialog.dismiss();
            whenReady(this::install);
            return;
        }
        card.bytes.setText(Lang.text(R.string.ui_allow_scndoc_to_install_apps_in_android_sett));
        card.controls(Lang.text(R.string.ui_later),Lang.text(R.string.ui_open_settings),()->{
            card.dialog.dismiss();
            try{
                host.startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+host.getPackageName())),701);
            }catch(Exception e){install();}
        });
    }
    void permissionResult(){
        if(ready!=null&&ready.exists()&&host.getPackageManager().canRequestPackageInstalls())install();
        else host.toast(Lang.text(R.string.ui_installation_permission_required));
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
        Panel panel=new Panel(host,Lang.text(R.string.ui_version_history),R.drawable.ic_history,host.teal,false);
        try{
            if(Lang.english()){
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(host.getAssets().open("history_en.md"),"UTF-8"))){
                    String line;
                    while((line=reader.readLine())!=null){
                        if(line.startsWith("## "))panel.title("SCNDOC "+line.substring(3));
                        else if(line.startsWith("- "))panel.note("• "+line.substring(2));
                    }
                }
                panel.show();
                return;
            }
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
                panel.title("SCNDOC "+file.replace(".txt",""));
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(host.getAssets().open("changes/"+file),"UTF-8"))){
                    String line;
                    while((line=reader.readLine())!=null)panel.note(line);
                }

            }
        }catch(IOException | NumberFormatException e){host.toast(Lang.text(R.string.ui_version_history_unavailable));return;}
        panel.show();

    }
    void check(boolean manual){
        if(manual)manualRequested=true;
        if(running){if(manual)host.toast(Lang.text(R.string.ui_already_checking_for_updates));return;}
        if(!manual&&SystemClock.elapsedRealtime()<next)return;
        running=true;next=SystemClock.elapsedRealtime()+60000;
        if(manual)host.toast(Lang.text(R.string.ui_checking_for_updates));
        io.execute(()->{
            try{
                PackageInfo local=host.getPackageManager().getPackageInfo(host.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
                HttpURLConnection c=connect("https://api.github.com/repos/"+REPO+"/releases/latest");
                JSONObject release;
                try{
                    if(c.getResponseCode()==404){finish(Lang.text(R.string.ui_no_stable_release_yet) );return;}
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
                final String changes=notes.isEmpty()?"":Lang.text(R.string.ui_what_s_new_421)+notes;
                if(code>=local.getLongVersionCode()&&(host.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0){
                    whenReady(()->{
                        running=false;manualRequested=false;
                        new Panel(host,Lang.text(R.string.ui_stable_version),R.drawable.ic_download,host.teal,true)
                            .confirm(Lang.text(R.string.ui_export_your_documents_before_switching_from_)+changes,Lang.text(R.string.ui_view_release),()->{

                                try{host.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+REPO+"/releases/latest")));}
                                catch(Exception e){host.toast(Lang.text(R.string.ui_open_scndoc_releases_on_github));}
                            });
                    });
                    return;
                }
                if(code<=local.getLongVersionCode()||release.optBoolean("prerelease")||release.optBoolean("draft")){
                    finish(Lang.text(R.string.ui_version)+local.versionName+Lang.text(R.string.ui_is_up_to_date));return;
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
                        offer(version,notes,url,length,digest,local,code);
                    });
                    return;
                }
                finish(Lang.text(R.string.ui_apk_unavailable));
            }catch(Exception e){finish(Lang.text(R.string.ui_could_not_check_for_updates_try_again_later));}
        });
    }
    private void finish(String message){
        host.runOnUiThread(()->{running=false;if(manualRequested&&!host.isDestroyed())host.toast(message);manualRequested=false;});
    }
    private void download(UpdateCard card,String url,long length,String digest,PackageInfo local,int code){
        running=true;
        java.util.concurrent.atomic.AtomicBoolean cancelled=card.cancelled;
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
                            card.update(percent,received);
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
                    complete(target,card);
                });
            }catch(Exception e){
                target.delete();
                host.runOnUiThread(()->{
                    running=false;
                    if(cancelled.get()||host.isDestroyed())return;
                    card.failed(e instanceof SecurityException);
                });
            }
        });
    }
}
