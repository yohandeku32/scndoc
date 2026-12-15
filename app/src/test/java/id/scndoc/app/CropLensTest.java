package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class CropLensTest {
    @Test public void lensStaysOppositeTheFinger(){
        for(float width:new float[]{320,360,480,1080}){
            for(float x:new float[]{0,.1f,.49f,.51f,.85f,1}){
                float cx=CropLens.center(width,61,12,x);
                assertTrue(cx>=61&&cx<=width-61);
                assertTrue((x<.5f)==(cx>width/2));
            }
        }
    }
    @Test public void selectedPointAlwaysAtCenterEvenAtImageEdges(){
        for(float t:new float[]{0,.05f,.5f,.97f,1}){
            float offset=CropLens.origin(74,t,530);
            assertEquals(74,offset+t*530*CropLens.ZOOM,.001f);
        }
    }
}
