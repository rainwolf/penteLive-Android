package be.submanifold.pentelive.notes;

import com.google.gson.JsonParseException;

import java.io.UnsupportedEncodingException;

import be.submanifold.pentelive.net.Forms;
import be.submanifold.pentelive.net.Json;

/** Turn-based private note wire model and reply classification. No Android dependencies. */
public final class TbNotes {
    public static final String PATH = "/gameServer/tb/note";
    public static final int MAX_LENGTH = 2000;

    private TbNotes() {
    }

    public static final class Note {
        public final String note;
        public final boolean canEdit;
        public final Long updated;

        public Note(String note, boolean canEdit, Long updated) {
            this.note = note;
            this.canEdit = canEdit;
            this.updated = updated;
        }
    }

    public enum Entry { EDITABLE, READ_ONLY, SUBSCRIBE_PROMPT }

    public enum SaveOutcome { SAVED, CONFLICT, SUBSCRIBERS_ONLY, TOO_LONG, FAILED }

    public static final class SaveResult {
        public final SaveOutcome outcome;
        public final Note note;

        SaveResult(SaveOutcome outcome, Note note) {
            this.outcome = outcome;
            this.note = note;
        }
    }

    private static final class Raw {
        String note;
        Boolean canEdit;
        Long updated;
        String error;
    }

    private static Raw raw(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            return Json.GSON.fromJson(body, Raw.class);
        } catch (JsonParseException e) {
            return null;
        }
    }

    public static Note parseNote(String body) {
        Raw r = raw(body);
        if (r == null || r.note == null || r.canEdit == null) {
            return null;
        }
        return new Note(r.note, r.canEdit, r.updated);
    }

    public static String errorCode(String body) {
        Raw r = raw(body);
        return r == null ? null : r.error;
    }

    public static Note classifyLoad(int code, String body) {
        return code == 200 ? parseNote(body) : null;
    }

    public static SaveResult classifySave(int code, String body) {
        if (code == 200) {
            Note n = parseNote(body);
            return n == null ? failed() : new SaveResult(SaveOutcome.SAVED, n);
        }
        String err = errorCode(body);
        if (code == 409 && "conflict".equals(err)) {
            Note n = parseNote(body);
            return n == null ? failed() : new SaveResult(SaveOutcome.CONFLICT, n);
        }
        if (code == 403 && "subscribers_only".equals(err)) {
            return new SaveResult(SaveOutcome.SUBSCRIBERS_ONLY, null);
        }
        if (code == 400 && "too_long".equals(err)) {
            return new SaveResult(SaveOutcome.TOO_LONG, null);
        }
        return failed();
    }

    private static SaveResult failed() {
        return new SaveResult(SaveOutcome.FAILED, null);
    }

    public static Entry entry(Note n) {
        if (n.canEdit) {
            return Entry.EDITABLE;
        }
        return n.note.isEmpty() ? Entry.SUBSCRIBE_PROMPT : Entry.READ_ONLY;
    }

    /** True when the viewer has a stored, non-blank note (drives the orange toolbar icon). */
    public static boolean hasNote(Note n) {
        return n != null && n.note != null && !n.note.trim().isEmpty();
    }

    public static String path(String gid) throws UnsupportedEncodingException {
        return PATH + "?" + Forms.encode("gid", gid);
    }

    public static String saveForm(String gid, String text, Long updated)
            throws UnsupportedEncodingException {
        return Forms.encode("gid", gid, "note", text,
                "updated", updated == null ? "" : Long.toString(updated));
    }
}
