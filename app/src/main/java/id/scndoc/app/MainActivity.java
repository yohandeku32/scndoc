package id.scndoc.app;
import android.app.*;
import com.google.mlkit.vision.documentscanner.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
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
    final int ink=0xff142b37, teal=0xff006e62, mist=0xffedf3f5;
    LinearLayout home,editor;
    FrameLayout stage;
    Button backPage,nextPage;
    int paper,kb;
    Bitmap shown;
    TextView text(String s,int size,int color){
        TextView t=new TextView(this);
        t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    android.graphics.drawable.GradientDrawable shape(int color,int radius){
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    Button button(String label,boolean primary,Runnable action){
        Button b=new Button(this);
        b.setText(label);b.setTextSize(14);b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium",0));
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),0,dp(6),0);
        b.setStateListAnimator(null);b.setTextColor(primary?Color.WHITE:ink);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x24009988),shape(primary?teal:Color.WHITE,16),null));
        b.setOnClickListener(v->{if(!busy)action.run();});
        return b;
    }
    LinearLayout line(LinearLayout parent){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l,-1,-2);return l;
    }
    void cell(LinearLayout l,View v,int height,float weight){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),weight);
        p.setMargins(dp(3),dp(4),dp(3),dp(4));l.addView(v,p);
    }
    LinearLayout column(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    void camera(){
        try{
            new File(getCacheDir(),"photo.jpg").delete();
            startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(MediaStore.EXTRA_OUTPUT,Capture.URI)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),1);
        }catch(Exception e){toast("Kamera tidak tersedia");}
    }
    void scan(){
        GmsDocumentScannerOptions options=new GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true).setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL).build();
        busy=true;status.setText("Menyiapkan pemindai…");
        GmsDocumentScanning.getClient(options).getStartScanIntent(this)
          .addOnSuccessListener(this,sender->{
              busy=false;label();
              try{startIntentSenderForResult(sender,5,null,0,0,0);}
              catch(Exception e){camera();}
          }).addOnFailureListener(this,e->{busy=false;label();toast("Modul belum siap. Membuka kamera biasa.");camera();});
    }
    void pick(){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/jpeg","image/png"})
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),2);
    }
    void remove(){
        new AlertDialog.Builder(this).setMessage("Hapus halaman ini?")
          .setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,i)->{
            pages.remove(index).delete();index=Math.max(0,Math.min(index,pages.size()-1));show();
          }).show();
    }
    void options(){
        new AlertDialog.Builder(this).setTitle("Dokumen").setItems(new String[]{"Kamera biasa","Hapus halaman aktif","Dokumen baru"},(d,i)->{
            if(i==0)camera();
            if(i==1)remove();
            if(i==2)new AlertDialog.Builder(this).setMessage("Tutup semua halaman? Perubahan yang belum diekspor akan hilang.")
                .setNegativeButton("Batal",null).setPositiveButton("Tutup",(a,b)->{
                    for(File f:pages)f.delete();pages.clear();index=0;show();
                }).show();
        }).show();
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(mist);
        getWindow().setNavigationBarColor(mist);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root=column();root.setBackgroundColor(mist);
        root.setOnApplyWindowInsetsListener((v,w)->{
            v.setPadding(dp(13)+w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop()+dp(8),dp(13)+w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom()+dp(10));return w;
        });
        setContentView(root);
        LinearLayout top=line(root);
        TextView brand=text("scndoc",29,ink);brand.setTypeface(Typeface.DEFAULT_BOLD);brand.setLetterSpacing(-0.045f);
        cell(top,brand,48,2);
        cell(top,button("Folder",false,this::folders),44,1);
        Button more=button("•••",false,this::options);more.setContentDescription("Opsi dokumen");
        cell(top,more,44,.6f);
        status=text("",13,teal);status.setGravity(Gravity.CENTER);root.addView(status,-1,dp(32));
        stage=new FrameLayout(this);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        home=column();home.setGravity(Gravity.CENTER);home.setBackground(shape(ink,26));
        stage.addView(home,-1,-1);
        ImageView art=new ImageView(this);art.setImageResource(R.drawable.scan);
        home.addView(art,dp(150),dp(144));
        TextView title=text("Pindai dokumen",25,Color.WHITE);title.setTypeface(Typeface.DEFAULT_BOLD);
        home.addView(title);
        TextView hint=text("Tepi kertas terdeteksi otomatis",14,0xffb6d2d4);
        home.addView(hint,-2,dp(38));
        preview=new ImageView(this);preview.setPadding(dp(6),dp(6),dp(6),dp(6));
        preview.setContentDescription("Pratinjau halaman");stage.addView(preview,-1,-1);
        editor=column();root.addView(editor,-1,-2);
        LinearLayout nav=line(editor);
        cell(nav,backPage=button("‹",false,()->{if(index>0){index--;show();}}),44,.65f);
        backPage.setContentDescription("Halaman sebelumnya");
        cell(nav,button("Potong",false,()->annotate(true)),44,1);
        cell(nav,button("Putar",false,()->edit("rotation",90)),44,1);
        cell(nav,button("Efek",false,()->new AlertDialog.Builder(this).setTitle("Efek halaman")
            .setSingleChoiceItems(filters,value(current(),"filter"),(d,i)->{d.dismiss();edit("filter",i);}).show()),44,1);
        cell(nav,nextPage=button("›",false,()->{if(index+1<pages.size()){index++;show();}}),44,.65f);
        nextPage.setContentDescription("Halaman berikutnya");
        LinearLayout tools=line(editor);
        cell(tools,button("Salin teks",false,this::ocr),46,1);
        cell(tools,button("Tanda tangan",false,()->annotate(false)),46,1.3f);
        cell(tools,button("Ekspor",true,this::exportMenu),46,1);
        LinearLayout actions=line(root);
        cell(actions,button("＋  Pindai",true,this::scan),54,1);
        cell(actions,button("Impor berkas",false,this::pick),54,1);
        if(state!=null){
            paper=state.getInt("paper");kb=state.getInt("kb");
            for(String name:state.getStringArrayList("files")){
                File f=new File(getCacheDir(),name);if(f.exists())pages.add(f);
            }
            index=Math.max(0,Math.min(state.getInt("index"),pages.size()-1));
        }
        show();
    }
    final String[] filters={"Asli","Abu-abu","Fotokopi","Kontras","Bersih"};
    void label(){
        boolean empty=pages.isEmpty();
        home.setVisibility(empty?View.VISIBLE:View.GONE);
        preview.setVisibility(empty?View.GONE:View.VISIBLE);
        editor.setVisibility(empty?View.GONE:View.VISIBLE);
        backPage.setAlpha(index==0?.35f:1f);nextPage.setAlpha(index+1>=pages.size()?.35f:1f);
        status.setText(empty?"PDF   /   JPG   /   PNG":"Halaman "+(index+1)+" dari "+pages.size()+"     •     "+filters[value(current(),"filter")]);
    }
    void annotate(boolean crop){
        if(shown==null)return;
        Markup m=new Markup(this,shown,crop);
        Dialog d=new Dialog(this,android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=column();body.setFitsSystemWindows(true);
        TextView guide=text(crop?"Geser empat sudut kertas":"Tulis langsung di area tanda tangan",16,ink);
        guide.setGravity(Gravity.CENTER);body.addView(guide,-1,dp(54));
        body.addView(m,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=line(body);
        cell(bar,button("Batal",false,d::dismiss),52,1);
        if(crop)cell(bar,button("Auto",false,m::detect),52,1);
        cell(bar,button("Ulang",false,m::reset),52,1);
        cell(bar,button("Terapkan",true,()->{
            if(crop&&!Paper.valid(m.corners)){toast("Periksa posisi sudut");return;}
            if(!crop&&m.strokes.isEmpty()){toast("Tulis tanda tangan dulu");return;}
            d.dismiss();busy=true;
            worker.execute(()->{
                ArrayList<File> output=new ArrayList<>();
                try{
                    append(m.apply(),output);
                    runOnUiThread(()->{
                        pages.set(index,output.get(0));show();
                    });
                }catch(Exception e){runOnUiThread(()->{busy=false;toast("Gagal menerapkan perubahan");});}
            });
        }),52,1.4f);
        d.setContentView(body);d.show();
        if(crop)m.detect();
    }
    void ocr(){
        if(shown==null)return;
        busy=true;status.setText("Membaca teks…");
        TextRecognizer client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        client.process(InputImage.fromBitmap(shown,0)).addOnCompleteListener(task->{
            client.close();busy=false;label();
            if(isDestroyed()||isFinishing())return;
            if(!task.isSuccessful()||task.getResult().getText().trim().isEmpty()){toast("Teks belum terbaca");return;}
            EditText result=new EditText(this);result.setText(task.getResult().getText());result.setMaxLines(14);
            new AlertDialog.Builder(this).setTitle("Hasil OCR").setView(result)
                .setPositiveButton("Salin",(d,i)->{
                    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("scndoc",result.getText().toString()));
                    toast("Teks disalin");
                }).setNegativeButton("Tutup",null).show();
        });
    }
    File archive;
    void folders(){
        File base=new File(getFilesDir(),"Dokumen");base.mkdirs();
        File[] dirs=base.listFiles(File::isDirectory);
        if(dirs==null)return;
        Arrays.sort(dirs);
        String[] names=new String[dirs.length+1];names[0]="＋  Folder baru";
        for(int j=0;j<dirs.length;j++)names[j+1]=dirs[j].getName();
        new AlertDialog.Builder(this).setTitle("Folder di perangkat").setItems(names,(d,i)->{
            if(i>0){openFolder(dirs[i-1]);return;}
            EditText input=new EditText(this);input.setHint("Nama folder");input.setSingleLine();
            new AlertDialog.Builder(this).setTitle("Folder baru").setView(input).setPositiveButton("Buat",(a,b)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()||name.contains("/")||name.startsWith(".")){toast("Nama folder tidak valid");return;}
                File dir=new File(base,name);
                if(dir.mkdir()||dir.isDirectory())openFolder(dir);else toast("Gagal membuat folder");
            }).show();
        }).show();
    }
    void openFolder(File dir){
        File[] docs=dir.listFiles(f->f.getName().endsWith(".pdf"));
        if(docs==null)return;
        Arrays.sort(docs,Collections.reverseOrder());
        ArrayList<String> items=new ArrayList<>();
        int offset=pages.isEmpty()?0:1;
        if(offset==1)items.add("Simpan salinan PDF di sini");
        for(File doc:docs)items.add(doc.getName());
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(dir.getName());
        if(items.isEmpty())dialog.setMessage("Belum ada dokumen");
        else dialog.setItems(items.toArray(new String[0]),(d,i)->{
            if(i<offset){archive=dir;exportMenu();return;}
            File doc=docs[i-offset];
            new AlertDialog.Builder(this).setTitle(doc.getName()).setItems(new String[]{"Tambahkan ke editor","Hapus PDF"},(a,b)->{
                if(b==0)onActivityResult(2,RESULT_OK,new Intent().setData(Uri.fromFile(doc)));
                else new AlertDialog.Builder(this).setMessage("Hapus PDF dari folder ini?")
                    .setPositiveButton("Hapus",(x,y)->toast(doc.delete()?"PDF dihapus":"Gagal menghapus")).setNegativeButton("Batal",null).show();
            }).show();
        });
        dialog.setNegativeButton("Kembali",(d,i)->folders()).show();
    }
    void exportMenu(){
        File dir=archive;archive=null;
        LinearLayout form=column();form.setPadding(dp(22),dp(8),dp(22),0);
        Spinner format=new Spinner(this);
        format.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
            dir==null?new String[]{"PDF • Semua halaman","JPG • Halaman ini"}:new String[]{"PDF • Semua halaman"}));
        form.addView(format,-1,dp(52));
        Spinner size=new Spinner(this);
        size.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Rasio asli","A4 · 210 × 297 mm","F4 · 210 × 330 mm"}));
        size.setSelection(paper);form.addView(size,-1,dp(52));
        format.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> a,View v,int i,long id){size.setEnabled(i==0);}
            public void onNothingSelected(AdapterView<?> a){}
        });
        EditText target=new EditText(this);target.setHint("Target KB (opsional)");
        target.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if(kb>0)target.setText(String.valueOf(kb));form.addView(target);
        form.addView(text("Kosongkan untuk kualitas penuh. Ukuran kecil dapat mengurangi ketajaman teks.",13,ink));
        new AlertDialog.Builder(this).setTitle("Ekspor dokumen").setView(form).setNegativeButton("Batal",null)
            .setPositiveButton("Simpan",(d,i)->{
                paper=size.getSelectedItemPosition();
                try{kb=target.length()==0?0:Integer.parseInt(target.getText().toString());}
                catch(Exception e){toast("Target KB tidak valid");return;}
                if(dir==null)save(format.getSelectedItemPosition()==0?3:4);
                else onActivityResult(3,RESULT_OK,new Intent().setData(Uri.fromFile(new File(dir,"scndoc-"+System.currentTimeMillis()+".pdf"))));
            }).show();
    }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putInt("paper",paper);out.putInt("kb",kb);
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
    void show(){
        label();
        File f=current();
        if(f==null){shown=null;preview.setImageDrawable(null);return;}
        busy=true;
        worker.execute(()->{
            Bitmap b=render(f);
            runOnUiThread(()->{shown=b;preview.setImageBitmap(b);busy=false;if(b==null)toast("Halaman tidak tersedia");});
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
            int[] color=mode==4?pixels.clone():null;
            for(int i=0;i<pixels.length;i++){
                int c=pixels[i],gray=(77*Color.red(c)+150*Color.green(c)+29*Color.blue(c))>>8;
                pixels[i]=gray;
            }
            int r=Math.max(1,Math.min(w,h)/45);
            int[] result=new int[w*h];
            for(int y=0;y<h;y++){
                if(mode==2||mode==4)for(int x=0;x<w;x++){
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
                    if(mode==2||mode==4){
                        int count=(Math.min(h,y+r+1)-Math.max(0,y-r))*(Math.min(w,x+r+1)-Math.max(0,x-r));
                        if(mode==4){
                            int c=color[y*w+x];
                            float gain=Math.min(2.1f,260f/Math.max(1,sum/count));
                            result[y*w+x]=Color.rgb(Math.min(255,(int)(Color.red(c)*gain)),Math.min(255,(int)(Color.green(c)*gain)),Math.min(255,(int)(Color.blue(c)*gain)));
                            continue;
                        }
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
        if(("file".equals(uri.getScheme())&&uri.getPath().endsWith(".pdf"))||"application/pdf".equals(getContentResolver().getType(uri))){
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
    Bitmap scaled(File f,float factor)throws IOException{
        Bitmap b=render(f);
        if(b==null)throw new IOException();
        if(factor>=1)return b;
        Bitmap small=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*factor)),Math.max(1,Math.round(b.getHeight()*factor)),true);
        if(b!=small)b.recycle();return small;
    }
    void writeDocument(OutputStream out,boolean pdf,float factor,int quality)throws IOException{
        if(!pdf){
            Bitmap b=scaled(current(),factor);
            if(!b.compress(Bitmap.CompressFormat.JPEG,quality,out))throw new IOException();
            b.recycle();return;
        }
        PdfDocument doc=new PdfDocument();
        try{
            int i=0;
            for(File file:pages){
                Bitmap b=scaled(file,factor);
                int[] size=Paper.size(paper,b.getWidth(),b.getHeight());
                int w=size[0],h=size[1];
                PdfDocument.Page p=doc.startPage(new PdfDocument.PageInfo.Builder(w,h,++i).create());
                float ratio=Math.min((float)w/b.getWidth(),(float)h/b.getHeight());
                float x=(w-b.getWidth()*ratio)/2,y=(h-b.getHeight()*ratio)/2;
                p.getCanvas().drawColor(Color.WHITE);
                p.getCanvas().drawBitmap(b,null,new RectF(x,y,w-x,h-y),new Paint(Paint.FILTER_BITMAP_FLAG));
                doc.finishPage(p);b.recycle();
            }
            doc.writeTo(out);
        }finally{doc.close();}
    }
    String export(Uri uri,boolean pdf)throws IOException{
        File tmp=File.createTempFile("export",".tmp",getCacheDir());
        try{
            float factor=1;
            long target=kb*1024L;
            for(int trial=0;trial<6;trial++){
                try(OutputStream out=new FileOutputStream(tmp)){writeDocument(out,pdf,factor,95-trial*10);}
                if(target==0||tmp.length()<=target||factor<=.24f)break;
                factor=Math.max(.24f,factor*(float)Math.sqrt((double)target/tmp.length())*.92f);
            }
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt");InputStream in=new FileInputStream(tmp)){
                if(out==null)throw new IOException();
                byte[] buffer=new byte[32768];int n;
                while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            return "Tersimpan · "+((tmp.length()+1023)/1024)+" KB"+(target>0&&tmp.length()>target?" (melebihi target)":"");
        }finally{tmp.delete();}
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||code<1||code>5)return;
        busy=true;status.setText((code<3||code==5)?"Menambahkan halaman…":"Menyimpan…");
        worker.execute(()->{
            ArrayList<File> added=new ArrayList<>();
            try{
                String message;
                if(code==5){
                    GmsDocumentScanningResult scan=GmsDocumentScanningResult.fromActivityResultIntent(data);
                    if(scan==null||scan.getPages()==null)throw new IOException();
                    for(GmsDocumentScanningResult.Page page:scan.getPages())read(page.getImageUri(),added);
                }else if(code==1)read(Capture.URI,added);
                else if(code==2){
                    ClipData clip=data.getClipData();
                    if(clip==null)read(data.getData(),added);
                    else for(int i=0;i<clip.getItemCount();i++)read(clip.getItemAt(i).getUri(),added);
                } 
                message=(code==3||code==4)?export(data.getData(),code==3):"";
                runOnUiThread(()->{
                    busy=false;
                    if((code<3||code==5)){index=pages.size();pages.addAll(added);if(added.isEmpty())index=Math.max(0,index-1);show();}
                    else{label();toast(message);}
                });
            }catch(Exception e){
                for(File file:added)file.delete();
                runOnUiThread(()->{busy=false;label();toast((code<3||code==5)?"Gagal membaca berkas. Periksa format dan sandi PDF.":"Gagal menyimpan. Periksa ruang penyimpanan.");});
            }finally{if(code==1)new File(getCacheDir(),"photo.jpg").delete();}
        });
    }
    protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
