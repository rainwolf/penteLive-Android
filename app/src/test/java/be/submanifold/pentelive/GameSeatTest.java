package be.submanifold.pentelive;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GameSeatTest {
    @Test public void player1_isSeated() { assertTrue(Game.isSeated("iostest", "graviton", "iostest")); }
    @Test public void player2_caseInsensitive_isSeated() { assertTrue(Game.isSeated("iostest", "Graviton", "graviton")); }
    @Test public void spectatorOrParent_isNotSeated() { assertFalse(Game.isSeated("kidstb1", "graviton", "iostest")); }
    @Test public void notLoggedIn_isNotSeated() {
        assertFalse(Game.isSeated("", "", ""));
        assertFalse(Game.isSeated("", "graviton", null));
    }
    @Test public void missingPlayers_isNotSeated() { assertFalse(Game.isSeated(null, null, "iostest")); }
}
