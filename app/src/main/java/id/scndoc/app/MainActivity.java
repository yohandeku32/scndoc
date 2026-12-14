package id.scndoc.app;
import android.app.*;
import android.os.*;
import android.provider.MediaStore;
import android.graphics.*;
import android.graphics.pdf.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    final ArrayList<File> pages=new ArrayList<>();
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    LinearLayout root;
    ImageView preview;
    TextView status;
    int index;
    boolean busy;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void row(String[] labels,Runnable... actions){
        LinearLayout line=new LinearLayout(this);
        root.addView(line,-1,-2);
        for(int i=0;i<labels.length;i++){
            Button b=new Button(this);
            b.setAllCaps(false);
            b.setText(labels[i]);
            b.setTextSize(13);
            b.setPadding(0,0,0,0);
            b.setTextColor(i==0?Color.WHITE:0xff103c38);
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(i==0?0xff00695c:0xffdcefe9));
            Runnable action=actions[i];
            b.setOnClickListener(v->{if(!busy)action.run();});
            line.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));
        }
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xfff3f6f5);
        root.setOnApplyWindowInsetsListener((v,w)->{
            v.setPadding(dp(12)+w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop()+dp(8),dp(12)+w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom()+dp(8));return w;
        });
        setContentView(root);
        TextView title=new TextView(this);
        title.setText("scndoc");
        title.setTextSize(29);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xff00695c);
        root.addView(title);
        status=new TextView(this);
        status.setGravity(Gravity.CENTER);
        root.addView(status,-1,dp(36));
        preview=new ImageView(this);
        root.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        row(new String[]{"‹ Sebelum","Putar","Hapus","Berikut ›"},
            ()->{if(index>0){index--;show();}},
            ()->edit("rotation",90),
            ()->{if(current()!=null)new AlertDialog.Builder(this).setMessage("Hapus halaman ini?")
                .setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,i)->{
                    pages.remove(index).delete();index=Math.max(0,Math.min(index,pages.size()-1));show();
                }).show();},
            ()->{if(index+1<pages.size()){index++;show();}});
        row(new String[]{"Asli","Abu-abu","Fotokopi","Kontras"},
            ()->edit("filter",0),()->edit("filter",1),()->edit("filter",2),()->edit("filter",3));
        row(new String[]{"Kamera","Impor PDF / JPG"},()->{
            try{
                new File(getCacheDir(),"photo.jpg").delete();
                startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    .putExtra(MediaStore.EXTRA_OUTPUT,Capture.URI)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),1);
            }catch(Exception e){toast("Kamera tidak tersedia");}
        },()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/jpeg","image/png"})
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),2));
        row(new String[]{"Simpan PDF","JPG halaman ini"},()->save(3),()->save(4));
        if(state!=null){
            for(String name:state.getStringArrayList("files")){
                File f=new File(getCacheDir(),name);if(f.exists())pages.add(f);
            }
            index=Math.max(0,Math.min(state.getInt("index"),pages.size()-1));
        }
        show();
    }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        ArrayList<String> names=new ArrayList<>();
        for(File f:pages)names.add(f.getName());
        out.putStringArrayList("files",names);out.putInt("index",index);
    }
    File current(){return pages.isEmpty()?null:pages.get(index);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void save(int request){
        if(current()==null){toast("Tambahkan halaman dulu");return;}
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(request==3?"application/pdf":"image/jpeg")
            .putExtra(Intent.EXTRA_TITLE,"scndoc-"+System.currentTimeMillis()+(request==3?".pdf":".jpg")),request);
    }
    int value(File f,String key){return getPreferences(0).getInt(f.getName()+key,0);}
    void edit(String key,int n){
        File f=current();if(f==null)return;
        if(key.equals("rotation"))n=(value(f,key)+n)%360;
        getPreferences(0).edit().putInt(f.getName()+key,n).apply();show();
    }
    void label(){
        status.setText(current()==null?"Mulai dengan kamera atau impor dokumen":
            "Halaman "+(index+1)+" / "+pages.size()+"   ·   "+new String[]{"Asli","Abu-abu","Fotokopi","Kontras"}[value(current(),"filter")]);
    }
    void show(){
        label();
        File f=current();
        if(f==null){preview.setImageDrawable(null);return;}
        busy=true;
        worker.execute(()->{
            Bitmap b=render(f);
            runOnUiThread(()->{preview.setImageBitmap(b);busy=false;if(b==null)toast("Halaman tidak tersedia");});
        });
    }
    Bitmap render(File f){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inMutable=true;
        Bitmap b=BitmapFactory.decodeFile(f.getPath(),options);
        if(b==null)return null;
        int mode=value(f,"filter"),angle=value(f,"rotation");
        int w=b.getWidth(),h=b.getHeight();
        if(mode!=0){
            int[] pixels=new int[w*h];
            b.getPixels(pixels,0,w,0,0,w,h);
            int[] columns=new int[w];
            for(int i=0;i<pixels.length;i++){
                int c=pixels[i],gray=(77*Color.red(c)+150*Color.green(c)+29*Color.blue(c))>>8;
                pixels[i]=gray;
            }
            int r=Math.max(1,Math.min(w,h)/45);
            int[] result=new int[w*h];
            for(int y=0;y<h;y++){
                if(mode==2)for(int x=0;x<w;x++){
                    if(y==0)for(int j=0;j<Math.min(r,h);j++)columns[x]+=pixels[j*w+x];
                    if(y+r<h)columns[x]+=pixels[(y+r)*w+x];
                    if(y>r)columns[x]-=pixels[(y-r-1)*w+x];
                }
                int sum=0;
                for(int j=0;j<Math.min(r,w);j++)sum+=columns[j];
                for(int x=0;x<w;x++){
                    if(x+r<w)sum+=columns[x+r];
                    if(x>r)sum-=columns[x-r-1];
                    int g=pixels[y*w+x];
                    if(mode==2){
                        int count=(Math.min(h,y+r+1)-Math.max(0,y-r))*(Math.min(w,x+r+1)-Math.max(0,x-r));
                        g=(g<45||g<sum/count-14)?0:255;
                    }
                    if(mode==3)g=Math.max(0,Math.min(255,(g-120)*2+128));
                    result[y*w+x]=Color.rgb(g,g,g);
                }
            }
            b.setPixels(result,0,w,0,0,w,h);
        }
        if(angle==0)return b;
        Matrix m=new Matrix();m.postRotate(angle);
        Bitmap rotated=Bitmap.createBitmap(b,0,0,w,h,m,true);b.recycle();return rotated;
    }
    void append(Bitmap b,ArrayList<File> added)throws IOException{
        File f=File.createTempFile("page",".jpg",getCacheDir());
        added.add(f);
        try(OutputStream out=new FileOutputStream(f)){
            if(!b.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException();
        }finally{b.recycle();}
    }
    void read(Uri uri,ArrayList<File> added)throws IOException{
        if("application/pdf".equals(getContentResolver().getType(uri))){
            try(PdfRenderer pdf=new PdfRenderer(getContentResolver().openFileDescriptor(uri,"r"))){
                for(int i=0;i<pdf.getPageCount();i++){
                    try(PdfRenderer.Page p=pdf.openPage(i)){
                        double scale=2200.0/Math.max(p.getWidth(),p.getHeight());
                        Bitmap b=Bitmap.createBitmap(Math.max(1,(int)(p.getWidth()*scale)),Math.max(1,(int)(p.getHeight()*scale)),Bitmap.Config.ARGB_8888);
                        b.eraseColor(Color.WHITE);
                        p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
                        append(b,added);
                    }
                }
            }
        }else{
            Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                double scale=Math.min(1,2200.0/Math.max(w,h));
                decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
            });
            append(b,added);
        }
    }
    void export(Uri uri,boolean pdf)throws IOException{
        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new IOException();
            if(!pdf){
                Bitmap b=render(current());
                if(b==null||!b.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException();
                b.recycle();return;
            }
            PdfDocument doc=new PdfDocument();
            try{
                int i=0;
                for(File file:pages){
                    Bitmap b=render(file);
                    if(b==null)throw new IOException();
                    float scale=842f/Math.max(b.getWidth(),b.getHeight());
                    int w=Math.max(1,Math.round(b.getWidth()*scale)),h=Math.max(1,Math.round(b.getHeight()*scale));
                    PdfDocument.Page p=doc.startPage(new PdfDocument.PageInfo.Builder(w,h,++i).create());
                    p.getCanvas().drawBitmap(b,null,new Rect(0,0,w,h),new Paint(Paint.FILTER_BITMAP_FLAG));
                    doc.finishPage(p);b.recycle();
                }
                doc.writeTo(out);
            }finally{doc.close();}
        }
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||code<1||code>4)return;
        busy=true;status.setText(code<3?"Menambahkan halaman…":"Menyimpan…");
        worker.execute(()->{
            ArrayList<File> added=new ArrayList<>();
            try{
                if(code==1)read(Capture.URI,added);
                else if(code==2){
                    ClipData clip=data.getClipData();
                    if(clip==null)read(data.getData(),added);
                    else for(int i=0;i<clip.getItemCount();i++)read(clip.getItemAt(i).getUri(),added);
                }else export(data.getData(),code==3);
                runOnUiThread(()->{
                    busy=false;
                    if(code<3){index=pages.size();pages.addAll(added);if(added.isEmpty())index=Math.max(0,index-1);show();}
                    else{label();toast("Berhasil disimpan");}
                });
            }catch(Exception e){
                for(File file:added)file.delete();
                runOnUiThread(()->{busy=false;label();toast(code<3?"Gagal membaca berkas. Periksa format dan sandi PDF.":"Gagal menyimpan. Periksa ruang penyimpanan.");});
            }finally{if(code==1)new File(getCacheDir(),"photo.jpg").delete();}
        });
    }
    protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
