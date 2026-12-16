package id.scndoc.app;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia;
import android.net.Uri;
import androidx.camera.core.*;
import androidx.camera.view.CameraController;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.concurrent.*;

public final class SmartCamera extends ComponentActivity {
    static final int REQUEST=720, FALLBACK=RESULT_FIRST_USER;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final ArrayList<String> pages=new ArrayList<>();
    final OutlineTracker tracker=new OutlineTracker();
    final ActivityResultLauncher<PickVisualMediaRequest> photoPicker=
        registerForActivityResult(new PickVisualMedia(),this::pickedPhoto);
    FrameLayout pageButton;
    ImageView thumbnail;
    LifecycleCameraController camera;
    PreviewView preview;
    LinearLayout root;
    FrameLayout stage;
    Outline outline;
    TextView hint,countLabel,light,title;
    View shutter,controls;
    boolean torch,started,delivered,foreground;
    volatile boolean working,review;
    long lastSample,holdUntil;
    int limit;
    volatile int quality;
    TextView qualityButton;
    TextView toggle;
    LinearLayout toolbar;
    private static final int MINT=0xff8bf2ce;
    private static final int GLASS=0xb0101417;
    boolean choosing,showOutline;
    static final String SHOW_OUTLINE="showOutline";
    SharedPreferences cameraPrefs;
    Markup crop;
    File raw;

    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    TextView label(String text,int sp){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(sp);v.setTextColor(Color.WHITE);
        v.setGravity(Gravity.CENTER);v.setTypeface(Typeface.create("sans-serif-medium",0));return v;
    }
    TextView button(LinearLayout row,String text,Runnable task){
        TextView b=label(text,14);b.setOnClickListener(v->{if(!working)task.run();});
        row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));return b;
    }
    LinearLayout bar(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        row.setPadding(dp(8),dp(5),dp(8),dp(5));root.addView(row,-1,-2);return row;
    }
    private LinearLayout cameraRow(int maxWidth){
        LinearLayout row=new LinearLayout(this){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int width=Math.min(dp(maxWidth),MeasureSpec.getSize(widthSpec));
                super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),heightSpec);
            }
        };
        row.setGravity(Gravity.CENTER);
        return row;
    }
    private TextView cameraControl(String name,Runnable task){
        TextView item=label(name,13);
        item.setSingleLine();
        item.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        item.setCompoundDrawablePadding(dp(4));
        item.setPadding(dp(9),0,dp(9),0);
        item.setOnClickListener(v->{if(!working&&!review&&!choosing)task.run();});
        item.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x38ffffff),null,shape(Color.WHITE,22)));
        toolbar.addView(item,new LinearLayout.LayoutParams(0,dp(48),1));
        return item;
    }
    private void indicator(TextView view,boolean active,int yes,int no){
        int color=active?MINT:Color.WHITE;
        android.graphics.drawable.Drawable icon=getDrawable(active?yes:no).mutate();
        icon.setTint(color);
        view.setCompoundDrawablesWithIntrinsicBounds(icon,null,null,null);
        view.setTextColor(color);
        view.setSelected(active);
        view.setContentDescription(view.getText()+", "+Lang.text(active?R.string.ui_on:R.string.ui_off));
    }
    private void refreshIndicators(){
        indicator(toggle,showOutline,R.drawable.ic_cam_guides,R.drawable.ic_cam_guides_off);
        indicator(light,torch,R.drawable.ic_cam_flash,R.drawable.ic_cam_flash_off);
    }
    private void fitCameraBars(){
        boolean compact=getResources().getConfiguration().screenHeightDp<480;
        controls.setPadding(dp(8),dp(compact?2:10),dp(8),dp(compact?5:16));
        FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)hint.getLayoutParams();
        params.bottomMargin=dp(compact?4:12);
        hint.setLayoutParams(params);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){back();}
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        limit=getIntent().getIntExtra("limit",0);
        cameraPrefs=getSharedPreferences(ScanQuality.PREFS,MODE_PRIVATE);
        showOutline=cameraPrefs.getBoolean(SHOW_OUTLINE,true);
        quality=ScanQuality.index(cameraPrefs.getInt(ScanQuality.KEY,-1),getIntent().getIntExtra("previous",2));

        if(saved!=null){
            ArrayList<String> list=saved.getStringArrayList("pages");
            if(list!=null)pages.addAll(list);
        }
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if(android.os.Build.VERSION.SDK_INT>=29){
            getWindow().setNavigationBarContrastEnforced(false);
            getWindow().setStatusBarContrastEnforced(false);
        }
        FrameLayout full=new FrameLayout(this);
        full.setBackgroundColor(Color.BLACK);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars()|
                androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
            return insets;
        });
        FrameLayout top=new FrameLayout(this);
        top.setPadding(dp(12),dp(4),dp(12),dp(4));
        root.addView(top,-1,-2);
        toolbar=cameraRow(360);
        toolbar.setBackground(new android.graphics.drawable.InsetDrawable(shape(GLASS,22),0,dp(3),0,dp(3)));
        top.addView(toolbar,new FrameLayout.LayoutParams(-1,dp(48),Gravity.CENTER));
        qualityButton=cameraControl("",this::chooseQuality);
        qualityButton.setCompoundDrawablesWithIntrinsicBounds(0,0,R.drawable.ic_cam_quality,0);
        updateQuality();
        toggle=cameraControl(Lang.text(R.string.ui_guides),()->{
            showOutline=!showOutline;
            holdUntil=SystemClock.elapsedRealtime()+400;
            cameraPrefs.edit().putBoolean(SHOW_OUTLINE,showOutline).apply();
            outline.invalidate();
            refreshIndicators();
        });
        light=cameraControl(Lang.text(R.string.ui_flash),this::toggleLight);
        refreshIndicators();
        title=label(Lang.text(R.string.ui_crop),15);
        title.setVisibility(View.GONE);
        top.addView(title,new FrameLayout.LayoutParams(-1,dp(48),Gravity.CENTER));
        stage=new FrameLayout(this);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        preview=new PreviewView(this);
        preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        full.addView(preview,-1,-1);
        outline=new Outline();full.addView(outline,-1,-1);
        // Contrast fades toward the image, leaving the live view visible behind controls.
        for(int gravity:new int[]{Gravity.TOP,Gravity.BOTTOM}){
            View shade=new View(this);
            boolean upper=gravity==Gravity.TOP;
            shade.setBackground(new GradientDrawable(upper?GradientDrawable.Orientation.TOP_BOTTOM:
                GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0x88000000,0x33000000,0x00000000}));
            full.addView(shade,new FrameLayout.LayoutParams(-1,dp(upper?108:148),gravity));
        }
        full.addView(root,-1,-1);
        hint=label(Lang.text(R.string.ui_opening_camera),13);
        hint.setPadding(dp(13),dp(7),dp(13),dp(7));hint.setBackground(shape(GLASS,18));
        FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
        stage.addView(hint,badge);
        LinearLayout bottom=cameraRow(400);
        controls=bottom;
        LinearLayout.LayoutParams bottomParams=new LinearLayout.LayoutParams(-1,-2);
        bottomParams.gravity=Gravity.CENTER_HORIZONTAL;
        root.addView(bottom,bottomParams);
        fitCameraBars();
        FrameLayout left=new FrameLayout(this);
        bottom.addView(left,new LinearLayout.LayoutParams(0,dp(64),1));
        ImageButton gallery=new ImageButton(this);
        gallery.setContentDescription(Lang.text(R.string.ui_gallery));
        gallery.setTooltipText(Lang.text(R.string.ui_gallery));
        gallery.setImageResource(R.drawable.ic_gallery);
        gallery.setScaleType(ImageView.ScaleType.CENTER);
        gallery.setPadding(0,0,0,0);
        gallery.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x40ffffff),
            new android.graphics.drawable.InsetDrawable(shape(GLASS,13),dp(4)),null));
        gallery.setOnClickListener(v->openGallery());
        left.addView(gallery,new FrameLayout.LayoutParams(dp(52),dp(52),Gravity.CENTER));
        shutter=new View(this);
        shutter.setContentDescription(Lang.text(R.string.ui_take_photo));
        GradientDrawable ring=shape(0x44000000,32);
        ring.setStroke(dp(2),Color.WHITE);
        android.graphics.drawable.LayerDrawable release=new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[]{ring,shape(Color.WHITE,32)});
        release.setLayerInset(1,dp(5),dp(5),dp(5),dp(5));
        shutter.setBackground(release);
        shutter.setOnClickListener(v->capture());
        bottom.addView(shutter,dp(62),dp(62));
        FrameLayout right=new FrameLayout(this);
        bottom.addView(right,new LinearLayout.LayoutParams(0,dp(64),1));
        pageButton=new FrameLayout(this);
        right.addView(pageButton,new FrameLayout.LayoutParams(dp(58),dp(58),Gravity.CENTER));
        thumbnail=new ImageView(this);
        thumbnail.setBackground(shape(Color.WHITE,13));
        thumbnail.setClipToOutline(true);
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pageButton.addView(thumbnail,new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.CENTER));
        countLabel=label("",11);
        countLabel.setTextColor(0xff102720);
        countLabel.setBackground(shape(0xff8bf2ce,12));
        countLabel.setMinWidth(dp(21));
        countLabel.setPadding(dp(5),0,dp(5),0);
        countLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        pageButton.addView(countLabel,new FrameLayout.LayoutParams(-2,dp(21),Gravity.BOTTOM|Gravity.END));
        pageButton.setOnClickListener(v->{if(!working&&!review&&!choosing&&foreground)finishPages();});

        updateButtons();setContentView(full);
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)startCamera();
        else requestPermissions(new String[]{Manifest.permission.CAMERA},31);
    }
    @Override public void onSaveInstanceState(Bundle state){
        state.putStringArrayList("pages",pages);super.onSaveInstanceState(state);
    }
    @Override public void onRequestPermissionsResult(int id,String[] permissions,int[] result){
        super.onRequestPermissionsResult(id,permissions,result);
        if(id!=31)return;
        if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)startCamera();
        else fallback();
    }
    void fallback(){
        if(isFinishing()||isDestroyed())return;
        if(!pages.isEmpty()){finishPages();return;}
        setResult(FALLBACK);finish();
    }
    void startCamera(){
        try{
            camera=new LifecycleCameraController(this);
            camera.setEnabledUseCases(CameraController.IMAGE_ANALYSIS|CameraController.IMAGE_CAPTURE);
            camera.setImageCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY);
            camera.setImageAnalysisAnalyzer(worker,this::analyze);
            preview.setController(camera);
            camera.bindToLifecycle(this);
            camera.getInitializationFuture().addListener(()->{
                if(isFinishing()||isDestroyed())return;
                try{
                    camera.getInitializationFuture().get();
                    started=true;
                    light.setVisibility(camera.getCameraInfo()!=null&&camera.getCameraInfo().hasFlashUnit()?View.VISIBLE:View.GONE);
                }catch(Exception e){fallback();}
            },getMainExecutor());
        }catch(Exception e){fallback();}
    }
    void updateQuality(){
        qualityButton.setText(ScanQuality.LABELS[quality]);
        qualityButton.setContentDescription(Lang.text(R.string.ui_camera_quality_340)+ScanQuality.LABELS[quality]+
            Lang.text(R.string.ui_up_to_341)+ScanQuality.EDGES[quality]+Lang.text(R.string.ui_pixels));
    }
    void chooseQuality(){
        if(working||review||choosing)return;
        choosing=true;outline.invalidate();
        android.app.Dialog sheet=new android.app.Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12),dp(10),dp(12),dp(12));
        list.setBackground(shape(0xff1c2023,26));
        TextView heading=label(Lang.text(R.string.ui_camera_quality),16);
        list.addView(heading,-1,dp(48));
        for(int i=0;i<ScanQuality.EDGES.length;i++){
            int id=i;
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18),0,dp(18),0);
            TextView name=label(ScanQuality.LABELS[i],14);
            name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            TextView size=label(ScanQuality.EDGES[i]+" px",14);
            size.setTextColor(0xffb8c2c8);
            if(i==quality){
                row.setBackground(shape(0xff28433b,18));
                name.setTextColor(0xff8bf2ce);size.setTextColor(0xff8bf2ce);
                row.setSelected(true);
            }
            row.addView(name,new LinearLayout.LayoutParams(0,-1,1));row.addView(size,-2,-1);
            row.setOnClickListener(v->{
                quality=id;
                cameraPrefs.edit().putInt(ScanQuality.KEY,id).apply();
                updateQuality();sheet.dismiss();
            });
            list.addView(row,-1,dp(48));
        }
        TextView close=label(Lang.text(R.string.ui_done),15);
        close.setTextColor(0xff8bf2ce);
        close.setOnClickListener(v->sheet.dismiss());
        list.addView(close,-1,dp(48));
        ScrollView scroll=new ScrollView(this);
        scroll.addView(list,-1,-2);
        sheet.setContentView(scroll);
        sheet.setCanceledOnTouchOutside(true);
        sheet.setOnDismissListener(dialog->{
            choosing=false;tracker.reset();holdUntil=SystemClock.elapsedRealtime()+500;
        });
        Window window=sheet.getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.38f);
        sheet.show();
        window.setLayout(Math.min(dp(360),getResources().getDisplayMetrics().widthPixels-dp(36)),-2);
    }
    void toggleLight(){
        if(!started||review)return;
        torch=!torch;camera.enableTorch(torch);
        refreshIndicators();tracker.reset();
    }
    void updateButtons(){
        pageButton.setVisibility(pages.isEmpty()?View.INVISIBLE:View.VISIBLE);
        if(pages.isEmpty())return;
        countLabel.setText(String.valueOf(pages.size()));
        pageButton.setContentDescription(Lang.text(R.string.ui_done_346)+pages.size()+")");
        String name=pages.get(pages.size()-1);
        if(name.equals(thumbnail.getTag()))return;
        thumbnail.setTag(name);
        thumbnail.setImageResource(R.drawable.ic_gallery);
        File file=new File(getCacheDir(),name);
        int edge=dp(48);
        worker.execute(()->{
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(file.getPath(),opts);
            if(opts.outWidth<=0||opts.outHeight<=0)return;
            opts.inJustDecodeBounds=false;
            opts.inSampleSize=1;
            while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>edge*2)opts.inSampleSize*=2;
            Bitmap image=BitmapFactory.decodeFile(file.getPath(),opts);
            if(image!=null)runOnUiThread(()->{
                if(!isDestroyed()&&!isFinishing()&&name.equals(thumbnail.getTag()))thumbnail.setImageBitmap(image);
                else image.recycle();
            });
        });
    }

    void analyze(ImageProxy frame){
        try{
            long now=SystemClock.elapsedRealtime();
            if(working||review||now-lastSample<115)return;
            lastSample=now;
            Rect r=frame.getCropRect();
            int step=Math.max(1,(Math.max(r.width(),r.height())+479)/480);
            int w=r.width()/step,h=r.height()/step;
            if(w<20||h<20)return;
            ImageProxy.PlaneProxy plane=frame.getPlanes()[0];
            ByteBuffer buf=plane.getBuffer();
            int[] y=new int[w*h];long sum=0;
            for(int j=0;j<h;j++){
                int offset=(r.top+j*step)*plane.getRowStride()+r.left*plane.getPixelStride();
                for(int i=0;i<w;i++){
                    int pos=offset+i*step*plane.getPixelStride();
                    int v=buf.get(pos)&255;
                    if(step>=2){
                        int dx=plane.getPixelStride(),dy=plane.getRowStride();
                        v=(v+(buf.get(pos+dx)&255)+(buf.get(pos+dy)&255)+(buf.get(pos+dx+dy)&255)+2)/4;
                    }
                    y[j*w+i]=v;sum+=v;
                }
            }
            float[] q=CameraEngine.find(y,w,h);
            float detail=q==null?0:FocusGuide.detail(y,w,h,q);
            int frameRotation=frame.getImageInfo().getRotationDegrees();
            int brightness=(int)(sum/y.length);
            runOnUiThread(()->{
                if(!foreground||working||review||choosing||!started||isFinishing()||now<holdUntil||
                        SystemClock.elapsedRealtime()-now>350)return;
                CameraInfo info=camera.getCameraInfo();
                int angle=info==null||preview.getDisplay()==null?frameRotation:
                    info.getSensorRotationDegrees(preview.getDisplay().getRotation());
                outline.points=tracker.update(FocusGuide.rotate(q,angle),now);
                String message=FocusGuide.check(tracker.observation,brightness,detail);
                outline.invalidate();
                String side=limit==0?"":limit==1||!pages.isEmpty()?Lang.text(R.string.ui_back_347):Lang.text(R.string.ui_front_348);
                hint.setText(side+guideLabel(message));

            });
        }finally{frame.close();}
    }
    final class Outline extends View {
        float[] points;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Outline(){super(SmartCamera.this);pen.setStrokeWidth(dp(2));pen.setStrokeJoin(Paint.Join.ROUND);}
        @Override protected void onDraw(Canvas c){
            if(points==null)return;
            if(showOutline){
            Path p=new Path();
            for(int i=0;i<8;i+=2){
                float x=points[i]*getWidth(),y=points[i+1]*getHeight();
                if(i==0)p.moveTo(x,y);else p.lineTo(x,y);
            }
            p.close();pen.setStyle(Paint.Style.FILL);pen.setColor(0x146efac4);c.drawPath(p,pen);
            pen.setStyle(Paint.Style.STROKE);pen.setColor(0xff80ffcf);c.drawPath(p,pen);
            }

        }
    }

    void openGallery(){
        if(working||review||choosing||!foreground)return;
        if(limit>0&&pages.size()>=limit){finishPages();return;}
        working=true;tracker.reset();outline.points=null;outline.invalidate();
        if(torch&&started)toggleLight();
        toggle.setEnabled(false);
        try{
            photoPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(PickVisualMedia.ImageOnly.INSTANCE).build());
        }catch(ActivityNotFoundException e){
            resumeCamera(Lang.text(R.string.ui_gallery_unavailable));
        }
    }
    void pickedPhoto(Uri uri){
        if(isDestroyed()||isFinishing())return;
        if(uri==null){resumeCamera(Lang.text(R.string.ui_point_at_the_document));return;}
        working=true;toggle.setEnabled(false);shutter.setAlpha(.4f);
        hint.setText(Lang.text(R.string.ui_opening_photo));
        worker.execute(()->decode(null,uri,null));
    }
    void resumeCamera(String message){
        working=false;toggle.setEnabled(true);shutter.setAlpha(1);
        tracker.reset();holdUntil=SystemClock.elapsedRealtime()+1500;
        hint.setText(message);
    }
    void capture(){
        if(!started||working||review||choosing||!foreground)return;
        working=true;toggle.setEnabled(false);hint.setText(Lang.text(R.string.ui_taking_photo));
        shutter.setAlpha(.4f);
        try{
            int rotation=preview.getDisplay().getRotation();
            CapturePose pose=new CapturePose(preview.getWidth(),preview.getHeight(),
                camera.getCameraInfo().getSensorRotationDegrees(rotation));
            raw=File.createTempFile("capture-",".jpg",getCacheDir());
            File file=raw;
            camera.takePicture(new ImageCapture.OutputFileOptions.Builder(file).build(),getMainExecutor(),
                new ImageCapture.OnImageSavedCallback(){
                    @Override public void onError(ImageCaptureException e){retry();}
                    @Override public void onImageSaved(ImageCapture.OutputFileResults result){
                        if(isDestroyed()||isFinishing()){file.delete();return;}
                        worker.execute(()->decode(file,null,pose));
                    }
                });
        }catch(Exception e){retry();}
    }
    void retry(){
        if(raw!=null)raw.delete();
        working=false;toggle.setEnabled(true);shutter.setAlpha(1);holdUntil=SystemClock.elapsedRealtime()+1800;
        hint.setText(Lang.text(R.string.ui_could_not_take_photo_try_again));
    }
    private static Bitmap alignCapture(Bitmap image,File file,CapturePose pose){
        if(pose==null||pose.correction(image.getWidth(),image.getHeight(),0)==0)return image;
        int exif=0;
        try{
            android.media.ExifInterface metadata=new android.media.ExifInterface(file.getAbsolutePath());
            switch(metadata.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1)){
                case android.media.ExifInterface.ORIENTATION_ROTATE_90: exif=90;break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_180: exif=180;break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_270: exif=270;break;
            }
        }catch(IOException ignored){
            // Use the camera sensor rotation when metadata is missing.
        }
        int degrees=pose.correction(image.getWidth(),image.getHeight(),exif);
        Matrix transform=new Matrix();
        transform.setRotate(degrees);
        Bitmap aligned=Bitmap.createBitmap(image,0,0,image.getWidth(),image.getHeight(),transform,false);
        if(aligned!=image)image.recycle();
        return aligned;
    }
    void decode(File file,Uri photo,CapturePose pose){
        try{
            ImageDecoder.Source source=photo==null?ImageDecoder.createSource(file):
                ImageDecoder.createSource(getContentResolver(),photo);
            Bitmap decoded=ImageDecoder.decodeBitmap(source,(decoder,info,src)->{
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                float k=ScanQuality.scale(w,h,quality);
                decoder.setTargetSize(Math.max(1,Math.round(w*k)),Math.max(1,Math.round(h*k)));
            });
            Bitmap b=alignCapture(decoded,file,pose);
            float k=Math.min(1f,1200f/Math.max(b.getWidth(),b.getHeight()));
            int w=Math.max(1,Math.round(b.getWidth()*k)),h=Math.max(1,Math.round(b.getHeight()*k));
            Bitmap sample=Bitmap.createScaledBitmap(b,w,h,true);
            int[] y=new int[w*h];sample.getPixels(y,0,w,0,0,w,h);
            if(sample!=b)sample.recycle();
            for(int i=0;i<y.length;i++)y[i]=(77*Color.red(y[i])+150*Color.green(y[i])+29*Color.blue(y[i]))>>8;
            float[] detected=CameraEngine.find(y,w,h);
            float[] q=detected==null?new float[]{0,0,1,0,1,1,0,1}:detected;
            boolean soft=FocusGuide.detail(y,w,h,q)<.007f;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing()){b.recycle();return;}
                review=true;working=false;
                root.setBackgroundColor(0xff101214);
                if(torch){torch=false;camera.enableTorch(false);refreshIndicators();}
                toolbar.setVisibility(View.GONE);
                outline.setVisibility(View.GONE);
                title.setVisibility(View.VISIBLE);
                crop=new Markup(this,b,true);
                if(showOutline)crop.corners=q;
                stage.addView(crop,stage.indexOfChild(hint),new FrameLayout.LayoutParams(-1,-1));
                // Keep the crop handles unobstructed.
                hint.setVisibility(View.GONE);
                title.setText(soft?Lang.text(R.string.ui_check_focus):Lang.text(R.string.ui_crop));
                controls.setVisibility(View.GONE);
                TextView guideText=label(soft?Lang.text(R.string.ui_the_photo_may_be_blurry_check_it_before_cont):Lang.text(R.string.ui_adjust_the_page_corners),13);
                guideText.setTextColor(soft?0xffffd17a:Color.WHITE);
                root.addView(guideText,-1,dp(38));
                LinearLayout actions=bar();
                button(actions,photo==null?Lang.text(R.string.ui_reset_166):Lang.text(R.string.ui_cancel),this::retake);
                if(limit==0||pages.size()+1<limit)button(actions,limit>0?Lang.text(R.string.ui_back_357):Lang.text(R.string.ui_page_358),()->save(false));
                TextView use=button(actions,Lang.text(R.string.ui_done),()->save(true));
                use.setBackground(shape(0xff8bf2ce,26));use.setTextColor(0xff10251f);
            });
        }catch(Exception e){
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                if(photo==null)retry();else resumeCamera(Lang.text(R.string.ui_could_not_open_photo));
            });
        }finally{if(file!=null)file.delete();}
    }
    void save(boolean finishAfter){
        if(!Paper.valid(crop.corners)){toast(Lang.text(R.string.ui_check_all_four_corners));return;}
        working=true;crop.setEnabled(false);title.setText(Lang.text(R.string.ui_saving));
        float[] q=crop.corners.clone();
        Bitmap b=crop.page;
        worker.execute(()->{
            File out=null;
            try{
                Bitmap bitmap=Markup.rectify(b,q,showOutline);
                try{
                    out=File.createTempFile("smart-",".png",getCacheDir());
                    try(FileOutputStream stream=new FileOutputStream(out)){
                        if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,stream))throw new IOException();
                    }
                }finally{if(bitmap!=b)bitmap.recycle();}
                File saved=out;
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing()){saved.delete();return;}
                    pages.add(saved.getName());working=false;
                    if(finishAfter)finishPages();else retake();
                });
            }catch(Exception e){
                if(out!=null)out.delete();
                runOnUiThread(()->{working=false;crop.setEnabled(true);title.setText(Lang.text(R.string.ui_crop));toast(Lang.text(R.string.ui_could_not_save_page));});
            }
        });
    }
    void retake(){
        if(!review||working)return;
        stage.removeView(crop);crop=null;
        root.setBackgroundColor(Color.TRANSPARENT);
        root.removeViews(root.indexOfChild(controls)+1,2);
        toggle.setEnabled(true);title.setVisibility(View.GONE);
        toolbar.setVisibility(View.VISIBLE);
        controls.setVisibility(View.VISIBLE);hint.setVisibility(View.VISIBLE);
        hint.setText(Lang.text(R.string.ui_point_at_the_next_page));
        tracker.reset();outline.points=null;outline.setVisibility(View.VISIBLE);shutter.setAlpha(1);
        updateButtons();holdUntil=SystemClock.elapsedRealtime()+1500;review=false;
    }
    void finishPages(){
        if(pages.isEmpty())return;
        delivered=true;
        setResult(RESULT_OK,new Intent().putStringArrayListExtra("pages",pages));
        finish();
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void back(){
        if(working)return;
        if(review)retake();else if(!pages.isEmpty())finishPages();else finish();
    }

    private String guideLabel(String value){
        switch(value){
            case FocusGuide.ALIGN: return Lang.text(R.string.ui_point_at_the_document);
            case FocusGuide.CLOSER: return Lang.text(R.string.ui_move_closer);
            case FocusGuide.BACK: return Lang.text(R.string.ui_move_farther_away);
            case FocusGuide.LIGHT: return Lang.text(R.string.ui_add_more_light);
            case FocusGuide.FOCUS: return Lang.text(R.string.ui_tap_to_focus);

            case FocusGuide.READY: return Lang.text(R.string.ui_ready);
            default: return value;
        }
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        fitCameraBars();
        tracker.reset();
        outline.points=null;
        outline.invalidate();
        holdUntil=SystemClock.elapsedRealtime()+350;
    }
    @Override protected void onResume(){super.onResume();foreground=true;tracker.reset();outline.points=null;outline.invalidate();}
    @Override protected void onPause(){foreground=false;super.onPause();}
    @Override protected void onDestroy(){
        if(camera!=null){camera.clearImageAnalysisAnalyzer();camera.unbind();}
        worker.shutdown();
        if(raw!=null)raw.delete();
        if(isFinishing()&&!delivered)for(String name:pages)new File(getCacheDir(),name).delete();
        super.onDestroy();
    }
}
