package id.scndoc.app;

import android.graphics.Bitmap;
import android.util.Log;
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Mat;

final class CameraEngine {
    private static final boolean available=load();
    private static boolean load(){
        try{return OpenCVLoader.initLocal();}
        catch(LinkageError|RuntimeException e){Log.w("scndoc","OpenCV unavailable",e);return false;}
    }

    static float[] find(int[] luminance,int w,int h){
        if(available){
            try{
                float[] result=DocumentCv.detect(luminance,w,h);
                if(result!=null)return result;
            }catch(LinkageError|RuntimeException e){Log.w("scndoc","Contour detection failed",e);}
        }
        return PaperRegion.find(luminance.clone(),w,h);
    }

    static Bitmap crop(Bitmap page,float[] src,int w,int h,int left,int top,int right,int bottom){
        if(!available||w<2||h<2||page.getConfig()!=Bitmap.Config.ARGB_8888)return null;
        // Skip resampling when the entire frame is already straight.
        if(w==page.getWidth()&&h==page.getHeight()&&
            java.util.Arrays.equals(src,new float[]{0,0,w,0,w,h,0,h}))
            return page.copy(Bitmap.Config.ARGB_8888,true);
        try{
            Mat out=new Mat();
            try{
                Mat input=new Mat();
                try{
                    Utils.bitmapToMat(page,input);
                    DocumentCv.warp(input,out,src,w,h,left,top,right,bottom);
                }finally{input.release();}
                Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                Utils.matToBitmap(out,b);
                return b;
            }finally{out.release();}
        }catch(LinkageError|RuntimeException e){Log.w("scndoc","Using Canvas crop",e);return null;}
    }
}
