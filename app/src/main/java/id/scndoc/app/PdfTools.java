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
        else if(tool==MERGE&&a.pages.size()<2)a.toast(Lang.text(R.string.ui_tap_add_to_include_another_file));
        else options(tool==SPLIT?1:0);
    }
    void choose(int tool){
        if(a.pages.isEmpty())a.pick(tool);
        else if(tool==MERGE)a.pick();
        else afterPick(tool);
    }
    void menu(){
        Panel p=new Panel(a,"PDF Toolbox",R.drawable.ic_toolbox,0xff5437a5,false);
        p.row(Lang.text(R.string.ui_merge_files),R.drawable.ic_add,a.teal,()->choose(MERGE));
        p.row(Lang.text(R.string.ui_reorder_pages),R.drawable.ic_grid,a.teal,()->choose(ORDER));
        p.row(Lang.text(R.string.ui_split_pdf),R.drawable.ic_convert,Panel.GREEN,()->choose(SPLIT));
        p.row(Lang.text(R.string.ui_export_pdf),R.drawable.ic_doc,Panel.GREEN,()->choose(EXPORT));
        p.show();
    }
    void order(){
        if(a.pages.size()<2){a.toast(Lang.text(R.string.ui_add_another_page));return;}
        Panel p=new Panel(a,Lang.text(R.string.ui_reorder_pages),R.drawable.ic_grid,a.teal,false);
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
                    TextView label=a.text("   "+(pos+1)+Lang.text(R.string.ui_original_248)+(a.pages.indexOf(page)+1),14,a.ink);
                    row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                    a.action(row,R.drawable.ic_prev,Lang.text(R.string.ui_up),()->move(pos,pos-1)).setRotation(90);
                    a.action(row,R.drawable.ic_next,Lang.text(R.string.ui_down),()->move(pos,pos+1)).setRotation(90);
                    row.setOnLongClickListener(v->v.startDragAndDrop(ClipData.newPlainText("page",""),new View.DragShadowBuilder(v),page,0));
                    row.setOnDragListener((v,event)->{
                        if(!(event.getLocalState() instanceof File)||!draft.contains(event.getLocalState()))return false;
                        switch(event.getAction()){
                            case DragEvent.ACTION_DRAG_ENTERED:v.setBackground(a.shape(a.soft,12));break;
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
        p.action(Lang.text(R.string.ui_apply),true,()->{
            p.close();
            if(draft.equals(a.pages))return;
            File selected=a.current();a.checkpoint();a.pages.clear();a.pages.addAll(draft);
            a.index=draft.indexOf(selected);a.show();
        });
        p.show();
    }
    void options(int initial){
        Panel p=new Panel(a,Lang.text(R.string.ui_export_pdf),R.drawable.ic_convert,Panel.GREEN,false);
        Panel.Choice mode=p.choose(Lang.text(R.string.ui_output),new String[]{Lang.text(R.string.ui_single_pdf),Lang.text(R.string.ui_split_to_zip)},initial);
        p.title(Lang.text(R.string.ui_pages)+a.pages.size()+")");
        EditText range=p.input(Lang.text(R.string.ui_all_or_1_3_5),false);
        Panel.Choice paper=p.choose(Lang.text(R.string.ui_paper),new String[]{Lang.text(R.string.ui_original),"A4","F4"},a.paper);
        Panel.Choice numbers=p.choose(Lang.text(R.string.ui_page_numbers),new String[]{Lang.text(R.string.ui_none),Lang.text(R.string.ui_bottom)},0);
        p.title("Watermark");
        EditText mark=p.input(Lang.text(R.string.ui_optional_text),false);
        mark.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(60)});
        p.title(Lang.text(R.string.ui_compression));
        EditText kb=p.input(Lang.text(R.string.ui_target_kb_per_pdf),false);
        kb.setInputType(InputType.TYPE_CLASS_NUMBER);
        p.title(Lang.text(R.string.ui_lock_pdf));
        EditText pass=p.input(Lang.text(R.string.ui_optional_password),false);
        pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setSaveEnabled(false);
        p.note(Lang.text(R.string.ui_the_password_protects_the_exported_file_only));
        TextView error=a.text("",14,Panel.RED);p.content.addView(error,-1,-2);
        p.note(Lang.text(R.string.ui_the_original_pdf_text_will_no_longer_be_sear));
        p.action(Lang.text(R.string.ui_prepare_file),true,()->{
            ArrayList<File> files=new ArrayList<>();
            try{for(int i:PageRange.parse(range.getText().toString(),a.pages.size()))files.add(a.pages.get(i));}
            catch(IllegalArgumentException e){error.setText(Lang.text(R.string.ui_check_page_numbers_example_1_3_5));return;}
            int limit;
            try{limit=kb.length()==0?0:Integer.parseInt(kb.getText().toString());}
            catch(NumberFormatException e){error.setText(Lang.text(R.string.ui_invalid_size_in_kb));return;}
            String password=pass.getText().toString();
            if(password.length()>0&&!password.matches("[ -~]{6,64}")){
                error.setText(Lang.text(R.string.ui_use_6_64_latin_letters_digits_or_common_symb));return;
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
        a.busy=true;a.status.setVisibility(View.VISIBLE);a.status.setText(Lang.text(R.string.ui_preparing_document));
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
                            zip.putNextEntry(new ZipEntry(String.format(Locale.ROOT,Lang.text(R.string.ui_page_03d_pdf),i+1)));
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
                    Panel p=new Panel(a,split?Lang.text(R.string.ui_zip_ready):Lang.text(R.string.ui_pdf_ready),R.drawable.ic_doc,Panel.GREEN,true);
                    p.note(files.size()+Lang.text(R.string.ui_pages_279)+((complete.length()+1023)/1024)+" KB"+(exceeded?Lang.text(R.string.ui_target_size_exceeded):""));
                    p.dialog.setOnDismissListener(d->{if(pending!=complete)complete.delete();});
                    p.action(Lang.text(R.string.ui_cancel),false,p::close);
                    p.action(Lang.text(R.string.ui_save),true,()->{
                        pending=complete;p.close();
                        a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType(split?"application/zip":"application/pdf")
                            .putExtra(Intent.EXTRA_TITLE,"scndoc-"+System.currentTimeMillis()+(split?".zip":".pdf")),810);
                    });p.show();
                });
            }catch(Exception e){
                if(result!=null)result.delete();
                a.runOnUiThread(()->{a.finishWork();a.label();a.toast(Lang.text(R.string.ui_could_not_prepare_pdf_check_the_document_siz));});
            }finally{if(temp!=null)temp.delete();if(locked!=null)locked.delete();}
        });
    }
    void deliver(int result,Intent data){
        File file=pending;pending=null;
        if(file==null){a.toast(Lang.text(R.string.ui_prepare_document_again));return;}
        if(result!=Activity.RESULT_OK||data==null){file.delete();return;}
        a.busy=true;
        a.worker.execute(()->{
            boolean ok=false;
            try(OutputStream out=a.getContentResolver().openOutputStream(data.getData(),"wt")){
                copy(file,out);out.flush();ok=true;
            }catch(Exception ignored){ok=false;}finally{file.delete();}
            String message=ok?Lang.text(R.string.ui_saved_documents):Lang.text(R.string.ui_could_not_save_document);
            a.runOnUiThread(()->{a.finishWork();a.toast(message);});
        });
    }
}
