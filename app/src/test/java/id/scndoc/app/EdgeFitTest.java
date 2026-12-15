package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;

public class EdgeFitTest {
    private final float[] full={0,0,1,0,1,1,0,1};

    @Test public void straightenSlantedSheetWithoutLosingMarginText() {
        int[] p=new int[400*500];
        for (int y=0;y<500;y++) for (int x=0;x<400;x++) {
            boolean paper=x>=4+y*.012 && x<395-y*.01 && y>=5+x*.015 && y<495-x*.01;
            boolean ink=x>=18 && x<80 && y>=16 && y<22;
            p[y*400+x]=paper&&!ink ? 0xffeeeeee : 0xff242424;
        }
        float[] q=EdgeFit.refine(p,400,500,full);
        for (int i=0;i<8;i+=2) {
            double x=q[i]*400,y=q[i+1]*500;
            assertTrue(x>=4+y*.012 && x<395-y*.01);
            assertTrue(y>=5+x*.015 && y<495-x*.01);
        }
        assertTrue(q[0]*400<18 && q[6]*400<18);
        assertTrue(q[1]*500<16 && q[3]*500<16);
    }

    @Test public void ignoreWeakContrastAndPartialInk() {
        int[] p=new int[400*500];
        Arrays.fill(p,0xffeeeeee);
        Arrays.fill(p,0,400*5,0xffdddddd);
        for(int y=0;y<8;y++) Arrays.fill(p,400*y,400*y+100,0xff222222);
        assertArrayEquals(full,EdgeFit.refine(p,400,500,full),.00001f);
    }
}
