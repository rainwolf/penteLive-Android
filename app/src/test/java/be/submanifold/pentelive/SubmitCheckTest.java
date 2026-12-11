package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Pure tests for the submit fingerprint used to tell whether a lost submit reached the server. */
public class SubmitCheckTest {

    private static JsonModels.GameResponse game(String moves, String currentPlayer) {
        JsonModels.GameResponse g = new JsonModels.GameResponse();
        g.moves = moves;
        g.currentPlayer = currentPlayer;
        return g;
    }

    @Test public void nullsAreUnknown() {
        assertNull(SubmitCheck.applied(null, new JsonModels.GameResponse()));
        assertNull(SubmitCheck.applied("x", null));
        assertNull(SubmitCheck.fingerprint(null));
    }

    @Test public void unchangedIsFalse() {
        JsonModels.GameResponse g = game("1,2", "alice");
        assertEquals(Boolean.FALSE, SubmitCheck.applied(SubmitCheck.fingerprint(g), game("1,2", "alice")));
    }

    @Test public void newMoveIsTrue() {
        assertEquals(Boolean.TRUE, SubmitCheck.applied(SubmitCheck.fingerprint(game("1,2", "alice")), game("1,2,3", "bob")));
    }

    @Test public void phaseChangeIsTrue() {
        JsonModels.GameResponse a = game("1,2", "alice"), b = game("1,2", "alice");
        b.goState = "EVALUATE_DEAD_STONES";
        assertEquals(Boolean.TRUE, SubmitCheck.applied(SubmitCheck.fingerprint(a), b));
    }
}
