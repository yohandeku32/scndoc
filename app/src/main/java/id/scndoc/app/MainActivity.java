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
    PagePreview preview;
    final Edits edits=new Edits();
    final String[] adjustments={"filter","strength","rotation","light","contrast","smartOff"};
    ImageView undoButton,redoButton;
    HorizontalScrollView stripView;
    LinearLayout film;
    final ExecutorService thumbs=Executors.newSingleThreadExecutor();
    final android.util.LruCache<String,Bitmap> thumbnails=new android.util.LruCache<String,Bitmap>(6*1024*1024){
        protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    Edits.State snapshot(){
        Map<String,Integer> values=new HashMap<>();
        for(File page:pages)for(String key:adjustments)
            values.put(page.getName()+key,key.equals("strength")?strength(page):value(page,key));
        return new Edits.State(pages,index,values);
    }
    void checkpoint(){
        if(!pages.isEmpty())edits.save(snapshot());
    }
    void releaseUnused(boolean end){
        List<File> old=edits.unused(pages,end);
        if(!old.isEmpty())forgetPages(old);
    }
    void rewind(boolean redo){
        Edits.State state=edits.step(snapshot(),redo);
        if(state==null)return;
        pages.clear();pages.addAll(state.pages);index=state.index;
        SharedPreferences.Editor prefs=getPreferences(0).edit();
        for(Map.Entry<String,Integer> e:state.values.entrySet())prefs.putInt(e.getKey(),e.getValue());
        prefs.apply();
        tap(preview);show();
    }
    void navigate(int target){
        if(busy||target<0||target>=pages.size()||target==index)return;
        pageDirection=Integer.compare(target,index);index=target;tap(preview);show();
    }
    String thumbKey(File page){
        StringBuilder key=new StringBuilder(page.getName());
        for(String name:adjustments)key.append(':').append(name.equals("strength")?strength(page):value(page,name));
        return key.toString();
    }
    void thumbnail(ImageView view,File page){
        String key=thumbKey(page);
        if(key.equals(view.getTag()))return;
        view.setTag(key);
        Bitmap cached=thumbnails.get(key);
        if(cached!=null){view.setImageBitmap(cached);return;}
        view.setImageDrawable(null);
        thumbs.execute(()->{
            if(Thread.currentThread().isInterrupted())return;
            Bitmap b=thumbnails.get(key);
            if(b==null){
                if(!key.equals(thumbKey(page)))return;
                b=render(page,value(page,"filter"),strength(page),false,256);
                if(b==null||!key.equals(thumbKey(page)))return;
                thumbnails.put(key,b);
            }
            Bitmap result=b;
            runOnUiThread(()->{
                if(!isDestroyed()&&key.equals(view.getTag())&&key.equals(thumbKey(page)))view.setImageBitmap(result);
            });
        });
    }
    void visibleThumbs(){
        if(pages.size()<2||film.getChildCount()!=pages.size())return;
        int first=Math.max(0,stripView.getScrollX()/dp(54)-2);
        int end=Math.min(pages.size(),first+stripView.getWidth()/dp(54)+6);
        for(int i=0;i<film.getChildCount();i++){
            ImageView image=(ImageView)film.getChildAt(i);
            if(i>=first&&i<end)thumbnail(image,pages.get(i));
            else if(image.getTag()!=null){image.setTag(null);image.setImageDrawable(null);}
        }
    }
    void filmstrip(){
        undoButton.setEnabled(edits.canUndo());undoButton.setAlpha(edits.canUndo()?1f:.28f);
        redoButton.setEnabled(edits.canRedo());redoButton.setAlpha(edits.canRedo()?1f:.28f);
        stripView.setVisibility(pages.size()>1?View.VISIBLE:View.GONE);
        if(pages.size()<2){film.removeAllViews();return;}
        if(film.getChildCount()!=pages.size()){
            film.removeAllViews();
            for(int i=0;i<pages.size();i++){
                int target=i;
                ImageView image=new ImageView(this);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setPadding(dp(4),dp(4),dp(4),dp(4));
                image.setContentDescription(Lang.text(R.string.ui_page)+(i+1));
                image.setOnClickListener(v->navigate(target));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(48),dp(60));
                lp.setMargins(dp(3),dp(4),dp(3),dp(4));film.addView(image,lp);
            }
        }
        for(int i=0;i<film.getChildCount();i++){
            View v=film.getChildAt(i);boolean active=i==index;
            if(v.getBackground()!=null&&v.isSelected()==active)continue;
            v.setSelected(active);
            android.graphics.drawable.GradientDrawable bg=shape(active?(dark?0xff2b416e:0xffe7eeff):soft,9);
            if(active)bg.setStroke(dp(2),teal);
            v.setBackground(bg);
        }
        stripView.post(()->{
            if(index>=film.getChildCount()||isDestroyed())return;
            View active=film.getChildAt(index);
            stripView.scrollTo(active.getLeft()+(active.getWidth()-stripView.getWidth())/2,0);
            visibleThumbs();
        });
    }

    TextView status;
    int index;
    boolean busy;
    LinearLayout processing;
    TextView processingTitle;

    void processing(String title){
        if(processing==null){
            processing=column();
            processing.setGravity(Gravity.CENTER);
            processing.setClickable(true);
            processing.setBackgroundColor(mist);
            processingTitle=text(title,18,ink);
            processingTitle.setGravity(Gravity.CENTER);
            processing.addView(processingTitle,-1,dp(52));
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(true);
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(teal));
            processing.addView(bar,dp(192),dp(12));
            addContentView(processing,new ViewGroup.LayoutParams(-1,-1));
        }
        processingTitle.setText(title);
        processing.setVisibility(View.VISIBLE);
    }
    void hideProcessing(){
        if(processing!=null)processing.setVisibility(View.GONE);
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    int ink=0xff131820, teal=0xff2455ea, mist=0xffffffff, secondary=0xff697281;
    int surface=Color.WHITE,soft=0xfff0f2f6,lineColor=0xffdedede;
    boolean dark,haptics;
    int pageDirection;
    final Trash trash=new Trash(this);

    void configureTheme(){
        int mode=pref("theme",0);
        dark=mode==2||(mode==0&&(getResources().getConfiguration().uiMode&
            android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES);
        haptics=pref("haptics",1)==1;
        if(dark){
            setTheme(android.R.style.Theme_Material_NoActionBar);
            ink=0xfff3f5fa;secondary=0xffb2bdca;mist=0xff101216;
            surface=0xff1b1e24;soft=0xff292e37;lineColor=0xff373e49;teal=0xff4168d5;
        }
    }
    int tint(int color){
        if(!dark||color==ink||color==secondary)return color;
        if(color==Panel.RED||color==0xffbf302b)return 0xffff9197;
        if(color==Panel.GREEN)return 0xff7edbb6;
        if(color==0xff996009)return 0xffffcf85;
        if(color==0xff5437a5||color==0xff5842a8)return 0xffc2b3ff;
        return 0xffadc4ff;
    }
    void tap(View v){
        if(haptics)v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    void animateIn(View view,int distance){
        view.animate().cancel();view.setTranslationX(dp(distance));view.setAlpha(.65f);
        view.animate().translationX(0).alpha(1).setDuration(165)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    LinearLayout home,editor;
    FrameLayout stage;
    ImageView backPage,nextPage;
    int paper,kb;
    Bitmap shown;
    TextView text(String s,int size,int color){
        TextView t=new TextView(this);
        t.setText(s);t.setTextSize(size);t.setTextColor(color==teal?tint(teal):color);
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
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x242455ea),shape(primary?teal:surface,16),null));
        b.setOnClickListener(v->{if(!busy){tap(v);action.run();}});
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
    void camera(){camera(1);}
    void camera(int request){
        try{
            new File(getCacheDir(),"photo.jpg").delete();
            startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(MediaStore.EXTRA_OUTPUT,Capture.URI)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),request);
        }catch(Exception e){toast(Lang.text(R.string.ui_camera_unavailable));}
    }
    void scannerUnavailable(){
        new Panel(this,Lang.text(R.string.ui_scanner_unavailable),R.drawable.ic_camera,teal,true)
            .confirm(Lang.text(R.string.ui_take_a_photo_with_the_phone_camera),Lang.text(R.string.ui_open_camera),this::camera);
    }
    void scan(){scan(false);}
    void scan(boolean cards){
        Intent intent=new Intent(this,SmartCamera.class)
            .putExtra("previous",pref("resolution",2))
            .putExtra("limit",cards?Math.max(1,2-pages.size()):0);
        processing(Lang.text(R.string.ui_opening_camera));
        try{startActivityForResult(intent,cards?SmartCamera.REQUEST+1:SmartCamera.REQUEST);}
        catch(Exception e){hideProcessing();legacyScan(cards);}
    }
    void legacyScan(boolean cards){
        GmsDocumentScannerOptions.Builder builder=new GmsDocumentScannerOptions.Builder();
        if(cards)builder.setPageLimit(Math.max(1,2-pages.size()));
        GmsDocumentScannerOptions options=builder
            .setGalleryImportAllowed(false).setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE).build();
        busy=true;status.setVisibility(View.VISIBLE);status.setText(Lang.text(R.string.ui_starting_scanner));
        GmsDocumentScanning.getClient(options).getStartScanIntent(this)
          .addOnSuccessListener(this,sender->{
              if(returnRequested){finishWork();return;}busy=false;label();
              try{processing(Lang.text(R.string.ui_preparing_page));startIntentSenderForResult(sender,cards?Cards.REQUEST:5,null,0,0,0);}
              catch(Exception e){hideProcessing();scannerUnavailable();}
          }).addOnFailureListener(this,e->{if(returnRequested){finishWork();return;}busy=false;label();scannerUnavailable();});
    }
    final PdfTools pdfTools=new PdfTools(this);
    final Signatures signatures=new Signatures(this);
    void pick(){pick(2);}
    void pick(int request){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/jpeg","image/png"})
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,request<ERASE_FILE),request);
    }
    void remove(){
        new Panel(this,pages.size()==1?Lang.text(R.string.ui_delete_document):Lang.text(R.string.ui_delete_page)+(index+1)+"?",R.drawable.ic_delete,Panel.RED,true)
            .askDelete(()->{
                if(pages.size()==1){
                    remember();
                    ScanRecord item=new ScanRecord(activeId,activeTime,index,pages);
                    releaseUnused(true);
                    activeId=null;pages.clear();index=0;
                    trash.moveScan(item);tab(false);show();return;
                }
                checkpoint();
                pages.remove(index);index=Math.max(0,Math.min(index,pages.size()-1));
                show();
            });
    }
    private static final int[] EDGES={1600,2200,3000};
    private static final int[] JPG={80,90,95,100};
    int pref(String key,int fallback){return getPreferences(0).getInt(key,fallback);}
    int strength(File f){return pref(f.getName()+"strength",100);}
    void settings(){
        Panel p=new Panel(this,Lang.text(R.string.ui_settings),R.drawable.ic_effects,teal,false);
        boolean wasEnglish=Lang.english();
        Panel.Choice language=p.choose(Lang.text(R.string.ui_app_language),new String[]{"Bahasa Indonesia","English"},wasEnglish?1:0);
        int oldTheme=pref("theme",0);
        Panel.Choice theme=p.choose(Lang.text(R.string.ui_theme),new String[]{Lang.text(R.string.ui_system),Lang.text(R.string.ui_light),Lang.text(R.string.ui_dark)},oldTheme);
        Panel.Choice touch=p.choose(Lang.text(R.string.ui_haptic_feedback),new String[]{Lang.text(R.string.ui_off),Lang.text(R.string.ui_on)},haptics?1:0);
        Panel.Choice lock=p.choose(Lang.text(R.string.ui_app_lock),new String[]{Lang.text(R.string.ui_off),Lang.text(R.string.ui_biometrics_pin)},UnlockActivity.enabled(this)?1:0);
        SharedPreferences cameraPrefs=getSharedPreferences(ScanQuality.PREFS,MODE_PRIVATE);
        int qualityIndex=ScanQuality.index(cameraPrefs.getInt(ScanQuality.KEY,-1),pref("resolution",2));
        Panel.Choice captureQuality=p.choose(Lang.text(R.string.ui_camera_quality),ScanQuality.LABELS,qualityIndex);
        TextView pixels=text("",13,secondary);
        pixels.setPadding(dp(4),0,0,dp(6));
        p.content.addView(pixels,-1,-2);
        captureQuality.changed=i->pixels.setText(Lang.text(R.string.ui_up_to)+ScanQuality.EDGES[i]+" px");
        captureQuality.changed.accept(qualityIndex);
        Panel.Choice resolution=p.choose(Lang.text(R.string.ui_import_resolution),new String[]{"1600 px","2200 px","3000 px"},pref("resolution",2));
        Panel.Choice effect=p.choose(Lang.text(R.string.ui_default_effect),filters,pref("defaultFilter",0));
        TextView level=text("",14,ink);
        p.content.addView(level,-1,dp(32));
        SeekBar amount=new SeekBar(this);
        amount.setMax(100);amount.setProgress(pref("defaultStrength",100));
        level.setText(Lang.text(R.string.ui_intensity)+amount.getProgress()+"%");
        amount.setContentDescription(Lang.text(R.string.ui_default_intensity));
        amount.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));
        amount.setThumbTintList(android.content.res.ColorStateList.valueOf(teal));
        amount.setOnSeekBarChangeListener(new Slider(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){level.setText(Lang.text(R.string.ui_intensity)+n+"%");}
        });
        p.content.addView(amount,-1,dp(44));
        effect.changed=i->{int show=i==0?View.GONE:View.VISIBLE;level.setVisibility(show);amount.setVisibility(show);};
        effect.select(effect.selected);
        Panel.Choice quality=p.choose(Lang.text(R.string.ui_jpg_quality),new String[]{"80%","90%","95%","100%"},pref("jpg",2));
        Panel.Choice page=p.choose(Lang.text(R.string.ui_pdf_paper_size),new String[]{Lang.text(R.string.ui_original),"A4","F4"},pref("paper",0));
        p.note("A4  210 × 297 mm     ·     F4  210 × 330 mm");
        p.action(Lang.text(R.string.ui_save_changes),true,()->{
            boolean enable=lock.selected==1&&!UnlockActivity.enabled(this);
            if(enable&&androidx.biometric.BiometricManager.from(this).canAuthenticate(UnlockActivity.METHODS)
                    !=androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS){
                toast(Lang.text(R.string.ui_set_up_a_screen_lock_in_android_settings));return;
            }
            paper=page.selected;
            haptics=touch.selected==1;
            if(lock.selected==0)UnlockActivity.set(this,false);
            cameraPrefs.edit().putInt(ScanQuality.KEY,captureQuality.selected).apply();
            getPreferences(0).edit().putInt("theme",theme.selected).putInt("haptics",touch.selected).putInt("resolution",resolution.selected)
                .putInt("defaultFilter",effect.selected).putInt("defaultStrength",amount.getProgress())
                .putInt("jpg",quality.selected).putInt("paper",paper).apply();
            boolean refresh=theme.selected!=oldTheme||wasEnglish!=(language.selected==1);
            if(wasEnglish!=(language.selected==1))Lang.select(this,language.selected==1);
            p.close();
            if(enable){
                refreshAfterUnlock=refresh;
                startActivityForResult(new Intent(this,UnlockActivity.class),UnlockActivity.ENABLE);
            }else if(refresh)recreate();
            else toast(Lang.text(R.string.ui_settings_saved));
        });
        p.show();
    }
    abstract static class Slider implements SeekBar.OnSeekBarChangeListener{
        public void onStartTrackingTouch(SeekBar bar){}
        public void onStopTrackingTouch(SeekBar bar){}
    }
    SeekBar adjustment(LinearLayout group,String name,int initial){
        LinearLayout row=line(group);
        TextView label=text(name,14,ink);row.addView(label,dp(83),dp(48));
        SeekBar slider=new SeekBar(this);slider.setMax(200);
        slider.setContentDescription(name);slider.setProgress(initial+100);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(teal));
        row.addView(slider,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView number=text("",14,teal);number.setGravity(Gravity.CENTER);
        number.setContentDescription(Lang.text(R.string.ui_reset)+name);
        number.setOnClickListener(v->slider.setProgress(100));
        row.addView(number,dp(48),dp(48));slider.setTag(number);
        return slider;
    }
    void effects(){
        File page=current();
        if(page==null||shown==null)return;
        Dialog dialog=new Dialog(this,dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=column();
        body.setFitsSystemWindows(true);
        body.setBackgroundColor(mist);
        LinearLayout header=line(body);
        cell(header,button(Lang.text(R.string.ui_cancel),false,dialog::dismiss),46,1);
        TextView title=text(Lang.text(R.string.ui_effects),18,ink);title.setGravity(Gravity.CENTER);
        cell(header,title,46,1.3f);
        FrameLayout canvas=new FrameLayout(this);
        canvas.setBackgroundColor(soft);
        canvas.setPadding(dp(12),dp(10),dp(12),dp(10));
        body.addView(canvas,new LinearLayout.LayoutParams(-1,0,1));
        ImageView original=new ImageView(this),layer=new ImageView(this);
        FrameLayout composite=new FrameLayout(this);
        composite.addView(original,-1,-1);composite.addView(layer,-1,-1);
        canvas.addView(composite,-1,-1);
        ProgressBar loading=new ProgressBar(this);
        canvas.addView(loading,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER));
        LinearLayout controls=column();controls.setPadding(dp(16),dp(8),dp(16),dp(12));
        ScrollView sliders=new ScrollView(this){
            protected void onMeasure(int width,int height){
                int max=(int)(getResources().getDisplayMetrics().heightPixels*.45f);
                super.onMeasure(width,View.MeasureSpec.makeMeasureSpec(Math.min(max,View.MeasureSpec.getSize(height)),View.MeasureSpec.AT_MOST));
            }
        };
        sliders.addView(controls,-1,-2);body.addView(sliders,-1,-2);
        HorizontalScrollView list=new HorizontalScrollView(this);list.setHorizontalScrollBarEnabled(false);
        LinearLayout strip=new LinearLayout(this);list.addView(strip,-2,-2);controls.addView(list,-1,-2);
        TextView level=text("",15,ink);level.setGravity(Gravity.CENTER);
        controls.addView(level,-1,dp(36));
        SeekBar amount=new SeekBar(this);
        amount.setContentDescription(Lang.text(R.string.ui_effect_intensity));amount.setMax(100);amount.setProgress(strength(page));
        amount.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));
        amount.setThumbTintList(android.content.res.ColorStateList.valueOf(teal));
        controls.addView(amount,-1,dp(46));
        SeekBar light=adjustment(controls,Lang.text(R.string.ui_brightness),value(page,"light"));
        SeekBar contrast=adjustment(controls,Lang.text(R.string.ui_contrast),value(page,"contrast"));
        HorizontalScrollView smartBar=new HorizontalScrollView(this);
        smartBar.setHorizontalScrollBarEnabled(false);
        LinearLayout switches=new LinearLayout(this);
        smartBar.addView(switches,-2,-2);
        controls.addView(smartBar,1,new LinearLayout.LayoutParams(-1,dp(48)));
        String[] names={Lang.text(R.string.ui_shadows),Lang.text(R.string.ui_creases),Lang.text(R.string.ui_whiten),Lang.text(R.string.ui_sharpen),Lang.text(R.string.ui_noise),Lang.text(R.string.ui_keep_colors)};
        ImageView before=new ImageView(this);
        before.setVisibility(View.GONE);canvas.addView(before,-1,-1);
        TextView compare=text(Lang.text(R.string.ui_press_and_hold_to_compare),12,secondary);
        compare.setGravity(Gravity.CENTER);body.addView(compare,2,new LinearLayout.LayoutParams(-1,dp(26)));
        canvas.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN&&original.getDrawable()!=null){
                before.setImageDrawable(original.getDrawable());
                composite.setVisibility(View.INVISIBLE);before.setVisibility(View.VISIBLE);
                compare.setText(Lang.text(R.string.ui_before_effects));
            }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                before.setVisibility(View.GONE);before.setImageDrawable(null);
                composite.setVisibility(View.VISIBLE);
                compare.setText(Lang.text(R.string.ui_press_and_hold_to_compare));
            }
            return true;
        });
        class Preview {
            int disabled=value(page,"smartOff");
            void refreshSwitches(){
                for(int i=0;i<switches.getChildCount();i++){
                    Button b=(Button)switches.getChildAt(i);
                    boolean on=(disabled&(1<<i))==0;
                    b.setSelected(on);
                    b.setText((on?"✓  ":"")+names[i]);
                    b.setContentDescription(names[i]+(on?Lang.text(R.string.ui_on_89):Lang.text(R.string.ui_off_90)));
                    b.setTextColor(on?0xff145c50:secondary);
                    b.setBackground(shape(on?0xffdaf5ea:soft,20));
                }
            }
            void updateTone(){
                int b=light.getProgress()-100,c=contrast.getProgress()-100;
                ((TextView)light.getTag()).setText((b>0?"+":"")+b);
                ((TextView)contrast.getTag()).setText((c>0?"+":"")+c);
                float s=Tone.scale(c),k=Tone.offset(b,c);
                Paint paint=new Paint();
                paint.setColorFilter(new ColorMatrixColorFilter(new float[]{
                    s,0,0,0,k, 0,s,0,0,k, 0,0,s,0,k, 0,0,0,1,0}));
                composite.setLayerType(View.LAYER_TYPE_HARDWARE,paint);
                composite.setLayerPaint(paint);
            }
            int mode=value(page,"filter");
            volatile int generation=0;
            void blend(){
                int n=mode==0?0:amount.getProgress();
                layer.setAlpha(n/100f);
                level.setText(mode==0?Lang.text(R.string.ui_no_effects):Lang.text(R.string.ui_intensity)+n+"%");
                amount.setEnabled(mode!=0);
            }
            void select(int id){
                boolean same=mode==id&&original.getDrawable()!=null;
                mode=id;
                smartBar.setVisibility(id==SmartPaper.MODE?View.VISIBLE:View.GONE);
                refreshSwitches();
                int flags=disabled;
                int ticket=++generation;
                for(int i=0;i<strip.getChildCount();i++){
                    Button tab=(Button)strip.getChildAt(i);
                    boolean picked=((Integer)tab.getTag())==id;
                    tab.setSelected(picked);tab.setTextColor(picked?Color.WHITE:ink);
                    tab.setBackground(shape(picked?teal:soft,12));
                }
                list.post(()->list.smoothScrollTo(strip.findViewWithTag(Integer.valueOf(id)).getLeft()-dp(48),0));
                blend();if(!same)layer.setImageDrawable(null);
                loading.setVisibility(View.VISIBLE);
                worker.execute(()->{
                    if(ticket!=generation)return;
                    Bitmap base=render(page,0,0,true);
                    if(ticket!=generation)return;
                    Bitmap filtered=id==0?null:render(page,id,100,true,1350,flags);
                    runOnUiThread(()->{
                        if(ticket!=generation||!dialog.isShowing())return;
                        original.setImageBitmap(base);layer.setImageBitmap(filtered);
                        loading.setVisibility(View.GONE);
                    });
                });
            }
        }
        Preview live=new Preview();
        Slider tuning=new Slider(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){live.updateTone();}
        };
        light.setOnSeekBarChangeListener(tuning);contrast.setOnSeekBarChangeListener(tuning);
        live.updateTone();
        dialog.setOnDismissListener(d->live.generation++);
        amount.setOnSeekBarChangeListener(new Slider(){
            public void onProgressChanged(SeekBar b,int n,boolean user){live.blend();}
        });
        for(int i=0;i<names.length;i++){
            final int bit=1<<i;
            Button item=button(names[i],false,()->{
                live.disabled^=bit;live.select(SmartPaper.MODE);
            });
            item.setTextSize(13);item.setPadding(dp(13),0,dp(13),0);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,dp(40));
            params.setMargins(0,dp(6),dp(6),0);switches.addView(item,params);
        }
        for(int id:new int[]{0,SmartPaper.MODE,1,2,3,4}){
            Button tab=button(filters[id],false,()->live.select(id));
            tab.setTag(id);
            tab.setPadding(dp(14),0,dp(14),0);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(44));
            lp.setMargins(0,0,dp(6),0);strip.addView(tab,lp);
        }
        cell(header,button(Lang.text(R.string.ui_apply),true,()->{
            checkpoint();
            getPreferences(0).edit().putInt(page.getName()+"filter",live.mode)
                .putInt(page.getName()+"smartOff",live.disabled)
                .putInt(page.getName()+"strength",amount.getProgress())
                .putInt(page.getName()+"light",light.getProgress()-100)
                .putInt(page.getName()+"contrast",contrast.getProgress()-100).apply();
            dialog.dismiss();show();
        }),46,1.2f);
        dialog.setContentView(body);dialog.show();live.select(live.mode);
    }
    String activeId;
    long activeTime;
    SharedPreferences history;
    ArrayList<ScanRecord> scans=new ArrayList<>();
    boolean returnRequested;

    File scanDir(){return getDir("scans",MODE_PRIVATE);}
    void remember(){
        if(pages.isEmpty()){
            if(activeId!=null)history.edit().remove(activeId).apply();
            activeId=null;
            return;
        }
        if(activeId==null){
            activeId=UUID.randomUUID().toString();
            activeTime=System.currentTimeMillis();
        }
        ScanRecord item=new ScanRecord(activeId,activeTime,index,pages);
        history.edit().putString(activeId,item.encode()).apply();
    }
    void forgetPages(List<File> files){
        SharedPreferences.Editor e=getPreferences(0).edit();
        for(File f:files){
            for(String key:adjustments)e.remove(f.getName()+key);
        }
        e.apply();
        worker.execute(()->{for(File f:files)f.delete();});
    }
    void resumeScan(ScanRecord entry){
        for(File f:entry.pages)if(!f.isFile()){toast(Lang.text(R.string.ui_some_pages_are_unavailable));return;}
        activeId=entry.id;activeTime=entry.time;
        pages.clear();pages.addAll(entry.pages);index=entry.index;
        search.clearFocus();
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
        show();
    }
    void homeScreen(){
        if(busy){returnRequested=true;return;}
        returnRequested=false;
        remember();
        releaseUnused(true);
        activeId=null;pages.clear();index=0;
        tab(false);show();
    }
    void handleBack(){
        if(awaitingUnlock)return;
        if(trash.page!=null){trash.close();return;}
        if(!pages.isEmpty()||busy){homeScreen();return;}
        if(filesOnly||search.hasFocus()||search.length()>0){tab(false);return;}
        moveTaskToBack(true);
    }
    @Override public void onBackPressed(){handleBack();}
    @android.annotation.TargetApi(33)
    private void registerBack(){
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::handleBack);
    }
    void finishWork(){
        hideProcessing();
        busy=false;
        if(returnRequested)homeScreen();
    }
    String scanTitle(ScanRecord entry){
        return Lang.text(R.string.ui_scan)+new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",Lang.locale()).format(new java.util.Date(entry.time));
    }
    boolean displayScans(String q){
        int count=0;
        for(ScanRecord item:scans){
            String name=scanTitle(item);
            if(!name.toLowerCase(Locale.ROOT).contains(q))continue;
            if(count==0){
                TextView heading=text(Lang.text(R.string.ui_scan_history),21,ink);
                heading.setTypeface(Typeface.DEFAULT_BOLD);
                LinearLayout header=line(recent);
                header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
                if(q.isEmpty()){
                    TextView clear=text(Lang.text(R.string.ui_clear_history),14,tint(Panel.RED));
                    clear.setGravity(Gravity.CENTER);
                    clear.setPadding(dp(8),0,dp(8),0);
                    clickable(clear,()->new Panel(this,Lang.text(R.string.ui_clear_all_history),R.drawable.ic_delete,Panel.RED,true)
                        .askDelete(trash::clearHistory),Color.TRANSPARENT,16);
                    header.addView(clear,-2,dp(54));
                }else heading.setMinHeight(dp(54));
            }
            if(count++>=3&&!filesOnly&&q.isEmpty()){
                Button all=button(Lang.text(R.string.ui_view_all),false,()->tab(true));
                all.setTextColor(tint(teal));recent.addView(all,-1,dp(48));break;
            }
            LinearLayout row=line(recent);row.setPadding(0,dp(9),0,dp(9));
            ImageView mark=icon(R.drawable.ic_scan,teal);
            mark.setBackground(shape(soft,9));row.addView(mark,dp(46),dp(58));
            mark.setPadding(dp(2),dp(2),dp(2),dp(2));
            mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
            thumbnail(mark,item.pages.get(0));
            LinearLayout detail=column();detail.setPadding(dp(12),0,0,0);
            TextView title=text(name,15,ink);title.setTypeface(Typeface.create("sans-serif-medium",0));
            detail.addView(title,-1,-2);
            detail.addView(text(item.pages.size()+Lang.text(R.string.ui_pages_last_viewed_page)+(item.index+1),12,secondary),-1,-2);
            row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
            action(row,R.drawable.ic_more,Lang.text(R.string.ui_options_for)+name,()->{
                Panel menu=new Panel(this,name,R.drawable.ic_scan,teal,false);
                menu.row(Lang.text(R.string.ui_resume_editing),R.drawable.ic_pen,teal,()->resumeScan(item));
                menu.row(Lang.text(R.string.ui_remove_from_history),R.drawable.ic_delete,Panel.RED,()->
                    new Panel(this,Lang.text(R.string.ui_delete_scan),R.drawable.ic_delete,Panel.RED,true)
                        .askDelete(()->trash.moveScan(item)));
                menu.show();
            });
            clickable(row,()->resumeScan(item),Color.TRANSPARENT,12);
        }
        return count>0;
    }
    void menuButton(LinearLayout bar,boolean editing){
        ImageView anchor=icon(R.drawable.ic_more,ink);
        anchor.setContentDescription(editing?Lang.text(R.string.ui_document_options):Lang.text(R.string.ui_more));
        bar.addView(anchor,dp(48),dp(48));
        clickable(anchor,()->floatingMenu(anchor,editing),Color.TRANSPARENT,24);
    }
    void floatingMenu(View anchor,boolean editing){
        LinearLayout panel=column();
        panel.setPadding(dp(7),dp(7),dp(7),dp(7));
        ScrollView scroll=new ScrollView(this);
        scroll.addView(panel,-1,-2);
        int width=Math.min(dp(258),getWindow().getDecorView().getWidth()-dp(32));
        PopupWindow popup=new PopupWindow(scroll,width,-2,true);
        popup.setBackgroundDrawable(shape(surface,22));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(12));
        android.transition.TransitionSet enter=new android.transition.TransitionSet();
        enter.addTransition(new android.transition.Fade());
        enter.addTransition(new android.transition.ChangeBounds());
        popup.setEnterTransition(enter.setDuration(150));
        popup.setExitTransition(new android.transition.Fade().setDuration(100));
        class Menu {
            void row(int drawable,String label,Runnable task){
                int color=editing&&drawable==R.drawable.ic_delete?tint(Panel.RED):ink;
                LinearLayout item=line(panel);
                item.setPadding(dp(12),0,dp(10),0);
                item.addView(icon(drawable,color),dp(23),dp(23));
                TextView name=text(label,15,color);
                name.setPadding(dp(14),dp(13),0,dp(13));name.setMinHeight(dp(50));
                item.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                clickable(item,()->{popup.dismiss();task.run();},Color.TRANSPARENT,14);
            }
            void divider(){
                View rule=new View(MainActivity.this);rule.setBackgroundColor(lineColor);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);
                lp.setMargins(dp(12),dp(4),dp(12),dp(4));panel.addView(rule,lp);
            }
        }
        Menu menu=new Menu();
        if(editing&&pages.size()<=2)menu.row(R.drawable.ic_card,Lang.text(R.string.ui_arrange_cards_on_a4),()->new Cards(this).review());
        if(editing)menu.row(R.drawable.ic_toolbox,"PDF Toolbox",pdfTools::menu);
        if(!editing)menu.row(R.drawable.ic_delete,Lang.text(R.string.ui_trash),trash::show);
        menu.row(R.drawable.ic_effects,Lang.text(R.string.ui_settings),this::settings);
        menu.divider();
        if(editing)menu.row(R.drawable.ic_delete,Lang.text(R.string.ui_delete_page_111),this::remove);
        else{
            menu.row(R.drawable.ic_download,Lang.text(R.string.ui_check_for_updates),()->updates.check(true));
            menu.row(R.drawable.ic_history,Lang.text(R.string.ui_version_history),updates::history);
        }
        popup.showAsDropDown(anchor,0,dp(3),editing?Gravity.START:Gravity.END);
    }
    LinearLayout topHome,topEdit,actions,recent;
    ScrollView library;
    TextView pageInfo;

    android.graphics.drawable.Drawable glyph(int id,int color){
        android.graphics.drawable.Drawable d=getDrawable(id).mutate();
        d.setTint(color);return d;
    }
    void clickable(View v,Runnable action,int bg,int radius){
        v.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x250E4EE9),shape(bg,radius),null));
        v.setOnClickListener(view->{if(!busy){tap(view);action.run();}});
    }
    ImageView icon(int id,int color){
        ImageView v=new ImageView(this);v.setImageDrawable(glyph(id,color));
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);return v;
    }
    ImageView action(LinearLayout bar,int id,String desc,Runnable task){
        ImageView v=icon(id,ink);v.setContentDescription(desc);
        clickable(v,task,Color.TRANSPARENT,24);bar.addView(v,dp(48),dp(48));return v;
    }
    void tool(LinearLayout bar,int id,String name,Runnable task){
        LinearLayout item=column();item.setGravity(Gravity.CENTER);
        item.addView(icon(id,ink),dp(24),dp(28));
        TextView caption=text(name,12,ink);caption.setGravity(Gravity.CENTER);
        item.addView(caption,-1,dp(24));clickable(item,task,Color.TRANSPARENT,12);
        item.setMinimumWidth(dp(68));
        caption.setSingleLine(true);
        caption.setPadding(dp(6),0,dp(6),0);
        bar.addView(item,new LinearLayout.LayoutParams(-2,dp(68),1));
    }
    EditText search;
    LinearLayout shortcuts;
    ImageView startTab,filesTab,toolsTab;
    boolean filesOnly;
    ArrayList<File> savedDocs=new ArrayList<>();
    void tile(LinearLayout row,String title,int drawable,int color,Runnable task){
        LinearLayout group=column();group.setGravity(Gravity.CENTER);
        ImageView badge=icon(drawable,ink);
        badge.setBackground(shape(surface,25));
        group.addView(badge,dp(48),dp(48));
        TextView name=text(title,19,ink);
        name.setTypeface(Typeface.create("sans-serif-medium",0));
        name.setLetterSpacing(-.035f);name.setGravity(Gravity.CENTER);
        name.setPadding(0,dp(10),0,0);
        group.addView(name,-1,-2);
        int background=color;
        if(dark)background=color==0xffddf4fa?0xff173743:color==0xffe0f6df?0xff1a372d:
            color==0xfffff4bd?0xff40351f:surface;
        clickable(group,task,background,25);
        if(color==0xfff8f8f8){
            android.graphics.drawable.GradientDrawable outline=shape(Color.TRANSPARENT,25);
            outline.setStroke(dp(1),lineColor);group.setForeground(outline);
        }
        cell(row,group,128,1);
    }
    void tab(boolean files){
        if(filesOnly!=files&&library.isLaidOut())animateIn(library,files?14:-14);
        filesOnly=files;
        shortcuts.setVisibility(files?View.GONE:View.VISIBLE);
        selectTab(files?filesTab:startTab);
        search.clearFocus();search.setText("");
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
        library.scrollTo(0,0);
    }
    void dashboard(){
        home.setFocusableInTouchMode(true);
        shortcuts=column();home.addView(shortcuts,-1,-2);
        TextView greeting=text(Lang.text(R.string.ui_hello_where_to_start),38,ink);
        greeting.setTypeface(Typeface.DEFAULT_BOLD);greeting.setLetterSpacing(-.05f);
        greeting.setPadding(dp(7),dp(18),0,dp(50));
        shortcuts.addView(greeting,-1,-2);
        LinearLayout first=line(shortcuts),second=line(shortcuts);
        tile(first,Lang.text(R.string.ui_scan_115),R.drawable.ic_scan,0xffddf4fa,this::scan);
        tile(first,Lang.text(R.string.ui_import),R.drawable.ic_import_doc,0xfff8f8f8,this::pick);
        tile(second,Lang.text(R.string.ui_convert),R.drawable.ic_convert,0xffe0f6df,()->pick(6));
        tile(second,Lang.text(R.string.ui_folders),R.drawable.ic_folder,0xfffff4bd,this::folders);
        LinearLayout toolbox=new LinearLayout(this);
        toolbox.setGravity(Gravity.CENTER_VERTICAL);
        toolbox.setPadding(dp(14),dp(12),dp(16),dp(12));
        ImageView toolboxIcon=icon(R.drawable.ic_toolbox,tint(0xff5437a5));
        toolboxIcon.setBackground(shape(surface,24));
        toolbox.addView(toolboxIcon,dp(48),dp(48));
        TextView toolboxTitle=text("PDF Toolbox",19,ink);
        toolboxTitle.setTypeface(Typeface.create("sans-serif-medium",0));
        toolboxTitle.setLetterSpacing(-.025f);
        toolboxTitle.setPadding(dp(14),0,dp(4),0);
        toolbox.addView(toolboxTitle,new LinearLayout.LayoutParams(0,-2,1));
        toolbox.addView(icon(R.drawable.ic_next,tint(0xff5437a5)),dp(20),dp(20));
        clickable(toolbox,pdfTools::menu,dark?0xff302747:0xffeee8ff,24);
        LinearLayout.LayoutParams toolboxLayout=new LinearLayout.LayoutParams(-1,-2);
        toolboxLayout.setMargins(dp(3),dp(4),dp(3),0);
        shortcuts.addView(toolbox,toolboxLayout);
        search=new EditText(this);
        search.setSingleLine();search.setTextSize(15);search.setTextColor(ink);
        search.setHint(Lang.text(R.string.ui_search_documents_or_folders));search.setHintTextColor(secondary);
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(glyph(R.drawable.ic_search,ink),null,null,null);
        search.setCompoundDrawablePadding(dp(10));search.setPadding(dp(16),0,dp(12),0);
        android.graphics.drawable.GradientDrawable field=shape(surface,28);
        field.setStroke(dp(1),lineColor);search.setBackground(field);
        LinearLayout.LayoutParams bounds=new LinearLayout.LayoutParams(-1,dp(52));
        bounds.setMargins(dp(3),dp(14),dp(3),dp(4));home.addView(search,bounds);
        recent=column();recent.setPadding(dp(7),0,dp(7),0);home.addView(recent,-1,-2);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable s){displayFiles();}
        });
        search.setOnFocusChangeListener((v,focus)->{
            if(focus)library.post(()->library.smoothScrollTo(0,search.getTop()-dp(8)));
        });
    }
    static final int ERASE_FILE=12, SIGN_FILE=13, OCR_FILE=14;

    void selectTab(ImageView active){
        for(ImageView item:new ImageView[]{startTab,filesTab,toolsTab}){
            boolean selected=item==active;
            if(selected&&!item.isSelected()&&item.isLaidOut()){
                item.setScaleX(.88f);item.setScaleY(.88f);
                item.animate().scaleX(1).scaleY(1).setDuration(160).start();
            }
            item.setBackground(shape(selected?Color.WHITE:Color.TRANSPARENT,24));
            item.setColorFilter(selected?Color.BLACK:Color.WHITE);
            item.setSelected(selected);
        }
    }

    void openTools(){
        search.clearFocus();
        getSystemService(android.view.inputmethod.InputMethodManager.class)
            .hideSoftInputFromWindow(search.getWindowToken(),0);
        Panel p=new Panel(this,Lang.text(R.string.ui_tools),R.drawable.ic_tools,teal,false);
        p.row(Lang.text(R.string.ui_scan_card),R.drawable.ic_card,teal,()->scan(true));
        p.row("PDF Toolbox",R.drawable.ic_toolbox,0xff5437a5,pdfTools::menu);
        p.row(Lang.text(R.string.ui_eraser),R.drawable.ic_eraser,Panel.GREEN,()->pick(ERASE_FILE));
        p.row(Lang.text(R.string.ui_sign_stamp),R.drawable.ic_pen,0xff5842a8,()->pick(SIGN_FILE));
        p.row(Lang.text(R.string.ui_copy_text_ocr),R.drawable.ic_ocr,teal,()->pick(OCR_FILE));
        selectTab(toolsTab);
        p.dialog.setOnDismissListener(v->selectTab(filesOnly?filesTab:startTab));
        p.show();
    }
    void navigation(){
        actions=line(root);actions.setPadding(dp(7),dp(8),dp(7),dp(10));
        LinearLayout pill=new LinearLayout(this);
        pill.setBackground(shape(Color.BLACK,36));pill.setPadding(dp(6),dp(6),dp(6),dp(6));
        actions.addView(pill,-2,-2);
        startTab=action(pill,R.drawable.ic_grid,Lang.text(R.string.ui_home),()->tab(false));
        filesTab=action(pill,R.drawable.ic_doc,Lang.text(R.string.ui_saved_documents),()->tab(true));
        toolsTab=action(pill,R.drawable.ic_tools,Lang.text(R.string.ui_tools),this::openTools);
        actions.setGravity(Gravity.CENTER);
        tab(false);
    }
    int listGeneration;
    void recentFiles(){
        int generation=++listGeneration;
        worker.execute(()->{
            ArrayList<ScanRecord> records=new ArrayList<>();
            File root=scanDir();
            for(Map.Entry<String,?> entry:history.getAll().entrySet()){
                if(entry.getKey().startsWith(Trash.PREFIX))continue;
                ScanRecord item=ScanRecord.decode(entry.getKey(),(String)entry.getValue(),root);
                if(item!=null)records.add(item);
            }
            records.sort((a,b)->Long.compare(b.time,a.time));
            File[] dirs=new File(getFilesDir(),"Dokumen").listFiles(File::isDirectory);
            ArrayList<File> docs=new ArrayList<>();
            if(dirs!=null)for(File dir:dirs){
                File[] files=dir.listFiles(f->f.getName().endsWith(".pdf"));
                if(files!=null)Collections.addAll(docs,files);
            }
            docs.sort((a,b)->Long.compare(b.lastModified(),a.lastModified()));
            runOnUiThread(()->{
                if(isDestroyed()||generation!=listGeneration)return;
                scans=records;savedDocs=docs;displayFiles();
            });
        });
    }
    void displayFiles(){
        recent.removeAllViews();
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        ArrayList<File> docs=new ArrayList<>();
        boolean anyScan=displayScans(q);
        for(File file:savedDocs){
            if((file.getName()+" "+file.getParentFile().getName()).toLowerCase(Locale.ROOT).contains(q))docs.add(file);
        }
        if(docs.isEmpty()){
            if(!anyScan&&(!q.isEmpty()||filesOnly)){
                TextView empty=text(q.isEmpty()?Lang.text(R.string.ui_no_documents_yet):Lang.text(R.string.ui_no_documents_found),15,secondary);
                empty.setGravity(Gravity.CENTER);recent.addView(empty,-1,dp(90));
            }
            return;
        }
        TextView heading=text(!q.isEmpty()?Lang.text(R.string.ui_search_results):filesOnly?Lang.text(R.string.ui_saved_pdfs):Lang.text(R.string.ui_recent_pdfs),21,ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);recent.addView(heading,-1,dp(58));
        int limit=filesOnly||!q.isEmpty()?docs.size():Math.min(10,docs.size());
        for(File doc:docs.subList(0,limit)){
            LinearLayout row=line(recent);row.setPadding(0,dp(12),0,dp(12));
            ImageView symbol=icon(R.drawable.ic_doc,teal);
            symbol.setBackground(shape(soft,9));row.addView(symbol,dp(44),dp(52));
            LinearLayout detail=column();detail.setPadding(dp(14),0,0,0);
            TextView name=text(doc.getName(),15,ink);
            name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setTypeface(Typeface.create("sans-serif-medium",0));
            detail.addView(name,-1,dp(25));
            String date=new java.text.SimpleDateFormat("dd MMM yyyy",Lang.locale()).format(new java.util.Date(doc.lastModified())).toString();
            TextView meta=text(doc.getParentFile().getName()+"  ·  "+date+"  ·  "+((doc.length()+1023)/1024)+" KB",12,secondary);
            meta.setSingleLine();detail.addView(meta,-1,dp(22));
            row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
            row.addView(icon(R.drawable.ic_next,secondary),dp(18),dp(20));
            clickable(row,()->onActivityResult(2,RESULT_OK,new Intent().setData(Uri.fromFile(doc))),Color.TRANSPARENT,8);
            View rule=new View(this);rule.setBackgroundColor(lineColor);recent.addView(rule,-1,1);
        }
    }
    void addPage(){
        Panel p=new Panel(this,Lang.text(R.string.ui_add_page),R.drawable.ic_add,teal,false);
        LinearLayout pair=line(p.content);
        tile(pair,Lang.text(R.string.ui_scan_115),R.drawable.ic_scan,0xffddf4fa,()->{p.close();scan();});
        tile(pair,Lang.text(R.string.ui_import),R.drawable.ic_import_doc,0xffe0f6df,()->{p.close();pick();});
        p.show();
    }
    final Updates updates=new Updates(this);
    boolean paused=true;
    boolean isStoppedForUpdate(){return paused||awaitingUnlock;}
    boolean awaitingUnlock,refreshAfterUnlock;
    @Override protected void onStart(){
        super.onStart();
        awaitingUnlock=UnlockActivity.enter(this,awaitingUnlock);
    }
    @Override protected void onStop(){
        UnlockActivity.leave(this);super.onStop();
    }
    protected void onPause(){paused=true;super.onPause();}
    protected void onResume(){
        paused=false;
        super.onResume();
        if(!awaitingUnlock&&!isFinishing())updates.resume();
    }
    void initLayout(){
        topHome=line(root);topHome.setPadding(dp(6),dp(5),0,dp(5));
        TextView brand=text(getString(R.string.scndoc_name),29,ink);brand.setSingleLine();brand.setAutoSizeTextTypeUniformWithConfiguration(14,29,1,android.util.TypedValue.COMPLEX_UNIT_SP);brand.setTypeface(Typeface.DEFAULT_BOLD);brand.setLetterSpacing(-.05f);
        topHome.addView(brand,new LinearLayout.LayoutParams(0,dp(56),1));

        menuButton(topHome,false);
        topEdit=line(root);
        action(topEdit,R.drawable.ic_prev,Lang.text(R.string.ui_back_to_home),this::homeScreen);
        menuButton(topEdit,true);
        pageInfo=text("",13,ink);pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setSingleLine();pageInfo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pageInfo.setTypeface(Typeface.create("sans-serif-medium",0));
        topEdit.addView(pageInfo,new LinearLayout.LayoutParams(0,dp(58),1));
        action(topEdit,R.drawable.ic_folder,Lang.text(R.string.ui_save_to_folder),this::folders);
        action(topEdit,R.drawable.ic_share,Lang.text(R.string.ui_share),this::shareMenu);
        Button exportButton=button(Lang.text(R.string.ui_export),true,this::exportMenu);
        topEdit.addView(exportButton,dp(82),dp(40));
        status=text("",13,teal);status.setVisibility(View.GONE);status.setGravity(Gravity.CENTER);root.addView(status,-1,-2);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        stage=new FrameLayout(this);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        library=new ScrollView(this);library.setFillViewport(true);library.setVerticalScrollBarEnabled(false);
        home=column();home.setGravity(Gravity.TOP);
        library.addView(home,-1,-2);stage.addView(library,-1,-1);
        dashboard();
        preview=new PagePreview(this,direction->navigate(index+direction));preview.setPadding(dp(12),dp(12),dp(12),dp(12));
        preview.setBackground(shape(soft,12));
        preview.setContentDescription(Lang.text(R.string.ui_page_preview));stage.addView(preview,-1,-1);
        editor=column();root.addView(editor,-1,-2);
        stripView=new HorizontalScrollView(this);stripView.setHorizontalScrollBarEnabled(false);
        stripView.setOnScrollChangeListener((v,x,y,ox,oy)->visibleThumbs());
        film=new LinearLayout(this);film.setGravity(Gravity.CENTER);
        stripView.setFillViewport(true);stripView.addView(film,-2,-2);
        editor.addView(stripView,-1,dp(68));
        LinearLayout nav=line(editor);nav.setGravity(Gravity.CENTER);
        undoButton=action(nav,R.drawable.ic_undo,Lang.text(R.string.ui_undo),()->rewind(false));
        nav.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        backPage=action(nav,R.drawable.ic_prev,Lang.text(R.string.ui_previous_page),()->{navigate(index-1);});
        TextView counter=text("",14,ink);counter.setGravity(Gravity.CENTER);counter.setTag("counter");
        nav.addView(counter,dp(88),dp(52));
        nextPage=action(nav,R.drawable.ic_next,Lang.text(R.string.ui_next_page),()->{navigate(index+1);});
        nav.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        redoButton=action(nav,R.drawable.ic_redo,Lang.text(R.string.ui_redo),()->rewind(true));
        View rule=new View(this);rule.setBackgroundColor(lineColor);editor.addView(rule,-1,dp(1));
        HorizontalScrollView strip=new HorizontalScrollView(this);
        strip.setFillViewport(true);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout tools=new LinearLayout(this);
        strip.addView(tools,-2,-2);
        editor.addView(strip,-1,dp(68));
        tool(tools,R.drawable.ic_crop,Lang.text(R.string.ui_crop),()->annotate(true));
        tool(tools,R.drawable.ic_rotate,Lang.text(R.string.ui_rotate),()->edit("rotation",90));
        tool(tools,R.drawable.ic_effects,Lang.text(R.string.ui_effects),this::effects);
        tool(tools,R.drawable.ic_eraser,Lang.text(R.string.ui_erase),()->annotate(false,true));
        tool(tools,R.drawable.ic_ocr,Lang.text(R.string.ui_text),this::ocr);
        tool(tools,R.drawable.ic_pen,Lang.text(R.string.ui_sign_stamp),signatures::menu);
        tool(tools,R.drawable.ic_add,Lang.text(R.string.ui_add),this::addPage);
        navigation();
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        worker.execute(this::clearOldShares);
        configureTheme();
        getWindow().setStatusBarColor(mist);
        getWindow().setNavigationBarColor(mist);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root=column();root.setBackgroundColor(mist);
        root.setOnApplyWindowInsetsListener((v,w)->{
            v.setPadding(dp(13)+w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop()+dp(8),dp(13)+w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom()+dp(10));return w;
        });
        setContentView(root);
        paper=pref("paper",0);
        history=getSharedPreferences("scan-history",MODE_PRIVATE);
        initLayout();
        if(Build.VERSION.SDK_INT>=33)registerBack();
        if(state!=null){
            paper=state.getInt("paper");kb=state.getInt("kb");
            String prepared=state.getString("prepared");
            if(prepared!=null&&prepared.matches("toolbox[0-9]+[.](pdf|zip)"))pdfTools.pending=new File(getCacheDir(),prepared);
            String id=state.getString("activeScan");
            if(id!=null){
                ScanRecord saved=ScanRecord.decode(id,history.getString(id,null),scanDir());
                if(saved!=null){resumeScan(saved);return;}
            }
        }
        show();
        if(state!=null&&state.getBoolean("trashOpen"))trash.show();
    }
    final String[] filters={Lang.text(R.string.ui_original),Lang.text(R.string.ui_grayscale),Lang.text(R.string.ui_photocopy),Lang.text(R.string.ui_contrast),Lang.text(R.string.ui_clean),Lang.text(R.string.ui_smart)};
    void label(){
        boolean empty=pages.isEmpty();
        filmstrip();
        topHome.setVisibility(empty?View.VISIBLE:View.GONE);
        topEdit.setVisibility(empty?View.GONE:View.VISIBLE);
        actions.setVisibility(empty?View.VISIBLE:View.GONE);
        library.setVisibility(empty?View.VISIBLE:View.GONE);
        preview.setVisibility(empty?View.GONE:View.VISIBLE);
        editor.setVisibility(empty?View.GONE:View.VISIBLE);
        backPage.setAlpha(index==0?.35f:1f);nextPage.setAlpha(index+1>=pages.size()?.35f:1f);
        status.setVisibility(View.GONE);status.setText("");
        if(empty)recentFiles();
        else{
            int mode=value(current(),"filter");
            pageInfo.setText(filters[mode]+(mode==0?"":" "+strength(current())+"%"));
            ((TextView)editor.findViewWithTag("counter")).setText((index+1)+" / "+pages.size());
        }
    }
    void annotate(boolean crop){annotate(crop,false);}
    void annotate(boolean crop,boolean erase){
        if(shown==null)return;
        Markup m=erase?new Eraser(this,shown):new Markup(this,shown,crop);
        Dialog d=new Dialog(this,dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout body=column();body.setFitsSystemWindows(true);
        TextView guide=text(erase?Lang.text(R.string.ui_brush_over_the_area_to_erase):crop?Lang.text(R.string.ui_drag_the_four_page_corners):Lang.text(R.string.ui_sign_directly_in_the_signature_area),16,ink);
        guide.setGravity(Gravity.CENTER);body.addView(guide,-1,dp(54));
        body.addView(m,new LinearLayout.LayoutParams(-1,0,1));
        if(erase){
            LinearLayout sizes=line(body);
            TextView label=text(Lang.text(R.string.ui_brush_size),14,ink);
            label.setPadding(dp(16),0,0,0);sizes.addView(label);
            SeekBar brush=new SeekBar(this);
            brush.setContentDescription(Lang.text(R.string.ui_brush_size));brush.setMax(95);brush.setProgress(35);
            brush.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar b){}
                public void onStopTrackingTouch(SeekBar b){}
                public void onProgressChanged(SeekBar b,int v,boolean user){
                    m.pen.setStrokeWidth((v+5)/1000f);m.invalidate();
                }
            });
            sizes.addView(brush,new LinearLayout.LayoutParams(0,dp(52),1));
        }
        LinearLayout bar=line(body);
        cell(bar,button(Lang.text(R.string.ui_cancel),false,d::dismiss),52,1);
        if(crop)cell(bar,button("Auto",false,m::detect),52,1);
        cell(bar,button(Lang.text(R.string.ui_reset_166),false,m::reset),52,1);
        cell(bar,button(Lang.text(R.string.ui_apply),true,()->{
            if(crop&&!Paper.valid(m.corners)){toast(Lang.text(R.string.ui_check_the_corners));return;}
            if(!crop&&(erase?((Eraser)m).selected.isEmpty():m.strokes.isEmpty())){toast(erase?Lang.text(R.string.ui_select_an_area_first):Lang.text(R.string.ui_add_a_signature_first));return;}
            File sourcePage=current();
            if(crop||erase)processing(erase?Lang.text(R.string.ui_erasing):Lang.text(R.string.ui_straightening_edges));
            d.dismiss();busy=true;
            worker.execute(()->{
                ArrayList<File> output=new ArrayList<>();
                try{
                    // Apply geometry to unfiltered pixels. Rotation is already rendered.
                    boolean adjusted=(crop||erase) && (value(sourcePage,"filter")!=0 ||
                        value(sourcePage,"light")!=0 || value(sourcePage,"contrast")!=0);
                    Bitmap raw=adjusted?render(sourcePage,0,0,true,0):m.page;
                    if(raw==null)throw new IOException();
                    try { append(m.apply(raw),output); }
                    finally { if(raw!=m.page)raw.recycle(); }
                    if(crop||erase){
                        android.content.SharedPreferences.Editor e=getPreferences(0).edit();
                        for(String key:adjustments)if(!key.equals("rotation"))
                            e.putInt(output.get(0).getName()+key,key.equals("strength")?
                                strength(sourcePage):value(sourcePage,key));
                        e.apply();
                    }
                    runOnUiThread(()->{
                        checkpoint();pages.set(index,output.get(0));show();
                    });
                }catch(Exception e){runOnUiThread(()->{finishWork();toast(Lang.text(R.string.ui_could_not_apply_changes));});}
            });
        }),52,1.4f);
        drawing=d;d.setOnDismissListener(v->drawing=null);d.setContentView(body);d.show();
        if(crop)m.detect();
    }
    void ocr(){
        if(shown==null)return;
        busy=true;status.setVisibility(View.VISIBLE);status.setText(Lang.text(R.string.ui_reading_text));
        TextRecognizer client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        client.process(InputImage.fromBitmap(shown,0)).addOnCompleteListener(task->{
            client.close();if(returnRequested){finishWork();return;}busy=false;label();
            if(isDestroyed()||isFinishing())return;
            if(!task.isSuccessful()||task.getResult().getText().trim().isEmpty()){toast(Lang.text(R.string.ui_no_text_detected));return;}
            Panel p=new Panel(this,Lang.text(R.string.ui_ocr_results),R.drawable.ic_ocr,0xff6544bb,false);
            EditText result=p.input(Lang.text(R.string.ui_scanned_text),true);
            result.setText(task.getResult().getText());
            p.action(Lang.text(R.string.ui_copy_text),true,()->{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("scndoc",result.getText().toString()));
                p.close();toast(Lang.text(R.string.ui_text_copied));
            });
            p.show();
        });
    }
    void folders(){
        File base=new File(getFilesDir(),"Dokumen");base.mkdirs();
        File[] dirs=base.listFiles(File::isDirectory);
        if(dirs==null){toast(Lang.text(R.string.ui_could_not_open_folder));return;}
        Arrays.sort(dirs);
        Panel p=new Panel(this,Lang.text(R.string.ui_folders),R.drawable.ic_folder,0xff996009,false);
        if(dirs.length==0)p.note(Lang.text(R.string.ui_create_a_folder_to_save_pdfs_on_this_device));
        for(File dir:dirs)p.row(dir.getName(),R.drawable.ic_folder,0xff996009,()->openFolder(dir));
        p.action(Lang.text(R.string.ui_create_folder),true,()->{
            p.close();
            Panel create=new Panel(this,Lang.text(R.string.ui_new_folder),R.drawable.ic_folder,teal,true);
            EditText input=create.input(Lang.text(R.string.ui_folder_name),false);
            TextView error=text("",13,Panel.RED);
            error.setVisibility(View.GONE);create.content.addView(error,-1,-2);
            create.action(Lang.text(R.string.ui_cancel),false,create::close);
            create.action(Lang.text(R.string.ui_create),true,()->{
                String name=input.getText().toString().trim();
                File dir=new File(base,name);
                if(name.isEmpty()||name.contains("/")||name.startsWith(".")||name.indexOf(0)>=0){
                    error.setText(Lang.text(R.string.ui_avoid_slashes_and_leading_periods));
                }else if(dir.mkdir()||dir.isDirectory()){
                    create.close();openFolder(dir);return;
                }else error.setText(Lang.text(R.string.ui_could_not_create_folder));
                error.setVisibility(View.VISIBLE);
            });
            create.show();
        });
        p.show();
    }
    void openFolder(File dir){
        File[] docs=dir.listFiles(f->f.getName().endsWith(".pdf"));
        if(docs==null){toast(Lang.text(R.string.ui_could_not_open_folder));return;}
        Arrays.sort(docs,Collections.reverseOrder());
        Panel p=new Panel(this,dir.getName(),R.drawable.ic_folder,teal,false);
        if(docs.length==0)p.note(Lang.text(R.string.ui_this_folder_is_empty));
        for(File doc:docs)p.row(doc.getName(),R.drawable.ic_doc,teal,()->{
            Panel file=new Panel(this,doc.getName(),R.drawable.ic_doc,teal,false);
            file.note(dir.getName()+"   ·   "+((doc.length()+1023)/1024)+" KB");
            file.row(Lang.text(R.string.ui_add_to_editor),R.drawable.ic_add,teal,()->onActivityResult(2,RESULT_OK,new Intent().setData(Uri.fromFile(doc))));
            file.row(Lang.text(R.string.ui_delete_pdf),R.drawable.ic_delete,Panel.RED,()->
                new Panel(this,Lang.text(R.string.ui_delete_pdf_190),R.drawable.ic_delete,Panel.RED,true)
                .askDelete(()->{
                    toast(trash.movePdf(doc,false)?Lang.text(R.string.ui_moved_to_trash):Lang.text(R.string.ui_could_not_move_pdf));
                    if(pages.isEmpty())recentFiles();
                }));
            file.show();
        });
        p.action(Lang.text(R.string.ui_back_193),false,()->{p.close();folders();});
        if(!pages.isEmpty())p.action(Lang.text(R.string.ui_save_here),true,()->{p.close();exportMenu(dir);});
        p.show();
    }
    void clearOldShares(){
        File[] files=new File(getCacheDir(),"shares").listFiles();
        long cutoff=System.currentTimeMillis()-86400000L;
        if(files!=null)for(File file:files)if(file.lastModified()<cutoff)file.delete();
    }
    void shareMenu(){
        if(current()==null)return;
        Panel panel=new Panel(this,Lang.text(R.string.ui_share),R.drawable.ic_share,Panel.GREEN,false);
        panel.action(Lang.text(R.string.ui_pdf_all_pages)+pages.size()+")",true,()->{panel.close();shareDocument(true);});
        panel.action(Lang.text(R.string.ui_jpg_page)+(index+1),false,()->{panel.close();shareDocument(false);});
        panel.show();
    }
    void shareDocument(boolean pdf){
        if(busy||current()==null)return;
        busy=true;
        processing(Lang.text(R.string.ui_preparing)+(pdf?"PDF":"JPG")+"…");
        worker.execute(()->{
            File file=null;
            try{
                clearOldShares();
                File dir=new File(getCacheDir(),"shares");
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
                file=File.createTempFile("scndoc-",pdf?".pdf":".jpg",dir);
                try(OutputStream out=new FileOutputStream(file)){
                    writeDocument(out,pdf,1f,JPG[pref("jpg",2)]);
                }
                Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".updates",file);
                Intent send=new Intent(Intent.ACTION_SEND)
                    .setType(pdf?"application/pdf":"image/jpeg")
                    .putExtra(Intent.EXTRA_STREAM,uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(ClipData.newRawUri("scndoc",uri));
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    boolean cancelled=returnRequested;
                    finishWork();
                    if(cancelled||!hasWindowFocus())return;
                    try{startActivity(Intent.createChooser(send,Lang.text(R.string.ui_share)));}
                    catch(ActivityNotFoundException e){toast(Lang.text(R.string.ui_no_sharing_apps_available));}
                });
            }catch(IOException|RuntimeException|OutOfMemoryError e){
                if(file!=null)file.delete();
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    finishWork();
                    toast(Lang.text(R.string.ui_could_not_prepare_document));
                });
            }
        });
    }
    void exportMenu(){exportMenu(null);}
    void exportMenu(File dir){
        Panel p=new Panel(this,Lang.text(R.string.ui_export),R.drawable.ic_convert,Panel.GREEN,false);
        Panel.Choice format=p.choose("Format",dir==null?new String[]{"PDF","JPG"}:new String[]{"PDF"},0);
        TextView info=text("",14,secondary);p.content.addView(info,-1,-2);
        Panel.Choice size=p.choose(Lang.text(R.string.ui_paper_size),new String[]{Lang.text(R.string.ui_original),"A4","F4"},paper);
        format.changed=i->{
            size.box.setVisibility(i==0?View.VISIBLE:View.GONE);
            info.setText(i==0?Lang.text(R.string.ui_all_pages)+pages.size()+")":Lang.text(R.string.ui_only_page)+(index+1));
        };
        format.select(0);
        p.title(Lang.text(R.string.ui_file_size));
        EditText target=p.input(Lang.text(R.string.ui_target_kb_optional),false);
        target.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if(kb>0)target.setText(String.valueOf(kb));
        p.note(Lang.text(R.string.ui_leave_blank_to_keep_the_original_quality_the));
        TextView error=text("",13,Panel.RED);error.setVisibility(View.GONE);p.content.addView(error,-1,-2);
        p.action(Lang.text(R.string.ui_save),true,()->{
            try{kb=target.length()==0?0:Integer.parseInt(target.getText().toString());}
            catch(NumberFormatException e){error.setText(Lang.text(R.string.ui_enter_a_valid_size_in_kb));error.setVisibility(View.VISIBLE);return;}
            paper=size.selected;p.close();
            if(dir==null)save(format.selected==0?3:4);
            else onActivityResult(3,RESULT_OK,new Intent().setData(Uri.fromFile(new File(dir,"scndoc-"+System.currentTimeMillis()+".pdf"))));
        });
        p.show();
    }
    protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putInt("paper",paper);out.putInt("kb",kb);
        out.putString("activeScan",activeId);
        out.putBoolean("trashOpen",trash.page!=null);
        if(pdfTools.pending!=null)out.putString("prepared",pdfTools.pending.getName());
    }
    File current(){return pages.isEmpty()?null:pages.get(index);}
    private Dialog drawing;
    private TextView banner;
    void toast(String s){
        if(isFinishing()||isDestroyed())return;
        ViewGroup decor=(ViewGroup)(drawing!=null?drawing.getWindow():getWindow()).getDecorView();
        if(banner!=null)decor.removeView(banner);
        TextView note=text(s,14,Color.WHITE);banner=note;
        note.setGravity(Gravity.CENTER);note.setPadding(dp(20),dp(13),dp(20),dp(13));
        note.setBackground(shape(ink,24));note.setElevation(dp(6));
        note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        lp.setMargins(dp(20),0,dp(20),dp(90)+root.getPaddingBottom());
        decor.addView(note,lp);note.setAlpha(0);note.setTranslationY(dp(10));
        note.animate().alpha(1).translationY(0).setDuration(170).start();
        note.postDelayed(()->note.animate().alpha(0).setDuration(160).withEndAction(()->{
            decor.removeView(note);if(banner==note)banner=null;
        }).start(),3000);
    }
    void save(int request){
        if(current()==null){toast(Lang.text(R.string.ui_add_a_page_first));return;}
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(request==3?"application/pdf":"image/jpeg")
            .putExtra(Intent.EXTRA_TITLE,"scndoc-"+System.currentTimeMillis()+(request==3?".pdf":".jpg")),request);
    }
    int value(File f,String key){return getPreferences(0).getInt(f.getName()+key,0);}
    void edit(String key,int n){
        File f=current();if(f==null)return;
        checkpoint();
        if(key.equals("rotation"))n=(value(f,key)+n)%360;
        getPreferences(0).edit().putInt(f.getName()+key,n).apply();show();
    }
    void show(){show(0);}
    void show(int request){
        int direction=pageDirection;pageDirection=0;
        remember();
        releaseUnused(pages.isEmpty());
        if(returnRequested){hideProcessing();busy=false;homeScreen();return;}
        label();
        File f=current();
        if(f==null){hideProcessing();busy=false;shown=null;preview.setImageDrawable(null);return;}
        busy=true;
        worker.execute(()->{
            Bitmap b=render(f);
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                shown=b;preview.setImageBitmap(b);
                if(direction!=0&&b!=null)animateIn(preview,18*direction);
                boolean cancelled=returnRequested;
                finishWork();
                if(cancelled||!f.equals(current()))return;
                if(b==null){toast(Lang.text(R.string.ui_page_unavailable));return;}
                switch(request){
                    case Cards.REQUEST: new Cards(this).review();break;
                    case ERASE_FILE: annotate(false,true);break;
                    case SIGN_FILE: signatures.menu();break;
                    case OCR_FILE: ocr();break;
                }
            });
        });
    }
    Bitmap render(File f){
        return render(f,value(f,"filter"),strength(f),false);
    }
    Bitmap render(File f,int mode,int percent,boolean small){
        return render(f,mode,percent,small,small?1350:0);
    }
    Bitmap render(File f,int mode,int percent,boolean small,int maxEdge){
        return render(f,mode,percent,small,maxEdge,value(f,"smartOff"));
    }
    Bitmap render(File f,int mode,int percent,boolean small,int maxEdge,int flags){
        BitmapFactory.Options options=new BitmapFactory.Options();
        if(maxEdge>0){
            options.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(f.getPath(),options);
            options.inJustDecodeBounds=false;
            options.inSampleSize=1;
            while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>maxEdge)options.inSampleSize*=2;
        }
        options.inMutable=true;
        Bitmap b=BitmapFactory.decodeFile(f.getPath(),options);
        if(b==null)return null;
        int angle=value(f,"rotation");
        int w=b.getWidth(),h=b.getHeight();
        int brightness=small?0:value(f,"light"),contrast=small?0:value(f,"contrast");
        float scale=Tone.scale(contrast),offset=Tone.offset(brightness,contrast);
        if((mode!=0&&percent>0)||brightness!=0||contrast!=0){
            int[] row=new int[w];
            boolean local=mode==2||mode==4;
            boolean smart=mode==SmartPaper.MODE&&percent>0;
            byte[] gray=local||smart?new byte[w*h]:null;
            int[] columns=new int[w];
            int radius=Math.max(1,Math.min(w,h)/45);
            if(local||smart){
                for(int y=0;y<h;y++){
                    b.getPixels(row,0,w,0,y,w,1);
                    for(int x=0;x<w;x++)gray[y*w+x]=(byte)Tone.gray(row[x]);
                }
                if(local)for(int y=0;y<Math.min(radius,h);y++)
                    for(int x=0;x<w;x++)columns[x]+=gray[y*w+x]&255;
            }
            SmartPaper enhancer=smart?new SmartPaper(gray,w,h,flags):null;
            for(int y=0;y<h;y++){
                b.getPixels(row,0,w,0,y,w,1);
                int sum=0;
                if(local)for(int x=0;x<w;x++){
                    if(y+radius<h)columns[x]+=gray[(y+radius)*w+x]&255;
                    if(y>radius)columns[x]-=gray[(y-radius-1)*w+x]&255;
                    if(x<radius)sum+=columns[x];
                }
                for(int x=0;x<w;x++){
                    int mean=0;
                    if(local){
                        if(x+radius<w)sum+=columns[x+radius];
                        if(x>radius)sum-=columns[x-radius-1];
                        int count=(Math.min(h,y+radius+1)-Math.max(0,y-radius))*(Math.min(w,x+radius+1)-Math.max(0,x-radius));
                        mean=sum/count;
                    }
                    int filtered=smart?enhancer.process(row[x],x,y,percent):Tone.apply(row[x],mode,mean,percent);
                    row[x]=Tone.adjust(filtered,scale,offset);
                }
                b.setPixels(row,0,w,0,y,w,1);
            }
        }
        if(angle==0)return b;
        Matrix m=new Matrix();m.postRotate(angle);
        Bitmap rotated=Bitmap.createBitmap(b,0,0,w,h,m,true);b.recycle();return rotated;
    }
    void append(Bitmap b,ArrayList<File> added)throws IOException{
        File f=File.createTempFile("page",".png",scanDir());
        added.add(f);
        try(OutputStream out=new FileOutputStream(f)){
            if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
        }finally{b.recycle();}
    }
    void read(Uri uri,ArrayList<File> added)throws IOException{
        read(uri,added,false);
    }
    void read(Uri uri,ArrayList<File> added,boolean scanned)throws IOException{
        if(("file".equals(uri.getScheme())&&uri.getPath().endsWith(".pdf"))||"application/pdf".equals(getContentResolver().getType(uri))){
            try(PdfRenderer pdf=new PdfRenderer(getContentResolver().openFileDescriptor(uri,"r"))){
                for(int i=0;i<pdf.getPageCount();i++){
                    try(PdfRenderer.Page p=pdf.openPage(i)){
                        double scale=(double)EDGES[pref("resolution",2)]/Math.max(p.getWidth(),p.getHeight());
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
                double scale=Math.min(1,(double)EDGES[pref("resolution",2)]/Math.max(w,h));
                decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
            });
            if(scanned){
                Bitmap clean=Markup.rectify(b,new float[]{0,0,1,0,1,1,0,1});
                if(clean!=b)b.recycle();
                b=clean;
            }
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
        writePdf(out,factor,pages,paper,"",false,0);
    }
    void writePdf(OutputStream out,float factor,List<File> source,int sheet,String watermark,boolean numbers,int offset)throws IOException{
        PdfDocument doc=new PdfDocument();
        try{
            int i=0;
            for(File file:source){
                Bitmap b=scaled(file,factor);
                int[] size=Paper.size(sheet,b.getWidth(),b.getHeight());
                int w=size[0],h=size[1];
                PdfDocument.Page p=doc.startPage(new PdfDocument.PageInfo.Builder(w,h,++i).create());
                int available=numbers?Math.max(1,h-26):h;
                float ratio=Math.min((float)w/b.getWidth(),(float)available/b.getHeight());
                float x=(w-b.getWidth()*ratio)/2,y=(available-b.getHeight()*ratio)/2;
                p.getCanvas().drawColor(Color.WHITE);
                p.getCanvas().drawBitmap(b,null,new RectF(x,y,w-x,available-y),new Paint(Paint.FILTER_BITMAP_FLAG));
                Canvas canvas=p.getCanvas();
                Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
                ink.setTextAlign(Paint.Align.CENTER);
                if(!watermark.isEmpty()){
                    ink.setColor(0x50515b74);ink.setTextSize(48);
                    ink.setTextSize(Math.min(48,48*w*.85f/Math.max(1,ink.measureText(watermark))));
                    canvas.save();canvas.rotate(-30,w/2f,h/2f);
                    canvas.drawText(watermark,w/2f,h/2f,ink);canvas.restore();
                }
                if(numbers){
                    ink.setTextSize(12);ink.setColor(0xff273044);
                    canvas.drawText(String.valueOf(offset+i),w/2f,h-8,ink);
                }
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
                try(OutputStream out=new FileOutputStream(tmp)){writeDocument(out,pdf,factor,JPG[pref("jpg",2)]-trial*10);}
                if(target==0||tmp.length()<=target||factor<=.24f)break;
                factor=Math.max(.24f,factor*(float)Math.sqrt((double)target/tmp.length())*.92f);
            }
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt");InputStream in=new FileInputStream(tmp)){
                if(out==null)throw new IOException();
                byte[] buffer=new byte[32768];int n;
                while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            return Lang.text(R.string.ui_saved)+((tmp.length()+1023)/1024)+" KB"+(target>0&&tmp.length()>target?Lang.text(R.string.ui_over_target):"");
        }finally{tmp.delete();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==Signatures.PHOTO){
            if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)camera(code);
            else toast(Lang.text(R.string.ui_allow_camera_access_to_photograph_stamps));
        }
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(UnlockActivity.handle(this,code,result)){
            awaitingUnlock=false;
            if(code==UnlockActivity.ENABLE){
                if(refreshAfterUnlock){refreshAfterUnlock=false;recreate();}
                else toast(result==RESULT_OK?Lang.text(R.string.ui_app_lock_enabled):Lang.text(R.string.ui_app_lock_was_not_enabled));
            }
            return;
        }
        if(code==701){updates.permissionResult();return;}
        if(code==810){pdfTools.deliver(result,data);return;}
        if(signatures.result(code,result,data))return;
        if(code==SmartCamera.REQUEST||code==SmartCamera.REQUEST+1){
            boolean cards=code==SmartCamera.REQUEST+1;
            if(result==SmartCamera.FALLBACK){hideProcessing();legacyScan(cards);return;}
            if(result!=RESULT_OK||data==null){hideProcessing();return;}
            ArrayList<String> names=data.getStringArrayListExtra("pages");
            if(names==null||names.isEmpty()){hideProcessing();return;}
            busy=true;processing(Lang.text(R.string.ui_opening_editor));
            worker.execute(()->{
                ArrayList<File> added=new ArrayList<>();
                try{
                    for(String name:names){
                        if(!name.matches("smart-[-0-9]+[.]png"))throw new IOException();
                        File input=new File(getCacheDir(),name);
                        File output=File.createTempFile("page",".png",scanDir());
                        added.add(output);
                        if(!input.renameTo(output)){
                            java.nio.file.Files.copy(input.toPath(),output.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            input.delete();
                        }
                    }
                    SharedPreferences.Editor defaults=getPreferences(0).edit();
                    for(File page:added){
                        defaults.putInt(page.getName()+"filter",pref("defaultFilter",0));
                        defaults.putInt(page.getName()+"strength",pref("defaultStrength",100));
                    }
                    defaults.apply();
                    runOnUiThread(()->{
                        if(isDestroyed())return;
                        checkpoint();index=pages.size();pages.addAll(added);search.clearFocus();
                        show(cards?Cards.REQUEST:0);
                    });
                }catch(Exception e){
                    for(File file:added)file.delete();
                    runOnUiThread(()->{finishWork();toast(Lang.text(R.string.ui_could_not_open_scan));});
                }
            });
            return;
        }
        if(code==5||code==Cards.REQUEST){
            if(result!=RESULT_OK)hideProcessing();
            else processing(Lang.text(R.string.ui_straightening_edges));
        }
        if(result!=RESULT_OK||code<1||code>OCR_FILE)return;
        busy=true;status.setVisibility(View.VISIBLE);status.setText((code<3||code>=5)?Lang.text(R.string.ui_adding_pages):Lang.text(R.string.ui_saving));
        worker.execute(()->{
            ArrayList<File> added=new ArrayList<>();
            try{
                String message;
                if(code==5||code==Cards.REQUEST){
                    GmsDocumentScanningResult scan=GmsDocumentScanningResult.fromActivityResultIntent(data);
                    if(scan==null||scan.getPages()==null)throw new IOException();
                    for(GmsDocumentScanningResult.Page page:scan.getPages()){
                        String title=Lang.text(R.string.ui_processing_page)+(added.size()+1)+Lang.text(R.string.ui_of)+scan.getPages().size();
                        runOnUiThread(()->processing(title));
                        read(page.getImageUri(),added,true);
                    }
                }else if(code==1)read(Capture.URI,added);
                else if(code==2||code>=6){
                    ClipData clip=data.getClipData();
                    if(clip==null)read(data.getData(),added);
                    else for(int i=0;i<clip.getItemCount();i++)read(clip.getItemAt(i).getUri(),added);
                } 
                if(!added.isEmpty()){
                    SharedPreferences.Editor defaults=getPreferences(0).edit();
                    for(File page:added){
                        defaults.putInt(page.getName()+"filter",pref("defaultFilter",0));
                        defaults.putInt(page.getName()+"strength",pref("defaultStrength",100));
                    }
                    defaults.apply();
                }
                message=(code==3||code==4)?export(data.getData(),code==3):"";
                runOnUiThread(()->{
                    busy=false;
                    if((code<3||code>=5)){if(!added.isEmpty())checkpoint();index=pages.size();pages.addAll(added);if(added.isEmpty())index=Math.max(0,index-1);search.clearFocus();show(code);if(code==6&&!pages.isEmpty())exportMenu();if(code>=PdfTools.ORDER&&code<=PdfTools.MERGE&&!pages.isEmpty())pdfTools.afterPick(code);}
                    else{finishWork();label();toast(message);}
                });
            }catch(Exception e){
                for(File file:added)file.delete();
                runOnUiThread(()->{finishWork();label();toast((code<3||code>=5)?Lang.text(R.string.ui_could_not_read_the_file_check_the_format_and):Lang.text(R.string.ui_could_not_save_check_available_storage));});
            }finally{if(code==1)new File(getCacheDir(),"photo.jpg").delete();}
        });
    }
    protected void onDestroy(){updates.close();releaseUnused(true);thumbs.shutdownNow();worker.shutdown();super.onDestroy();}
}
