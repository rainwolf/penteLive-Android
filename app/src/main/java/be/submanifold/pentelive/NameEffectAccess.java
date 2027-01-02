package be.submanifold.pentelive;

/** What the name effect settings offer: nothing, a look at the effects, or a choice. */
enum NameEffectAccess {
    HIDDEN, PREVIEW, CHOOSE;

    static NameEffectAccess of(boolean loggedIn, boolean canChoose) {
        if (!loggedIn) {
            return HIDDEN;
        }
        return canChoose ? CHOOSE : PREVIEW;
    }

    /** Whether OK sends the choice: only CHOOSE, and only a changed one. */
    boolean saves(int chosen, int current) {
        return this == CHOOSE && chosen != current;
    }
}
