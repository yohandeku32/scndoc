package id.scndoc.app;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.*;
import static org.junit.Assert.*;

public class LauncherIconTest {
    private Document read(String path) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("src/main/"+path));
    }
    @Test public void singlePermanentLauncherForAllThemes() throws Exception {
        Document manifest=read("AndroidManifest.xml");
        assertEquals(0,manifest.getElementsByTagName("activity-alias").getLength());
        NodeList categories=manifest.getElementsByTagName("category");
        int launchers=0;
        for(int i=0;i<categories.getLength();i++){
            Element category=(Element)categories.item(i);
            if(!"android.intent.category.LAUNCHER".equals(category.getAttribute("android:name")))continue;
            Element activity=(Element)category.getParentNode().getParentNode();
            assertEquals(".MainActivity",activity.getAttribute("android:name"));
            assertEquals("true",activity.getAttribute("android:exported"));
            launchers++;
        }
        assertEquals(1,launchers);
        Element app=(Element)manifest.getElementsByTagName("application").item(0);
        assertEquals("@mipmap/ic_launcher",app.getAttribute("android:icon"));
        assertEquals("@mipmap/ic_launcher",app.getAttribute("android:roundIcon"));
        for(int api:new int[]{26,33}){
            Document icon=read("res/mipmap-anydpi-v"+api+"/ic_launcher.xml");
            Element bg=(Element)icon.getElementsByTagName("background").item(0);
            assertEquals("@android:color/black",bg.getAttribute("android:drawable"));
        }
    }
}
