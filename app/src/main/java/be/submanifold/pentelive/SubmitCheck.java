package be.submanifold.pentelive;

/**
 * Tells whether a submit whose reply was lost reached the server: compares a fingerprint of the
 * game taken before the submit with the game as the server reports it now.
 */
final class SubmitCheck {

    private SubmitCheck() {
    }

    /** The turn-relevant state of {@code g}, or null for null input. */
    static String fingerprint(JsonModels.GameResponse g) {
        if (g == null) {
            return null;
        }
        return s(g.moves) + "|" + s(g.currentPlayer) + "|" + s(g.state) + "|" + s(g.goState) + "|"
                + s(g.dPenteState) + "|" + s(g.renjuPhase) + "|" + s(g.renjuOffers) + "|"
                + s(g.renjuSwaps) + "|" + s(g.swap2pass);
    }

    /** TRUE = the server state changed since {@code before}, FALSE = unchanged, null = unknown. */
    static Boolean applied(String before, JsonModels.GameResponse after) {
        if (before == null || after == null) {
            return null;
        }
        return !fingerprint(after).equals(before);
    }

    private static String s(Object o) {
        return o == null ? "" : o.toString();
    }
}
