package be.submanifold.pentelive;

/** Move-count decisions for the turn-based Renju swap window (stones already placed). */
final class RenjuSwapWindow {
    private RenjuSwapWindow() {}

    /** "Place 10" (Branch B) is offered only in the move-4 window. */
    static boolean showPlaceTen(int stones) {
        return stones == 4;
    }

    /** Box radius for the move placed after "Don't swap"; 0 = whole board. */
    static int dontSwapBoxRadius(int stones) {
        return stones >= 5 ? 0 : stones;
    }

    /** Box radius while renjuPhase is MOVE: 9x9 only for move 5 (4 stones placed). */
    static int moveBoxRadius(int stones) {
        return stones == 4 ? 4 : 0;
    }
}
