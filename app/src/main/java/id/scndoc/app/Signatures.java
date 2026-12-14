package id.scndoc.app;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import java.util.*;
import java.io.*;

final class Signatures {
    final MainActivity a;
    Signatures(MainActivity host){a=host;}
    File library(){return a.getDir("signatures",Context.MODE_PRIVATE);}
    void menu(){
        if(a.shown==null)return;
        Panel p=new Panel(a,"Signature Studio",R.drawable.ic_pen,0xff5842a8,false);
        p.row("Buat tanda tangan",R.drawable.ic_pen,0xff5842a8,this::draw);
        p.row("Impor foto",R.drawable.ic_import_doc,a.teal,()->a.startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),811));
        p.row("Paraf langsung",R.drawable.ic_add,Panel.GREEN,()->a.annotate(false));
        File[] saved=library().listFiles(f->f.getName().endsWith(".png"));
        if(saved!=null&&saved.length>0){
            Arrays.sort(saved,Collections.reverseOrder());
            p.title("Koleksi di perangkat");
            for(File file:saved){
                LinearLayout row=a.line(p.content);
                ImageView image=new ImageView(a);
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=4;
                image.setImageBitmap(BitmapFactory.decodeFile(file.getPath(),options));
                image.setContentDescription("Gunakan tanda tangan");
                row.addView(image,new LinearLayout.LayoutParams(0,a.dp(74),1));
                a.clickable(image,()->{p.close();place(BitmapFactory.decodeFile(file.getPath()),false);},0xfff6f7fa,14);
                a.action(row,R.drawable.ic_delete,"Hapus tanda tangan",()->{
                    p.close();
                    new Panel(a,"Hapus tanda tangan?",R.drawable.ic_delete,Panel.RED,true)
                        .confirm("Dokumen yang sudah ditandatangani tetap sama.","Hapus",()->{
                            if(!file.delete())a.toast("Gagal menghapus");menu();
                        });
                });
            }
        }
        p.show();
    }
    void draw(){
        Panel p=new Panel(a,"Tanda tangan",R.drawable.ic_pen,a.teal,false);
        Path path=new Path();
        View pad=new View(a){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c){
                pen.setColor(0xff142d63);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(a.dp(3));c.drawPath(path,pen);
            }
            public boolean onTouchEvent(MotionEvent e){
                getParent().requestDisallowInterceptTouchEvent(true);
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN)path.moveTo(e.getX(),e.getY());
                else if(e.getActionMasked()==MotionEvent.ACTION_MOVE||e.getActionMasked()==MotionEvent.ACTION_UP)
                    path.lineTo(e.getX(),e.getY());
                invalidate();return true;
            }
        };
        pad.setBackground(a.shape(0xfff4f6fa,18));p.content.addView(pad,-1,a.dp(190));
        p.action("Ulang",false,()->{path.reset();pad.invalidate();});
        p.action("Lanjut",true,()->{
            if(path.isEmpty()){a.toast("Buat tanda tangan dulu");return;}
            Bitmap b=Bitmap.createBitmap(pad.getWidth(),pad.getHeight(),Bitmap.Config.ARGB_8888);
            pad.draw(new Canvas(b));Bitmap ink=cut(b);
            if(ink!=null){p.close();place(ink,true);}
        });p.show();
    }
    void imported(Intent data){
        if(data==null||a.shown==null)return;
        a.busy=true;
        a.worker.execute(()->{
            Bitmap ink=null;
            try{
                Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),data.getData()),(decoder,info,source)->{
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    float s=Math.min(1f,1500f/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,Math.round(w*s)),Math.max(1,Math.round(h*s)));
                });
                ink=cut(b);
            }catch(Exception ignored){}
            Bitmap image=ink;
            a.runOnUiThread(()->{
                a.finishWork();
                if(a.isDestroyed()||a.current()==null)return;
                if(image==null)a.toast("Gunakan tinta gelap dengan latar terang");
                else place(image,true);
            });
        });
    }
    static Bitmap cut(Bitmap b){
        int w=b.getWidth(),h=b.getHeight(),left=w,right=-1,top=h,bottom=-1;
        int[] pixels=new int[w*h];b.getPixels(pixels,0,w,0,0,w,h);
        for(int i=0;i<pixels.length;i++){
            int alpha=Ink.alpha(pixels[i]);
            pixels[i]=alpha<<24;
            if(alpha<30)continue;
            int x=i%w,y=i/w;
            left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);
        }
        if(right<=left||bottom<=top)return null;
        return Bitmap.createBitmap(pixels,top*w+left,w,right-left+1,bottom-top+1,Bitmap.Config.ARGB_8888);
    }
    final class Stamp extends View {
        final Bitmap page,ink;
        final RectF frame=new RectF();
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float x=.5f,y=.7f,zoom=.35f,rotation;
        int color=0xff163d98,alpha=255;
        Stamp(Bitmap b){super(a);ink=b;page=a.shown;setBackgroundColor(0xffeef1f5);}
        void sign(Canvas canvas,float w,float h){
            float rad=(float)Math.toRadians(rotation);
            float cw=Math.abs((float)Math.cos(rad)),sw=Math.abs((float)Math.sin(rad));
            float bw=cw*ink.getWidth()+sw*ink.getHeight(),bh=cw*ink.getHeight()+sw*ink.getWidth();
            float s=Math.min(zoom*w/ink.getWidth(),Math.min(w/bw,h/bh));
            float mx=bw*s/(2*w),my=bh*s/(2*h);
            x=Math.max(mx,Math.min(1-mx,x));y=Math.max(my,Math.min(1-my,y));
            pen.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));pen.setAlpha(alpha);
            canvas.save();canvas.translate(w*x,h*y);canvas.rotate(rotation);canvas.scale(s,s);
            canvas.drawBitmap(ink,null,new RectF(-ink.getWidth()/2f,-ink.getHeight()/2f,ink.getWidth()/2f,ink.getHeight()/2f),pen);
            canvas.restore();
        }
        protected void onDraw(Canvas canvas){
            float s=Math.min((float)getWidth()/page.getWidth(),(float)getHeight()/page.getHeight());
            if(s<=0)return;
            float w=page.getWidth()*s,h=page.getHeight()*s;
            frame.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            canvas.drawBitmap(page,null,frame,new Paint(Paint.FILTER_BITMAP_FLAG));
            canvas.translate(frame.left,frame.top);sign(canvas,w,h);
        }
        public boolean onTouchEvent(MotionEvent e){
            if(frame.isEmpty())return false;
            x=(e.getX()-frame.left)/frame.width();y=(e.getY()-frame.top)/frame.height();invalidate();return true;
        }
        Bitmap apply(){
            Bitmap out=page.copy(Bitmap.Config.ARGB_8888,true);
            sign(new Canvas(out),out.getWidth(),out.getHeight());return out;
        }
    }
    void slider(LinearLayout form,String label,int initial,int max,java.util.function.IntConsumer callback){
        LinearLayout row=a.line(form);
        row.addView(a.text(label,14,a.ink),a.dp(90),a.dp(43));
        SeekBar seek=new SeekBar(a);seek.setMax(max);seek.setProgress(initial);seek.setContentDescription(label);
        seek.setOnSeekBarChangeListener(new MainActivity.Slider(){
            public void onProgressChanged(SeekBar b,int n,boolean user){callback.accept(n);}
        });
        row.addView(seek,new LinearLayout.LayoutParams(0,a.dp(43),1));
    }
    void place(Bitmap ink,boolean fresh){
        if(ink==null||a.shown==null){a.toast("Gambar tidak tersedia");return;}
        Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=a.column();body.setFitsSystemWindows(true);body.setBackgroundColor(Color.WHITE);
        LinearLayout header=a.line(body);
        a.cell(header,a.button("Batal",false,dialog::dismiss),48,1);
        Stamp stamp=new Stamp(ink);
        body.addView(stamp,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout form=a.column();form.setPadding(a.dp(14),0,a.dp(14),a.dp(8));
        ScrollView controls=new ScrollView(a){
            protected void onMeasure(int w,int h){
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(h),(int)(getResources().getDisplayMetrics().heightPixels*.44f)),MeasureSpec.AT_MOST));
            }
        };
        controls.addView(form,-1,-2);body.addView(controls,-1,-2);
        form.addView(a.text("Geser tanda tangan ke tempatnya",14,a.secondary),-1,a.dp(36));
        int[] colors={0xff151515,0xff163d98,0xffbf2334};
        String[] names={"Hitam","Biru","Merah"};
        LinearLayout palette=a.line(form);
        for(int i=0;i<3;i++){
            final int color=colors[i];
            Button btn=a.button(names[i],false,()->{stamp.color=color;stamp.invalidate();});
            btn.setTextColor(color);btn.setBackground(a.shape((color&0xffffff)|0x14000000,14));a.cell(palette,btn,44,1);
        }
        slider(form,"Ukuran",30,95,v->{stamp.zoom=(v+5)/100f;stamp.invalidate();});
        slider(form,"Rotasi",180,360,v->{stamp.rotation=v-180;stamp.invalidate();});
        slider(form,"Opasitas",100,100,v->{stamp.alpha=Math.max(1,Math.round(2.55f*v));stamp.invalidate();});
        CheckBox save=new CheckBox(a);save.setText("Simpan di koleksi perangkat");
        if(fresh)form.addView(save,-1,a.dp(48));
        a.cell(header,a.button("Terapkan",true,()->{
            if(stamp.alpha==0){stamp.alpha=1;}
            boolean keep=save.isChecked();
            dialog.dismiss();a.busy=true;
            a.worker.execute(()->{
                ArrayList<File> added=new ArrayList<>();
                try{
                    a.append(stamp.apply(),added);
                    if(keep){
                        File file=new File(library(),System.currentTimeMillis()+".png");
                        try(OutputStream out=new FileOutputStream(file)){
                            if(!ink.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
                        }catch(IOException ex){file.delete();throw ex;}
                    }
                    a.runOnUiThread(()->{a.checkpoint();a.pages.set(a.index,added.get(0));a.show();});
                }catch(Exception e){
                    for(File f:added)f.delete();
                    a.runOnUiThread(()->{a.finishWork();a.toast("Tanda tangan gagal disimpan");});
                }
            });
        }),48,1);
        dialog.setContentView(body);dialog.show();
    }
}
