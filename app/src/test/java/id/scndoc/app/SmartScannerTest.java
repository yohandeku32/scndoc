package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class SmartScannerTest {
    @Test public void keepPaperAndIgnoreGlare(){
        int[] p=new int[10000];
        for(int y=10;y<90;y++)Arrays.fill(p,y*100+20,y*100+80,210);
        p[0]=p[9999]=255;
        assertArrayEquals(new float[]{.2f,.1f,.8f,.1f,.8f,.9f,.2f,.9f},
                PaperRegion.find(p,100,100),.001f);
        assertNull(PaperRegion.find(new int[10000],100,100));
    }
    @Test public void cardFitsA4(){
        int[] a=CardSheet.bounds(2480,3508,0,2,856,540);
        int[] b=CardSheet.bounds(2480,3508,1,2,856,540);
        assertTrue(a[3]<b[1]);
        assertEquals(85.6,(a[2]-a[0])*210.0/2480,.1);
        assertEquals(3508,a[1]+b[3],1);
        int[] one=CardSheet.bounds(2480,3508,0,1,500,500);
        assertEquals(one[2]-one[0],one[3]-one[1]);
        assertEquals(3508,one[1]+one[3],1);
    }
    @Test public void repairOnlyMarkedArea(){
        int[] p=new int[25];Arrays.fill(p,0xffe1daca);
        p[0]=0xff010203;p[12]=p[13]=0xff000000;
        BitSet mask=new BitSet();mask.set(12,14);
        Repair.fill(p,5,5,mask);
        assertEquals(0xff010203,p[0]);
        for(int i=1;i<p.length;i++)assertEquals(0xffe1daca,p[i]);
    }
    @Test public void repairAtEdge(){
        int[] p={0,0xffcccccc,0xffcccccc,0xffcccccc};
        BitSet mask=new BitSet();mask.set(0);
        Repair.fill(p,2,2,mask);
        assertEquals(0xffcccccc,p[0]);
    }
}
