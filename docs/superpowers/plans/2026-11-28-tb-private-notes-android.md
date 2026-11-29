# Turn-Based Private Notes (Android) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A player seated in a turn-based (TB) game gets a "Private notes" entry on the TB board screen that opens one private notepad per (game, player), served by `/gameServer/tb/note`. Subscribers can edit it, lapsed subscribers can read it, and non-subscribers without a note get the subscribers-only prompt.

**Architecture:** All parsing, form building, reply classification and editor state live in two pure-Java classes in a new `notes` package (`TbNotes`, `TbNoteEditor`), unit-tested on the JVM. `TbNotesClient` makes the two calls over `AuthedHttp`, which gains one POST variant that returns 4xx bodies without appending credentials. `BoardActivity` probes the endpoint whenever `Game.parseGame` finishes and the viewer is seated. It shows the overflow item only when the probe returned valid Note JSON, and on tap opens the new `TbNotesActivity` or the subscribers-only prompt. `TbNotesActivity` handles back through `OnBackPressedDispatcher`. The server's `canEdit` decides what the user can do. `PentePlayer.mSubscriber` only picks the menu label.

**Tech Stack:** Java (minSdk 26, compileSdk/targetSdk 37 in `app/build.gradle:7,12`), AndroidX AppCompat 1.8.0 + `androidx.activity:activity:1.13.0` (`OnBackPressedCallback`), Gson through `net.Json.GSON`, JUnit 4 local unit tests (`returnDefaultValues = true`, `app/build.gradle:74-82`), okhttp3 MockWebServer 5.5.0 for `AuthedHttpTest`, Gradle through Android Studio JBR.

**Spec:** `/Users/waliedothman/mariposa/coding/pente.org-project/pente.org/docs/superpowers/specs/2026-11-28-tb-private-notes-design.md` and the wire contract `/Users/waliedothman/mariposa/coding/pente.org-project/pente.org/docs/superpowers/specs/2026-11-28-tb-private-notes-contract.md`. Where they differ, the contract wins: `updated` is epoch ms (a number) or null, not ISO.

**Base:** `main` at `a8f3fc6`. Every `file:line` below was checked against that commit. Paths are relative to `/Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android/`. Earlier tasks shift line numbers, so match on the quoted code, not the number.

## Global Constraints

- Repo `/Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android`. Always use `git -C <repo>`, never a git command that depends on the cwd.
- Commits: `git -C <repo> commit -S -m "..."`. Stage explicit paths only, never `git add -A` or `git add .`. No co-author or generated-by lines. After each commit, read the diffstat and check the file count.
- The working tree at `a8f3fc6` already carries an unrelated modification to `app/src/debug/res/raw/dev_localhost.crt`. Never stage, commit or revert it.
- Gradle needs JDK 17+. `GRADLE <task>` means exactly `env TMPDIR=/private/tmp/claude-501/tb-notes/android JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android/gradlew -p /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android <task>`. Always run the full form, because the default `JAVA_HOME` is JDK 8 and fails. Create `/private/tmp/claude-501/tb-notes/android` first.
- Scratch, E2E helper scripts, screenshots and logcat dumps go only under `/private/tmp/claude-501/tb-notes/android/`, never in the repo. Before each commit, `git -C <repo> status --porcelain | grep '^??'` must list only files this plan creates.
- Never fetch-and-run packages (no `npx`/`uvx`/`pipx run`/`bunx`). Use only the Gradle wrapper and tools already installed.
- Never commit `PentePlayer.development = true` (`app/src/main/java/be/submanifold/pentelive/PentePlayer.java:37`).
- Wire contract, verbatim:
  - Endpoint `/gameServer/tb/note`. Note JSON `{ "note": "<string, empty if none>", "canEdit": true|false, "updated": <number epoch ms> | null }`.
  - GET `?gid=<long>`: 200 Note JSON for a seated player; 400 `{"error":"bad_request"}`, 404 `{"error":"not_found"}`, 403 `{"error":"not_player"}`.
  - POST form params `gid`, `note`, `updated` (empty string = client loaded no note). 403 `{"error":"subscribers_only"}`; 400 `{"error":"too_long"}` above 2000 Java chars; 409 `{"error":"conflict", "note":..., "canEdit":..., "updated":...}` (current server state, nothing written); 200 Note JSON after write. Empty `note` deletes → 200 with `note:""`, `updated:null`.
  - Any reply that is not parseable JSON with the fields above (404 HTML before deploy, 200 login page on expired session) → hide Notes / show generic error; never crash.
  - Notes button shown only when the viewer is p1 or p2 of the TB game.
  - Subscriber → editable panel + Save. Not subscriber + stored note → read-only + "Renew to edit". Not subscriber + no note → subscribers-only prompt.
  - 409 → show "This note was changed on another device", show the server text, keep the user's unsaved text available (not discarded), and adopt the server `updated` so the next Save can succeed.
  - Render the note as plain text; client-side limit 2000 characters.
- The note text is rendered with `TextView`/`EditText` `setText` only, never `Html.fromHtml` or `Linkify`.
- Back handling: no `onBackPressed()` override, no `View.setOnKeyListener`/`KEYCODE_BACK`/`dispatchKeyEvent` interception. Use `getOnBackPressedDispatcher().addCallback(...)`, as `WebViewActivity.java:153-170` does. With targetSdk 36+, predictive back calls neither of the other two.
- The subscribers-only dialog copies the builder at `Game.java:922-935` (`feature_not_available` title, message, `subscribe_now` → `StoreActivity`, `dismiss`). It must not copy `builder.setOnDismissListener(arg0 -> host.finish())` at `Game.java:933` on the board: dismissing the notes prompt must leave the board open.
- `PentePlayer.mSubscriber` is a `Boolean` that `PentePlayer.java:467` can set to `null`. Read it only as `Boolean.TRUE.equals(PentePlayer.mSubscriber)`.
- Every new string goes in `app/src/main/res/values/strings.xml` and `app/src/main/res/values-de/strings.xml` (German is the only other locale; `values-night`, `values-v31`, `values-v35`, `values-w820dp` hold no strings for this). Escape apostrophes as `\'`. The reused `feature_not_available`, `subscribe_now` and `dismiss` already exist (`values/strings.xml:262,140,19`).
- Pure classes (`TbNotes`, `TbNoteEditor`) never import `android.*` or `be.submanifold.pentelive.Game`.

## Review Focus

1. **The user's note text itself contains a logged-out marker** (`Error: not logged in` or `Invalid name or password, please try again.` appear verbatim inside JSON strings). Today `LoggedOutDetector.isLoggedOut` (`net/LoggedOutDetector.java:18-31`) matches them anywhere in the body. A saved note with that text would make every GET and POST re-login and then throw `NotLoggedInException`, so Notes would vanish and Save would fail after the first POST had already written. Expected: for `/gameServer/tb/note` only the forwarded login page (`name="login_form"`, which JSON would escape as `name=\"login_form\"`) and the `/gameServer/mobile/index.jsp` redirect count. Pinned: `tbNote_jsonContainingMarkers_isNotLoggedIn` and `tbNote_loginPage_isLoggedOut` (Task 2).
2. **A double tap on Save, or Save while a save is in flight.** The second POST carries the stale `updated`, gets 409, and shows a false "changed on another device" banner. Expected: Save is disabled from click until the reply is handled. Pinned: source test `saveButtonDisabledWhileSaving` (Task 4) and E2E step 4.
3. **The activity is recreated while the user has unsaved text** (dark-mode switch or process death; the manifest sets no `configChanges` for the activity). Re-running the GET would overwrite the restored `EditText` text with the server copy and lose the edit (anti-goal: losing note text). Expected: editor state is saved in `onSaveInstanceState`, restored, and the GET is skipped. Pinned: `TbNoteEditorTest.restore_roundTrip` (Task 1), source test `restoredStateSkipsReload` (Task 4: the restore branch returns before any `.execute(` and rebuilds the conflict banner), E2E step 5.
4. **Stale app subscriber flag versus the server.** `mSubscriber` can say subscriber while the server says `canEdit:false` (lapsed since the dashboard load), or the reverse right after a Play purchase. Expected: the editor and Save follow `canEdit` only. A 403 `subscribers_only` on Save switches to read-only and keeps the typed text in the field. `mSubscriber` only changes the menu label. Pinned: `entry_*` and `classifySave_subscribersOnly` (Task 1), source test `entryUsesServerNoteNotSubscriberFlag` (Task 5), E2E step 7.
5. **A non-JSON or unexpected reply** (404 HTML before the server deploy, a 200 HTML page, 500, `{"error":"not_player"}`, an ISO-string `updated` from a server that followed the design doc instead of the contract, network failure). Expected: on the board the Notes item stays hidden; in the notes screen, load shows a toast and closes, save shows `notes_save_failed` and keeps the text. Never a crash. Pinned: `parseNote_*` and `classifyLoad_*` (Task 1), E2E step 2.

---

## File Structure

| File | Status | Responsibility |
|---|---|---|
| `app/src/main/java/be/submanifold/pentelive/notes/TbNotes.java` | Create | Pure: `Note` model, parse, path, form, load/save classification, entry state. |
| `app/src/main/java/be/submanifold/pentelive/notes/TbNoteEditor.java` | Create | Pure: loaded `updated`, baseline text, conflict text, `canEdit`, dirty check, restore. |
| `app/src/main/java/be/submanifold/pentelive/net/AuthedHttp.java` | Modify | `postFormReturningErrors(path, form, timeoutMs)`. |
| `app/src/main/java/be/submanifold/pentelive/net/LoggedOutDetector.java` | Modify | Narrow rule for `/gameServer/tb/note`. |
| `app/src/main/java/be/submanifold/pentelive/notes/TbNotesClient.java` | Create | Blocking `load` / `save`; run inside a `BackgroundTask`. |
| `app/src/main/java/be/submanifold/pentelive/Game.java` | Modify | Pure `isSeated(...)`, field `mSeated`, `isViewerSeated()`, `probeNotes()` call in `parseGame`. |
| `app/src/main/java/be/submanifold/pentelive/notes/TbNotesPrompt.java` | Create | Shared subscribers-only dialog. |
| `app/src/main/java/be/submanifold/pentelive/notes/TbNotesActivity.java` | Create | The notes screen. |
| `app/src/main/res/layout/activity_tb_notes.xml` | Create | Toolbar, banner, server-text, editor, renew and save buttons. |
| `app/src/main/AndroidManifest.xml` | Modify | Register `.notes.TbNotesActivity` (portrait). |
| `app/src/main/java/be/submanifold/pentelive/BoardActivity.java` | Modify | Notes probe, menu visibility and label, tap handling, `onResume` re-probe. |
| `app/src/main/res/menu/boardview_menu.xml` | Modify | `action_notes` overflow item. |
| `app/src/main/res/values/strings.xml`, `app/src/main/res/values-de/strings.xml` | Modify | `notes_*` strings. |
| `app/src/test/java/be/submanifold/pentelive/notes/TbNotesTest.java`, `TbNoteEditorTest.java` | Create | Pure logic tests. |
| `app/src/test/java/be/submanifold/pentelive/net/AuthedHttpTest.java`, `LoggedOutDetectorTest.java` | Modify | Transport tests. |
| `app/src/test/java/be/submanifold/pentelive/GameSeatTest.java` | Create | `isSeated` tests. |
| `app/src/test/java/be/submanifold/pentelive/TbNotesWiringSourceTest.java` | Create | Source and resource pins (no Robolectric in this project, same style as `BackWiringSourceTest`). |

---

### Task 0: Branch

**Files:** none.

- [ ] **Step 1: Create the branch**

Run: `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android branch --list tb-private-notes`. If it prints nothing, run `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android checkout main && git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android pull --ff-only && git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android checkout -b tb-private-notes`. Otherwise run `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android checkout tb-private-notes`.
Expected: `git -C ... rev-parse --abbrev-ref HEAD` prints `tb-private-notes`; `git -C ... status --short` shows only ` M app/src/debug/res/raw/dev_localhost.crt`.

---

### Task 1: Pure notes model and editor state

**Files:**
- Create: `app/src/main/java/be/submanifold/pentelive/notes/TbNotes.java`
- Create: `app/src/main/java/be/submanifold/pentelive/notes/TbNoteEditor.java`
- Test: `app/src/test/java/be/submanifold/pentelive/notes/TbNotesTest.java`, `app/src/test/java/be/submanifold/pentelive/notes/TbNoteEditorTest.java`

**Interfaces:**
- Consumes: `be.submanifold.pentelive.net.Json.GSON`, `be.submanifold.pentelive.net.Forms.encode(String...)` (throws `UnsupportedEncodingException`).
- Produces (package `be.submanifold.pentelive.notes`):
  - `public final class TbNotes` (private constructor, class doc "No Android dependencies"):
    - `public static final String PATH = "/gameServer/tb/note";` and `public static final int MAX_LENGTH = 2000;`
    - `public static final class Note { public final String note; public final boolean canEdit; public final Long updated; public Note(String note, boolean canEdit, Long updated) }`
    - `public enum Entry { EDITABLE, READ_ONLY, SUBSCRIBE_PROMPT }`
    - `public enum SaveOutcome { SAVED, CONFLICT, SUBSCRIBERS_ONLY, TOO_LONG, FAILED }`
    - `public static final class SaveResult { public final SaveOutcome outcome; public final Note note; }`. `note` is non-null only for `SAVED` and `CONFLICT`.
    - `public static Note parseNote(String body)`. It returns null for a null or empty body, for anything Gson cannot read into a JSON object (catch `JsonParseException`, as `BlockedPlayers.parseRaw` does at `blocked/BlockedPlayers.java:52-60`), when `note` is missing or null, when `canEdit` is missing or null, or when `updated` is not a whole number. Parse into a private raw class with boxed `String note; Boolean canEdit; Long updated; String error;`. Extra fields (`error` on a 409) are ignored.
    - `public static String errorCode(String body)` returns the `error` string, or null.
    - `public static Note classifyLoad(int code, String body)` returns `code == 200 ? parseNote(body) : null`.
    - `public static SaveResult classifySave(int code, String body)`: 200 + valid Note → `SAVED`; 409 + `errorCode == "conflict"` + valid Note fields → `CONFLICT`; 403 + `"subscribers_only"` → `SUBSCRIBERS_ONLY`; 400 + `"too_long"` → `TOO_LONG`; anything else → `FAILED`.
    - `public static Entry entry(Note n)`: `canEdit` → `EDITABLE`; else non-empty `note` → `READ_ONLY`; else `SUBSCRIBE_PROMPT`.
    - `public static String path(String gid) throws UnsupportedEncodingException` returns `PATH + "?" + Forms.encode("gid", gid)`.
    - `public static String saveForm(String gid, String text, Long updated) throws UnsupportedEncodingException` returns `Forms.encode("gid", gid, "note", text, "updated", updated == null ? "" : Long.toString(updated))`.
  - `public final class TbNoteEditor` (pure, no-arg constructor = not loaded):
    - `public void loaded(TbNotes.Note n)` sets `updated`, `baseline = n.note`, `canEdit = n.canEdit`, clears the conflict text, marks it loaded. It is used after both a GET and a successful save.
    - `public void conflict(TbNotes.Note server)` sets `updated = server.updated`, `baseline = server.note`, `canEdit = server.canEdit`, `conflictText = server.note`. It never touches the user's text, which lives only in the `EditText`.
    - `public void lapsed()` sets `canEdit = false`.
    - `public boolean isLoaded()`, `public boolean canEdit()`, `public Long updated()`, `public String baseline()`, `public String conflictText()` (null = no conflict shown).
    - `public boolean isDirty(String current)` returns false when not loaded, else `!baseline.equals(current)`.
    - `public static TbNoteEditor restore(Long updated, String baseline, String conflictText, boolean canEdit)` returns a loaded editor.

- [ ] **Step 1: Write the failing tests**

`TbNotesTest`:

```java
private static final String SAMPLE = "{\"note\":\"push left, keep 3\",\"canEdit\":true,\"updated\":1764300000000}";

@Test public void parseNote_contractSample() {
    TbNotes.Note n = TbNotes.parseNote(SAMPLE);
    assertEquals("push left, keep 3", n.note);
    assertTrue(n.canEdit);
    assertEquals(Long.valueOf(1764300000000L), n.updated);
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
```

`TbNoteEditorTest`:

```java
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
```

- [ ] **Step 2: Run to verify they fail**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.notes.*"`
Expected: FAIL, compilation errors (`TbNotes`, `TbNoteEditor` not found).

- [ ] **Step 3: Implement `TbNotes` and `TbNoteEditor`** with the Interfaces above.

- [ ] **Step 4: Run to verify they pass**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.notes.*"`
Expected: PASS, 11 tests in `TbNotesTest`, 6 in `TbNoteEditorTest`.
Run: `grep -n "import android\|import be.submanifold.pentelive.Game" /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android/app/src/main/java/be/submanifold/pentelive/notes/TbNotes.java /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android/app/src/main/java/be/submanifold/pentelive/notes/TbNoteEditor.java`
Expected: no output.

- [ ] **Step 5: Commit**

```bash
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android add app/src/main/java/be/submanifold/pentelive/notes/TbNotes.java app/src/main/java/be/submanifold/pentelive/notes/TbNoteEditor.java app/src/test/java/be/submanifold/pentelive/notes/TbNotesTest.java app/src/test/java/be/submanifold/pentelive/notes/TbNoteEditorTest.java
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android commit -S -m "feat(notes): TB private note model, reply classification and editor state"
```

---

### Task 2: Transport: POST that keeps error bodies, logged-out rule, client

**Files:**
- Modify: `app/src/main/java/be/submanifold/pentelive/net/AuthedHttp.java:113-134` (add the new method after `postFormAllowingErrors`)
- Modify: `app/src/main/java/be/submanifold/pentelive/net/LoggedOutDetector.java:18-31`
- Create: `app/src/main/java/be/submanifold/pentelive/notes/TbNotesClient.java`
- Test: `app/src/test/java/be/submanifold/pentelive/net/AuthedHttpTest.java`, `app/src/test/java/be/submanifold/pentelive/net/LoggedOutDetectorTest.java`

**Interfaces:**
- Consumes: Task 1 `TbNotes.path`, `saveForm`, `classifyLoad`, `classifySave`, `SaveResult`, `SaveOutcome.FAILED`. Existing `AuthedHttp.getAllowingErrors(String, int)` (`AuthedHttp.java:101-103`), `RedactingLog.e(String, String, Throwable)`.
- Produces:
  - `public Reply postFormReturningErrors(String path, String form, int timeoutMs) throws IOException` in `AuthedHttp`, implemented as `send(path, () -> exchangePost(path, form, timeoutMs, true, FORM_TYPE))`. Javadoc: unlike `postFormAllowingErrors` it appends no credentials; the cookie session authenticates, as for `/gameServer/tb/game`.
  - `LoggedOutDetector.isLoggedOut`: when `requestPath.equals("/gameServer/tb/note")`, return `body.contains("name=\"login_form\"") || finalPath.equals("/gameServer/mobile/index.jsp")` and skip the other markers. Every other path is unchanged.
  - `public final class TbNotesClient` (private constructor, class doc "Blocking calls to /gameServer/tb/note; run inside a BackgroundTask"):
    - `static final int TIMEOUT_MS = 30_000;`
    - `public static TbNotes.Note load(String gid)` returns `TbNotes.classifyLoad(code, body)` of `getAllowingErrors(TbNotes.path(gid), TIMEOUT_MS)`. It catches `IOException | RuntimeException`, logs `RedactingLog.e(TAG, "note load failed", e)` and returns null. Never log the body.
    - `public static TbNotes.SaveResult save(String gid, String text, Long updated)` POSTs `TbNotes.saveForm(...)` with `postFormReturningErrors(TbNotes.PATH, form, TIMEOUT_MS)` and returns `classifySave`. The same exceptions give `TbNotes.classifySave(0, null)` (that is, `FAILED`).

- [ ] **Step 1: Write the failing tests**

In `LoggedOutDetectorTest` add:

```java
@Test public void tbNote_jsonContainingMarkers_isNotLoggedIn() {
    assertFalse(LoggedOutDetector.isLoggedOut("/gameServer/tb/note", "/gameServer/tb/note",
            "{\"note\":\"Error: not logged in. Invalid name or password, please try again. name=\\\"login_form\\\"\",\"canEdit\":true,\"updated\":1}"));
}
@Test public void tbNote_loginPage_isLoggedOut() {
    assertTrue(LoggedOutDetector.isLoggedOut("/gameServer/tb/note", "/gameServer/tb/note",
            "<form name=\"login_form\" method=\"post\" action=\"/gameServer/index.jsp\">"));
    assertTrue(LoggedOutDetector.isLoggedOut("/gameServer/tb/note", "/gameServer/mobile/index.jsp", ""));
}
```

The existing `errorPageNotLoggedIn_isLoggedOut` and `indexJsonError_isLoggedOut` must keep passing unchanged.

In `AuthedHttpTest`, using its existing `loggedIn`, `serve`, `loginSuccess` and `data` helpers (`AuthedHttpTest.java:69-116`):

```java
@Test public void postFormReturningErrors_returns409Body_withoutCredentials() throws Exception {
    loggedIn("tok");
    serve(loginSuccess("tok"), (r, n) -> new MockResponse().setResponseCode(409)
            .setBody("{\"error\":\"conflict\",\"note\":\"t\",\"canEdit\":true,\"updated\":2}"));
    AuthedHttp.Reply r = http.postFormReturningErrors("/gameServer/tb/note", "gid=5&note=x&updated=1", 30_000);
    assertEquals(409, r.code);
    assertTrue(r.body.contains("\"conflict\""));
    String sent = data.get(0).getBody().readUtf8();
    assertEquals("gid=5&note=x&updated=1", sent);
    assertFalse(sent.contains("password2"));
}
@Test public void postFormReturningErrors_loginPage_reLogsInAndRetriesTheSameForm() throws Exception {
    loggedIn("old");
    serve(loginSuccess("new"), (r, loginsSoFar) -> loginsSoFar == 0
            ? new MockResponse().setResponseCode(200).setBody("<form name=\"login_form\" method=\"post\">")
            : new MockResponse().setResponseCode(200).setBody("{\"note\":\"x\",\"canEdit\":true,\"updated\":3}"));
    AuthedHttp.Reply r = http.postFormReturningErrors("/gameServer/tb/note", "gid=5&note=x&updated=", 30_000);
    assertEquals(200, r.code);
    assertEquals(2, data.size());
    assertEquals("gid=5&note=x&updated=", data.get(1).getBody().readUtf8());
}
```

- [ ] **Step 2: Run to verify they fail**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.net.LoggedOutDetectorTest" --tests "be.submanifold.pentelive.net.AuthedHttpTest"`
Expected: FAIL. `postFormReturningErrors` is missing (compile error). After a stub, `tbNote_jsonContainingMarkers_isNotLoggedIn` fails.

- [ ] **Step 3: Implement** `postFormReturningErrors`, the `LoggedOutDetector` rule, and `TbNotesClient`, as in Interfaces.

- [ ] **Step 4: Run to verify they pass**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.net.*"`
Expected: PASS, with no failures in any existing `net` test.

- [ ] **Step 5: Commit**

```bash
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android add app/src/main/java/be/submanifold/pentelive/net/AuthedHttp.java app/src/main/java/be/submanifold/pentelive/net/LoggedOutDetector.java app/src/main/java/be/submanifold/pentelive/notes/TbNotesClient.java app/src/test/java/be/submanifold/pentelive/net/AuthedHttpTest.java app/src/test/java/be/submanifold/pentelive/net/LoggedOutDetectorTest.java
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android commit -S -m "feat(notes): tb/note client, error-keeping form POST and note-safe logged-out check"
```

---

### Task 3: Seat detection on `Game`

**Files:**
- Modify: `app/src/main/java/be/submanifold/pentelive/Game.java:740-746` (add the helper next to `isCancelPromptFor`), the `parseGame` player blocks at `:767-790`, and `:1065`
- Modify: `app/src/main/java/be/submanifold/pentelive/BoardActivity.java` (an empty `public void probeNotes()` placeholder, so `Game` compiles; Task 5 fills it in)
- Test: `app/src/test/java/be/submanifold/pentelive/GameSeatTest.java`

**Interfaces:**
- Consumes: `parseGame` locals `p1Name`, `p2Name` (`Game.java:767`, both default `""`) and `PentePlayer.mPlayerName` (default `""`, `PentePlayer.java:39`).
- Produces:
  - `static boolean isSeated(String p1Name, String p2Name, String me)`, package-private and pure. It returns false when `me` is null or empty, else true when `me` `equalsIgnoreCase` a non-null `p1Name` or `p2Name`, the same comparison `parseGame` uses at `:770`/`:784`.
  - `private boolean mSeated;`. It is set once per `parseGame` after both player blocks: `mSeated = isSeated(p1Name, p2Name, PentePlayer.mPlayerName);`. It is not parcelled: it is false until the first JSON parse.
  - `public boolean isViewerSeated()`.
  - In `parseGame`, directly before `((BoardActivity) boardView.getContext()).invalidateOptionsMenu();` (`:1065`), call `((BoardActivity) boardView.getContext()).probeNotes();`.

- [ ] **Step 1: Write the failing test** `GameSeatTest`:

```java
@Test public void player1_isSeated() { assertTrue(Game.isSeated("iostest", "graviton", "iostest")); }
@Test public void player2_caseInsensitive_isSeated() { assertTrue(Game.isSeated("iostest", "Graviton", "graviton")); }
@Test public void spectatorOrParent_isNotSeated() { assertFalse(Game.isSeated("kidstb1", "graviton", "iostest")); }
@Test public void notLoggedIn_isNotSeated() {
    assertFalse(Game.isSeated("", "", ""));
    assertFalse(Game.isSeated("", "graviton", null));
}
@Test public void missingPlayers_isNotSeated() { assertFalse(Game.isSeated(null, null, "iostest")); }
```

- [ ] **Step 2: Run to verify it fails**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.GameSeatTest"`
Expected: FAIL, `isSeated` not found.

- [ ] **Step 3: Implement** as in Interfaces, including the empty `probeNotes()` in `BoardActivity`.

- [ ] **Step 4: Run to verify it passes**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.GameSeatTest" --tests "be.submanifold.pentelive.GameCancelPromptTest" --tests "be.submanifold.pentelive.GameCharacterizationTest"`
Expected: PASS (5 new tests; the existing ones unchanged).

- [ ] **Step 5: Commit**

```bash
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android add app/src/main/java/be/submanifold/pentelive/Game.java app/src/main/java/be/submanifold/pentelive/BoardActivity.java app/src/test/java/be/submanifold/pentelive/GameSeatTest.java
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android commit -S -m "feat(notes): know whether the viewer is seated in a TB game"
```

---

### Task 4: Notes screen and subscribers-only prompt

**Files:**
- Create: `app/src/main/java/be/submanifold/pentelive/notes/TbNotesPrompt.java`
- Create: `app/src/main/java/be/submanifold/pentelive/notes/TbNotesActivity.java`
- Create: `app/src/main/res/layout/activity_tb_notes.xml`
- Modify: `app/src/main/AndroidManifest.xml:49-50` (add the activity after `.BoardActivity`)
- Modify: `app/src/main/res/values/strings.xml:733`, `app/src/main/res/values-de/strings.xml:430` (insert before `</resources>`)
- Test: `app/src/test/java/be/submanifold/pentelive/TbNotesWiringSourceTest.java`

**Interfaces:**
- Consumes: Tasks 1-2 (`TbNotes`, `TbNoteEditor`, `TbNotesClient.load/save`), `BackgroundTask<Params, Result>`, `StoreActivity`, `MyApplication.activityResumed(Activity)`/`activityPaused()` (as `SendMessageActivity.java:96-106` does).
- Produces:
  - `public final class TbNotesPrompt { public static void showSubscribersOnly(Activity host, boolean finishHostOnDismiss) }`. It is an `androidx.appcompat.app.AlertDialog.Builder` with title `feature_not_available`, message `notes_subscribers_only`, positive `subscribe_now` → `host.startActivity(new Intent(host, StoreActivity.class))`, and negative `dismiss`. It calls `host.finish()` on dismiss only when `finishHostOnDismiss` is true.
  - `public class TbNotesActivity extends AppCompatActivity` with `public static final String EXTRA_GID = "gid";` (String, `Game.getGameID()`).
  - Layout ids: `toolbar`, `notesBanner` (TextView, gone), `notesServerText` (TextView, gone, `textIsSelectable`), `notesInput` (EditText, `maxLength="2000"`, `inputType="textMultiLine|textCapSentences"`, `gravity="top"`, hint `@string/notes_hint`, `importantForAutofill="no"`), `notesRenewButton` (gone, text `notes_renew_to_edit`), `notesSaveButton` (text `notes_save`). The root element copies `activity_send_message.xml:1-12` (a `RelativeLayout` with `android:fitsSystemWindows="true"`), because targetSdk 37 (`app/build.gradle:12`) enforces edge-to-edge and the app has no `EdgeToEdge`/`WindowInsetsCompat` handling; 23 of 59 layouts use this attribute. Toolbar styling copies `activity_send_message.xml:14-25`. Manifest entry: `android:name=".notes.TbNotesActivity"`, `android:screenOrientation="portrait"`, `android:windowSoftInputMode="adjustResize"`.
- Behaviour (one line each; the implementer writes the bodies):
  - `onCreate`: title `notes_title`. With a `savedInstanceState` that has `notes_loaded`, rebuild the editor with `TbNoteEditor.restore` from the keys `notes_updated` (absent = null), `notes_baseline`, `notes_conflict`, `notes_can_edit`, then apply the mode, and **do not** load or `setText`, because Android restores the `EditText` itself. If `editor.conflictText() != null`, rebuild the conflict UI (`notesBanner` = `notes_conflict`, `notesServerText` = `notes_conflict_server_version` + `"\n"` + `conflictText`, both visible), because plain `TextView`s do not save their text or visibility. The restore branch returns before the load task is created. Otherwise disable `notesInput` and `notesSaveButton` (`setEnabled(false)`) and run a load task, so nothing typed before the GET returns can be overwritten.
  - Known limitation (accepted, no text lost): if the activity is recreated while a save is in flight, that result is dropped and the restored editor keeps the old `updated`; the next Save may show a false conflict banner, with the user's text kept.
  - `onResume` / `onPause` call `MyApplication.activityResumed(this)` / `MyApplication.activityPaused()`, as `SendMessageActivity.java:96-106` does.
  - Load result: re-enable `notesInput` and `notesSaveButton` first. null → toast `notes_load_failed`, `finish()`. `TbNotes.entry(note)`: `EDITABLE` → `editor.loaded(note)`, `notesInput.setText(note.note)`, editable mode. `READ_ONLY` → same, read-only mode. `SUBSCRIBE_PROMPT` → `TbNotesPrompt.showSubscribersOnly(this, true)`.
  - Read-only mode: `notesInput.setKeyListener(null)`, `notesInput.setTextIsSelectable(true)`, Save gone, `notesBanner` shows `notes_read_only`, `notesRenewButton` visible → `StoreActivity`. The field's current text is never cleared.
  - Save click, registered as `notesSaveButton.setOnClickListener(...)` (a local or field named `notesSaveButton`), whose lambda calls `notesSaveButton.setEnabled(false)` first and then `new SaveTask(gid, notesInput.getText().toString(), editor.updated()).execute()`, a `BackgroundTask` around `TbNotesClient.save`. Every outcome re-enables Save (if still editable) and recomputes the back callback.
    - `SAVED` → `editor.loaded(r.note)`, hide banner and server text, toast `notes_saved`. Do not `setText`.
    - `CONFLICT` → `editor.conflict(r.note)`, `notesBanner` = `notes_conflict`, `notesServerText` = `getString(R.string.notes_conflict_server_version) + "\n" + r.note.note`, both visible. `notesInput` is untouched. If `!r.note.canEdit`, also read-only mode.
    - `SUBSCRIBERS_ONLY` → `editor.lapsed()`, read-only mode.
    - `TOO_LONG` → toast `notes_too_long`. `FAILED` → toast `notes_save_failed`.
  - Both tasks ignore their result when `isFinishing() || isDestroyed()`.
  - Back: one `OnBackPressedCallback` field, registered with `getOnBackPressedDispatcher().addCallback(this, backCallback)`. It is enabled only while `editor.isDirty(current text)`, updated from a `TextWatcher` on `notesInput` and after every load/save. `handleOnBackPressed` shows an AlertDialog titled `notes_discard_title` with positive `notes_discard` → `finish()` and negative `notes_keep_editing`. When it is disabled, the system finishes the activity (predictive back works).
  - `onSaveInstanceState`: when `editor.isLoaded()`, write the five keys above.
- Strings (English / German):

| name | en | de |
|---|---|---|
| `notes_title` | `Private notes` | `Private Notizen` |
| `notes_menu_locked` | `Private notes (subscribers)` | `Private Notizen (Abonnenten)` |
| `notes_subscribers_only` | `Private game notes are a subscriber feature. Only you can see them.` | `Private Spielnotizen sind eine Abonnentenfunktion. Nur du kannst sie sehen.` |
| `notes_hint` | `Only you can see this note.` | `Nur du kannst diese Notiz sehen.` |
| `notes_save` | `Save` | `Speichern` |
| `notes_saved` | `Saved` | `Gespeichert` |
| `notes_conflict` | `This note was changed on another device` | `Diese Notiz wurde auf einem anderen Gerät geändert` |
| `notes_conflict_server_version` | `Saved version:` | `Gespeicherte Version:` |
| `notes_read_only` | `Your subscription has ended. You can read this note but not change it.` | `Dein Abo ist abgelaufen. Du kannst diese Notiz lesen, aber nicht ändern.` |
| `notes_renew_to_edit` | `Renew to edit` | `Zum Bearbeiten verlängern` |
| `notes_load_failed` | `Could not load your note.` | `Deine Notiz konnte nicht geladen werden.` |
| `notes_save_failed` | `Could not save your note. Your text is still here.` | `Deine Notiz konnte nicht gespeichert werden. Dein Text ist noch da.` |
| `notes_too_long` | `A note can be at most 2000 characters.` | `Eine Notiz darf höchstens 2000 Zeichen lang sein.` |
| `notes_discard_title` | `Discard unsaved changes?` | `Ungespeicherte Änderungen verwerfen?` |
| `notes_discard` | `Discard` | `Verwerfen` |
| `notes_keep_editing` | `Keep editing` | `Weiter bearbeiten` |

`notes_title` doubles as the subscriber menu label in Task 5.

- [ ] **Step 1: Write the failing source test** `TbNotesWiringSourceTest`. Copy the `read(name)` helper from `BackWiringSourceTest.java:14-18` and add a `readRes(String relPath)` that resolves `src/main/` + relPath (falling back to `app/`):

```java
@Test public void notesActivityBackUsesDispatcherOnly() throws Exception {
    String s = read("notes/TbNotesActivity.java");
    assertTrue(s.contains("getOnBackPressedDispatcher().addCallback("));
    assertFalse(s.contains("setOnKeyListener"));
    assertFalse(s.contains("KEYCODE_BACK"));
    assertFalse(s.contains("void onBackPressed("));
    assertFalse(s.contains("dispatchKeyEvent"));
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
    assertEquals(16, n);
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
```

- [ ] **Step 2: Run to verify it fails**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.TbNotesWiringSourceTest"`
Expected: FAIL (`NoSuchFileException` for `TbNotesActivity.java`).

- [ ] **Step 3: Implement** `TbNotesPrompt`, `TbNotesActivity`, the layout, the manifest entry and the 16 strings in both files, as in Interfaces.

- [ ] **Step 4: Run to verify it passes, and that it builds**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.TbNotesWiringSourceTest" :app:assembleDebug`
Expected: PASS (8 tests), `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android add app/src/main/java/be/submanifold/pentelive/notes/TbNotesPrompt.java app/src/main/java/be/submanifold/pentelive/notes/TbNotesActivity.java app/src/main/res/layout/activity_tb_notes.xml app/src/main/AndroidManifest.xml app/src/main/res/values/strings.xml app/src/main/res/values-de/strings.xml app/src/test/java/be/submanifold/pentelive/TbNotesWiringSourceTest.java
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android commit -S -m "feat(notes): private notes screen with conflict, read-only and back handling"
```

---

### Task 5: Notes entry point on the TB board

**Files:**
- Modify: `app/src/main/res/menu/boardview_menu.xml:23-29` (add a fifth item after `action_new_message`)
- Modify: `app/src/main/java/be/submanifold/pentelive/BoardActivity.java`: the toolbar listener branch at `:236-316` (next to `else if (id == R.id.go_territory)` at `:288`), `onResume` `:744-748`, `onPrepareOptionsMenu` `:817-821`, and the `probeNotes()` placeholder from Task 3
- Test: `app/src/test/java/be/submanifold/pentelive/TbNotesWiringSourceTest.java` (extend)

**Interfaces:**
- Consumes: `Game.isViewerSeated()`, `Game.getGameID()` (Task 3), `TbNotesClient.load` (Task 2), `TbNotes.entry` (Task 1), `TbNotesPrompt.showSubscribersOnly`, `TbNotesActivity.EXTRA_GID` (Task 4).
- Produces:
  - Menu item `<item android:id="@+id/action_notes" android:title="@string/notes_title" app:showAsAction="never"/>`. It goes in the overflow, because the toolbar already shows four `always` icons and the repo has no notes drawable.
  - `BoardActivity` fields `private TbNotes.Note notesProbe;` and `private int notesProbeSeq;`.
  - `public void probeNotes()`: if `game == null || !game.isViewerSeated()`, set `notesProbe = null` and return. Otherwise increment `notesProbeSeq` and run a `BackgroundTask<Void, TbNotes.Note>` that calls `TbNotesClient.load(game.getGameID())`. In `onPostExecute` it drops the result when its captured seq is not the current one or the activity is finishing, else sets `notesProbe` and calls `invalidateOptionsMenu()`. Keep the previous `notesProbe` while a new probe runs, so the item does not flicker.
  - `onResume` calls `probeNotes()` after its existing lines. Returning from `TbNotesActivity` or `StoreActivity` refreshes the state.
  - `onPrepareOptionsMenu`: `MenuItem notes = menu.findItem(R.id.action_notes); notes.setVisible(game.isViewerSeated() && notesProbe != null); notes.setTitle(Boolean.TRUE.equals(PentePlayer.mSubscriber) ? R.string.notes_title : R.string.notes_menu_locked);`
  - Toolbar listener `else if (id == R.id.action_notes) { openNotes(); }`, with `private void openNotes()`: if `notesProbe == null`, return. `TbNotes.entry(notesProbe)` = `SUBSCRIBE_PROMPT` → `TbNotesPrompt.showSubscribersOnly(BoardActivity.this, false)`. Otherwise start `TbNotesActivity` with `EXTRA_GID = game.getGameID()`. `mSubscriber` is not consulted here.

- [ ] **Step 1: Extend the source test**

```java
@Test public void boardMenuHasOverflowNotesItem() throws Exception {
    String m = readRes("res/menu/boardview_menu.xml");
    int i = m.indexOf("@+id/action_notes");
    assertTrue(i > 0);
    assertTrue(m.substring(i, m.indexOf("/>", i)).contains("app:showAsAction=\"never\""));
}
@Test public void notesItemOnlyForSeatedViewerWithValidProbe() throws Exception {
    String s = read("BoardActivity.java");
    int i = s.indexOf("public boolean onPrepareOptionsMenu(Menu menu)");
    String body = s.substring(i, s.indexOf("return super.onPrepareOptionsMenu", i));
    assertTrue(body.contains("game.isViewerSeated() && notesProbe != null"));
    assertTrue(body.contains("Boolean.TRUE.equals(PentePlayer.mSubscriber)"));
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
```

- [ ] **Step 2: Run to verify it fails**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.TbNotesWiringSourceTest"`
Expected: FAIL on the 4 new tests; the 7 from Task 4 pass.

- [ ] **Step 3: Implement** the menu item and the `BoardActivity` changes, as in Interfaces.

- [ ] **Step 4: Run to verify it passes, plus the board suites**

Run: `GRADLE :app:testDebugUnitTest --tests "be.submanifold.pentelive.TbNotesWiringSourceTest" --tests "be.submanifold.pentelive.BackWiringSourceTest" --tests "be.submanifold.pentelive.NavButtonsSourceTest" :app:assembleDebug`
Expected: PASS (11 in `TbNotesWiringSourceTest`), `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android add app/src/main/res/menu/boardview_menu.xml app/src/main/java/be/submanifold/pentelive/BoardActivity.java app/src/test/java/be/submanifold/pentelive/TbNotesWiringSourceTest.java
git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android commit -S -m "feat(notes): private notes entry on the TB board for seated players"
```

---

### Task 6: Full suite and emulator end-to-end against the local backend

**Files:** none committed. `PentePlayer.development` is set to `true` only for this check and reverted before finishing. Scratch (screenshots, logcat, helper script) goes in `/private/tmp/claude-501/tb-notes/android/`.

**Interfaces:**
- Consumes: everything above, and a local pente.org stack running the server branch `tb-private-notes`, with `dsg_src/sql/2026-11-28-tb-note.sql` applied and deployed with `./justCompile`. Accounts `iostest` and `graviton`. Their credentials are in `/Users/waliedothman/.claudeboat/projects/-Users-waliedothman-mariposa-coding-pente-org-project/memory/local-backend-test-accounts.md`; keep them only in shell env vars and never write them to a file. You need one active TB game G between them; find it with SQL on `tb_game` (`p1_pid`/`p2_pid`, `state='A'`; `dsg_src/sql/schema.sql:971-975`) or create one from the app. HTTP checks use Python `urllib` with an unverified SSL context (`curl`/`wget` are hook-blocked); log in by POSTing `name2`/`password2` to `/gameServer/login.jsp` with a cookie jar. Commands, exactly as in the server plan (`pente.org/docs/superpowers/plans/2026-11-28-tb-private-notes-server-web.md:27`):
  - SQL: `docker compose -f /Users/waliedothman/mariposa/coding/pente.org-project/pente.org/docker-compose.yml exec -T main_db sh -c 'mariadb -uroot -p"$MYSQL_ROOT_PASSWORD" dsg'` with SQL on stdin. Never print `.env` values.
  - Redis: `docker compose -f /Users/waliedothman/mariposa/coding/pente.org-project/pente.org/docker-compose.yml exec -T pente_cache redis-cli HDEL pid:player <a>` (the cached player lives in Redis, which survives a `pente.org` restart). Below, "`HDEL`" means this command.
- Both accounts are non-subscribers by default (server plan lines 273-275). This task creates and removes its own temporary subscription row `transactionid='tbnote-e2e-android'`; it never edits a row it did not create.

- [ ] **Step 1: Full unit suite and debug build**

Run: `GRADLE :app:testDebugUnitTest :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`, 0 failures.

- [ ] **Step 2: Emulator run.** Set `PentePlayer.development = true`, then run `GRADLE :app:installDebug` on a running emulator. Record PASS or FAIL for each step with its evidence (a screenshot path, or an SQL or JSON line):
  0. Setup. SQL: `select pid, name from dsg_player where name in ('iostest','graviton');` (record `<a>` = iostest). `select pid, level, paymentdate, transactionid from dsg_subscribers where pid in (<a>,<b>);` and the same for `dsg_subscribers_ios`; if either account is an active subscriber through a row this task did not create, stop and report. Then `insert into dsg_subscribers (pid, level, paymentdate, transactionid, amount, verified) values (<a>, 131072, now(), 'tbnote-e2e-android', 0, 1);` (131072 = `MySQLDSGPlayerStorer.ONEYEAR`, as in the server plan line 275) and `HDEL`. In the app, return to the dashboard and pull to refresh (`MainActivity.java:96`), so `PentePlayer.mSubscriber` reloads (`PentePlayer.java:340`/`443`).
  1. As `iostest` (confirm with urllib that `GET /gameServer/tb/note?gid=<G>` gives `canEdit:true`), open G from the dashboard. The overflow menu shows `Private notes`. Open it: the field is empty, with the hint, and the toolbar sits below the status bar (not under it). Tap the field so the keyboard opens: the Save button stays fully visible above the keyboard and the navigation bar (screenshot).
  2. Hide on a non-JSON reply. If a server without the endpoint is available (the local stack still on `main` before the server deploy), open G there first: no Notes item, no crash. Otherwise mark this step "covered by `classifyLoad_onlyA200WithNoteJson`" and go on.
  3. Type `push left, keep 3` and Save. Toast `Saved`. SQL: `select note, updated from tb_note where gid=<G>` has the text. As `graviton` (urllib) GET the same gid: `note` is `""` (opponent isolation). Back out and reopen: the text loads.
  4. Double tap Save quickly: one POST only (server access log or SQL `updated` changes once), no conflict banner.
  5. Type an unsaved edit and toggle dark mode (`adb shell cmd uimode night yes`, then `no`). The activity recreates, and the unsaved text is still in the field. Back → `Discard unsaved changes?` → `Keep editing` keeps it.
  6. Conflict. With the screen open on an unsaved edit `plan B`, POST as `iostest` via urllib `gid=<G>&note=from tablet&updated=<current updated>`. Then Save in the app: banner `This note was changed on another device`, `Saved version:` + `from tablet`, and the field still reads `plan B`. Save again: `Saved`, and SQL shows `plan B`.
  7. Lapsed. SQL: `update dsg_subscribers set paymentdate = now() - interval 2 year where transactionid='tbnote-e2e-android';`, then `HDEL`. Confirm with urllib that GET now says `canEdit:false`. Return to the dashboard and pull to refresh (`MainActivity.java:96`) so `mSubscriber` drops. Open G: the item reads `Private notes (subscribers)`, the screen opens read-only with the text, the banner reads `notes_read_only`, and `Renew to edit` opens the store. Also: with the screen opened before the lapse and an edit typed, Save → read-only, and the typed text stays. Restore: `update dsg_subscribers set paymentdate = now() where transactionid='tbnote-e2e-android';`, then `HDEL`; GET shows `canEdit:true`; pull to refresh on the dashboard again.
  8. Non-subscriber without a note: as `graviton` (non-subscriber, no `tb_note` row of its own for G; confirm with urllib GET `{"note":"","canEdit":false,"updated":null}`), open G and tap Notes → `Feature not available` dialog. `dismiss` leaves the board open, and `subscribe now` opens the store.
  9. Non-player. As `iostest`, open a TB game between two other players (in-app web view game link → `WebViewActivity` → board), if one exists locally: no Notes item, and the urllib GET as `iostest` is 403 `not_player`. If no such game exists, mark it "covered by `GameSeatTest` and the server 403".
  10. Expired session: restart the `pente.org` container, then open Notes on G. It loads with no error (`AuthedHttp` logs in again).
  11. Delete: clear the field and Save → `Saved`. SQL: no `tb_note` row for (G, `iostest`).
  12. `adb logcat -d` saved to `/private/tmp/claude-501/tb-notes/android/logcat.txt` has no `FATAL EXCEPTION` from `be.submanifold.pentelive` and no note text in `RedactingLog` lines.
  13. Cleanup. SQL: `delete from dsg_subscribers where transactionid='tbnote-e2e-android';` and `delete from tb_note where gid=<G>;`, then `HDEL`. SQL `select count(*) from dsg_subscribers where transactionid='tbnote-e2e-android'` → 0.

- [ ] **Step 3: Revert, clean and tidy**

Run: `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android diff app/src/main/java/be/submanifold/pentelive/PentePlayer.java`. If the only change is the `development` flag, run `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android checkout -- app/src/main/java/be/submanifold/pentelive/PentePlayer.java`. Then run `GRADLE clean` and `git -C /Users/waliedothman/mariposa/coding/pente.org-project/pentelive-android status --porcelain`.
Expected: only ` M app/src/debug/res/raw/dev_localhost.crt` (pre-existing), no untracked files. `git -C ... log --oneline main..tb-private-notes` shows the five commits from Tasks 1-5.

---

## Deployment note

Release the app only after the SQL migration (main + replica) and the server are deployed (spec "Prod deploy order"). On an older server, GET returns 404 HTML, `classifyLoad` returns null, and the Notes item never appears, so an early release degrades quietly.

## Self-review notes (writer)

- Spec coverage (Android): entry only for p1/p2 → Tasks 3 and 5. Same endpoint, contract parsing → Tasks 1-2. Three states, with `canEdit` as authority and `mSubscriber` for display → Tasks 1 (`entry`), 4 and 5. Reused subscribers-only dialog, without the board-closing dismiss listener → Task 4 `TbNotesPrompt`. 409 handling that keeps the user's text → Tasks 1 (`conflict`) and 4. Hide on non-JSON → Tasks 1, 2 and 5. 2000-char limit → layout `maxLength` (Task 4) plus server `too_long` handling. Plain-text render → Global Constraints and source test. Back through `OnBackPressedDispatcher` → Task 4. German strings → Task 4. E2E → Task 6. Kids accounts and account deletion are server-only, so nothing is needed on Android (a parent viewing a kid's game is not seated, so it never probes).
- Decisions this plan makes where the spec leaves a choice: an overflow menu item rather than a toolbar icon (four `always` icons already, no notes drawable); a separate activity rather than a dialog (back handling, keyboard, state restore); a probe on every `parseGame` and `onResume`, so lapse or purchase changes show without reopening the board; the unsaved-changes prompt on back; Save does not `setText` after success, so typing during a save is never overwritten.
- Deviation, with reason: `LoggedOutDetector` gets a path-specific rule for `/gameServer/tb/note`, because this is the first endpoint that echoes arbitrary user text back inside the body (Review Focus 1).
