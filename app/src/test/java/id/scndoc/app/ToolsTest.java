package id.scndoc.app;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class ToolsTest {
    @Test public void preserveOrder(){
        assertEquals(Arrays.asList(3,0,1),PageRange.parse("4, 1-2, 4",4));
        assertEquals(Arrays.asList(0,1),PageRange.parse("",2));
    }
    @Test public void rejectInvalid(){
        for(String s:new String[]{"0","5","3-2","-1","1,,3","1-","a","1-2-3"}){
            try{PageRange.parse(s,4);fail(s);}catch(IllegalArgumentException expected){}
        }
    }
    @Test public void inkMask(){
        assertEquals(0,Ink.alpha(0xffffffff));
        assertEquals(0,Ink.alpha(0x00000000));
        assertEquals(255,Ink.alpha(0xff000000));
        assertEquals(255,Ink.alpha(0xff1122cc));
        assertTrue(Ink.alpha(0xffaaaaaa)<Ink.alpha(0xff555555));
    }
}
