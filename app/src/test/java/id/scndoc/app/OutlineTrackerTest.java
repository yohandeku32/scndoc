package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class OutlineTrackerTest {
    final OutlineTracker tracker=new OutlineTracker();
    float[] page(float x){
        return new float[]{.15f+x,.1f,.85f+x,.1f,.85f+x,.9f,.15f+x,.9f};
    }
    void start(){
        assertNull(tracker.update(page(0),0));
        assertArrayEquals(page(0),tracker.update(page(0),125),.00001f);
    }
    @Test public void stillPhoneAndOneBadCorner(){
        start();
        for(int i=2;i<28;i++){
            float[] q=page(i%2==0?.004f:-.004f);
            if(i==11)q[0]+=.025f;
            assertArrayEquals(page(0),tracker.update(q,i*125),.00001f);
        }
    }
    @Test public void jumpNeedsConfirmationAndNeverTriggersShutter(){
        start();
        assertArrayEquals(page(0),tracker.update(page(.1f),250),.00001f);
        assertNull(tracker.observation);
        assertArrayEquals(page(0),tracker.update(page(0),375),.00001f);
        tracker.update(page(.1f),500);
        assertArrayEquals(page(.1f),tracker.update(page(.1f),625),.00001f);
    }
    @Test public void missingFramesExpire(){
        start();
        assertNotNull(tracker.update(null,250));
        assertNull(tracker.observation);
        assertNull(tracker.update(null,600));
    }
    @Test public void sameOutlineDifferentFirstCorner(){
        start();
        float[] q=page(0),r=new float[8];
        for(int i=0;i<8;i++)r[i]=q[(i+2)%8];
        tracker.update(r,250);
        assertArrayEquals(q,tracker.observation,.00001f);
    }
    @Test public void slowPanMovesOutlineWithoutFiring(){
        start();
        FocusGuide g=new FocusGuide();
        for(int i=1;i<=12;i++){
            float[] result=tracker.update(page(i*.007f),125+i*125);
            assertNotNull(result);
            g.update(tracker.observation,150,.04f,125+i*125);
            assertTrue(g.progress<1);
            if(i==12)assertTrue(result[0]>.21f);
        }
    }
}
