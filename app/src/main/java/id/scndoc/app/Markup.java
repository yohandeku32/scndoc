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
        // Find light page extrema on a darker desk. Keep manual handles for low contrast.
        int w=page.getWidth(),h=page.getHeight(),step=Math.max(1,Math.max(w,h)/350);
        int[] hist=new int[256];int count=0;
        for(int y=0;y<h;y+=step)for(int x=0;x<w;x+=step){hist[Color.green(page.getPixel(x,y))]++;count++;}
        int level=0;
        for(int n=0;level<255&&n<count*.75;level++)n+=hist[level];
        int[] scores={Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE};
        float[] q=new float[8];
        for(int y=0;y<h;y+=step)for(int x=0;x<w;x+=step){
            if(Color.green(page.getPixel(x,y))<Math.max(120,level-32))continue;
            for(int i=0;i<4;i++){
                int s=(i==0||i==3?-x:x)+(i<2?-y:y);
                if(s>scores[i]){
                    scores[i]=s;q[2*i]=(float)x/w;q[2*i+1]=(float)y/h;
                }
            }
        }
        if(Paper.valid(q))corners=q;
        invalidate();
    }
    protected void onDraw(Canvas c){
        float scale=Math.min((getWidth()-36*density)/page.getWidth(),(getHeight()-36*density)/page.getHeight());
        if(scale<=0)return;
        float w=page.getWidth()*scale,h=page.getHeight()*scale;
        frame.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
        c.drawBitmap(page,null,frame,new Paint(Paint.FILTER_BITMAP_FLAG));
        c.translate(frame.left,frame.top);
        if(!crop){c.scale(w,w);c.drawPath(strokes,pen);return;}
        Paint p=new Paint(1);p.setColor(0xff00aa86);p.setStrokeWidth(2*density);
        for(int i=0;i<8;i+=2){
            int j=(i+2)%8;
            c.drawLine(corners[i]*w,corners[i+1]*h,corners[j]*w,corners[j+1]*h,p);
            c.drawCircle(corners[i]*w,corners[i+1]*h,9*density,p);
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        if(frame.isEmpty())return false;
        float x=Math.max(0,Math.min(1,(e.getX()-frame.left)/frame.width()));
        float y=Math.max(0,Math.min(1,(e.getY()-frame.top)/frame.height()));
        if(crop){
            if(e.getAction()==0){
                double best=Double.MAX_VALUE;
                for(int i=0;i<8;i+=2){
                    double d=Math.hypot((x-corners[i])*frame.width(),(y-corners[i+1])*frame.height());
                    if(d<best){handle=i;best=d;}
                }
            }
            if(handle>=0){corners[handle]=x;corners[handle+1]=y;}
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
    static Bitmap rectify(Bitmap page,float[] corners){
        int w=page.getWidth(),h=page.getHeight();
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
        a-=left+Math.round(trim[2]*(float)a/pw);
        b-=top+Math.round(trim[3]*(float)b/ph);
        m.postTranslate(-left,-top);
        Bitmap out=Bitmap.createBitmap(a,b,Bitmap.Config.ARGB_8888);
        out.eraseColor(Color.WHITE);new Canvas(out).drawBitmap(page,m,new Paint(Paint.FILTER_BITMAP_FLAG));return out;
    }
    static int distance(float[] q,int i,int j){
        return Math.max(1,(int)Math.round(Math.hypot(q[i]-q[j],q[i+1]-q[j+1])));
    }
}
