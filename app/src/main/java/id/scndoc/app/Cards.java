package id.scndoc.app;

import android.graphics.*;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;

final class Cards {
    static final int REQUEST=11;
    final MainActivity a;
    final ArrayList<File> files;
    final boolean[] flip={false,false};

    Cards(MainActivity activity){
        a=activity;
        files=new ArrayList<>(a.pages);
    }

    void review(){
        if(files.isEmpty()||files.size()>2||a.busy)return;
        Panel p=new Panel(a,"Kartu di A4",R.drawable.ic_card,a.teal,false);
        LinearLayout list=a.column();
        p.content.addView(list,-1,-2);
        Runnable refresh=()->{
            list.removeAllViews();
            for(int i=0;i<files.size();i++){
                int side=i;
                LinearLayout row=a.line(list);
                ImageView image=new ImageView(a){
                    @Override public void setImageBitmap(Bitmap b){
                        super.setImageBitmap(b);
                        if(b!=null)setRotation((b.getHeight()>b.getWidth()?90:0)+(flip[side]?180:0));
                    }
                };
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(image,new LinearLayout.LayoutParams(0,a.dp(112),1));
                Runnable orient=()->{
                    if(image.getDrawable()==null)return;
                    boolean portrait=image.getDrawable().getIntrinsicHeight()>image.getDrawable().getIntrinsicWidth();
                    image.setRotation((portrait?90:0)+(flip[side]?180:0));
                };
                a.thumbnail(image,files.get(i));

                image.setContentDescription(i==0?"Sisi depan":"Sisi belakang");
                image.setPadding(a.dp(6),a.dp(6),a.dp(6),a.dp(6));
                row.addView(a.button("Putar",false,()->{flip[side]=!flip[side];orient.run();}),-2,a.dp(50));
            }
        };
        refresh.run();
        if(files.size()==2)p.action("Tukar sisi",false,()->{
            java.util.Collections.swap(files,0,1);
            boolean temp=flip[0];flip[0]=flip[1];flip[1]=temp;
            refresh.run();
        });
        else p.action("Tambah sisi",false,()->{p.close();a.scan(true);});
        p.action("Susun A4",true,()->{p.close();compose();});
        p.show();
    }

    private void compose(){
        a.busy=true;
        a.processing("Menyusun kartu…");
        a.worker.execute(()->{
            ArrayList<File> output=new ArrayList<>();
            try{
                int w=2480,h=3508;
                Bitmap sheet=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                sheet.eraseColor(Color.WHITE);
                Canvas c=new Canvas(sheet);
                for(int i=0;i<files.size();i++){
                    File f=files.get(i);
                    Bitmap page=a.render(f,a.value(f,"filter"),a.strength(f),false,0);
                    if(page==null)throw new IOException();
                    int x=page.getWidth(),y=page.getHeight();
                    boolean portrait=y>x;
                    int[] box=CardSheet.bounds(w,h,i,files.size(),Math.max(x,y),Math.min(x,y));
                    c.save();
                    c.translate((box[0]+box[2])/2f,(box[1]+box[3])/2f);
                    c.rotate((portrait?90:0)+(flip[i]?180:0));
                    float rw=(portrait?box[3]-box[1]:box[2]-box[0])/2f;
                    float rh=(portrait?box[2]-box[0]:box[3]-box[1])/2f;
                    c.drawBitmap(page,null,new RectF(-rw,-rh,rw,rh),new Paint(Paint.FILTER_BITMAP_FLAG));
                    c.restore();page.recycle();
                }
                a.append(sheet,output);
                a.runOnUiThread(()->{
                    if(a.isDestroyed())return;
                    a.checkpoint();a.pages.clear();a.pages.addAll(output);a.index=0;
                    a.paper=1;a.show();
                });
            }catch(Exception e){
                for(File file:output)file.delete();
                a.runOnUiThread(()->{a.finishWork();a.toast("Gagal menyusun kartu");});
            }
        });
    }
}
