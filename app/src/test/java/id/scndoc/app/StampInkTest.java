package id.scndoc.app;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class StampInkTest {
    @Test public void removeWarmPaperAndKeepInkColor(){
        int[] image=new int[100];Arrays.fill(image,0xfff7f2e5);
        image[22]=0xff173fa9;image[77]=0xffbb2027;
        assertArrayEquals(new int[]{2,2,6,6},StampInk.extract(image,10,10));
        assertEquals(0,image[0]);
        assertEquals(0xff173fa9,image[22]);assertEquals(0xffbb2027,image[77]);
    }
    @Test public void preserveTransparentPng(){
        int[] image={0,0xff102030,0x80ff0000,0};
        int[] copy=image.clone();
        assertNotNull(StampInk.extract(image,2,2));
        assertArrayEquals(copy,image);
    }
    @Test public void ignoreEmptyPage(){
        int[] image=new int[256];Arrays.fill(image,0xfffafafa);
        assertNull(StampInk.extract(image,16,16));
    }
    @Test public void constrainNamesAndRotation(){
        assertEquals("Kantor_A",StampInk.name(" Kantor/A "));
        assertEquals("Unit_B",StampInk.name("Unit\\B"));
        assertEquals(-179,StampInk.angle(181),.01);
        assertEquals(179,StampInk.angle(-181),.01);
    }
}
