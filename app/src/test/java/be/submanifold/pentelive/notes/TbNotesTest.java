package be.submanifold.pentelive.notes;

import org.junit.Test;
import static org.junit.Assert.*;

public class TbNotesTest {
private static final String SAMPLE = "{\"note\":\"push left, keep 3\",\"canEdit\":true,\"updated\":1764300000000}";

@Test public void parseNote_contractSample() {
    TbNotes.Note n = TbNotes.parseNote(SAMPLE);
    assertEquals("push left, keep 3", n.note);
    assertTrue(n.canEdit);
    assertEquals(Long.valueOf(1764300000000L), n.updated);
}
@Test public void hasNote_onlyForNonBlankNote() {
    assertTrue(TbNotes.hasNote(new TbNotes.Note("plan", true, 1L)));
    assertTrue(TbNotes.hasNote(new TbNotes.Note("plan", false, 1L)));
    assertFalse(TbNotes.hasNote(new TbNotes.Note("", true, null)));
    assertFalse(TbNotes.hasNote(new TbNotes.Note("  \n ", true, 1L)));
    assertFalse(TbNotes.hasNote(null));
}
@Test public void parseNote_emptyNoteNullUpdated() {
    TbNotes.Note n = TbNotes.parseNote("{\"note\":\"\",\"canEdit\":false,\"updated\":null}");
    assertEquals("", n.note); assertFalse(n.canEdit); assertNull(n.updated);
}
@Test public void parseNote_rejectsWhatIsNotNoteJson() {
    assertNull(TbNotes.parseNote(null));
    assertNull(TbNotes.parseNote(""));
    assertNull(TbNotes.parseNote("null"));
    assertNull(TbNotes.parseNote("<html><form name=\"login_form\"></form></html>"));
    assertNull(TbNotes.parseNote("<!doctype html><title>404</title>"));
    assertNull(TbNotes.parseNote("[1,2]"));
    assertNull(TbNotes.parseNote("{\"canEdit\":true,\"updated\":null}"));            // no note
    assertNull(TbNotes.parseNote("{\"note\":\"x\",\"updated\":null}"));              // no canEdit
    assertNull(TbNotes.parseNote("{\"note\":\"x\",\"canEdit\":true,\"updated\":\"2026-11-28T10:00:00Z\"}"));
    assertNull(TbNotes.parseNote("{\"error\":\"not_player\"}"));
}
@Test public void classifyLoad_onlyA200WithNoteJson() {
    assertNotNull(TbNotes.classifyLoad(200, SAMPLE));
    assertNull(TbNotes.classifyLoad(404, "<html>Not Found</html>"));
    assertNull(TbNotes.classifyLoad(403, "{\"error\":\"not_player\"}"));
    assertNull(TbNotes.classifyLoad(200, "<form name=\"login_form\">"));
    assertNull(TbNotes.classifyLoad(500, ""));
}
@Test public void classifySave_saved() {
    TbNotes.SaveResult r = TbNotes.classifySave(200, "{\"note\":\"\",\"canEdit\":true,\"updated\":null}");
    assertEquals(TbNotes.SaveOutcome.SAVED, r.outcome); assertEquals("", r.note.note); assertNull(r.note.updated);
}
@Test public void classifySave_conflictCarriesServerState() {
    TbNotes.SaveResult r = TbNotes.classifySave(409,
            "{\"error\":\"conflict\",\"note\":\"from tablet\",\"canEdit\":true,\"updated\":1764300000001}");
    assertEquals(TbNotes.SaveOutcome.CONFLICT, r.outcome);
    assertEquals("from tablet", r.note.note);
    assertEquals(Long.valueOf(1764300000001L), r.note.updated);
}
@Test public void classifySave_subscribersOnly() {
    assertEquals(TbNotes.SaveOutcome.SUBSCRIBERS_ONLY, TbNotes.classifySave(403, "{\"error\":\"subscribers_only\"}").outcome);
    assertNull(TbNotes.classifySave(403, "{\"error\":\"subscribers_only\"}").note);
}
@Test public void classifySave_tooLong() {
    assertEquals(TbNotes.SaveOutcome.TOO_LONG, TbNotes.classifySave(400, "{\"error\":\"too_long\"}").outcome);
}
@Test public void classifySave_everythingElseFails() {
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(403, "{\"error\":\"not_player\"}").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(400, "{\"error\":\"bad_request\"}").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(404, "<html>Not Found</html>").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(409, "<html>").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(409, "{\"error\":\"conflict\"}").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(200, "<form name=\"login_form\">").outcome);
    assertEquals(TbNotes.SaveOutcome.FAILED, TbNotes.classifySave(500, "").outcome);
}
@Test public void entry_threeStates() {
    assertEquals(TbNotes.Entry.EDITABLE, TbNotes.entry(new TbNotes.Note("", true, null)));
    assertEquals(TbNotes.Entry.EDITABLE, TbNotes.entry(new TbNotes.Note("x", true, 1L)));
    assertEquals(TbNotes.Entry.READ_ONLY, TbNotes.entry(new TbNotes.Note("x", false, 1L)));
    assertEquals(TbNotes.Entry.SUBSCRIBE_PROMPT, TbNotes.entry(new TbNotes.Note("", false, null)));
}
@Test public void path_and_saveForm() throws Exception {
    assertEquals("/gameServer/tb/note?gid=50000000001234", TbNotes.path("50000000001234"));
    assertEquals("gid=5&note=a+%26+b%0Ac+%C3%A9&updated=", TbNotes.saveForm("5", "a & b\nc é", null));
    assertEquals("gid=5&note=&updated=1764300000000", TbNotes.saveForm("5", "", 1764300000000L));
}
}
