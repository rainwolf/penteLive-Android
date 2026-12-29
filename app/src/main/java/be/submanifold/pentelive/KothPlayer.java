package be.submanifold.pentelive;

/**
 * Created by waliedothman on 06/07/16.
 */
public class KothPlayer {
    private final String name;
    private final String rating;
    private final String lastGame;
    private final boolean canBeChallenged;
    private final int crown;
    private final int color;
    private final int nameEffect;

    public KothPlayer(String name, String rating, String lastGame, boolean canBeChallenged, int crown, int color, int nameEffect) {
        this.name = name;
        this.rating = rating;
        this.lastGame = lastGame;
        this.canBeChallenged = canBeChallenged;
        this.crown = crown;
        this.color = color;
        this.nameEffect = nameEffect;
    }

    public boolean isCanBeChallenged() {
        return canBeChallenged;
    }

    public String getName() {
        return name;
    }

    public String getRating() {
        return rating;
    }

    public String getLastGame() {
        return lastGame;
    }

    public int getCrown() {
        return crown;
    }

    public int getColor() {
        return color;
    }

    public int getNameEffect() {
        return nameEffect;
    }
}
