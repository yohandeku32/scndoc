package id.scndoc.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class PaperTest {
    @Test public void portraitAndLandscape(){
        assertArrayEquals(new int[]{595,842},Paper.size(1,300,400));
        assertArrayEquals(new int[]{935,595},Paper.size(2,400,300));
        assertArrayEquals(new int[]{421,842},Paper.size(0,100,200));
    }
    @Test public void rejectCrossedCorners(){
        assertTrue(Paper.valid(new float[]{0,0,1,0,1,1,0,1}));
        assertFalse(Paper.valid(new float[]{0,0,1,1,1,0,0,1}));
    }
}
