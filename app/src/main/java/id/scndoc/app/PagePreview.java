package id.scndoc.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.ImageView;
import java.util.function.IntConsumer;

final class PagePreview extends ImageView {
    private final Matrix matrix=new Matrix();
    private final GestureDetector taps;
    private final ScaleGestureDetector pinch;
    private final IntConsumer turn;
    private float zoom=1,dx,dy,startX,startY,lastX,lastY;
    private boolean multi,panning;
    private ValueAnimator animation;
    private final int slop;
    PagePreview(Context context,IntConsumer turn){
        super(context);
        this.turn=turn;
        setScaleType(ScaleType.MATRIX);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector detector){
                scale(zoom*detector.getScaleFactor(),detector.getFocusX(),detector.getFocusY());
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        taps=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
            public boolean onDown(MotionEvent e){return true;}
            public boolean onDoubleTap(MotionEvent e){
                multi=true;
                float x=e.getX(),y=e.getY();
                animation=ValueAnimator.ofFloat(zoom,zoom>1.01f?1f:2.5f);
                animation.setDuration(180);
                animation.addUpdateListener(v->scale((float)v.getAnimatedValue(),x,y));
                animation.start();return true;
            }
        });
    }
    void reset(){
        if(animation!=null)animation.cancel();
        zoom=1;dx=dy=0;layoutImage();
    }
    @Override public void setImageBitmap(Bitmap b){super.setImageBitmap(b);reset();}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);reset();
    }
    private void scale(float target,float x,float y){
        float z=Math.max(1,Math.min(6,target));
        float gain=z/zoom;
        dx=dx*gain+(x-getWidth()*.5f)*(1-gain);
        dy=dy*gain+(y-getHeight()*.5f)*(1-gain);
        zoom=z;layoutImage();
    }
    private void layoutImage(){
        if(getDrawable()==null)return;
        float w=getWidth()-getPaddingLeft()-getPaddingRight(),h=getHeight()-getPaddingTop()-getPaddingBottom();
        float iw=getDrawable().getIntrinsicWidth(),ih=getDrawable().getIntrinsicHeight();
        if(w<=0||h<=0||iw<=0||ih<=0)return;
        float factor=Math.min(w/iw,h/ih)*zoom;
        float x=(w-iw*factor)/2,y=(h-ih*factor)/2;
        dx=Viewport.clamp(dx,-x);dy=Viewport.clamp(dy,-y);
        matrix.setScale(factor,factor);matrix.postTranslate(x+dx,y+dy);setImageMatrix(matrix);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float x=e.getX(),y=e.getY();
        if(action==MotionEvent.ACTION_DOWN){
            if(animation!=null)animation.cancel();
            multi=false;panning=false;startX=lastX=x;startY=lastY=y;
        }
        if(e.getPointerCount()>1)multi=true;
        taps.onTouchEvent(e);pinch.onTouchEvent(e);
        if(action==MotionEvent.ACTION_MOVE&&!multi&&zoom>1.01f){
            panning=true;dx+=x-lastX;dy+=y-lastY;layoutImage();
        }
        if(action==MotionEvent.ACTION_UP){
            int direction=Viewport.swipe(x-startX,y-startY,Math.max(slop*3,getWidth()*.12f),zoom,multi||panning);
            if(direction!=0)turn.accept(direction);
            else if(!multi&&!panning)performClick();
        }
        lastX=x;lastY=y;return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
