package id.scndoc.app;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission;
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy;

final class PdfTools {
    final MainActivity a;
    File pending;
    PdfTools(MainActivity host){a=host;}
    static final int ORDER=7, EXPORT=8, SPLIT=9, MERGE=10;
    void afterPick(int tool){
        if(tool==ORDER)order();
        else if(tool==MERGE&&a.pages.size()<2)a.toast("Pilih Tambah untuk memasukkan berkas berikutnya.");
        else options(tool==SPLIT?1:0);
    }
    void choose(int tool){
        if(a.pages.isEmpty())a.pick(tool);
        else if(tool==MERGE)a.pick();
        else afterPick(tool);
    }
    void menu(){
        Panel p=new Panel(a,"PDF Toolbox",R.drawable.ic_toolbox,0xff5437a5,false);
        if(a.pages.isEmpty())p.note("Pilih alat, lalu buka PDF atau gambar. Untuk menggabungkan, pilih beberapa berkas sekaligus.");
        p.row("Gabungkan berkas",R.drawable.ic_add,a.teal,()->choose(MERGE));
        p.row("Urutkan halaman",R.drawable.ic_grid,a.teal,()->choose(ORDER));
        p.row("Ambil halaman tertentu",R.drawable.ic_doc,Panel.GREEN,()->choose(EXPORT));
        p.row("Pisahkan menjadi beberapa PDF",R.drawable.ic_convert,Panel.GREEN,()->choose(SPLIT));
        p.row("Kompres dan kunci PDF",R.drawable.ic_effects,Panel.GREEN,()->choose(EXPORT));
        p.row("Nomor halaman dan watermark",R.drawable.ic_pen,Panel.GREEN,()->choose(EXPORT));
        p.note("Ekspor memakai gambar halaman. Teks PDF asli tidak dapat dicari setelah ekspor.");
        p.show();
    }
    void order(){
        if(a.pages.size()<2){a.toast("Tambahkan satu halaman lagi");return;}
        Panel p=new Panel(a,"Urutkan halaman",R.drawable.ic_grid,a.teal,false);
        p.note("Tahan dan geser halaman, atau gunakan panah.");
        ArrayList<File> draft=new ArrayList<>(a.pages);
        LinearLayout list=a.column();p.content.addView(list,-1,-2);
        class Sorter {
            void move(int from,int to){
                if(from==to||to<0||to>=draft.size())return;
                draft.add(to,draft.remove(from));draw();
            }
            void draw(){
                list.removeAllViews();
                for(int i=0;i<draft.size();i++){
                    int pos=i;
                    File page=draft.get(i);
                    LinearLayout row=a.line(list);
                    row.setPadding(a.dp(5),a.dp(6),a.dp(5),a.dp(6));
                    ImageView preview=a.icon(R.drawable.ic_doc,a.teal);
                    preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    row.addView(preview,a.dp(44),a.dp(54));a.thumbnail(preview,page);
                    TextView label=a.text("   "+(pos+1)+"   ·   Asal "+(a.pages.indexOf(page)+1),14,a.ink);
                    row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                    a.action(row,R.drawable.ic_prev,"Naik",()->move(pos,pos-1)).setRotation(90);
                    a.action(row,R.drawable.ic_next,"Turun",()->move(pos,pos+1)).setRotation(90);
                    row.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("page",""),new View.DragShadowBuilder(v),page,0));
                    row.setOnDragListener((v,event)->{
                        if(!(event.getLocalState() instanceof File)||!draft.contains(event.getLocalState()))return false;
                        switch(event.getAction()){
                            case DragEvent.ACTION_DRAG_ENTERED:v.setBackground(a.shape(0xffe1eeff,12));break;
                            case DragEvent.ACTION_DRAG_EXITED:
                            case DragEvent.ACTION_DRAG_ENDED:v.setBackground(null);break;
                            case DragEvent.ACTION_DROP:move(draft.indexOf(event.getLocalState()),pos);break;
                        }
                        return true;
                    });
                }
            }
        }
        new Sorter().draw();
        p.action("Terapkan",true,()->{
            p.close();
            if(draft.equals(a.pages))return;
            File selected=a.current();a.checkpoint();a.pages.clear();a.pages.addAll(draft);
            a.index=draft.indexOf(selected);a.show();
        });
        p.show();
    }
    void options(int initial){
        Panel p=new Panel(a,"Ekspor PDF",R.drawable.ic_convert,Panel.GREEN,false);
        Panel.Choice mode=p.choose("Hasil",new String[]{"Satu PDF","Pisah ke ZIP"},initial);
        p.title("Halaman");
        EditText range=p.input("Semua atau 1-3, 5",false);
        p.note("Tersedia "+a.pages.size()+" halaman. Mode pisah menghasilkan satu PDF per halaman.");
        Panel.Choice paper=p.choose("Kertas",new String[]{"Asli","A4","F4"},a.paper);
        Panel.Choice numbers=p.choose("Nomor halaman",new String[]{"Tanpa","Bawah"},0);
        p.title("Watermark");
        EditText mark=p.input("Teks opsional",false);
        mark.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        p.title("Kompresi");
        EditText kb=p.input("Target KB per PDF",false);
        kb.setInputType(InputType.TYPE_CLASS_NUMBER);
        p.title("Kunci PDF");
        EditText pass=p.input("Kata sandi opsional",false);
        pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setSaveEnabled(false);
        p.note("Kunci hanya berlaku untuk PDF yang diekspor. Salinan di riwayat tetap dapat dibuka.");
        TextView error=a.text("",14,Panel.RED);p.content.addView(error,-1,-2);
        p.action("Siapkan file",true,()->{
            ArrayList<File> files=new ArrayList<>();
            try{for(int i:PageRange.parse(range.getText().toString(),a.pages.size()))files.add(a.pages.get(i));}
            catch(IllegalArgumentException e){error.setText("Periksa nomor halaman, misalnya 1-3, 5.");return;}
            int limit;
            try{limit=kb.length()==0?0:Integer.parseInt(kb.getText().toString());}
            catch(NumberFormatException e){error.setText("Ukuran KB tidak valid.");return;}
            String password=pass.getText().toString();
            if(password.length()>0&&!password.matches("[ -~]{6,64}")){
                error.setText("Gunakan 6–64 karakter Latin, angka atau simbol biasa.");return;
            }
            String watermark=mark.getText().toString().trim();
            boolean split=mode.selected==1,numbered=numbers.selected==1;
            int sheet=paper.selected;
            pass.setText("");p.close();
            prepare(files,limit,password,watermark,split,numbered,sheet);
        });
        p.show();
    }
    private void protect(File source,File dest,String password)throws IOException{
        PDFBoxResourceLoader.init(a.getApplicationContext());
        try(PDDocument doc=PDDocument.load(source)){
            StandardProtectionPolicy policy=new StandardProtectionPolicy(UUID.randomUUID().toString(),password,new AccessPermission());
            policy.setEncryptionKeyLength(256);policy.setPreferAES(true);
            doc.protect(policy);doc.save(dest);
        }
    }
    private static void copy(File input,OutputStream out)throws IOException{
        if(out==null)throw new IOException();
        try(InputStream stream=new FileInputStream(input)){
            byte[] buffer=new byte[65536];int n;
            while((n=stream.read(buffer))!=-1)out.write(buffer,0,n);
        }
    }
    private void prepare(ArrayList<File> files,int kb,String password,String mark,boolean split,boolean numbers,int paper){
        a.busy=true;a.status.setVisibility(View.VISIBLE);a.status.setText("Menyiapkan dokumen…");
        a.worker.execute(()->{
            File result=null,temp=null,locked=null;
            try{
                result=File.createTempFile("toolbox",split?".zip":".pdf",a.getCacheDir());
                temp=File.createTempFile("pages",".pdf",a.getCacheDir());
                locked=File.createTempFile("locked",".pdf",a.getCacheDir());
                boolean over=false;
                try(ZipOutputStream zip=split?new ZipOutputStream(new FileOutputStream(result)):null){
                    for(int i=0;i<(split?files.size():1);i++){
                        List<File> group=split?Collections.singletonList(files.get(i)):files;
                        float factor=1;
                        for(int trial=0;trial<6;trial++){
                            try(OutputStream out=new FileOutputStream(temp)){
                                a.writePdf(out,factor,group,paper,mark,numbers,split?i:0);
                            }
                            if(kb==0||temp.length()<=kb*1024L||factor<=.24f)break;
                            factor=Math.max(.24f,factor*(float)Math.sqrt(kb*1024d/temp.length())*.92f);
                        }
                        File src=temp;
                        if(!password.isEmpty()){protect(temp,locked,password);src=locked;}
                        if(kb>0&&src.length()>kb*1024L)over=true;
                        if(split){
                            zip.putNextEntry(new ZipEntry(String.format(Locale.ROOT,"halaman-%03d.pdf",i+1)));
                            copy(src,zip);zip.closeEntry();
                        }else try(OutputStream out=new FileOutputStream(result)){copy(src,out);}
                    }
                }
                final File complete=result;
                final boolean exceeded=over;
                a.runOnUiThread(()->{
                    boolean back=a.returnRequested;
                    a.finishWork();a.label();
                    if(back||a.isDestroyed()){complete.delete();return;}
                    Panel p=new Panel(a,split?"ZIP siap":"PDF siap",R.drawable.ic_doc,Panel.GREEN,true);
                    p.note(files.size()+" halaman   ·   "+((complete.length()+1023)/1024)+" KB"+(exceeded?"\nTarget ukuran terlampaui.":""));
                    p.dialog.setOnDismissListener(d->{if(pending!=complete)complete.delete();});
                    p.action("Batal",false,p::close);
                    p.action("Simpan",true,()->{
                        pending=complete;p.close();
                        a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType(split?"application/zip":"application/pdf")
                            .putExtra(Intent.EXTRA_TITLE,"scndoc-"+System.currentTimeMillis()+(split?".zip":".pdf")),810);
                    });p.show();
                });
            }catch(Exception e){
                if(result!=null)result.delete();
                a.runOnUiThread(()->{a.finishWork();a.label();a.toast("Gagal menyiapkan PDF. Periksa ukuran dokumen.");});
            }finally{if(temp!=null)temp.delete();if(locked!=null)locked.delete();}
        });
    }
    void deliver(int result,Intent data){
        File file=pending;pending=null;
        if(file==null){a.toast("Siapkan ulang dokumen");return;}
        if(result!=Activity.RESULT_OK||data==null){file.delete();return;}
        a.busy=true;
        a.worker.execute(()->{
            boolean ok=false;
            try(OutputStream out=a.getContentResolver().openOutputStream(data.getData(),"wt")){
                copy(file,out);out.flush();ok=true;
            }catch(Exception ignored){ok=false;}finally{file.delete();}
            String message=ok?"Dokumen tersimpan":"Gagal menyimpan dokumen";
            a.runOnUiThread(()->{a.finishWork();a.toast(message);});
        });
    }
}
