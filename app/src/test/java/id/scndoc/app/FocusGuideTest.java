package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class FocusGuideTest {
    final float[] q={.1f,.12f,.9f,.12f,.9f,.88f,.1f,.88f};
    @Test public void givesGuidanceWithoutSchedulingCapture(){
        assertEquals(FocusGuide.READY,FocusGuide.check(q,160,.05f));
        assertEquals(FocusGuide.FOCUS,FocusGuide.check(q,150,0));
        assertEquals(FocusGuide.LIGHT,FocusGuide.check(q,20,.04f));
        assertEquals(FocusGuide.ALIGN,FocusGuide.check(null,100,0));
        assertEquals(FocusGuide.BACK,FocusGuide.check(new float[]{0,0,1,0,1,1,0,1},160,.05f));
        assertEquals(FocusGuide.CLOSER,FocusGuide.check(new float[]{.4f,.4f,.6f,.4f,.6f,.6f,.4f,.6f},160,.05f));
    }
    @Test public void rotationAndBlur(){
        assertArrayEquals(q,FocusGuide.rotate(FocusGuide.rotate(q,90),270),.0001f);
        int[] p=new int[40000];
        assertEquals(0,FocusGuide.detail(p,200,200,q),0);
        for(int i=0;i<p.length;i++)p[i]=i%10<3?40:230;
        assertTrue(FocusGuide.detail(p,200,200,q)>.007f);
    }
}
