package id.scndoc.app;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

public class RecoveryTest {
    @Test public void restorePreservesEditsAndPosition(){
        File dir=new File("pages");
        ScanRecord scan=new ScanRecord("one",500,1,Arrays.asList(
            new File(dir,"page123.jpg"),new File(dir,"page456.png")));
        String key=Trash.PREFIX+scan.id;
        ScanRecord restored=ScanRecord.decode(key.substring(Trash.PREFIX.length()),scan.encode(),dir);
        assertEquals(scan.id,restored.id);assertEquals(scan.pages,restored.pages);
        assertEquals(scan.index,restored.index);assertEquals(scan.time,restored.time);
    }
    @Test public void restoreDoesNotOverwriteExistingFile()throws Exception{
        File dir=Files.createTempDirectory("restore").toFile();
        File old=new File(dir,"Rapor.pdf"),other=new File(dir,"Rapor (2).pdf");
        try{
            assertEquals(old,Trash.unique(dir,"Rapor.pdf"));
            assertTrue(old.createNewFile());assertTrue(other.createNewFile());
            assertEquals("Rapor (3).pdf",Trash.unique(dir,"Rapor.pdf").getName());
        }finally{old.delete();other.delete();dir.delete();}
    }
}
