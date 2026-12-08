package be.submanifold.pentelive.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ServerReplyTest {
    @Test public void extractsCreatingSetFailed() {
        String body = "<td><b><font color=\"#8b0000\">\n            Creating set failed: You can't invite yourself to a game.\n         </font></b>";
        assertEquals("You can't invite yourself to a game.", ServerReply.extractError(body));
    }
    @Test public void extractsReplyInvitationFailed() {
        assertEquals("Invalid set, already started.",
            ServerReply.extractError("<p>Reply Invitation failed: Invalid set, already started.</p>"));
    }
    @Test public void extractsMoveServletError() {
        assertEquals("Its not your turn.", ServerReply.extractError("<html>...\nError: Its not your turn.\n\n<br>"));
    }
    @Test public void unescapesEntities() {
        assertEquals("Player is ignoring \"you\" & co", ServerReply.extractError("Error: Player is ignoring &quot;you&quot; &amp; co<br>"));
    }
    @Test public void noErrorInEmptySuccessBody() { assertNull(ServerReply.extractError("")); assertNull(ServerReply.extractError(null)); }
    @Test public void fromMobileReply_302IsOk() { assertTrue(ServerReply.fromMobileReply(302, "").isOk()); }
    @Test public void fromMobileReply_200EmptyIsOk() { assertTrue(ServerReply.fromMobileReply(200, "\n").isOk()); }
    @Test public void fromMobileReply_200WithErrorIsRejected() {
        ServerReply r = ServerReply.fromMobileReply(200, "Error: Invalid move.<br>");
        assertEquals(ServerReply.Kind.REJECTED, r.kind); assertEquals("Invalid move.", r.serverText);
    }
    @Test public void fromMobileReply_500IsRejectedWithNullText() {
        ServerReply r = ServerReply.fromMobileReply(500, "<html>boom</html>");
        assertEquals(ServerReply.Kind.REJECTED, r.kind); assertNull(r.serverText);
    }
}
