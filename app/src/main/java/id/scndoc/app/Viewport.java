package id.scndoc.app;

final class Viewport {
    static float clamp(float offset,float extent){
        return extent<=0?0:Math.max(-extent,Math.min(offset,extent));
    }
    static int swipe(float x,float y,float min,float zoom,boolean consumed){
        if(consumed||zoom>1.01f||Math.abs(x)<min||Math.abs(x)<Math.abs(y)*1.5f)return 0;
        return x<0?1:-1;
    }
}
