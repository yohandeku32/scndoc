package id.scndoc.app;
import android.content.Context;
import android.graphics.*;
import android.view.*;

class Markup extends View {
    Bitmap page;
    boolean crop;
    RectF frame=new RectF();
    float[] corners={0,0,1,0,1,1,0,1};
    Path strokes=new Path();
    Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    float density;
    int handle=-1;
    private final Paint lensPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path lensClip=new Path();
    private final RectF lensImage=new RectF();
    Markup(Context c,Bitmap b,boolean crop){
        super(c);this.page=b;this.crop=crop;
        density=getResources().getDisplayMetrics().density;
        pen.setColor(0xff123880);pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(.004f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        setBackgroundColor(0xff142b37);
    }
    void reset(){
        strokes.reset();corners=new float[]{0,0,1,0,1,1,0,1};invalidate();
    }
    void detect(){
        float ratio=Math.min(1f,800f/Math.max(page.getWidth(),page.getHeight()));
        int w=Math.max(1,Math.round(page.getWidth()*ratio)),h=Math.max(1,Math.round(page.getHeight()*ratio));
        Bitmap sample=Bitmap.createScaledBitmap(page,w,h,true);
        int[] pixels=new int[w*h];
        sample.getPixels(pixels,0,w,0,0,w,h);
        if(sample!=page)sample.recycle();
        for(int i=0;i<pixels.length;i++)pixels[i]=(77*Color.red(pixels[i])+150*Color.green(pixels[i])+29*Color.blue(pixels[i]))>>8;
        float[] q=CameraEngine.find(pixels,w,h);
        if(q!=null)corners=q;
        invalidate();
    }
    protected void onDraw(Canvas c){
        float scale=Math.min((getWidth()-36*density)/page.getWidth(),(getHeight()-36*density)/page.getHeight());
        if(scale<=0)return;
        float w=page.getWidth()*scale,h=page.getHeight()*scale;
        frame.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
        c.drawBitmap(page,null,frame,new Paint(Paint.FILTER_BITMAP_FLAG));
        int original=c.save();
        c.translate(frame.left,frame.top);
        if(!crop){c.scale(w,w);c.drawPath(strokes,pen);c.restoreToCount(original);return;}
        Paint p=new Paint(1);p.setColor(0xff00aa86);p.setStrokeWidth(2*density);
        for(int i=0;i<8;i+=2){
            int j=(i+2)%8;
            c.drawLine(corners[i]*w,corners[i+1]*h,corners[j]*w,corners[j+1]*h,p);
            c.drawCircle(corners[i]*w,corners[i+1]*h,9*density,p);
        }
        c.restoreToCount(original);
        if(handle>=0)drawLens(c);
    }

    private void drawLens(Canvas c){
        float r=Math.min(61*density,Math.min(getWidth(),getHeight())*.21f);
        float cx=CropLens.center(getWidth(),r,12*density,corners[handle]);
        float cy=r+12*density;
        float w=frame.width()*CropLens.ZOOM,h=frame.height()*CropLens.ZOOM;
        float left=CropLens.origin(cx,corners[handle],frame.width());
        float top=CropLens.origin(cy,corners[handle+1],frame.height());
        lensImage.set(left,top,left+w,top+h);
        int save=c.save();
        lensClip.rewind();lensClip.addCircle(cx,cy,r,Path.Direction.CW);
        c.clipPath(lensClip);c.drawColor(0xff18242b);
        lensPaint.setStyle(Paint.Style.FILL);lensPaint.setColor(Color.WHITE);
        c.drawBitmap(page,null,lensImage,lensPaint);
        lensPaint.setStyle(Paint.Style.STROKE);
        for(int i=0;i<2;i++){
            lensPaint.setColor(i==0?0xab0a2630:0xff67ffce);
            lensPaint.setStrokeWidth((i==0?3.2f:1.4f)*density);
            for(int j:new int[]{(handle+6)%8,(handle+2)%8}){
                float dx=left+corners[j]*w-cx,dy=top+corners[j+1]*h-cy;
                float len=Math.max(1,(float)Math.hypot(dx,dy));
                c.drawLine(cx+dx*5*density/len,cy+dy*5*density/len,cx+dx,cy+dy,lensPaint);
            }
            c.drawCircle(cx,cy,4*density,lensPaint);
        }
        c.restoreToCount(save);
        lensPaint.setStrokeWidth(2*density);lensPaint.setColor(Color.WHITE);
        c.drawCircle(cx,cy,r,lensPaint);
    }
    public boolean onTouchEvent(MotionEvent e){
        if(!isEnabled()||frame.isEmpty())return false;
        float x=Math.max(0,Math.min(1,(e.getX()-frame.left)/frame.width()));
        float y=Math.max(0,Math.min(1,(e.getY()-frame.top)/frame.height()));
        if(crop){
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL){handle=-1;invalidate();return true;}
            if(e.getAction()==0){
                double best=Double.MAX_VALUE;
                for(int i=0;i<8;i+=2){
                    double d=Math.hypot((x-corners[i])*frame.width(),(y-corners[i+1])*frame.height());
                    if(d<best){handle=i;best=d;}
                }
            }
            if(handle>=0){corners[handle]=x;corners[handle+1]=y;}
            if(e.getActionMasked()==MotionEvent.ACTION_UP)handle=-1;
        }else{
            y*=frame.height()/frame.width();
            if(e.getAction()==0)strokes.moveTo(x,y);else strokes.lineTo(x,y);
        }
        invalidate();return true;
    }
    Bitmap apply(Bitmap page){
        int w=page.getWidth(),h=page.getHeight();
        if(!crop){
            Bitmap out=page.copy(Bitmap.Config.ARGB_8888,true);
            Canvas c=new Canvas(out);c.scale(w,w);c.drawPath(strokes,pen);return out;
        }
        return rectify(page,corners.clone());
    }
    static Bitmap rectify(Bitmap page,float[] corners){return rectify(page,corners,true);}
    static Bitmap rectify(Bitmap page,float[] corners,boolean refine){
        int w=page.getWidth(),h=page.getHeight();
        if(!refine){
            float[] points=corners.clone();
            for(int i=0;i<8;i++)points[i]*=i%2==0?w:h;
            return renderCrop(page,points,0,0,0,0);
        }
        float scale=Math.min(1f,1200f/Math.max(w,h));
        int sw=Math.max(1,Math.round(w*scale)),sh=Math.max(1,Math.round(h*scale));
        Bitmap sample=Bitmap.createScaledBitmap(page,sw,sh,true);
        int[] pixels=new int[sw*sh];
        sample.getPixels(pixels,0,sw,0,0,sw,sh);

        float[] src=EdgeFit.refine(pixels,sw,sh,corners.clone());
        for(int i=0;i<8;i++)src[i]*=i%2==0?w:h;
        int a=Math.max(distance(src,0,2),distance(src,4,6));
        int b=Math.max(distance(src,2,4),distance(src,6,0));
        Matrix m=new Matrix();
        if(!m.setPolyToPoly(src,0,new float[]{0,0,a,0,a,b,0,b},0,4))throw new IllegalArgumentException();
        // Check residual borders on a small rectified preview. Only warp the original once.
        int pw=Math.max(1,Math.round(a*scale)),ph=Math.max(1,Math.round(b*scale));
        Matrix check=new Matrix(m);
        check.preScale((float)w/sw,(float)h/sh);
        check.postScale((float)pw/a,(float)ph/b);
        Bitmap proof=Bitmap.createBitmap(pw,ph,Bitmap.Config.ARGB_8888);
        new Canvas(proof).drawBitmap(sample,check,new Paint(Paint.FILTER_BITMAP_FLAG));
        if(sample!=page)sample.recycle();
        if(pixels.length<pw*ph)pixels=new int[pw*ph];
        proof.getPixels(pixels,0,pw,0,0,pw,ph);
        proof.recycle();
        int[] trim=EdgeFit.border(pixels,pw,ph);
        int left=Math.round(trim[0]*(float)a/pw),top=Math.round(trim[1]*(float)b/ph);
        int right=Math.round(trim[2]*(float)a/pw),bottom=Math.round(trim[3]*(float)b/ph);
        return renderCrop(page,src,left,top,right,bottom);
    }
    private static Bitmap renderCrop(Bitmap page,float[] src,int left,int top,int right,int bottom){
        int a=Math.max(distance(src,0,2),distance(src,4,6))-left-right;
        int b=Math.max(distance(src,2,4),distance(src,6,0))-top-bottom;
        Bitmap corrected=CameraEngine.crop(page,src,a,b,left,top,right,bottom);
        if(corrected!=null)return corrected;
        Matrix m=new Matrix();
        int width=a+left+right,height=b+top+bottom;
        if(!m.setPolyToPoly(src,0,new float[]{0,0,width,0,width,height,0,height},0,4))throw new IllegalArgumentException();
        m.postTranslate(-left,-top);
        Bitmap out=Bitmap.createBitmap(a,b,Bitmap.Config.ARGB_8888);
        out.eraseColor(Color.WHITE);new Canvas(out).drawBitmap(page,m,new Paint(Paint.FILTER_BITMAP_FLAG));return out;
    }
    static int distance(float[] q,int i,int j){
        return Math.max(1,(int)Math.round(Math.hypot(q[i]-q[j],q[i+1]-q[j+1])));
    }
}
