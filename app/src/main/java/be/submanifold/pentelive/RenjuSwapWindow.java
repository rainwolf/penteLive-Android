package be.submanifold.pentelive;

/** Move-count decisions for the turn-based Renju swap window (stones already placed). */
final class RenjuSwapWindow {
    private RenjuSwapWindow() {}

    /** "Place 10" (Branch B) is offered only in the move-4 window. */
    static boolean showPlaceTen(int stones) {
        return stones == 4;
    }

    /**
     * Central-box radius for the next opening move given stones already placed
     * (server withinOpeningSquare): 1..4 stones -> same radius (3x3..9x9), 5+ (or 0) -> 0 = whole board.
     */
    static int openingBoxRadius(int stones) {
        return stones >= 1 && stones <= 4 ? stones : 0;
    }
}
