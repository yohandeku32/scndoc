package id.scndoc.app;

import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class EditorTest {
    File a=new File("pageA.jpg"), b=new File("pageB.jpg");
    Edits.State state(File file,int rotation){
        return new Edits.State(Collections.singletonList(file),0,Collections.singletonMap("rotation",rotation));
    }
    @Test public void protectFilesUntilEditorCloses(){
        Edits e=new Edits();
        e.save(state(a,90));
        assertTrue(e.unused(Collections.singletonList(b),false).isEmpty());
        Edits.State original=e.step(state(b,0),false);
        assertEquals(a,original.pages.get(0));
        assertEquals(90,(int)original.values.get("rotation"));
        assertEquals(b,e.step(original,true).pages.get(0));
        assertEquals(Collections.singletonList(a),e.unused(Collections.singletonList(b),true));
        assertFalse(e.canUndo());
    }
    @Test public void newEditDiscardsRedo(){
        Edits e=new Edits();
        e.save(state(a,0));e.step(state(b,90),false);
        e.save(state(a,0));
        assertFalse(e.canRedo());
        assertEquals(Collections.singletonList(b),e.unused(Collections.singletonList(a),false));
    }
    @Test public void pageOrderAndSelection(){
        Edits e=new Edits();
        ArrayList<File> files=new ArrayList<>(Arrays.asList(a,b));
        e.save(new Edits.State(files,1,Collections.emptyMap()));
        files.remove(1);
        Edits.State restored=e.step(state(a,0),false);
        assertEquals(Arrays.asList(a,b),restored.pages);
        assertEquals(1,restored.index);
    }
    @Test public void boundHistory(){
        Edits e=new Edits();
        for(int i=0;i<30;i++)e.save(state(a,i));
        for(int i=29;i>=5;i--)assertEquals(i,(int)e.step(state(a,i+1),false).values.get("rotation"));
        assertFalse(e.canUndo());
    }
    @Test public void pinchAndPanNeverTurnPages(){
        assertEquals(0,Viewport.swipe(-120,5,40,1,true));
        assertEquals(0,Viewport.swipe(-120,5,40,2,false));
        assertEquals(0,Viewport.swipe(-120,110,40,1,false));
        assertEquals(1,Viewport.swipe(-120,5,40,1,false));
        assertEquals(-1,Viewport.swipe(120,5,40,1,false));
        assertEquals(0f,Viewport.clamp(90,-10),0);
        assertEquals(-20f,Viewport.clamp(-90,20),0);
    }
}
