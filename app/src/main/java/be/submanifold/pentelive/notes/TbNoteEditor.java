package be.submanifold.pentelive.notes;

/** Editor state for the private note screen. No Android dependencies. */
public final class TbNoteEditor {
    private boolean loaded;
    private boolean canEdit;
    private Long updated;
    private String baseline = "";
    private String conflictText;

    public void loaded(TbNotes.Note n) {
        updated = n.updated;
        baseline = n.note;
        canEdit = n.canEdit;
        conflictText = null;
        loaded = true;
    }

    public void conflict(TbNotes.Note server) {
        updated = server.updated;
        baseline = server.note;
        canEdit = server.canEdit;
        conflictText = server.note;
        loaded = true;
    }

    public void lapsed() {
        canEdit = false;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public boolean canEdit() {
        return canEdit;
    }

    public Long updated() {
        return updated;
    }

    public String baseline() {
        return baseline;
    }

    public String conflictText() {
        return conflictText;
    }

    public boolean isDirty(String current) {
        return loaded && !baseline.equals(current);
    }

    public static TbNoteEditor restore(Long updated, String baseline, String conflictText,
                                       boolean canEdit) {
        TbNoteEditor e = new TbNoteEditor();
        e.loaded = true;
        e.updated = updated;
        e.baseline = baseline;
        e.conflictText = conflictText;
        e.canEdit = canEdit;
        return e;
    }
}
