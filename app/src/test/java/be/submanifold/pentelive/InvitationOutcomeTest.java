package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class InvitationOutcomeTest {

    private static Game game(String gid, String opponent) {
        return new Game(gid, "s" + gid, "Pente", opponent, "1500", "white (p1)", "5", "Not Rated", "false", "1", "0");
    }

    @Test public void gameIdsUnionsBothListsAndToleratesNull() {
        Set<String> ids = InvitationOutcome.gameIds(Arrays.asList(game("1", "a")), Arrays.asList(game("2", "b")));
        assertEquals(new HashSet<>(Arrays.asList("1", "2")), ids);
        assertEquals(Collections.singleton("1"), InvitationOutcome.gameIds(Arrays.asList(game("1", "a")), null));
    }

    @Test public void findsNewGameAgainstOpponentPreferringMyTurn() {
        Set<String> before = Collections.singleton("10");
        Game g10 = game("10", "bob");
        Game g11 = game("11", "Alice");
        Game g12 = game("12", "alice");
        assertSame(g11, InvitationOutcome.findStartedGame(before, Arrays.asList(g10, g11), Arrays.asList(g12), "alice"));
    }

    @Test public void fallsBackToNonActive() {
        Set<String> before = Collections.singleton("10");
        Game g12 = game("12", "alice");
        assertSame(g12, InvitationOutcome.findStartedGame(before, Arrays.asList(game("10", "bob")), Arrays.asList(g12), "alice"));
    }

    @Test public void nullWhenNothingNew() {
        Set<String> before = new HashSet<>(Arrays.asList("10", "12"));
        assertNull(InvitationOutcome.findStartedGame(before, Arrays.asList(game("10", "alice")), Arrays.asList(game("12", "alice")), "alice"));
    }
}
