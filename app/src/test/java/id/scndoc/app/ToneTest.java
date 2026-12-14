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
    @Test public void neutralAndClipping(){
        assertEquals(0xff123456,Tone.adjust(0xff123456,Tone.scale(0),Tone.offset(0,0)));
        assertEquals(0xff80ffff,Tone.adjust(0xff0080ff,1f,Tone.offset(100,0)));
        assertEquals(0xff00007f,Tone.adjust(0xff0080ff,1f,Tone.offset(-100,0)));
        assertEquals(0xff808080,Tone.adjust(0xff123456,Tone.scale(-100),Tone.offset(0,-100)));
        assertEquals(0xff0080ff,Tone.adjust(0xff4080c0,Tone.scale(100),Tone.offset(0,100)));
    }
}
