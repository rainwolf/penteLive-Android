package be.submanifold.pentelive.notes;

import org.junit.Test;
import static org.junit.Assert.*;

public class TbNoteEditorTest {
@Test public void notLoaded_isNeverDirty() { assertFalse(new TbNoteEditor().isDirty("anything")); }
@Test public void loaded_tracksBaseline() {
    TbNoteEditor e = new TbNoteEditor();
    e.loaded(new TbNotes.Note("plan A", true, 10L));
    assertTrue(e.isLoaded()); assertTrue(e.canEdit()); assertEquals(Long.valueOf(10L), e.updated());
    assertFalse(e.isDirty("plan A")); assertTrue(e.isDirty("plan B")); assertNull(e.conflictText());
}
@Test public void conflict_adoptsServerUpdated_andUserTextStaysDirty() {
    TbNoteEditor e = new TbNoteEditor();
    e.loaded(new TbNotes.Note("plan A", true, 10L));
    e.conflict(new TbNotes.Note("from tablet", true, 11L));
    assertEquals(Long.valueOf(11L), e.updated());
    assertEquals("from tablet", e.conflictText());
    assertTrue(e.isDirty("plan B"));   // the user's unsaved text is still unsaved
}
@Test public void loadedAfterConflict_clearsConflict() {
    TbNoteEditor e = new TbNoteEditor();
    e.conflict(new TbNotes.Note("t", true, 11L));
    e.loaded(new TbNotes.Note("plan B", true, 12L));
    assertNull(e.conflictText()); assertFalse(e.isDirty("plan B"));
}
@Test public void lapsed_dropsCanEdit() {
    TbNoteEditor e = new TbNoteEditor();
    e.loaded(new TbNotes.Note("x", true, 1L));
    e.lapsed();
    assertFalse(e.canEdit());
}
@Test public void restore_roundTrip() {
    TbNoteEditor e = TbNoteEditor.restore(null, "", "from tablet", false);
    assertTrue(e.isLoaded()); assertNull(e.updated()); assertEquals("", e.baseline());
    assertEquals("from tablet", e.conflictText()); assertFalse(e.canEdit()); assertTrue(e.isDirty("typed"));
}
}
