package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** Source-level guards for the dashboard tournament checkmark (no Robolectric available). */
public class TournamentCheckSourceTest {
    private static String slurp(String rel) throws Exception {
        Path p = Paths.get("src/main/" + rel);
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static String adapter() throws Exception {
        return slurp("java/be/submanifold/pentelive/DashboardListAdapter.java");
    }

    @Test public void tournamentRowUsesStatusGlyph() throws Exception {
        String s = adapter();
        assertTrue(s.contains("mainText = tournament.statusGlyph() + \"  \" + tournament.getName();"));
        assertFalse(s.contains("mainText = \"\\u2B24  \" + tournament.getName();"));
        assertTrue(s.contains("mainText = \"\\u2B24  \" + hill.getGame();")); // KotH unchanged
    }

    @Test public void contentDescriptionResetForEveryRow() throws Exception {
        String s = adapter().replaceAll("\\s+", " ");
        assertTrue(s.contains("nameTextView.setText(\"\"); nameTextView.setContentDescription(null);"));
    }

    @Test public void signedUpStringOnlyInContentDescription() throws Exception {
        String s = adapter();
        Matcher m = Pattern.compile("R\\.string\\.tournament_signed_up").matcher(s);
        int count = 0;
        while (m.find()) count++;
        assertEquals(1, count);
        String flat = s.replaceAll("\\s+", " ");
        assertTrue(flat.contains("if (tournament.isRegistered()) { nameTextView.setContentDescription(tournament.getName() + \", \" + ctx.getString(R.string.tournament_signed_up)); }"));
    }

    @Test public void stringInEveryLocale() throws Exception {
        assertTrue(slurp("res/values/strings.xml").contains("<string name=\"tournament_signed_up\">signed up</string>"));
        assertTrue(slurp("res/values-de/strings.xml").contains("<string name=\"tournament_signed_up\">angemeldet</string>"));
    }
}
