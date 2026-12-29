package be.submanifold.pentelive.liveGameRoom;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class LiveNameEffectTest {

    private static LivePlayer update(Object nameEffect) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", "ann");
        data.put("gameData", new ArrayList<Map<String, Object>>());
        data.put("nameColor", Collections.singletonMap("value", -16776961));
        data.put("unlimitedTBGames", true);
        if (nameEffect != null) {
            data.put("nameEffect", nameEffect);
        }
        TablesAndPlayers tables = new TablesAndPlayers("me");
        tables.updatePlayerData(Collections.singletonMap("data", data));
        return tables.players.get("ann");
    }

    @Test
    public void playerUpdateCarriesTheEffect() {
        assertEquals(3, update(3).getNameEffect());
    }

    @Test
    public void olderServersSendNoEffect() {
        assertEquals(0, update(null).getNameEffect());
    }
}
