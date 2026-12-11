package be.submanifold.pentelive;

/** Reads the move order from the server's stone-colour string, e.g. "white (p1)" or "black (p2)". */
final class StoneSeat {

    private StoneSeat() {
    }

    /** 1 when the player moves first, 2 when second, 0 when the string does not say. */
    static int moveOrder(String serverColor) {
        if (serverColor == null) {
            return 0;
        }
        if (serverColor.contains("(p1)")) {
            return 1;
        }
        if (serverColor.contains("(p2)")) {
            return 2;
        }
        return 0;
    }
}
