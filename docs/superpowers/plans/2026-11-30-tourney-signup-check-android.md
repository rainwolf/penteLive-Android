# Tournament "signed up" checkmark (Android) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On the dashboard's tournaments group, a tournament row the player is registered for shows a checkmark instead of the status dot, in the colour the dot would have had (orange for `tournamentState` "1"/"2", green for "3"). Rows the player is not registered for keep the dot exactly as today. There is no new visible text. TalkBack reads a localized "signed up".

**Architecture:** The server adds `registered` (boolean) to each dashboard `TournamentEntry` (separate pente.org plan). Gson reads it into `JsonModels.IndexResponse.TournamentEntry.registered`, which defaults to false when the field is missing (old server). `PentePlayer` copies it into `Tournament` through a new package-private static `tournamentsFrom(json)`, extracted from `populateFromJson` so it can be tested on the JVM (`populateFromJson` itself touches `MyApplication.getContext()` and prefs). `Tournament` carries the flag through its constructor and Parcel, and exposes `statusGlyph()` (U+2713 CHECK MARK when registered, U+2B24 otherwise). `DashboardListAdapter` uses `statusGlyph()` in place of the hard-coded U+2B24. The existing colour span (`sb.setSpan(fcs, 0, 1, ...)`) colours the glyph unchanged. The adapter also sets a content description on the name view only for registered rows, and clears it on every recycled row.

**Tech Stack:** Java (minSdk 26), Gson, JUnit 4 local unit tests (`returnDefaultValues = true`, `app/build.gradle:74-83`; no Robolectric, no Mockito, no androidTest sources), Gradle through the Android Studio JBR.

**Spec:** `/Users/waliedothman/mariposa/coding/pente.org-project/pente.org/docs/superpowers/specs/2026-11-30-tourney-signup-indicator-ideas.md`. Only the "Owner decisions (2026-11-30)" section (D1-D4) is authoritative. It overrides options A-D and the recommendation below it. In particular, there is no "Signed up" visible text, no new green colour and no `values-night` override, because the glyph reuses the dot's existing colours.

**Base:** `main` at `0822d26` (clean tree on 2026-11-30). Every `file:line` below was checked against that commit. Paths are relative to `/Users/waliedothman/mariposa/coding/pente.org-project/penteLive-Android/`. Earlier tasks shift line numbers, so match on the quoted code, not the number.

## Global Constraints

- Repo `/Users/waliedothman/mariposa/coding/pente.org-project/penteLive-Android`. Always use `git -C <repo>`, never a git command that depends on the cwd.
- Branch: before Task 1, run `git -C <repo> checkout main && git -C <repo> pull --ff-only && git -C <repo> checkout -b tourney-signup-check`.
- Commits: `git -C <repo> commit -S -m "..."`. Stage explicit paths only, never `git add -A` or `git add .`. No co-author or generated-by lines. After each commit, read the diffstat and check the file count.
- Gradle needs JDK 17+. The default `JAVA_HOME` is JDK 8 and fails. `GRADLE <task>` means exactly:
  `env TMPDIR=/private/tmp/claude-501/tourney-check JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" /Users/waliedothman/mariposa/coding/pente.org-project/penteLive-Android/gradlew -p /Users/waliedothman/mariposa/coding/pente.org-project/penteLive-Android <task>`
  Create `/private/tmp/claude-501/tourney-check` first.
- Scratch, screenshots and logcat dumps go only under `/private/tmp/claude-501/tourney-check/`, never in the repo. Before each commit, `git -C <repo> status --porcelain | grep '^??'` must list only files this plan creates.
- Never fetch-and-run packages (no `npx`/`uvx`/`pipx run`/`bunx`). Use only the Gradle wrapper and tools already installed.
- Never commit `PentePlayer.development = true` (`app/src/main/java/be/submanifold/pentelive/PentePlayer.java:37`).
- `app/src/main/java/be/submanifold/pentelive/JsonModels.java` uses CRLF line endings. Keep CRLF on the added line. The other edited Java files use LF and are ASCII, so write glyphs as Java `\uXXXX` escapes, never as literal characters.
- D3, no visible text: the new string may only be used in `setContentDescription(...)`. It must never reach `mainText`, `detailText` or `ratingText`.
- Strings: `values/` and `values-de/` are the only folders with `strings.xml` (`values-night`, `values-v31`, `values-v35` and `values-w820dp` hold no strings). Add the new string to both.
- Do not change the KotH group's U+2B24 at `DashboardListAdapter.java:313`, the colours, the row tap routing or the row layout.

## Review Focus

1. **Parcel order.** `PentePlayer` is passed to `MainActivity` as a Parcelable extra (`MainActivity.java:82`), and it writes its tournaments with `dest.writeList(mTournaments)` (`PentePlayer.java:629`). If `Tournament`'s read order does not match its write order, every field after the mismatch is corrupted, or the read throws, on every login. Parcel cannot run in a JVM unit test here (stub android.jar, no Robolectric), so this is pinned by the source test `parcelWritesAndReadsRegisteredLastInSameOrder` (Task 1) and by E2E step 2, which only passes if the parcelled player still shows the right glyphs.
2. **Recycled rows.** `getChildView` reuses `convertView` across groups (`DashboardListAdapter.java:247-249`). A content description set on a registered tournament row would stay on a later game or message row that reuses the view, and TalkBack would read "signed up" there. Expected: `nameTextView.setContentDescription(null)` in the per-row reset block, next to `nameTextView.setText("")` (`DashboardListAdapter.java:266`). Pinned: source test `contentDescriptionResetForEveryRow` (Task 2).
3. **Colour span length and emoji rendering.** The colour span covers index 0 to 1 (`DashboardListAdapter.java:408`). A glyph longer than one UTF-16 char, such as U+2714 + U+FE0E, would leave part of it uncoloured. A glyph drawn from the colour emoji font ignores `ForegroundColorSpan`, and U+2714 HEAVY CHECK MARK is an emoji code point. U+2713 CHECK MARK is a single BMP char and has no emoji property. U+2713 is chosen on purpose, and it matches the iOS plan (`penteLive-iOS/docs/superpowers/plans/2026-11-30-tourney-signup-check-ios.md`, which also uses U+2713). The web also uses U+2713, so all three platforms draw the same glyph. Do not switch Android to U+2714 unless an emulator test first proves U+FE0E (VS15, variation selector 15, which asks for the plain-text form) takes effect there, and then the colour span must cover `glyph.length()`, not 1. Pinned: `statusGlyph_isSingleCharSoSpanCoversIt` (Task 1) and the E2E colour check.
4. **Old server.** A server without the field must give `registered == false` and today's dot. Pinned: `gson_missingRegistered_isFalse` and `tournamentsFrom_*` (Task 1).
5. **No visible text (D3).** Pinned: source test `signedUpStringOnlyInContentDescription` (Task 2) and E2E step 2.

---

## File Structure

| File | Status | Responsibility |
|---|---|---|
| `app/src/main/java/be/submanifold/pentelive/JsonModels.java` | Modify | `public boolean registered;` on `TournamentEntry` (:109-116). |
| `app/src/main/java/be/submanifold/pentelive/Tournament.java` | Modify | `registered` field, 7-arg constructor, `isRegistered()`, `statusGlyph()`, Parcel read/write. |
| `app/src/main/java/be/submanifold/pentelive/PentePlayer.java` | Modify | Extract package-private static `tournamentsFrom(json)` from the loop at :368-378, passing `entry.registered`. |
| `app/src/main/java/be/submanifold/pentelive/DashboardListAdapter.java` | Modify | Glyph from `statusGlyph()` (:326), content description reset (:266) and set for registered rows. |
| `app/src/main/res/values/strings.xml` | Modify | `tournament_signed_up` after `tournament_started` (:52). |
| `app/src/main/res/values-de/strings.xml` | Modify | Same key, after `tournament_started` (:50). |
| `app/src/test/java/be/submanifold/pentelive/TournamentRegisteredTest.java` | Create | Gson parse, `tournamentsFrom` pass-through, glyph choice, Parcel order source guard. |
| `app/src/test/java/be/submanifold/pentelive/TournamentCheckSourceTest.java` | Create | Adapter and strings source guards. |

---

### Task 1: Carry `registered` from JSON into `Tournament` and choose the glyph

**Files:**
- Modify: `app/src/main/java/be/submanifold/pentelive/JsonModels.java:109-116`
- Modify: `app/src/main/java/be/submanifold/pentelive/Tournament.java` (whole file, about 86 lines)
- Modify: `app/src/main/java/be/submanifold/pentelive/PentePlayer.java:368-378`
- Create: `app/src/test/java/be/submanifold/pentelive/TournamentRegisteredTest.java`

**Interfaces:**
- `JsonModels.IndexResponse.TournamentEntry`: add `public boolean registered;` after `public String date;`.
- `Tournament(String game, String name, String tournamentID, String round, String tournamentState, String date, boolean registered)` replaces the 6-arg constructor. There is exactly one caller, `PentePlayer.java:372`. It is the only `new Tournament(` in `app/src` apart from `CREATOR`'s `new Tournament(in)`.
- `public boolean isRegistered()`.
- `public static final String DOT = "\u2B24";` and `public static final String CHECK = "\u2713";`, plus `public String statusGlyph()` returning `registered ? CHECK : DOT`.
- `static List<Tournament> tournamentsFrom(JsonModels.IndexResponse json)` in `PentePlayer` (package-private, like `populateGameLists` at :196). It returns an empty list when `json.tournaments` is null.

- [ ] **Step 1: Write the failing tests.** Create `TournamentRegisteredTest.java`:

```java
package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.junit.Test;

public class TournamentRegisteredTest {
    private static JsonModels.IndexResponse parse(String tournamentsJson) {
        return new Gson().fromJson("{\"player\":{\"name\":\"me\"},\"tournaments\":" + tournamentsJson + "}",
                JsonModels.IndexResponse.class);
    }

    @Test public void gson_registeredTrue() {
        assertTrue(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1,\"registered\":true}]").tournaments.get(0).registered);
    }

    @Test public void gson_registeredFalse() {
        assertFalse(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1,\"registered\":false}]").tournaments.get(0).registered);
    }

    @Test public void gson_missingRegistered_isFalse() {
        assertFalse(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1}]").tournaments.get(0).registered);
    }

    @Test public void tournamentsFrom_passesRegisteredAndOtherFields() {
        List<Tournament> ts = PentePlayer.tournamentsFrom(parse(
                "[{\"name\":\"Up\",\"eventId\":7,\"numRounds\":0,\"gameName\":\"Pente\",\"status\":1,\"date\":\"d1\",\"registered\":true},"
                + "{\"name\":\"Run\",\"eventId\":8,\"numRounds\":2,\"gameName\":\"Keryo-Pente\",\"status\":3,\"date\":\"d2\"}]"));
        assertEquals(2, ts.size());
        Tournament up = ts.get(0);
        assertEquals("Pente", up.getGame());
        assertEquals("Up", up.getName());
        assertEquals("7", up.getTournamentID());
        assertEquals("0", up.getRound());
        assertEquals("1", up.getTournamentState());
        assertEquals("d1", up.getDate());
        assertTrue(up.isRegistered());
        assertFalse(ts.get(1).isRegistered());
        assertEquals("3", ts.get(1).getTournamentState());
    }

    @Test public void tournamentsFrom_nullList_isEmpty() {
        assertTrue(PentePlayer.tournamentsFrom(new Gson().fromJson("{\"player\":{\"name\":\"me\"}}",
                JsonModels.IndexResponse.class)).isEmpty());
    }

    @Test public void statusGlyph_checkWhenRegistered_dotOtherwise() {
        assertEquals("\u2713", new Tournament("Pente", "T", "1", "0", "1", "d", true).statusGlyph());
        assertEquals("\u2B24", new Tournament("Pente", "T", "1", "0", "1", "d", false).statusGlyph());
    }

    @Test public void statusGlyph_isSingleCharSoSpanCoversIt() {
        // DashboardListAdapter colours index 0..1 only.
        assertEquals(1, Tournament.CHECK.length());
        assertEquals(1, Tournament.DOT.length());
    }

    // Parcel is a stub in JVM tests (no Robolectric), so guard the order in the source:
    // registered is written last and read last, as a byte, in both places.
    @Test public void parcelWritesAndReadsRegisteredLastInSameOrder() throws Exception {
        Path p = Paths.get("src/main/java/be/submanifold/pentelive/Tournament.java");
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replaceAll("\\s+", " ");
        assertTrue(s.contains("date = in.readString(); registered = in.readByte() != 0; }"));
        assertTrue(s.contains("dest.writeString(date); dest.writeByte((byte) (registered ? 1 : 0)); }"));
    }
}
```

- [ ] **Step 2: Run it and see it fail.** `GRADLE :app:testDebugUnitTest --tests be.submanifold.pentelive.TournamentRegisteredTest`. Expected: compilation fails, because `registered`, `tournamentsFrom`, the 7-arg constructor and `statusGlyph` do not exist yet.

- [ ] **Step 3: `JsonModels.java`.** In `TournamentEntry` (:109-116), after `            public String date;` add `            public boolean registered; // missing (old server) -> false`. Use a CRLF ending.

- [ ] **Step 4: `Tournament.java`.**
  - Add `private final boolean registered;` after `private final String date;`, and the two constants `DOT` / `CHECK` from Interfaces.
  - Change the constructor to the 7-arg form and assign `this.registered = registered;`.
  - Add `isRegistered()` and `statusGlyph()`.
  - In `protected Tournament(Parcel in)`, after `date = in.readString();` add `registered = in.readByte() != 0;`.
  - In `writeToParcel`, after `dest.writeString(date);` add `dest.writeByte((byte) (registered ? 1 : 0));`.

- [ ] **Step 5: `PentePlayer.java`.** Replace the block at :368-378 (from `// Tournaments` through `this.mTournaments = newTournament;`) with `this.mTournaments = tournamentsFrom(json);`. Add this method next to `populateGameLists`:

```java
    static List<Tournament> tournamentsFrom(JsonModels.IndexResponse json) {
        List<Tournament> out = new ArrayList<>();
        if (json.tournaments != null) {
            for (JsonModels.IndexResponse.TournamentEntry entry : json.tournaments) {
                // Tournament(game, name, tournamentID, round, tournamentState, date, registered)
                out.add(new Tournament(entry.gameName, entry.name,
                        String.valueOf(entry.eventId), String.valueOf(entry.numRounds),
                        String.valueOf(entry.status), entry.date, entry.registered));
            }
        }
        return out;
    }
```

- [ ] **Step 6: Run the tests and see them pass.** Run the Step 2 command. Expected: `BUILD SUCCESSFUL` and 8 tests pass. Then run `GRADLE :app:testDebugUnitTest`. Expected: the whole suite passes, including `UnknownGameIdTest` and `KidFlagTest`.

- [ ] **Step 7: Commit.** Stage the 4 files above, then `git -C <repo> commit -S -m "Carry tournament registered flag into Tournament"`. Check that the diffstat shows 4 files.

### Task 2: Render the checkmark and the TalkBack label

**Files:**
- Modify: `app/src/main/java/be/submanifold/pentelive/DashboardListAdapter.java:266, :324-337`
- Modify: `app/src/main/res/values/strings.xml:52`, `app/src/main/res/values-de/strings.xml:50`
- Create: `app/src/test/java/be/submanifold/pentelive/TournamentCheckSourceTest.java`

**Interfaces:** new string `tournament_signed_up`: `values` = `signed up`, `values-de` = `angemeldet`.

- [ ] **Step 1: Write the failing source test.** It follows the `TbNotesWiringSourceTest` pattern (no Robolectric):

```java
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
```

(In the Java test source, `"\\u2B24"` is an escaped backslash followed by `u2B24`, so it matches the six-character escape as written in `DashboardListAdapter.java`; Java does not treat a backslash preceded by another backslash as the start of a Unicode escape.)

- [ ] **Step 2: Run it and see it fail.** `GRADLE :app:testDebugUnitTest --tests be.submanifold.pentelive.TournamentCheckSourceTest`. Expected: 4 failures (assertion errors, not compile errors).

- [ ] **Step 3: Strings.** In `values/strings.xml`, after the `tournament_started` line (:52), add `    <string name="tournament_signed_up">signed up</string>`. In `values-de/strings.xml`, after its `tournament_started` line (:50), add `    <string name="tournament_signed_up">angemeldet</string>`.

- [ ] **Step 4: Adapter.**
  - In the reset block, immediately after `        nameTextView.setText("");` (:266), add `        nameTextView.setContentDescription(null);`.
  - In the `TOURNAMENTGROUP` branch, replace `mainText = "\u2B24  " + tournament.getName();` (:326) with `mainText = tournament.statusGlyph() + "  " + tournament.getName();`.
  - At the end of that branch, after `color = 0;` (:336), add:
    ```java
            if (tournament.isRegistered()) {
                nameTextView.setContentDescription(tournament.getName() + ", " + ctx.getString(R.string.tournament_signed_up));
            }
    ```
  - Leave the colour block at :403-409 unchanged. It already colours index 0 orange (`R.color.orange`) for states "1"/"2" and `Color.GREEN` otherwise, so the check gets the dot's colour.

- [ ] **Step 5: Run the tests and see them pass.** Run the Step 2 command, then `GRADLE :app:testDebugUnitTest`, then `GRADLE :app:assembleDebug` (this also checks that `R.string.tournament_signed_up` resolves). Expected: `BUILD SUCCESSFUL` each time.

- [ ] **Step 6: Commit.** Stage the 4 files, then `git -C <repo> commit -S -m "Show a checkmark for registered tournaments on the dashboard"`. Check that the diffstat shows 4 files.

### Task 3: Emulator check against the local backend (manual, no commit)

Prerequisite: the pente.org server change (the `registered` field in `IndexResponse.TournamentEntry`) is compiled into the local Docker stack. Without it, step 2 must show only dots. That is still a valid old-server check, but it does not prove the checkmark.

- [ ] **Step 1: Point the app at localhost.** Temporarily set `PentePlayer.development = true` (`PentePlayer.java:37`). Run `GRADLE :app:installDebug` on a running emulator. Log in as a local test account (credentials are in `pente-react-native/.env.local`; never copy them into the repo).
- [ ] **Step 2: Glyph and colour.** You need at least one upcoming tournament the account is signed up for, one it is not signed up for, and one in progress with rounds > 0 that it is in. Sign up through the row tap (`tournamentConfirm.jsp`) if needed, then refresh the dashboard. Expected:
  - Registered upcoming row (state 1): orange checkmark.
  - Registered in-progress row with 0 rounds, registration closed (state 2): orange checkmark. If no such tournament exists locally, record "state 2 not exercised" rather than skipping silently.
  - Unregistered row: dot, unchanged.
  - Registered in-progress row with rounds > 0 (state 3): green checkmark.
  - Visibility (pass rule): the check must be clearly visible, not just the right colour, in both light and dark mode, next to an unregistered dot. U+2713 is a thin stroke and `Color.GREEN` (#00FF00) on a light row is weak. If it fails, the fallback is to add `sb.setSpan(new StyleSpan(Typeface.BOLD), 0, 1, Spannable.SPAN_INCLUSIVE_INCLUSIVE)` for registered rows only, next to the colour span; this keeps a single char so the 0..1 span stays right. Do not fall back to U+2714 (see Review Focus 3).
  - Name position: U+2713 and U+2B24 come from fallback fonts with different advance widths, so tournament names start at slightly different x positions on registered and unregistered rows. This is expected and accepted (no added text, so D3 holds). Note it in the screenshot notes; do not pad to equalise.
  - No new words anywhere on the row.
  - Take screenshots in light and dark mode and save them under `/private/tmp/claude-501/tourney-check/`.

  This step also proves the Parcel round trip, because the dashboard renders from the `PentePlayer` parcelled into `MainActivity`.
- [ ] **Step 3: TalkBack (required, not optional).** This is the only check that catches a content-description leak on recycled rows; `contentDescriptionResetForEveryRow` only matches the source text. Turn TalkBack on and focus the registered row. Expected: it reads the name followed by "signed up". Then scroll so that rows are recycled and focus a game or message row. Expected: no "signed up". Withdraw and refresh. Expected: the row shows the dot again and has no label.
- [ ] **Step 4: Optionally, German.** Switch the emulator to German. Expected: TalkBack reads "angemeldet".
- [ ] **Step 5: Restore.** Set `development` back to `false`. `git -C <repo> status --porcelain` must show nothing, and `git -C <repo> diff main --stat` must list only the 8 files from Tasks 1-2.

## Deploy order (D4)

Deploy the server first. Old app builds ignore the new field. This build treats a missing field as false and shows today's dots, so the Android release can ship any time after the server deploy.
