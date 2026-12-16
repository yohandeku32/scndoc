package id.scndoc.app;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import static org.junit.Assert.*;

public class LanguageResourcesTest {
    private Set<String> keys(String suffix) throws Exception {
        File xml = new File("src/main/res/values" + suffix + "/ui.xml");
        NodeList items = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(xml).getElementsByTagName("string");
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < items.getLength(); i++) {
            Element item = (Element) items.item(i);
            String key = item.getAttribute("name");
            assertTrue(key, keys.add(key));
            assertFalse(key, item.getTextContent().replace("\"", "").trim().isEmpty());
        }
        return keys;
    }

    @Test public void bothLanguagesCoverTheSameControls() throws Exception {
        Set<String> base = keys("");
        assertTrue(base.contains("ui_app_language"));
        assertEquals(base, keys("-en"));
    }
}
