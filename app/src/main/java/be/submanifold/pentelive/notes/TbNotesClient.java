package be.submanifold.pentelive.notes;

import java.io.IOException;

import be.submanifold.pentelive.net.AuthedHttp;
import be.submanifold.pentelive.RedactingLog;

/** Blocking calls to /gameServer/tb/note; run inside a BackgroundTask. */
public final class TbNotesClient {
    static final int TIMEOUT_MS = 30_000;
    private static final String TAG = "TbNotesClient";

    private TbNotesClient() {
    }

    /** The note, or null when the reply is not a valid Note or the call failed. */
    public static TbNotes.Note load(String gid) {
        try {
            AuthedHttp.Reply r = AuthedHttp.shared().getAllowingErrors(TbNotes.path(gid), TIMEOUT_MS);
            return TbNotes.classifyLoad(r.code, r.body);
        } catch (IOException | RuntimeException e) {
            RedactingLog.e(TAG, "note load failed", e);
            return null;
        }
    }

    public static TbNotes.SaveResult save(String gid, String text, Long updated) {
        try {
            String form = TbNotes.saveForm(gid, text, updated);
            AuthedHttp.Reply r = AuthedHttp.shared().postFormReturningErrors(TbNotes.PATH, form, TIMEOUT_MS);
            return TbNotes.classifySave(r.code, r.body);
        } catch (IOException | RuntimeException e) {
            RedactingLog.e(TAG, "note save failed", e);
            return TbNotes.classifySave(0, null);
        }
    }
}
