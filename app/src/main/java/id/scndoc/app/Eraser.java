package id.scndoc.app;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.BitSet;

final class Eraser extends Markup {
    final Path selected=new Path();
    Eraser(MainActivity a,Bitmap b){
        super(a,b,false);
        pen.setColor(0x992455ea);
        pen.setStrokeWidth(.04f);
        pen.setStrokeJoin(Paint.Join.ROUND);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(frame.isEmpty())return false;
        if(e.getAction()==MotionEvent.ACTION_DOWN && !frame.contains(e.getX(),e.getY()))return false;
        super.onTouchEvent(e);
        if(e.getAction()==MotionEvent.ACTION_DOWN)strokes.rLineTo(.00001f,0);
        if(e.getAction()==MotionEvent.ACTION_UP){
            Path region=new Path();
            pen.getFillPath(strokes,region);
            selected.addPath(region);
            strokes.reset();
            invalidate();
        }
        return true;
    }

    @Override void reset(){selected.reset();super.reset();}
    @Override protected void onDraw(Canvas c){
        int state=c.save();
        super.onDraw(c);
        c.restoreToCount(state);
        if(frame.isEmpty())return;
        c.clipRect(frame);
        c.translate(frame.left,frame.top);
        c.scale(frame.width(),frame.width());
        Paint fill=new Paint(pen);
        fill.setStyle(Paint.Style.FILL);
        c.drawPath(selected,fill);
    }
    @Override Bitmap apply(Bitmap page){
        int w=page.getWidth(),h=page.getHeight();
        Paint brush=new Paint(pen);
        brush.setColor(Color.WHITE);
        brush.setStyle(Paint.Style.FILL);
        Path path=new Path();
        Matrix scale=new Matrix();scale.setScale(w,w);
        selected.transform(scale,path);
        RectF bounds=new RectF();path.computeBounds(bounds,true);
        float padding=brush.getStrokeWidth()/2+4;
        bounds.inset(-padding,-padding);
        Rect box=new Rect();bounds.roundOut(box);
        if(!box.intersect(0,0,w,h))throw new IllegalArgumentException();
        int width=box.width(),height=box.height();
        Bitmap tile=Bitmap.createBitmap(width,Math.min(height,128),Bitmap.Config.ARGB_8888);
        int[] row=new int[width];
        BitSet mask=new BitSet(width*height);
        for(int y=0;y<height;y+=tile.getHeight()){
            tile.eraseColor(Color.TRANSPARENT);
            Canvas c=new Canvas(tile);
            c.translate(-box.left,-box.top-y);
            c.drawPath(path,brush);
            for(int r=0;r<tile.getHeight() && y+r<height;r++){
                tile.getPixels(row,0,width,0,r,width,1);
                for(int x=0;x<width;x++)if(row[x]!=0)mask.set((y+r)*width+x);
            }
        }
        tile.recycle();
        if(mask.isEmpty()||mask.cardinality()==width*height)throw new IllegalArgumentException();
        int[] pixels=new int[width*height];
        page.getPixels(pixels,0,width,box.left,box.top,width,height);
        Repair.fill(pixels,width,height,mask);
        Bitmap result=page.copy(Bitmap.Config.ARGB_8888,true);
        result.setPixels(pixels,0,width,box.left,box.top,width,height);
        return result;
    }
}
