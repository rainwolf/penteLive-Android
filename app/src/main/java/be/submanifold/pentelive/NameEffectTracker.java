package be.submanifold.pentelive;

import java.util.HashMap;
import java.util.Map;

/**
 * Decides when the name effects of one list (or seat pair) play. Knows names only by key, so a
 * row that is bound again, or moves to another row view, keeps its effect. Pure: no Android classes.
 */
final class NameEffectTracker {
    // Ids shared with the server (NameEffect). 0 is none; as a saved choice 0 means not picked yet.
    static final int GLEAM = 1;
    static final int COMET = 2;
    static final int FIVE_IN_A_ROW = 3;
    static final int STONE_DROP = 4;
    static final int SPARKLE = 5;
    static final int COLOUR_WAVE = 6;
    static final int NO_EFFECT = 7;

    /** PARTLY neither starts an effect nor counts as having left the screen. */
    enum Sight {OUT, PARTLY, IN}

    private static final long NOT_PLAYING = -1;

    // Names in view, with the time their effect started or NOT_PLAYING.
    private final Map<String, Long> inView = new HashMap<>();

    /** The effect to draw: 0 for an unknown id or a name without a color. */
    static int playable(int effect, int color) {
        return color != 0 && effect >= GLEAM && effect <= COLOUR_WAVE ? effect : 0;
    }

    /** Position of a saved choice in the settings list, which is ordered by id from Gleam. */
    static int choiceIndex(int choice) {
        return choice >= GLEAM && choice <= NO_EFFECT ? choice - 1 : 0;
    }

    static float duration(int effect, int nameLength) {
        switch (effect) {
            case GLEAM:
                return 1200;
            case COMET:
                return 2000;
            case FIVE_IN_A_ROW:
                return 1480;
            case STONE_DROP:
                return 420 + 70 * nameLength;
            case SPARKLE:
                return 1410;
            default:
                return 1900;
        }
    }

    /** Names that came into view start playing; names no longer in sight are forgotten. */
    void update(Map<String, Sight> sights, boolean animate, long now) {
        inView.keySet().removeIf(key -> !sights.containsKey(key) || sights.get(key) == Sight.OUT);
        for (Map.Entry<String, Sight> entry : sights.entrySet()) {
            if (entry.getValue() == Sight.IN && !inView.containsKey(entry.getKey())) {
                inView.put(entry.getKey(), animate ? now : NOT_PLAYING);
            }
        }
    }

    /** Milliseconds into the effect, or -1 when the name is plain. */
    float elapsed(String key, long now, float duration) {
        Long start = inView.get(key);
        return start != null && start != NOT_PLAYING && now - start < duration ? now - start : -1;
    }

    /** No effect until the name has left the screen. */
    void stop(String key) {
        inView.put(key, NOT_PLAYING);
    }

    /** The name counts as not seen yet, so its effect plays again. */
    void forget(String key) {
        inView.remove(key);
    }

    void reset() {
        inView.clear();
    }
}
