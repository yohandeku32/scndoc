package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class FocusGuideTest {
    final float[] q={.1f,.12f,.9f,.12f,.9f,.88f,.1f,.88f};
    @Test public void needsSteadySharpFrames(){
        FocusGuide g=new FocusGuide();
        for(int i=0;i<6;i++)assertEquals(FocusGuide.HOLD,g.update(q,160,.05f,i*160));
        assertEquals(FocusGuide.READY,g.update(q,160,.05f,960));
        float[] moved=q.clone();moved[0]+=.04f;
        assertEquals(FocusGuide.HOLD,g.update(moved,160,.05f,1120));
        assertEquals(0,g.progress,0);
        assertEquals(FocusGuide.FOCUS,g.update(q,150,0,1280));
        assertEquals(FocusGuide.LIGHT,g.update(q,20,.04f,1440));
        assertEquals(FocusGuide.ALIGN,g.update(null,100,0,1600));
        assertEquals(FocusGuide.BACK,g.update(new float[]{0,0,1,0,1,1,0,1},160,.05f,1750));
    }
    @Test public void rotationAndBlur(){
        assertArrayEquals(q,FocusGuide.rotate(FocusGuide.rotate(q,90),270),.0001f);
        int[] p=new int[40000];
        assertEquals(0,FocusGuide.detail(p,200,200,q),0);
        for(int i=0;i<p.length;i++)p[i]=i%10<3?40:230;
        assertTrue(FocusGuide.detail(p,200,200,q)>.007f);
    }
}
