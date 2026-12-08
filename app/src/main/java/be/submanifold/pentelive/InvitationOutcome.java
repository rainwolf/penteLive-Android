package be.submanifold.pentelive;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds the game an accepted invitation started, by comparing the game lists before and after. */
final class InvitationOutcome {

    private InvitationOutcome() {
    }

    static Set<String> gameIds(List<Game> a, List<Game> b) {
        Set<String> ids = new HashSet<>();
        addAll(ids, a);
        addAll(ids, b);
        return ids;
    }

    private static void addAll(Set<String> ids, List<Game> games) {
        if (games == null) {
            return;
        }
        for (Game g : games) {
            ids.add(g.getGameID());
        }
    }

    /** The first game not in {@code gidsBefore} against {@code opponent} (ignoring case), active games first; null if none. */
    static Game findStartedGame(Set<String> gidsBefore, List<Game> active, List<Game> nonActive, String opponent) {
        Game g = firstNew(gidsBefore, active, opponent);
        return g != null ? g : firstNew(gidsBefore, nonActive, opponent);
    }

    private static Game firstNew(Set<String> gidsBefore, List<Game> games, String opponent) {
        if (games == null || opponent == null) {
            return null;
        }
        for (Game g : games) {
            if (!gidsBefore.contains(g.getGameID()) && opponent.equalsIgnoreCase(g.getOpponentName())) {
                return g;
            }
        }
        return null;
    }
}
