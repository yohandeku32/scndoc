package id.scndoc.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class ToneTest {
    @Test public void zeroIsOriginal(){
        for(int mode=0;mode<=4;mode++)assertEquals(0xff123456,Tone.apply(0xff123456,mode,172,0));
    }
    @Test public void halfPhotocopy(){
        assertEquals(0xff203040,Tone.apply(0xff406080,2,200,50));
        assertEquals(0xff000000,Tone.apply(0xff406080,2,200,100));
        assertEquals(0xffffffff,Tone.apply(0xffcccccc,2,200,100));
    }
    @Test public void fullStrength(){
        assertEquals(0xff4c4c4c,Tone.apply(0xffff0000,1,0,100));
        assertEquals(0xff505050,Tone.apply(0xff606060,3,0,100));
        assertEquals(0xff4080c0,Tone.apply(0xff204060,4,130,100));
    }
}
