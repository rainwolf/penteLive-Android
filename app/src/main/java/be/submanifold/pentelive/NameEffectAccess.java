package be.submanifold.pentelive;

/** What the name effect settings offer: nothing, a look at the effects, or a choice. */
enum NameEffectAccess {
    HIDDEN, PREVIEW, CHOOSE;

    static NameEffectAccess of(boolean loggedIn, boolean dashboardLoaded, boolean canChoose) {
        if (!loggedIn) {
            return HIDDEN;
        }
        if (canChoose) {
            return CHOOSE;
        }
        // not loaded yet: this may be a Patron
        return dashboardLoaded ? PREVIEW : HIDDEN;
    }

    /** Whether OK sends the choice: only CHOOSE, and only a changed one. */
    boolean saves(int chosen, int current) {
        return this == CHOOSE && chosen != current;
    }
}
