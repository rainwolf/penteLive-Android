package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.junit.Test;

import java.util.List;

import be.submanifold.pentelive.liveGameRoom.LivePlayer;

/** The name effect fields of new servers, and replies of older servers without them. */
public class NameEffectParsingTest {

    private static JsonModels.IndexResponse index(boolean newServer) {
        String player = newServer ? ",\"nameEffect\":2,\"nameEffectChoice\":7,\"canChooseNameEffect\":true" : "";
        String opponent = newServer ? ",\"opponentEffect\":3" : "";
        String inviter = newServer ? ",\"inviterEffect\":4" : "";
        String from = newServer ? ",\"fromEffect\":5" : "";
        String game = "{\"gid\":1,\"setId\":1,\"gameName\":\"Pente\",\"opponentName\":\"ann\",\"inviterName\":\"ann\",\"color\":\"white\"";
        return new Gson().fromJson("{\"player\":{\"name\":\"me\",\"color\":-16776961" + player + "}"
                + ",\"invitationsReceived\":[" + game + opponent + "}],\"invitationsSent\":[" + game + opponent + "}]"
                + ",\"activeGamesMyTurn\":[" + game + opponent + "}],\"activeGamesOpponentTurn\":[" + game + opponent + "}]"
                + ",\"openInvitationGames\":[" + game + inviter + "}]"
                + ",\"messages\":[{\"mid\":1,\"from\":\"ann\"" + from + "}]}", JsonModels.IndexResponse.class);
    }

    private static void assertDashboard(JsonModels.IndexResponse json, int opponent, int inviter) {
        PentePlayer player = new PentePlayer("me", "pw");
        player.populateGameLists(json);
        assertEquals(opponent, player.getInvitations().get(0).getNameEffect());
        assertEquals(opponent, player.getSentInvitations().get(0).getNameEffect());
        assertEquals(opponent, player.getActiveGames().get(0).getNameEffect());
        assertEquals(opponent, player.getNonActiveGames().get(0).getNameEffect());
        assertEquals(inviter, player.getPublicInvitations().get(0).getNameEffect());
    }

    @Test
    public void dashboard() {
        JsonModels.IndexResponse json = index(true);
        assertDashboard(json, 3, 4);
        assertEquals(5, json.messages.get(0).fromEffect);
        assertEquals(7, json.player.nameEffectChoice);
        assertTrue(json.player.canChooseNameEffect);
    }

    @Test
    public void dashboardOfAnOlderServer() {
        JsonModels.IndexResponse json = index(false);
        assertDashboard(json, 0, 0);
        assertEquals(0, json.messages.get(0).fromEffect);
        assertEquals(0, json.player.nameEffectChoice);
        assertFalse(json.player.canChooseNameEffect);
    }

    @Test
    public void onlineAndKothPlayers() {
        List<JsonModels.RoomEntry> rooms = new Gson().fromJson(
                "[{\"name\":\"Mobile\",\"players\":[{\"name\":\"ann\",\"nameEffect\":6},{\"name\":\"bob\"}]}]",
                new TypeToken<List<JsonModels.RoomEntry>>() {}.getType());
        assertEquals(6, rooms.get(0).players.get(0).nameEffect);
        assertEquals(0, rooms.get(0).players.get(1).nameEffect);
        List<JsonModels.KothPlayerEntry> step = new Gson().fromJson(
                "[{\"name\":\"ann\",\"nameEffect\":1},{\"name\":\"bob\"}]",
                new TypeToken<List<JsonModels.KothPlayerEntry>>() {}.getType());
        assertEquals(1, step.get(0).nameEffect);
        assertEquals(0, step.get(1).nameEffect);
    }

    @Test
    public void followers() {
        LivePlayer player = SocialActivity.parsePlayer("1;ann;1;-16776961;2;1650;4 \r".split(";"), 51);
        assertEquals("ann", player.getName());
        assertEquals(1650, player.getRating(51));
        assertEquals(4, player.getNameEffect());
    }

    @Test
    public void followersOfAnOlderServer() {
        LivePlayer player = SocialActivity.parsePlayer("1;ann;1;-16776961;2;1650".split(";"), 51);
        assertEquals(1650, player.getRating(51));
        assertEquals(0, player.getNameEffect());
    }
}
