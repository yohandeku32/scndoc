package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScanQualityTest {
    @Test public void honorsBothOrientationsAndNeverUpscales(){
        int[] edges={960,1600,3000,3840};
        for(int i=0;i<edges.length;i++){
            assertEquals(edges[i],Math.round(4032*ScanQuality.scale(4032,3024,i)));
            assertEquals(edges[i],Math.round(4032*ScanQuality.scale(3024,4032,i)));
            assertEquals(1f,ScanQuality.scale(640,480,i),0f);
            assertEquals(i,ScanQuality.index(i,2));
        }
    }
    @Test public void legacyAndInvalidPreferences(){
        assertEquals(1,ScanQuality.index(-1,0));
        assertEquals(2,ScanQuality.index(-1,1));
        assertEquals(2,ScanQuality.index(-1,2));
        assertEquals(2,ScanQuality.index(99,2));
    }
}
