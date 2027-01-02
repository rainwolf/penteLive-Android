package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** The store and billing texts exist in both languages and take the same arguments. */
public class StoreStringsTest {

    private static final Pattern STRING = Pattern.compile("<string ([^>]*)>(.*?)</string>", Pattern.DOTALL);
    private static final Pattern STORE_KEY = Pattern.compile("name=\"((?:store|billing)_[a-z_]+)\"");
    private static final Pattern PLACEHOLDER = Pattern.compile("%\\d+\\$[a-z]");

    /** The numbered placeholders of every translatable store and billing string, by key. */
    private static Map<String, Set<String>> placeholdersByKey(String folder) throws IOException {
        String xml = new String(Files.readAllBytes(new File("src/main/res/" + folder + "/strings.xml").toPath()),
                StandardCharsets.UTF_8);
        Map<String, Set<String>> result = new TreeMap<>();
        Matcher string = STRING.matcher(xml);
        while (string.find()) {
            Matcher key = STORE_KEY.matcher(string.group(1));
            if (!key.find() || string.group(1).contains("translatable=\"false\"")) {
                continue;
            }
            Set<String> placeholders = new TreeSet<>();
            Matcher placeholder = PLACEHOLDER.matcher(string.group(2));
            while (placeholder.find()) {
                placeholders.add(placeholder.group());
            }
            result.put(key.group(1), placeholders);
        }
        return result;
    }

    @Test
    public void everyStoreStringHasAGermanTranslation() throws IOException {
        Map<String, Set<String>> english = placeholdersByKey("values");
        Map<String, Set<String>> german = placeholdersByKey("values-de");
        assertTrue("only " + english.size() + " keys found", english.size() > 30);
        for (Map.Entry<String, Set<String>> entry : english.entrySet()) {
            assertEquals(entry.getKey(), entry.getValue(), german.get(entry.getKey()));
        }
    }
}
