package id.scndoc.app;

import java.io.File;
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
        a.toast("Dipindahkan ke Tempat Sampah");
    }
    void show(){
        Panel p=new Panel(a,"Tempat Sampah",R.drawable.ic_delete,a.teal,false);
        int count=0;
        ArrayList<ScanRecord> deleted=new ArrayList<>();
        for(Map.Entry<String,?> entry:a.history.getAll().entrySet()){
            String key=entry.getKey();
            if(!key.startsWith(PREFIX))continue;
            ScanRecord item=ScanRecord.decode(key.substring(PREFIX.length()),(String)entry.getValue(),a.scanDir());
            if(item!=null)deleted.add(item);
        }
        deleted.sort((x,y)->Long.compare(y.time,x.time));
        for(ScanRecord item:deleted){
            count++;
            String name=a.scanTitle(item)+" · "+item.pages.size()+" hal.";
            p.row(name,R.drawable.ic_scan,a.teal,()->options(name,()->{
                for(File file:item.pages)if(!file.isFile())return false;
                if(a.history.contains(item.id))return false;
                a.history.edit().remove(PREFIX+item.id).putString(item.id,item.encode()).apply();
                return true;
            },()->{
                a.history.edit().remove(PREFIX+item.id).apply();
                a.forgetPages(item.pages);
                return true;
            }));
        }
        File[] dirs=bin().listFiles(File::isDirectory);
        if(dirs!=null)for(File dir:dirs){
            File[] files=dir.listFiles(f->f.isFile()&&f.getName().endsWith(".pdf"));
            if(files==null)continue;
            for(File file:files){
                count++;
                String name=dir.getName()+" / "+file.getName();
                p.row(name,R.drawable.ic_doc,a.teal,()->options(name,()->movePdf(file,true),file::delete));
            }
        }
        if(count==0)p.note("Tempat Sampah kosong.");
        p.show();
    }
    interface Operation {boolean run();}
    void options(String name,Operation restore,Operation erase){
        Panel menu=new Panel(a,name,R.drawable.ic_doc,a.teal,false);
        menu.row("Pulihkan",R.drawable.ic_undo,a.teal,()->{
            a.toast(restore.run()?"Dokumen dipulihkan":"Gagal memulihkan dokumen");
            a.recentFiles();
        });
        menu.row("Hapus permanen",R.drawable.ic_delete,Panel.RED,()->
            new Panel(a,"Hapus permanen?",R.drawable.ic_delete,Panel.RED,true)
                .askDelete(()->{
                    a.toast(erase.run()?"Dokumen dihapus":"Gagal menghapus");show();
                }));
        menu.show();
    }
}
