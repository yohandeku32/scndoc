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
    static final int SIGN=811, IMAGE=812, PHOTO=813, EXPORT=814;
    File stamps(){return a.getDir("stamps",Context.MODE_PRIVATE);}
    File pending(){return new File(a.getCacheDir(),"studio-export.png");}
    void menu(){menu(false);}
    void menu(boolean seal){
        if(a.shown==null)return;
        Panel p=new Panel(a,"Paraf & Stempel",R.drawable.ic_pen,0xff5842a8,false);
        Panel.Choice tabs=p.choose("",new String[]{"Tanda tangan","Stempel"},seal?1:0);
        tabs.changed=selected->{
            while(p.content.getChildCount()>1)p.content.removeViewAt(1);
            contents(p,selected==1);
        };
        contents(p,seal);p.show();
    }
    void contents(Panel p,boolean seal){
        if(seal)p.row("Foto stempel",R.drawable.ic_camera,a.teal,()->{
            if(a.checkSelfPermission(android.Manifest.permission.CAMERA)==android.content.pm.PackageManager.PERMISSION_GRANTED)
                a.camera(PHOTO);
            else a.requestPermissions(new String[]{android.Manifest.permission.CAMERA},PHOTO);
        });
        else p.row("Buat tanda tangan",R.drawable.ic_pen,0xff5842a8,this::draw);
        p.row(seal?"Impor gambar":"Impor foto",R.drawable.ic_import_doc,a.teal,()->a.startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),seal?IMAGE:SIGN));
        if(!seal)p.row("Paraf langsung",R.drawable.ic_add,Panel.GREEN,()->a.annotate(false));
        File[] saved=(seal?stamps():library()).listFiles(f->f.getName().endsWith(".png"));
        if(saved==null||saved.length==0)return;
        Arrays.sort(saved,(l,r)->Long.compare(r.lastModified(),l.lastModified()));
        p.title("Koleksi");
        for(File file:saved){
            LinearLayout row=a.line(p.content);
            String label=seal?file.getName().substring(0,file.getName().length()-4):"Tanda tangan";
            ImageView image=new ImageView(a);
            image.setContentDescription(label);image.setPadding(a.dp(5),a.dp(5),a.dp(5),a.dp(5));
            image.setBackground(a.shape(0xfff6f7fa,12));
            row.addView(image,a.dp(86),a.dp(68));
            TextView caption=a.text(label,15,a.ink);caption.setPadding(a.dp(12),0,0,0);
            caption.setMaxLines(2);row.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
            a.thumbs.execute(()->{
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=4;
                Bitmap b=BitmapFactory.decodeFile(file.getPath(),options);
                a.runOnUiThread(()->{if(!a.isDestroyed())image.setImageBitmap(b);});
            });
            a.clickable(row,()->{
                p.close();
                place(BitmapFactory.decodeFile(file.getPath()),false,seal,label);
            },Color.TRANSPARENT,14);
            a.action(row,R.drawable.ic_delete,"Hapus "+label,()->{
                p.close();
                new Panel(a,seal?"Hapus stempel?":"Hapus tanda tangan?",R.drawable.ic_delete,Panel.RED,true)
                    .askDelete(()->{
                        if(!file.delete())a.toast("Gagal menghapus");
                        menu(seal);
                    });
            });
        }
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
            if(ink!=null){p.close();place(ink,true,false,"Paraf");}
        });p.show();
    }

    boolean result(int code,int result,Intent data){
        if(code==EXPORT){
            if(result!=Activity.RESULT_OK||data==null||data.getData()==null){pending().delete();return true;}
            a.busy=true;
            a.worker.execute(()->{
                boolean saved=false;
                try(InputStream in=new FileInputStream(pending());
                    OutputStream out=a.getContentResolver().openOutputStream(data.getData(),"wt")){
                    if(out==null)throw new IOException();
                    byte[] buf=new byte[32768];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    out.flush();saved=true;
                }catch(Exception ex){saved=false;}
                finally{pending().delete();}
                boolean success=saved;
                a.runOnUiThread(()->{a.finishWork();a.toast(success?"PNG tersimpan":"Gagal menyimpan PNG");});
            });
            return true;
        }
        if(code!=SIGN&&code!=IMAGE&&code!=PHOTO)return false;
        if(result!=Activity.RESULT_OK){
            if(code==PHOTO)new File(a.getCacheDir(),"photo.jpg").delete();
            return true;
        }
        android.net.Uri uri=code==PHOTO?Capture.URI:data==null?null:data.getData();
        if(uri==null)return true;
        boolean seal=code!=SIGN;
        a.busy=true;a.processing("Membuka gambar…");
        a.worker.execute(()->{
            Bitmap source=null;
            try{
                source=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),uri),(decoder,info,src)->{
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    float scale=Math.min(1f,1600f/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));
                });
            }catch(Exception ignored){}
            finally{if(code==PHOTO)new File(a.getCacheDir(),"photo.jpg").delete();}
            Bitmap b=source;
            a.runOnUiThread(()->{
                a.finishWork();
                if(a.isDestroyed()||a.current()==null)return;
                if(b==null){a.toast("Gambar tidak tersedia");return;}
                if(seal)select(b);else place(cut(b),true,false,"Paraf");
            });
        });
        return true;
    }
    Dialog screen(){
        return new Dialog(a,a.dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
    }
    void select(Bitmap image){
        Dialog dialog=screen();
        LinearLayout body=a.column();body.setFitsSystemWindows(true);body.setBackgroundColor(a.mist);
        TextView title=a.text("Potong area stempel",17,a.ink);title.setGravity(Gravity.CENTER);
        body.addView(title,-1,a.dp(54));
        Markup crop=new Markup(a,image,true);
        body.addView(crop,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=a.line(body);
        a.cell(bar,a.button("Batal",false,dialog::dismiss),52,1);
        a.cell(bar,a.button("Lanjut",true,()->{
            float[] q=crop.corners.clone();
            if(!Paper.valid(q)){a.toast("Periksa posisi sudut");return;}
            a.busy=true;dialog.dismiss();a.processing("Memisahkan tinta…");
            a.worker.execute(()->{
                Bitmap seal=null;
                try{
                    Bitmap b=Arrays.equals(q,new float[]{0,0,1,0,1,1,0,1})?image:Markup.rectify(image,q,false);
                    int w=b.getWidth(),h=b.getHeight();
                    int[] pixels=new int[w*h];b.getPixels(pixels,0,w,0,0,w,h);
                    int[] box=StampInk.extract(pixels,w,h);
                    if(box!=null)seal=Bitmap.createBitmap(pixels,box[1]*w+box[0],w,box[2],box[3],Bitmap.Config.ARGB_8888);
                }catch(Exception ignored){}
                Bitmap ink=seal;
                a.runOnUiThread(()->{
                    a.finishWork();if(a.isDestroyed()||a.current()==null)return;
                    if(ink==null){a.toast("Tinta tidak terlihat. Coba latar lebih terang.");select(image);}
                    else place(ink,true,true,"Stempel");
                });
            });
        }),52,1);
        dialog.setContentView(body);dialog.show();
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
        final boolean seal;
        final RectF frame=new RectF();
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float x=.5f,y=.7f,zoom=.35f,rotation;
        float lastX,lastY,span,angle;
        int color=0xff163d98,alpha=255,intensity=100,blend;
        SeekBar size,turn;
        Bitmap matte;
        Stamp(Bitmap b,boolean stamp){super(a);ink=b;seal=stamp;page=a.shown;setBackgroundColor(a.soft);}

        void configure(){
            pen.setXfermode(null);pen.setAlpha(alpha);
            if(!seal){pen.setColorFilter(new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN));return;}
            float gain=intensity/100f,offset=255*(1-gain);
            ColorMatrix matrix=new ColorMatrix(new float[]{
                gain,0,0,0,offset, 0,gain,0,0,offset, 0,0,gain,0,offset, 0,0,0,1,0});
            if(blend==2){
                ColorMatrix mono=new ColorMatrix();mono.setSaturation(0);matrix.postConcat(mono);
            }
            pen.setColorFilter(new ColorMatrixColorFilter(matrix));
        }
        void resetInk(){
            matte=null;configure();invalidate();
        }
        void paint(Canvas canvas,boolean exporting){
            Bitmap layer=ink;
            Paint brush=new Paint(pen);
            if(blend==1&&!exporting){
                if(android.os.Build.VERSION.SDK_INT>=29)brush.setBlendMode(BlendMode.MULTIPLY);
                else{
                    if(matte==null){
                        matte=Bitmap.createBitmap(ink.getWidth(),ink.getHeight(),Bitmap.Config.ARGB_8888);
                        matte.eraseColor(Color.WHITE);
                        new Canvas(matte).drawBitmap(ink,null,new Rect(0,0,ink.getWidth(),ink.getHeight()),pen);
                    }
                    layer=matte;brush.setAlpha(255);brush.setColorFilter(null);
                    brush.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
                }
            }
            canvas.drawBitmap(layer,null,new RectF(-ink.getWidth()/2f,-ink.getHeight()/2f,ink.getWidth()/2f,ink.getHeight()/2f),brush);
        }
        void sign(Canvas canvas,float w,float h){
            float rad=(float)Math.toRadians(rotation);
            float cw=Math.abs((float)Math.cos(rad)),sw=Math.abs((float)Math.sin(rad));
            float bw=cw*ink.getWidth()+sw*ink.getHeight(),bh=cw*ink.getHeight()+sw*ink.getWidth();
            float s=Math.min(zoom*w/ink.getWidth(),Math.min(w/bw,h/bh));
            float mx=bw*s/(2*w),my=bh*s/(2*h);
            x=Math.max(mx,Math.min(1-mx,x));y=Math.max(my,Math.min(1-my,y));
            canvas.save();canvas.translate(w*x,h*y);canvas.rotate(rotation);canvas.scale(s,s);
            paint(canvas,false);canvas.restore();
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
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_POINTER_UP){
                int i=e.getActionIndex()==0?1:0;
                lastX=e.getX(i);lastY=e.getY(i);span=0;return true;
            }
            float px=e.getX(),py=e.getY();
            if(e.getPointerCount()>=2){
                float dx=e.getX(1)-px,dy=e.getY(1)-py;
                px+=dx/2;py+=dy/2;
                float distance=(float)Math.hypot(dx,dy);
                float direction=(float)Math.toDegrees(Math.atan2(dy,dx));
                if(action==MotionEvent.ACTION_MOVE&&span>4&&distance>4){
                    zoom=Math.max(.05f,Math.min(1,zoom*distance/span));
                    rotation=StampInk.angle(rotation+direction-angle);
                    size.setProgress(Math.round(zoom*100)-5);turn.setProgress(Math.round(rotation)+180);
                }
                span=distance;angle=direction;
            }else span=0;
            if(action==MotionEvent.ACTION_MOVE){
                x+=(px-lastX)/frame.width();y+=(py-lastY)/frame.height();
            }
            lastX=px;lastY=py;invalidate();return true;
        }
        Bitmap apply(){
            Bitmap out=page.copy(Bitmap.Config.ARGB_8888,true);
            sign(new Canvas(out),out.getWidth(),out.getHeight());return out;
        }
        Bitmap isolated(){
            Bitmap b=Bitmap.createBitmap(ink.getWidth(),ink.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);c.translate(ink.getWidth()/2f,ink.getHeight()/2f);
            paint(c,true);return b;
        }
    }
    SeekBar slider(LinearLayout form,String label,int initial,int max,java.util.function.IntConsumer callback){
        LinearLayout row=a.line(form);
        row.addView(a.text(label,14,a.ink),a.dp(80),a.dp(44));
        SeekBar seek=new SeekBar(a);seek.setMax(max);seek.setProgress(initial);seek.setContentDescription(label);
        TextView value=a.text("",13,a.secondary);value.setGravity(Gravity.CENTER);
        java.util.function.IntConsumer display=n->value.setText(max==360?(n-180)+"°":(max==95?n+5:n)+"%");
        display.accept(initial);
        seek.setOnSeekBarChangeListener(new MainActivity.Slider(){
            public void onProgressChanged(SeekBar b,int n,boolean user){display.accept(n);if(user)callback.accept(n);}
        });
        row.addView(seek,new LinearLayout.LayoutParams(0,a.dp(44),1));
        row.addView(value,a.dp(52),a.dp(44));return seek;
    }

    void store(Stamp stamp,String label,boolean export){
        if(stamp.alpha==0){a.toast("Naikkan opasitas dulu");return;}
        String name=StampInk.name(label);
        if(name.isEmpty()){a.toast("Isi nama stempel");return;}
        File file=export?pending():new File(stamps(),name+".png");
        if(!export&&file.exists()){a.toast("Nama sudah digunakan");return;}
        Bitmap image=stamp.isolated();
        a.busy=true;
        a.worker.execute(()->{
            boolean ok=false;
            try(OutputStream out=new FileOutputStream(file)){
                ok=image.compress(Bitmap.CompressFormat.PNG,100,out);
            }catch(Exception ex){ok=false;}
            finally{image.recycle();}
            boolean saved=ok;
            a.runOnUiThread(()->{
                a.finishWork();
                if(a.isDestroyed())return;
                if(!saved){file.delete();a.toast("Gagal menyimpan stempel");return;}
                if(!export){a.toast("Stempel tersimpan");return;}
                try{
                    a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .setType("image/png").addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE,name+".png"),EXPORT);
                }catch(ActivityNotFoundException ex){file.delete();a.toast("Penyimpanan tidak tersedia");}
            });
        });
    }
    void place(Bitmap ink,boolean fresh,boolean seal,String label){
        if(ink==null||a.shown==null){a.toast("Gambar tidak tersedia");return;}
        Dialog dialog=new Dialog(a,a.dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=a.column();body.setFitsSystemWindows(true);body.setBackgroundColor(a.mist);
        LinearLayout header=a.line(body);
        a.cell(header,a.button("Batal",false,dialog::dismiss),48,1);
        Stamp stamp=new Stamp(ink,seal);stamp.configure();
        body.addView(stamp,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout form=a.column();form.setPadding(a.dp(14),0,a.dp(14),a.dp(8));
        ScrollView controls=new ScrollView(a){
            protected void onMeasure(int w,int h){
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(h),(int)(getResources().getDisplayMetrics().heightPixels*.44f)),MeasureSpec.AT_MOST));
            }
        };
        controls.addView(form,-1,-2);body.addView(controls,-1,-2);
        if(seal){
            LinearLayout modes=a.line(form);
            String[] names={"Normal","Multiply","Grayscale"};
            Button[] choices=new Button[3];
            for(int i=0;i<choices.length;i++){
                int mode=i;
                choices[i]=a.button(names[i],false,()->{
                    stamp.blend=mode;stamp.resetInk();
                    for(int j=0;j<choices.length;j++)style(choices[j],j==mode);
                });
                style(choices[i],i==0);a.cell(modes,choices[i],44,1);
            }
        }else{
            int[] colors={0xff151515,0xff163d98,0xffbf2334};
            String[] names={"Hitam","Biru","Merah"};
            LinearLayout palette=a.line(form);
            for(int i=0;i<3;i++){
                final int color=colors[i];
                Button btn=a.button(names[i],false,()->{stamp.color=color;stamp.resetInk();});
                btn.setTextColor(a.dark?Color.WHITE:color);btn.setBackground(a.shape((color&0xffffff)|0x30000000,14));a.cell(palette,btn,44,1);
            }
        }
        stamp.size=slider(form,"Ukuran",30,95,v->{stamp.zoom=(v+5)/100f;stamp.invalidate();});
        stamp.turn=slider(form,"Rotasi",180,360,v->{stamp.rotation=v-180;stamp.invalidate();});
        slider(form,"Opasitas",100,100,v->{stamp.alpha=Math.round(2.55f*v);stamp.resetInk();});
        if(seal)slider(form,"Intensitas",100,150,v->{stamp.intensity=v;stamp.resetInk();});
        CheckBox save=new CheckBox(a);save.setText("Simpan di koleksi perangkat");save.setTextColor(a.ink);
        if(fresh&&!seal)form.addView(save,-1,a.dp(48));
        if(seal){
            EditText name=new EditText(a);
            name.setSingleLine();name.setHint("Nama stempel");name.setTextColor(a.ink);name.setHintTextColor(a.secondary);
            name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(50)});
            name.setBackground(a.shape(a.soft,14));name.setPadding(a.dp(14),0,a.dp(14),0);
            name.setText(label);form.addView(name,-1,a.dp(48));
            LinearLayout actions=a.line(form);
            a.cell(actions,a.button("Simpan koleksi",false,()->store(stamp,name.getText().toString(),false)),50,1);
            a.cell(actions,a.button("Ekspor PNG",false,()->store(stamp,name.getText().toString(),true)),50,1);
        }
        a.cell(header,a.button("Terapkan",true,()->{
            if(stamp.alpha==0){a.toast("Naikkan opasitas dulu");return;}
boolean keep=save.isChecked();
            dialog.dismiss();a.busy=true;a.processing("Menyimpan…");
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
                    a.runOnUiThread(()->{a.finishWork();a.toast("Gagal menerapkan perubahan");});
                }
            });
        }),48,1);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.setContentView(body);dialog.show();
    }
    void style(Button button,boolean selected){
        button.setSelected(selected);button.setTextSize(13);
        button.setTextColor(selected?Color.WHITE:a.ink);
        button.setBackground(a.shape(selected?a.teal:a.soft,16));
    }
}
