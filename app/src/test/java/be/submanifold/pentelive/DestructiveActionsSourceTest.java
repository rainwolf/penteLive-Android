package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/** Source-level guards for destructive-action confirms, labels and account deletion (no Robolectric). */
public class DestructiveActionsSourceTest {
    private static String read(String rel) throws Exception {
        Path p = Paths.get("src/main/" + rel);
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static String slurp(String rel) throws Exception {
        return read(rel);
    }

    private static String slurpRes(String rel) throws Exception {
        return read(rel);
    }

    @Test
    public void messageMenuHasRealTitles() throws Exception {
        String m = slurpRes("res/menu/message_menu.xml");
        assertFalse(m.contains("@string/fav"));
        assertTrue(m.contains("@string/challenge_to_game"));
        int t = m.indexOf("@+id/action_trash");
        String item = m.substring(t, m.indexOf("/>", t));
        assertTrue(item.contains("@string/delete_message"));
        assertTrue(item.contains("app:showAsAction=\"never\""));
    }

    @Test
    public void favStringGone() throws Exception {
        assertFalse(slurpRes("res/values/strings.xml").contains("name=\"fav\""));
        assertFalse(slurpRes("res/values-de/strings.xml").contains("name=\"fav\""));
    }

    @Test
    public void trashUsesUndo() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/ReplyMessageActivity.java");
        assertTrue(s.contains("R.string.message_deleted"));
        assertTrue(s.contains("R.string.undo"));
        assertTrue(s.contains("deleteSnackbar.dismiss()"));
        assertEquals(1, s.split("protected void onPause\\(", -1).length - 1);
    }

    @Test
    public void aiRestartConfirms() throws Exception {
        assertTrue(slurp("java/be/submanifold/pentelive/MMAIActivity.java").contains("board.hasGameInProgress()"));
        assertTrue(slurp("java/be/submanifold/pentelive/MMAIBoardView.java").contains("owner(i) == myColor"));
    }

    @Test
    public void signInNotDuplicated() throws Exception {
        assertEquals(1, slurpRes("res/values/strings.xml").split("name=\"sign_in\"", -1).length - 1);
        assertEquals(1, slurpRes("res/values-de/strings.xml").split("name=\"sign_in\"", -1).length - 1);
    }

    @Test
    public void resignCopy() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/BoardActivity.java");
        assertTrue(s.contains("R.string.resign_confirm_title"));
        assertFalse(s.contains("R.string.rusure"));
    }

    @Test
    public void notRegisteredDialogFixed() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/LoginActivity.java");
        assertFalse(s.contains("setNegativeButton(getString(R.string.register), null)"));
        assertTrue(s.contains("PREFS_NOTREGISTERED_SHOWN_KEY"));
    }

    @Test
    public void deleteAccountHiddenForKids() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/SettingsActivity.java");
        assertTrue(s.contains("/gameServer/deletePlayer"));
        assertTrue(s.contains("PentePlayer.shouldTreatAsKid() ? View.GONE : View.VISIBLE"));
        assertFalse(s.contains("deletePlayer?name="));
    }
}
