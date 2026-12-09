package be.submanifold.pentelive;

import java.util.Map;

/**
 * Pure decisions for push notifications: what a payload is, which channel and ID it posts on,
 * whether it shows as a system notification, and where a tap on it leads. java.util only.
 */
final class NotificationRouting {

    enum Type { MOVE, INVITATION, MESSAGE, LIVE, REGISTERED, SILENT, OTHER }

    enum Route { BOARD, INVITATIONS, MESSAGE, LOBBY, HOME_GAME_GONE, HOME }

    static final String EXTRA_TYPE = "notifType", EXTRA_ID = "notifId";

    static final String CH_TURN = "penteLive_turnBased_channel",
            CH_MESSAGES = "penteLive_messages_channel",
            CH_LIVE = "penteLive_livePlay_channel";

    private static final String MOVE_PREFIX = "It's your move in a game of ";
    private static final String MOVE_SEP = " against ";
    private static final String INVITE_SEP = " has invited you to a game of ";
    private static final String MESSAGE_SEP = " sent you a new message! ";

    private NotificationRouting() {
    }

    static Type classify(Map<String, String> data) {
        if (data == null) return Type.OTHER;
        String message = data.get("message");
        if ("silentNotification".equals(message)) return Type.SILENT;
        if (data.containsKey("gameID")) return Type.MOVE;
        if (data.containsKey("setID")) return Type.INVITATION;
        if (data.containsKey("msgID")) return Type.MESSAGE;
        if (data.containsKey("liveBroadCastPlayer")) return Type.LIVE;
        if (message != null && (message.contains("registered for push notifications")
                || message.contains("registered for notifications"))) {
            return Type.REGISTERED;
        }
        return Type.OTHER;
    }

    static String key(Type t, Map<String, String> data) {
        if (data == null) return null;
        switch (t) {
            case MOVE: return data.get("gameID");
            case INVITATION: return data.get("setID");
            case MESSAGE: return data.get("msgID");
            case LIVE: return data.get("liveBroadCastPlayer");
            default: return null;
        }
    }

    static int notificationId(Type t, String key) {
        return (t.name() + ":" + key).hashCode();
    }

    /**
     * Data URI for a tap intent, unique per post. A cold-start tap leaves LoginActivity as the
     * task root; a later tap whose intent filter-equals that root intent only brings the task to
     * front (the trampoline never runs), so each tap intent must differ in its data.
     */
    static String tapData(long nonce) {
        return "pentelive-notification:" + nonce;
    }

    static String channelFor(Type t) {
        if (t == Type.LIVE) return CH_LIVE;
        if (t == Type.MESSAGE) return CH_MESSAGES;
        return CH_TURN;
    }

    /** {game, opponent}, or null when the wording does not match. */
    static String[] moveParts(String msg) {
        if (msg == null || !msg.startsWith(MOVE_PREFIX)) return null;
        String[] parts = msg.substring(MOVE_PREFIX.length()).split(MOVE_SEP, 2);
        return twoNonEmpty(parts);
    }

    /** {from, game}, or null when the wording does not match. */
    static String[] inviteParts(String msg) {
        if (msg == null) return null;
        return twoNonEmpty(msg.split(INVITE_SEP, 2));
    }

    /** {from, rest}, or null when the wording does not match. */
    static String[] messageParts(String msg) {
        if (msg == null) return null;
        return twoNonEmpty(msg.split(MESSAGE_SEP, 2));
    }

    private static String[] twoNonEmpty(String[] parts) {
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null;
        return parts;
    }

    /**
     * Whether to post a system notification. Silent pushes never post; a move for the game that
     * is on screen right now does not post (the board refreshes itself); everything else does.
     */
    static boolean shouldPostSystem(Type t, String key, boolean appVisible, String visibleGameId) {
        if (t == Type.SILENT) return false;
        if (t == Type.MOVE && appVisible && key != null && key.equals(visibleGameId)) return false;
        return true;
    }

    static Route route(Type t, boolean found) {
        switch (t) {
            case MOVE: return found ? Route.BOARD : Route.HOME_GAME_GONE;
            case INVITATION: return Route.INVITATIONS;
            case MESSAGE: return found ? Route.MESSAGE : Route.HOME;
            case LIVE: return Route.LOBBY;
            default: return Route.HOME;
        }
    }
}
