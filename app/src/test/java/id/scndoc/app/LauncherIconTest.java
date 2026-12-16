package id.scndoc.app;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import static org.junit.Assert.*;

public class LauncherIconTest {
    @Test public void bothIconsOpenTheEditorWithOnlyLightEnabledByDefault() throws Exception {
        NodeList aliases=DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new File("src/main/AndroidManifest.xml")).getElementsByTagName("activity-alias");
        assertEquals(2,aliases.getLength());
        int enabled=0;
        for(int i=0;i<aliases.getLength();i++){
            Element alias=(Element)aliases.item(i);
            String name=alias.getAttribute("android:name");
            assertTrue(name.equals(".LauncherLight")||name.equals(".LauncherDark"));
            assertEquals(".MainActivity",alias.getAttribute("android:targetActivity"));
            assertEquals("true",alias.getAttribute("android:exported"));
            boolean light=name.equals(".LauncherLight");
            assertEquals(String.valueOf(light),alias.getAttribute("android:enabled"));
            if(light)enabled++;
            String icon=light?"ic_launcher":"ic_launcher_dark";
            assertEquals("@mipmap/"+icon,alias.getAttribute("android:icon"));
            for(int api:new int[]{26,33})
                assertTrue(new File("src/main/res/mipmap-anydpi-v"+api+"/"+icon+".xml").isFile());
        }
        assertEquals(1,enabled);
    }
}
