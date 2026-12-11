package be.submanifold.pentelive;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

import be.submanifold.pentelive.NotificationRouting.Route;
import be.submanifold.pentelive.NotificationRouting.Type;

import static be.submanifold.pentelive.NotificationRouting.CH_LIVE;
import static be.submanifold.pentelive.NotificationRouting.CH_MESSAGES;
import static be.submanifold.pentelive.NotificationRouting.CH_TURN;
import static be.submanifold.pentelive.NotificationRouting.channelFor;
import static be.submanifold.pentelive.NotificationRouting.classify;
import static be.submanifold.pentelive.NotificationRouting.inviteParts;
import static be.submanifold.pentelive.NotificationRouting.key;
import static be.submanifold.pentelive.NotificationRouting.messageParts;
import static be.submanifold.pentelive.NotificationRouting.moveParts;
import static be.submanifold.pentelive.NotificationRouting.notificationId;
import static be.submanifold.pentelive.NotificationRouting.route;
import static be.submanifold.pentelive.NotificationRouting.shouldPostSystem;
import static be.submanifold.pentelive.NotificationRouting.tapData;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class NotificationRoutingTest {

    private static Map<String, String> m(String... kv) {
        Map<String, String> x = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) x.put(kv[i], kv[i + 1]);
        return x;
    }

    @Test
    public void classifiesByDataKey() {
        assertEquals(Type.MOVE, classify(m("gameID", "5", "message", "It's your move in a game of Pente against bob")));
        assertEquals(Type.INVITATION, classify(m("setID", "7", "message", "bob has invited you to a game of Pente")));
        assertEquals(Type.MESSAGE, classify(m("msgID", "9", "message", "bob sent you a new message! \n\"hi\"")));
        assertEquals(Type.LIVE, classify(m("liveBroadCastPlayer", "bob", "liveBroadCastGame", "Pente", "message", "Live Game Alert\nbob wants to play live Pente")));
        assertEquals(Type.SILENT, classify(m("message", "silentNotification")));
        assertEquals(Type.REGISTERED, classify(m("message", "Your device has been registered for push notifications")));
        assertEquals(Type.OTHER, classify(m("message", "Server maintenance tonight")));
        assertEquals(Type.OTHER, classify(m()));               // no message key: no NPE
    }

    @Test
    public void keysPerType() {
        assertEquals("5", key(Type.MOVE, m("gameID", "5")));
        assertEquals("7", key(Type.INVITATION, m("setID", "7")));
        assertEquals("9", key(Type.MESSAGE, m("msgID", "9")));
        assertEquals("bob", key(Type.LIVE, m("liveBroadCastPlayer", "bob")));
        assertNull(key(Type.OTHER, m("message", "x")));
    }

    @Test
    public void idsDistinctPerGame() {
        assertNotEquals(notificationId(Type.MOVE, "5"), notificationId(Type.MOVE, "6"));
        assertNotEquals(notificationId(Type.MOVE, "5"), notificationId(Type.INVITATION, "5"));
        assertEquals(notificationId(Type.MOVE, "5"), notificationId(Type.MOVE, "5"));
    }

    @Test
    public void channels() {
        assertEquals(CH_LIVE, channelFor(Type.LIVE));
        assertEquals(CH_MESSAGES, channelFor(Type.MESSAGE));
        assertEquals(CH_TURN, channelFor(Type.MOVE));
        assertEquals(CH_TURN, channelFor(Type.INVITATION));
    }

    @Test
    public void moveParts_ok() {
        assertArrayEquals(new String[]{"Pente", "bob"}, moveParts("It's your move in a game of Pente against bob"));
    }

    @Test
    public void moveParts_changedWordingIsNull() {
        assertNull(moveParts("Your turn vs bob"));
        assertNull(moveParts(null));
    }

    @Test
    public void inviteAndMessageParts() {
        assertArrayEquals(new String[]{"bob", "Pente"}, inviteParts("bob has invited you to a game of Pente"));
        assertArrayEquals(new String[]{"bob", "\n\"hi\""}, messageParts("bob sent you a new message! \n\"hi\""));
        assertNull(inviteParts("weird"));
        assertNull(messageParts("weird"));
    }

    @Test
    public void foreground() {
        assertTrue(shouldPostSystem(Type.MOVE, "5", false, null));
        assertTrue(shouldPostSystem(Type.MOVE, "6", true, "5"));    // other game while on game 5
        assertFalse(shouldPostSystem(Type.MOVE, "5", true, "5"));   // exact game on screen
        assertTrue(shouldPostSystem(Type.MESSAGE, "9", true, "5"));
        assertFalse(shouldPostSystem(Type.SILENT, null, false, null));
    }

    @Test
    public void routes() {
        assertEquals(Route.BOARD, route(Type.MOVE, true));
        assertEquals(Route.HOME_GAME_GONE, route(Type.MOVE, false));
        assertEquals(Route.INVITATIONS, route(Type.INVITATION, false));
        assertEquals(Route.MESSAGE, route(Type.MESSAGE, true));
        assertEquals(Route.HOME, route(Type.MESSAGE, false));
        assertEquals(Route.LOBBY, route(Type.LIVE, false));
        assertEquals(Route.HOME, route(Type.OTHER, false));
    }

    @Test
    public void tapDataIsUniquePerPost() {
        // A tap intent equal (filterEquals) to a cold-start task's root intent only brings the
        // task to front, so each post needs distinct data.
        assertNotEquals(tapData(1000L), tapData(1001L));
        assertTrue(tapData(5L).startsWith("pentelive-notification:"));
    }

    @Test
    public void tapIntentCarriesUniqueData() throws Exception {
        java.nio.file.Path p = Paths.get("src/main/java/be/submanifold/pentelive/MyFcmListenerService.java");
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        assertTrue(src.contains("intent.setData(Uri.parse(NotificationRouting.tapData(System.currentTimeMillis())))"));
    }
}
