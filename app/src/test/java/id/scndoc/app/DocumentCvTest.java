package id.scndoc.app;

import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;
import org.opencv.core.*;

public class DocumentCvTest {
    @BeforeClass public static void load(){nu.pattern.OpenCV.loadLocally();}

    @Test public void slopedPageWithPrintOnTwoBackgrounds(){
        for(int background:new int[]{47,211}){
            int[] pixels=new int[400*500];
            for(int y=0;y<500;y++)for(int x=0;x<400;x++){
                boolean sheet=y>=50+x*.05&&y<454-x*.04&&x>=62-y*.05&&x<330+y*.05;
                boolean print=x>90&&x<285&&y>100&&y<380&&y%26<4;
                pixels[y*400+x]=print?20:sheet?235:background;
            }
            float[] q=DocumentCv.detect(pixels,400,500);
            assertNotNull(q);
            assertArrayEquals(new float[]{.148f,.106f,.833f,.133f,.88f,.88f,.099f,.905f},q,.022f);
        }
    }
    @Test public void blankImageHasNoContour(){
        assertNull(DocumentCv.detect(new int[320*240],320,240));
    }
    @Test public void noChannelSwapOrScalingWhenTrimming(){
        Mat input=new Mat(80,100,CvType.CV_8UC4,new Scalar(30,100,190,255)),out=new Mat();
        try{
            input.put(30,40,new byte[]{(byte)230,52,70,(byte)255});
            DocumentCv.warp(input,out,new float[]{0,0,100,0,100,80,0,80},94,72,2,3,4,5);
            assertEquals(94,out.cols());assertEquals(72,out.rows());
            assertArrayEquals(new double[]{230,52,70,255},out.get(27,38),0);
            assertArrayEquals(new double[]{30,100,190,255},out.get(0,0),0);
        }finally{input.release();out.release();}
    }
}
