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

    @Test public void crossingEdgeKeepsSlope() {
        int[] p=new int[600*600];
        for(int y=0;y<600;y++)for(int x=0;x<600;x++)
            p[y*600+x]=y<56+.02*x ? 0xff333333 : 0xffeeeeee;
        float[] q=EdgeFit.refine(p,600,600,new float[]{.1f,.1f,.9f,.1f,.9f,.9f,.1f,.9f});
        assertEquals(9.6,(q[3]-q[1])*600,1);
        assertTrue(q[1]>=.1f && q[3]*600>67);
    }

    @Test public void historyAcceptsOldAndNewPages() {
        java.io.File root=new java.io.File("scans");
        ScanRecord r=new ScanRecord("test",1L,0,Arrays.asList(
            new java.io.File(root,"page123.jpg"),new java.io.File(root,"page456.png")));
        assertEquals(r.pages,ScanRecord.decode("test",r.encode(),root).pages);
    }

    @Test public void shortResidualWedgeAndThinBottomBorder(){
        int[] p=new int[600*500];
        Arrays.fill(p,0xffeeeeee);
        for(int y=0;y<500;y++){
            for(int x=0;x<Math.max(0,7-y/25);x++)p[y*600+x]=0xff666666;
            if(y>=498)Arrays.fill(p,y*600,y*600+600,0xffbbbbbb);
        }
        int[] trim=EdgeFit.border(p,600,500);
        assertTrue(trim[0]>=7 && trim[0]<=10);
        assertEquals(0,trim[1]);
        assertEquals(0,trim[2]);
        assertEquals(3,trim[3]);
    }

    @Test public void preserveCleanPageAndInsetText(){
        int[] p=new int[600*500];
        Arrays.fill(p,0xffeeeeee);
        Arrays.fill(p,4*600,7*600,0xff222222);
        assertArrayEquals(new int[4],EdgeFit.border(p,600,500));
    }
}
