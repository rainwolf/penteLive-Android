package be.submanifold.pentelive;

import android.content.Context;

/**
 * When to ask for notification permission (X1): only after the first moment notifications
 * matter (a move sent, an invitation sent or accepted), once as a pre-prompt on API 33+,
 * then as a dismissable home banner while notifications stay off.
 */
final class NotificationAsk {

    enum Action { NONE, PRE_PROMPT, BANNER }

    private NotificationAsk() {
    }

    static Action decide(int sdk, boolean enabled, boolean askPending, boolean prePromptShown, boolean bannerDismissed) {
        if (enabled || bannerDismissed) return Action.NONE;
        if (!askPending) return Action.NONE;
        if (sdk >= 33 && !prePromptShown) return Action.PRE_PROMPT;
        return Action.BANNER;
    }

    /** Records that the user just did something that a notification would follow up on. */
    static void markPending(Context c) {
        PrefUtils.saveBooleanToPrefs(c, PrefUtils.PREFS_NOTIF_ASK_PENDING_KEY, true);
    }

    static boolean isPending(Context c) {
        return PrefUtils.getBooleanFromPrefs(c, PrefUtils.PREFS_NOTIF_ASK_PENDING_KEY, false);
    }

    static boolean isPrePromptShown(Context c) {
        return PrefUtils.getBooleanFromPrefs(c, PrefUtils.PREFS_NOTIF_PREPROMPT_SHOWN_KEY, false);
    }

    static void markPrePromptShown(Context c) {
        PrefUtils.saveBooleanToPrefs(c, PrefUtils.PREFS_NOTIF_PREPROMPT_SHOWN_KEY, true);
    }

    static boolean isBannerDismissed(Context c) {
        return PrefUtils.getBooleanFromPrefs(c, PrefUtils.PREFS_NOTIF_BANNER_DISMISSED_KEY, false);
    }

    static void markBannerDismissed(Context c) {
        PrefUtils.saveBooleanToPrefs(c, PrefUtils.PREFS_NOTIF_BANNER_DISMISSED_KEY, true);
    }
}
