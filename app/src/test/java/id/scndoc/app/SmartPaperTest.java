package id.scndoc.app;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class SmartPaperTest {
    private static final int ALL=63;
    private static int gray(int level){return 0xff000000|level*0x010101;}
    private static int sample(int background,int center,int enabled){
        byte[] data=new byte[81];
        Arrays.fill(data,(byte)background);
        data[40]=(byte)center;
        return new SmartPaper(data,9,9,ALL^enabled).process(gray(center),4,4,100)&255;
    }
    @Test public void normalizeUnevenLighting(){
        byte[] image=new byte[32*16];
        for(int y=0;y<16;y++)for(int x=0;x<32;x++)image[y*32+x]=(byte)(x<16?140:235);
        SmartPaper p=new SmartPaper(image,32,16,0);
        int shadow=p.process(gray(140),3,7,100)&255;
        int light=p.process(gray(235),28,7,100)&255;
        assertTrue(shadow>=245&&Math.abs(light-shadow)<=5);
    }
    @Test public void protectInkAndKeepZeroUnchanged(){
        SmartPaper p=new SmartPaper(new byte[]{100},1,1,0);
        assertEquals(0xff183bbb,p.process(0xff183bbb,0,0,100));
        assertEquals(0xffc53b1e,p.process(0xffc53b1e,0,0,100));
        assertEquals(gray(100),p.process(gray(100),0,0,0));
        assertEquals(0,sample(235,0,ALL));
        assertEquals(121,sample(210,121,0));
    }
    @Test public void controlsHaveIndependentEffects(){
        assertTrue(sample(160,160,SmartPaper.SHADOW)>220);
        assertTrue(sample(230,190,SmartPaper.FOLD)>205);
        assertTrue(sample(215,215,SmartPaper.WHITE)>247);
        assertTrue(sample(230,95,SmartPaper.DETAIL)<95);
        assertTrue(sample(230,145,SmartPaper.NOISE)>210);
        SmartPaper p=new SmartPaper(new byte[]{100},1,1,SmartPaper.COLOR);
        assertNotEquals(0xff183bbb,p.process(0xff183bbb,0,0,100));
    }
    @Test public void narrowEdgesAndPartialTiles(){
        for(int w:new int[]{1,2,9,17,33}){
            byte[] data=new byte[w*13];Arrays.fill(data,(byte)180);
            SmartPaper p=new SmartPaper(data,w,13,0);
            int mid=p.process(gray(180),w-1,12,50)&255;
            assertTrue(mid>180&&mid<255);
        }
    }
}
