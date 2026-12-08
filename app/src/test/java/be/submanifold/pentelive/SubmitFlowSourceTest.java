package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;

/** Source-level guards for the confirmed-submit flow (X21; no Robolectric available). */
public class SubmitFlowSourceTest {

    private static String slurp(String rel) throws Exception {
        Path p = Paths.get("src/main/" + rel);
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    @Test public void noFinishImmediatelyAfterSubmit() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/BoardActivity.java");
        // exactly one call site left: the one inside sendMove; every path goes through sendMove
        assertEquals(1, s.split("game\\.submitMove\\(", -1).length - 1);
        assertTrue(s.contains("public void sendMove(String moves, String message, String renjuAction, boolean drawOffer, boolean alwaysClose, Runnable onSuccess)"));
    }

    @Test public void goScoreDialogUsesSendMove() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/Game.java");
        assertTrue(s.contains("host.sendMove(\"1\", \"\", null, false, true, null)"));
        assertTrue(s.contains("host.sendMove(\"0\", \"\", null, false, true, null)"));
        assertFalse(s.contains("host.finish();"));
    }

    @Test public void submitTaskReportsResult() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/Game.java");
        int i = s.indexOf("public class SubmitMoveTask extends BackgroundTask<Void, ServerReply>");
        assertTrue(i > 0);
        assertTrue(s.indexOf("listener.onSubmitResult(result)", i) > i);
        assertTrue(s.indexOf("getAllowingErrors(", i) > i);   // a 5xx must reach fromMobileReply, not throw
    }

    @Test public void guardsDestroyedActivity() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/BoardActivity.java");
        int i = s.indexOf("public void sendMove(");
        assertTrue(s.indexOf("isFinishing() || isDestroyed()", i) > i);
    }

    @Test public void networkFailureChecksServerFirst() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/BoardActivity.java");
        int i = s.indexOf("public void sendMove(");
        assertTrue(s.indexOf("game.checkMoveApplied(", i) > i);
    }

    @Test public void renjuPassClearsDrawArmed() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/BoardActivity.java");
        int i = s.indexOf("sendMove(\"225\"");
        assertTrue(i > 0);
        assertTrue(s.indexOf("renjuDrawArmed = false", i) > i);
    }
}
