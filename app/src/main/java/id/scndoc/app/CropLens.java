package id.scndoc.app;

final class CropLens {
    static final float ZOOM=3f;

    static float center(float width,float radius,float margin,float fraction){
        return fraction<.5f?width-radius-margin:radius+margin;
    }
    static float origin(float center,float fraction,float extent){
        return center-fraction*extent*ZOOM;
    }
}
