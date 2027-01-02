package be.submanifold.pentelive;

import static be.submanifold.pentelive.NameEffectAccess.CHOOSE;
import static be.submanifold.pentelive.NameEffectAccess.HIDDEN;
import static be.submanifold.pentelive.NameEffectAccess.PREVIEW;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.Test;

/** Players without Patron can look at the name effects; only Patron players can pick one. */
public class NameEffectAccessTest {

    @Test
    public void access() {
        assertEquals(HIDDEN, NameEffectAccess.of(false, false));
        assertEquals(HIDDEN, NameEffectAccess.of(false, true));
        assertEquals(PREVIEW, NameEffectAccess.of(true, false));
        assertEquals(CHOOSE, NameEffectAccess.of(true, true));
    }

    @Test
    public void onlyAChangedChoiceIsSaved() {
        assertTrue(CHOOSE.saves(3, 1));
        assertFalse(CHOOSE.saves(3, 3));
        assertFalse(PREVIEW.saves(3, 1));
        assertFalse(HIDDEN.saves(3, 1));
    }

    @Test
    public void settingsUseTheAccess() throws IOException {
        String s = read("src/main/java/be/submanifold/pentelive/SettingsActivity.java");
        assertFalse(s.contains("PentePlayer.canChooseNameEffect ? View.VISIBLE"));
        assertEquals(1, count(s, ".saves("));
        assertEquals(1, count(s, "changeNameEffect="));
        for (String dir : new String[] {"values", "values-de"}) {
            String res = read("src/main/res/" + dir + "/strings.xml");
            assertTrue(res.contains("name=\"name_effects_patron\""));
            assertTrue(res.contains("name=\"name_effects_see_patron\""));
        }
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    private static int count(String source, String part) {
        int n = 0;
        for (int i = source.indexOf(part); i >= 0; i = source.indexOf(part, i + part.length())) {
            n++;
        }
        return n;
    }
}
