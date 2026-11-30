package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/** Source-level guards for the notes screen (no Robolectric available). */
public class TbNotesWiringSourceTest {
    private static String slurp(Path p) throws Exception {
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static String read(String name) throws Exception {
        return slurp(Paths.get("src/main/java/be/submanifold/pentelive/" + name));
    }

    private static String readRes(String relPath) throws Exception {
        return slurp(Paths.get("src/main/" + relPath));
    }

    @Test public void notesActivityBackUsesDispatcherOnly() throws Exception {
        String s = read("notes/TbNotesActivity.java");
        assertTrue(s.contains("getOnBackPressedDispatcher().addCallback("));
        assertFalse(s.contains("setOnKeyListener"));
        assertFalse(s.contains("KEYCODE_BACK"));
        assertFalse(s.contains("void onBackPressed("));
        assertFalse(s.contains("dispatchKeyEvent"));
    }

    @Test public void inputAnchoredAboveButtonContainerNotAGoneButton() throws Exception {
        // A GONE anchor button drops the ABOVE rule and the EditText covers Renew.
        String x = readRes("res/layout/activity_tb_notes.xml");
        assertTrue(x.contains("android:id=\"@+id/notesButtons\""));
        assertTrue(x.contains("android:layout_above=\"@id/notesButtons\""));
        assertFalse(x.contains("android:layout_above=\"@id/notesSaveButton\""));
        assertFalse(x.contains("android:layout_above=\"@id/notesRenewButton\""));
    }

    @Test public void saveButtonDisabledWhileSaving() throws Exception {
        // The click listener disables Save before it executes the save task.
        String s = read("notes/TbNotesActivity.java");
        int i = s.indexOf("notesSaveButton.setOnClickListener(");
        assertTrue(i > 0);
        String listener = s.substring(i, s.indexOf(".execute(", i));
        assertTrue(listener.contains("setEnabled(false)"));
        assertTrue(s.contains("TbNotesClient.save("));
    }

    @Test public void restoredStateSkipsReload() throws Exception {
        String s = read("notes/TbNotesActivity.java");
        assertTrue(s.contains("onSaveInstanceState"));
        // the restore branch returns before any task is executed, so the GET never runs after a restore
        int r = s.indexOf("TbNoteEditor.restore(");
        assertTrue(r > 0);
        int exec = s.indexOf(".execute(", r);
        assertTrue(exec > r);
        assertTrue(s.substring(r, exec).contains("return;"));
        // the conflict banner is rebuilt from the restored editor
        assertTrue(s.substring(r, exec).contains("conflictText()"));
    }

    @Test public void noteRenderedAsPlainText() throws Exception {
        String s = read("notes/TbNotesActivity.java");
        assertFalse(s.contains("Html.fromHtml"));
        assertFalse(s.contains("Linkify"));
    }

    @Test public void notesActivityRegisteredPortrait() throws Exception {
        String m = readRes("AndroidManifest.xml");
        int i = m.indexOf("android:name=\".notes.TbNotesActivity\"");
        assertTrue(i > 0);
        assertTrue(m.substring(i, m.indexOf("/>", i)).contains("portrait"));
    }

    @Test public void everyNotesStringHasAGermanTranslation() throws Exception {
        String en = readRes("res/values/strings.xml"), de = readRes("res/values-de/strings.xml");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("name=\"(notes_[a-z_]+)\"").matcher(en);
        int n = 0;
        while (m.find()) { n++; assertTrue(m.group(1), de.contains("name=\"" + m.group(1) + "\"")); }
        assertEquals(17, n);
    }

    @Test public void notesInputCapsAt2000() throws Exception {
        assertTrue(readRes("res/layout/activity_tb_notes.xml").contains("android:maxLength=\"2000\""));
    }

    @Test public void notesLayoutFitsSystemWindows() throws Exception {
        // targetSdk 37 enforces edge-to-edge; the root must inset like activity_send_message.xml:11
        String l = readRes("res/layout/activity_tb_notes.xml");
        int root = l.indexOf("<", l.indexOf("?>") + 2);
        assertTrue(l.substring(root, l.indexOf(">", root)).contains("android:fitsSystemWindows=\"true\""));
    }

    @Test public void boardMenuHasToolbarNotesActionIcon() throws Exception {
        String m = readRes("res/menu/boardview_menu.xml");
        int i = m.indexOf("@+id/action_notes");
        assertTrue(i > 0);
        String item = m.substring(i, m.indexOf("/>", i));
        assertTrue(item.contains("app:showAsAction=\"always\""));
        assertTrue(item.contains("@drawable/ic_notes"));
    }
    @Test public void notesItemOnlyForSeatedViewerWithValidProbe() throws Exception {
        String s = read("BoardActivity.java");
        int i = s.indexOf("public boolean onPrepareOptionsMenu(Menu menu)");
        String body = s.substring(i, s.indexOf("return super.onPrepareOptionsMenu", i));
        assertTrue(body.contains("game.isViewerSeated() && notesProbe != null"));
        assertTrue(body.contains("TbNotes.hasNote(notesProbe)"));
        assertTrue(body.contains("R.color.orangeDash"));
        assertFalse(body.contains("notes_menu_locked"));
        assertFalse(body.contains("mSubscriber"));
    }
    @Test public void entryUsesServerNoteNotSubscriberFlag() throws Exception {
        String s = read("BoardActivity.java");
        assertTrue(s.contains("id == R.id.action_notes"));
        int i = s.indexOf("private void openNotes()");
        String branch = s.substring(i, s.indexOf("\n    }\n", i));
        assertTrue(branch.contains("TbNotes.entry(notesProbe)"));
        assertFalse(branch.contains("mSubscriber"));
        assertTrue(branch.contains("TbNotesPrompt.showSubscribersOnly(BoardActivity.this, false)"));
    }
    @Test public void probeIsSeqGuardedAndSkipsNonPlayers() throws Exception {
        String s = read("BoardActivity.java");
        int i = s.indexOf("public void probeNotes()");
        String body = s.substring(i, s.indexOf("\n    }\n", i));
        assertTrue(body.contains("!game.isViewerSeated()"));
        assertTrue(body.contains("notesProbeSeq"));
        assertTrue(s.contains("probeNotes();"));
        assertTrue(read("Game.java").contains("probeNotes();"));
    }
    @Test public void notSeatedProbeInvalidatesInFlightAndMenu() throws Exception {
        String s = read("BoardActivity.java");
        int i = s.indexOf("public void probeNotes()");
        String head = s.substring(i, s.indexOf("final int seq", i));
        assertTrue(head.contains("notesProbeSeq++"));
        assertTrue(head.contains("invalidateOptionsMenu()"));
    }
    @Test public void saveSubscribersOnlyToastsAndKeepsText() throws Exception {
        String s = read("notes/TbNotesActivity.java");
        int i = s.indexOf("case SUBSCRIBERS_ONLY:");
        String branch = s.substring(i, s.indexOf("break;", i));
        assertTrue(branch.contains("R.string.notes_save_failed_subscribers"));
        assertTrue(branch.indexOf("Toast") < branch.indexOf("editor.lapsed()"));
        assertTrue(readRes("res/values/strings.xml").contains("notes_save_failed_subscribers"));
        assertTrue(readRes("res/values-de/strings.xml").contains("notes_save_failed_subscribers"));
    }
}
