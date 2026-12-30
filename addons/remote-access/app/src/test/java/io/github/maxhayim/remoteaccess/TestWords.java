package io.github.maxhayim.remoteaccess;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The English of res/values/strings.xml, for the JVM tests: no Android resources there. */
final class TestWords {
    static final Words EN = TestWords::get;
    private static final Map<Integer, String> STRINGS = load();

    private static String get(int id, Object... args) {
        return String.format(STRINGS.get(id), args);
    }

    private static Map<Integer, String> load() {
        try {
            NodeList all = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new File("src/main/res/values/strings.xml")).getElementsByTagName("string");
            Map<Integer, String> m = new HashMap<>();
            for (int i = 0; i < all.getLength(); i++) {
                Element e = (Element) all.item(i);
                String v = e.getTextContent();
                if (v.startsWith("\"")) v = v.substring(1, v.length() - 1);
                v = v.replace("\\n", "\n").replace("\\'", "'").replace("\\\"", "\"");
                m.put(R.string.class.getField(e.getAttribute("name")).getInt(null), v);
            }
            return m;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
