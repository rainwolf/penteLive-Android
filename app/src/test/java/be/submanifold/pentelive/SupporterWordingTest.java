package be.submanifold.pentelive;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** Player texts say Supporter; sentences and codes compared with the server stay as they are. */
public class SupporterWordingTest {

    private static final Pattern STRING = Pattern.compile("<string [^>]*>(.*?)</string>", Pattern.DOTALL);

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
    }

    /** The text of every string element of the file, without its key. */
    private static List<String> values(String path) throws IOException {
        List<String> result = new ArrayList<>();
        Matcher string = STRING.matcher(read(path));
        while (string.find()) {
            result.add(string.group(1));
        }
        assertTrue("only " + result.size() + " strings found in " + path, result.size() > 100);
        return result;
    }

    @Test
    public void noSubscriberLeftInPlayerTexts() throws Exception {
        for (String text : values("src/main/res/values/strings.xml"))
            assertFalse(text, text.toLowerCase(Locale.ROOT).contains("subscriber"));
        for (String text : values("src/main/res/values-de/strings.xml"))
            assertFalse(text, text.toLowerCase(Locale.ROOT).contains("abonnent"));
    }

    @Test
    public void literalsThatMatchTheServerStay() throws Exception {
        String java = "src/main/java/be/submanifold/pentelive/";
        assertTrue(read(java + "liveGameRoom/LobbyActivity.java").contains(
            "\"Broadcasting to followers or friends is only available to subscribers\""));
        assertTrue(read(java + "SocialActivity.java").contains(
            "\"non-subscribers. Subscribers can follow an unlimited number of players.\""));
        assertTrue(read(java + "notes/TbNotes.java").contains("\"subscribers_only\""));
        assertTrue(read(java + "db/DbApi.java").contains("\"subscription_required\""));
    }
}
