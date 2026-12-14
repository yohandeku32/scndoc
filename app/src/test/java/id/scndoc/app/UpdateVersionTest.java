package id.scndoc.app;
import static org.junit.Assert.*;
import org.junit.Test;

public class UpdateVersionTest {
    @Test public void numericOrder(){
        assertTrue(UpdateVersion.code("v0.10-10")>UpdateVersion.code("v0.9-9"));
        assertEquals(4,UpdateVersion.code("v0.4-4"));
    }
    @Test public void ignoreOtherTags(){
        assertEquals(-1,UpdateVersion.code("v0.5-beta"));
        assertEquals(-1,UpdateVersion.code("v0.5-99999999999999"));
    }
}
