package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class NameEffectTrackerTest {

    private static final float DURATION = 1200;

    private final NameEffectTracker tracker = new NameEffectTracker();

    private static Map<String, NameEffectTracker.Sight> sights(Object... keysAndSights) {
        Map<String, NameEffectTracker.Sight> sights = new HashMap<>();
        for (int i = 0; i < keysAndSights.length; i += 2) {
            sights.put((String) keysAndSights[i], (NameEffectTracker.Sight) keysAndSights[i + 1]);
        }
        return sights;
    }

    private static Map<String, NameEffectTracker.Sight> in(String key) {
        return sights(key, NameEffectTracker.Sight.IN);
    }

    private void assertElapsed(float expected, String key, long now) {
        assertEquals(expected, tracker.elapsed(key, now, DURATION), 0);
    }

    @Test
    public void playsOnceWhenTheNameComesIntoView() {
        tracker.update(in("ann"), true, 1000);
        assertElapsed(0, "ann", 1000);
        tracker.update(in("ann"), true, 2199);
        assertElapsed(1199, "ann", 2199);
        tracker.update(in("ann"), true, 2200);
        assertElapsed(-1, "ann", 2200);
        tracker.update(in("ann"), true, 9000);
        assertElapsed(-1, "ann", 9000);
    }

    @Test
    public void playsAgainAfterLeavingTheScreen() {
        tracker.update(in("ann"), true, 1000);
        tracker.update(sights("ann", NameEffectTracker.Sight.OUT), true, 1500);
        assertElapsed(-1, "ann", 1500);
        tracker.update(in("ann"), true, 5000);
        assertElapsed(0, "ann", 5000);
    }

    @Test
    public void aReloadNeitherRestartsNorCutsTheEffect() {
        // The tracker only sees keys, so a reload that moves ann to another row view looks like this.
        tracker.update(in("ann"), true, 1000);
        tracker.update(sights("bob", NameEffectTracker.Sight.IN, "ann", NameEffectTracker.Sight.IN), true, 1400);
        assertElapsed(400, "ann", 1400);
        assertElapsed(0, "bob", 1400);
    }

    @Test
    public void aRecycledRowStopsTheOldPlayer() {
        tracker.update(in("ann"), true, 1000);
        tracker.update(in("bob"), true, 1100);
        assertElapsed(-1, "ann", 1100);
        assertElapsed(0, "bob", 1100);
    }

    @Test
    public void theSameOpponentInTwoRowsPlaysPerRow() {
        tracker.update(in("game 1 ann"), true, 1000);
        tracker.update(sights("game 1 ann", NameEffectTracker.Sight.IN, "game 2 ann", NameEffectTracker.Sight.IN), true, 3000);
        assertElapsed(-1, "game 1 ann", 3000);
        assertElapsed(0, "game 2 ann", 3000);
    }

    @Test
    public void partlyVisibleNeitherStartsNorResets() {
        tracker.update(sights("ann", NameEffectTracker.Sight.PARTLY), true, 1000);
        assertElapsed(-1, "ann", 1000);
        tracker.update(in("ann"), true, 2000);
        tracker.update(sights("ann", NameEffectTracker.Sight.PARTLY), true, 2100);
        tracker.update(in("ann"), true, 2200);
        assertElapsed(200, "ann", 2200);
    }

    @Test
    public void reducedMotionPlaysNothing() {
        tracker.update(in("ann"), false, 1000);
        assertElapsed(-1, "ann", 1000);
        tracker.update(in("ann"), true, 1100);
        assertElapsed(-1, "ann", 1100);
    }

    @Test
    public void aReopenedScreenPlaysAgain() {
        tracker.update(in("ann"), true, 1000);
        tracker.reset();
        assertElapsed(-1, "ann", 1100);
        tracker.update(in("ann"), true, 4000);
        assertElapsed(0, "ann", 4000);
    }

    @Test
    public void stoppedStaysPlainAndForgottenPlaysAgain() {
        tracker.update(in("ann"), true, 1000);
        tracker.stop("ann");
        tracker.update(in("ann"), true, 1100);
        assertElapsed(-1, "ann", 1100);
        tracker.forget("ann");
        tracker.update(in("ann"), true, 1200);
        assertElapsed(0, "ann", 1200);
    }

    @Test
    public void onlyKnownEffectsOnColoredNamesPlay() {
        for (int id = 1; id <= 6; id++) {
            assertEquals(id, NameEffectTracker.playable(id, 0xff0000ff));
            assertEquals(0, NameEffectTracker.playable(id, 0));
        }
        for (int id : new int[]{-1, 0, 7, 8, 99}) {
            assertEquals(0, NameEffectTracker.playable(id, 0xff0000ff));
        }
    }

    @Test
    public void notPickedYetIsGleamInTheSettings() {
        assertEquals(0, NameEffectTracker.choiceIndex(0));
        assertEquals(0, NameEffectTracker.choiceIndex(1));
        assertEquals(6, NameEffectTracker.choiceIndex(7));
        assertEquals(0, NameEffectTracker.choiceIndex(8));
    }
}
