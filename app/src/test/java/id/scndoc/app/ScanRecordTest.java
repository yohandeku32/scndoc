package id.scndoc.app;

import java.io.File;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class ScanRecordTest {
    final File root=new File("scans");
    @Test public void reopenAfterRestart(){
        ScanRecord item=new ScanRecord("a",1234,1,Arrays.asList(
            new File(root,"page9.jpg"),new File(root,"page2.jpg")));
        ScanRecord restored=ScanRecord.decode(item.id,item.encode(),root);
        assertEquals(item.pages,restored.pages);
        assertEquals(item.index,restored.index);
        assertEquals(item.time,restored.time);
    }
    @Test public void restoreIndexAfterDeletion(){
        assertEquals(0,ScanRecord.decode("a","123:5:page1.jpg",root).index);
    }
    @Test public void rejectMissingOrUnsafeRecords(){
        assertNull(ScanRecord.decode("x",null,root));
        assertNull(ScanRecord.decode("x","123:0",root));
        assertNull(ScanRecord.decode("x","123:0:page/../../private.jpg",root));
        assertNull(ScanRecord.decode("x","bad:0:page1.jpg",root));
    }
}
