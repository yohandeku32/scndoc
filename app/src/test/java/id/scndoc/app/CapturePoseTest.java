package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CapturePoseTest {
    @Test public void portraitFromEitherSensorMount(){
        assertEquals(90,new CapturePose(1080,2400,90).correction(4000,3000,0));
        assertEquals(270,new CapturePose(1080,2400,270).correction(4000,3000,0));
    }

    @Test public void landscapeInBothDirections(){
        assertEquals(270,new CapturePose(2400,1080,0).correction(3000,4000,90));
        assertEquals(90,new CapturePose(2400,1080,180).correction(3000,4000,90));
    }

    @Test public void noDoubleRotation(){
        CapturePose portrait=new CapturePose(1080,2400,90);
        assertEquals(0,portrait.correction(3000,4000,90));
        assertEquals(0,portrait.correction(3000,4000,0));
        assertEquals(0,portrait.correction(3000,3000,90));
        assertEquals(0,new CapturePose(2400,1080,180).correction(4000,3000,180));
    }

    @Test public void allMismatchesRequireExactlyOneQuarterTurn(){
        for(int sensor=0;sensor<360;sensor+=90)for(int exif=0;exif<360;exif+=90){
            assertEquals(90,new CapturePose(1080,2400,sensor).correction(4000,3000,exif)%180);
            assertEquals(90,new CapturePose(2400,1080,sensor).correction(3000,4000,exif)%180);
        }
    }
}
