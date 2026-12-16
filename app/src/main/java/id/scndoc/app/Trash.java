package id.scndoc.app;

import java.io.File;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Trash {
    static final String PREFIX="trash/";
    final MainActivity a;
    Trash(MainActivity host){a=host;}

    static File unique(File dir,String name){
        File to=new File(dir,name);
        String base=name.substring(0,name.length()-4);
        for(int i=2;to.exists();i++)to=new File(dir,base+" ("+i+").pdf");
        return to;
    }
    File bin(){return new File(a.getFilesDir(),"Trash");}
    boolean movePdf(File file,boolean restore){
        File root=restore?new File(a.getFilesDir(),"Dokumen"):bin();
        File folder=new File(root,file.getParentFile().getName());
        if(!folder.isDirectory()&&!folder.mkdirs())return false;
        return file.renameTo(unique(folder,file.getName()));
    }
    void moveScan(ScanRecord item){
        a.history.edit().putString(PREFIX+item.id,item.encode()).remove(item.id).apply();
        a.scans.remove(item);a.displayFiles();a.recentFiles();
        a.toast(Lang.text(R.string.ui_moved_to_trash));
    }
    LinearLayout page;
    ListView list;
    final ArrayList<Entry> items=new ArrayList<>();
    int generation;

    void clearHistory(){
        SharedPreferences.Editor edit=a.history.edit();
        File root=a.scanDir();
        int count=0;
        for(Map.Entry<String,?> entry:a.history.getAll().entrySet()){
            String key=entry.getKey();
            if(key.startsWith(PREFIX)||!(entry.getValue() instanceof String))continue;
            String value=(String)entry.getValue();
            if(ScanRecord.decode(key,value,root)==null)continue;
            edit.putString(PREFIX+key,value).remove(key);
            count++;
        }
        edit.apply();
        a.scans.clear();a.displayFiles();a.recentFiles();
        a.toast(count+Lang.text(R.string.ui_documents_moved_to_trash));
    }

    static final class Entry {
        final ScanRecord scan;
        final File file;
        Entry(ScanRecord scan,File file){this.scan=scan;this.file=file;}
    }

    void show(){
        if(page!=null)return;
        a.search.clearFocus();
        a.getSystemService(android.view.inputmethod.InputMethodManager.class)
            .hideSoftInputFromWindow(a.search.getWindowToken(),0);
        a.topHome.setVisibility(View.GONE);
        a.actions.setVisibility(View.GONE);
        a.stage.setVisibility(View.GONE);
        page=a.column();
        a.root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout header=a.line(page);
        a.action(header,R.drawable.ic_prev,Lang.text(R.string.ui_back_193),this::close);
        TextView title=a.text(Lang.text(R.string.ui_trash),23,a.ink);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title,-1,a.dp(60));
        list=new ListView(a);list.setDivider(null);list.setSelector(android.R.color.transparent);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return items.size();}
            public Object getItem(int i){return items.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                Row row=recycled==null?new Row():(Row)recycled;
                row.bind(items.get(i));return row;
            }
        });
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        TextView empty=a.text(Lang.text(R.string.ui_trash_is_empty),16,a.secondary);
        empty.setGravity(Gravity.CENTER);
        page.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        list.setEmptyView(empty);
        a.animateIn(page,18);
        refresh();
    }

    void close(){
        if(page==null)return;
        generation++;
        a.root.removeView(page);page=null;list=null;items.clear();
        a.stage.setVisibility(View.VISIBLE);
        a.label();
    }

    void refresh(){
        if(page==null)return;
        int request=++generation;
        a.worker.execute(()->{
            ArrayList<Entry> result=new ArrayList<>();
            for(Map.Entry<String,?> e:a.history.getAll().entrySet()){
                String key=e.getKey();
                if(!key.startsWith(PREFIX))continue;
                ScanRecord scan=ScanRecord.decode(key.substring(PREFIX.length()),(String)e.getValue(),a.scanDir());
                if(scan!=null)result.add(new Entry(scan,scan.pages.get(0)));
            }
            result.sort((x,y)->Long.compare(y.scan.time,x.scan.time));
            File[] dirs=bin().listFiles(File::isDirectory);
            if(dirs!=null)for(File dir:dirs){
                File[] files=dir.listFiles(f->f.isFile()&&f.getName().endsWith(".pdf"));
                if(files!=null)for(File file:files)result.add(new Entry(null,file));
            }
            a.runOnUiThread(()->{
                if(request!=generation||page==null||a.isDestroyed())return;
                items.clear();items.addAll(result);
                ((BaseAdapter)list.getAdapter()).notifyDataSetChanged();
            });
        });
    }

    final class Row extends LinearLayout {
        final ImageView picture;
        final TextView name,detail;
        final Button recover;
        final ImageView delete;
        Entry current;
        Row(){
            super(Trash.this.a);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(a.dp(4),a.dp(10),a.dp(4),a.dp(10));
            picture=new ImageView(a);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            picture.setBackground(a.shape(a.soft,10));picture.setClipToOutline(true);
            addView(picture,a.dp(92),a.dp(122));
            LinearLayout info=a.column();info.setPadding(a.dp(14),0,0,0);
            addView(info,new LinearLayout.LayoutParams(0,-2,1));
            name=a.text("",16,a.ink);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            detail=a.text("",13,a.secondary);
            info.addView(name,-1,-2);info.addView(detail,-1,-2);
            LinearLayout actions=a.line(info);
            recover=a.button(Lang.text(R.string.ui_restore),false,()->restore(current));
            recover.setTextColor(a.tint(a.teal));
            actions.addView(recover,new LinearLayout.LayoutParams(0,a.dp(48),1));
            delete=a.action(actions,R.drawable.ic_delete,Lang.text(R.string.ui_delete_forever),()->{
                Entry picked=current;
                new Panel(a,Lang.text(R.string.ui_delete_forever_370),R.drawable.ic_delete,Panel.RED,true)
                    .askDelete(()->erase(picked));
            });
            delete.setColorFilter(a.tint(Panel.RED));
        }
        void bind(Entry e){
            if(e==current)return;
            current=e;
            picture.setTag(null);picture.setImageDrawable(null);
            name.setText(e.scan!=null?a.scanTitle(e.scan):e.file.getName());
            picture.setContentDescription(Lang.text(R.string.ui_preview)+name.getText());
            if(e.scan!=null){
                detail.setText(e.scan.pages.size()+Lang.text(R.string.ui_pages_372));
                a.thumbnail(picture,e.file);
            }else{
                detail.setText("PDF · "+e.file.getParentFile().getName());
                picture.setTag(e);
                a.thumbs.execute(()->{
                    Bitmap b=renderPdf(e.file);
                    a.runOnUiThread(()->{
                        if(picture.getTag()!=e||page==null||a.isDestroyed())return;
                        if(b!=null)picture.setImageBitmap(b);
                        else detail.setText(Lang.text(R.string.ui_pdf_preview_unavailable));
                    });
                });
            }
        }
    }

    static Bitmap renderPdf(File file){
        try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
            PdfRenderer pdf=new PdfRenderer(fd);PdfRenderer.Page first=pdf.openPage(0)){
            float scale=360f/Math.max(first.getWidth(),first.getHeight());
            Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(first.getWidth()*scale)),
                Math.max(1,Math.round(first.getHeight()*scale)),Bitmap.Config.ARGB_8888);
            b.eraseColor(Color.WHITE);first.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return b;
        }catch(Exception ex){return null;}
    }
    void restore(Entry e){
        if(!items.contains(e))return;
        if(e.scan==null){
            if(!movePdf(e.file,true)){a.toast(Lang.text(R.string.ui_could_not_restore_pdf));return;}
        }else{
            ScanRecord scan=e.scan;
            for(File file:scan.pages)if(!file.isFile()){a.toast(Lang.text(R.string.ui_page_unavailable));return;}
            if(a.history.contains(scan.id))return;
            a.history.edit().remove(PREFIX+scan.id).putString(scan.id,scan.encode()).apply();
        }
        removed(e);a.toast(Lang.text(R.string.ui_document_restored));
    }
    void erase(Entry e){
        if(!items.contains(e))return;
        if(e.scan!=null){
            a.history.edit().remove(PREFIX+e.scan.id).apply();
            a.forgetPages(e.scan.pages);
        }else if(!e.file.delete()){a.toast(Lang.text(R.string.ui_could_not_delete_pdf));return;}
        removed(e);a.toast(Lang.text(R.string.ui_document_deleted));
    }
    void removed(Entry e){
        items.remove(e);
        ((BaseAdapter)list.getAdapter()).notifyDataSetChanged();
    }
}
