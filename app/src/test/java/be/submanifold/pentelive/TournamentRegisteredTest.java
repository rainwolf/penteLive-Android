package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.junit.Test;

public class TournamentRegisteredTest {
    private static JsonModels.IndexResponse parse(String tournamentsJson) {
        return new Gson().fromJson("{\"player\":{\"name\":\"me\"},\"tournaments\":" + tournamentsJson + "}",
                JsonModels.IndexResponse.class);
    }

    @Test public void gson_registeredTrue() {
        assertTrue(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1,\"registered\":true}]").tournaments.get(0).registered);
    }

    @Test public void gson_registeredFalse() {
        assertFalse(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1,\"registered\":false}]").tournaments.get(0).registered);
    }

    @Test public void gson_missingRegistered_isFalse() {
        assertFalse(parse("[{\"name\":\"T\",\"eventId\":1,\"status\":1}]").tournaments.get(0).registered);
    }

    @Test public void tournamentsFrom_passesRegisteredAndOtherFields() {
        List<Tournament> ts = PentePlayer.tournamentsFrom(parse(
                "[{\"name\":\"Up\",\"eventId\":7,\"numRounds\":0,\"gameName\":\"Pente\",\"status\":1,\"date\":\"d1\",\"registered\":true},"
                + "{\"name\":\"Run\",\"eventId\":8,\"numRounds\":2,\"gameName\":\"Keryo-Pente\",\"status\":3,\"date\":\"d2\"}]"));
        assertEquals(2, ts.size());
        Tournament up = ts.get(0);
        assertEquals("Pente", up.getGame());
        assertEquals("Up", up.getName());
        assertEquals("7", up.getTournamentID());
        assertEquals("0", up.getRound());
        assertEquals("1", up.getTournamentState());
        assertEquals("d1", up.getDate());
        assertTrue(up.isRegistered());
        assertFalse(ts.get(1).isRegistered());
        assertEquals("3", ts.get(1).getTournamentState());
    }

    @Test public void tournamentsFrom_nullList_isEmpty() {
        assertTrue(PentePlayer.tournamentsFrom(new Gson().fromJson("{\"player\":{\"name\":\"me\"}}",
                JsonModels.IndexResponse.class)).isEmpty());
    }

    @Test public void statusGlyph_checkWhenRegistered_dotOtherwise() {
        assertEquals("\u2713", new Tournament("Pente", "T", "1", "0", "1", "d", true).statusGlyph());
        assertEquals("\u2B24", new Tournament("Pente", "T", "1", "0", "1", "d", false).statusGlyph());
    }

    @Test public void statusGlyph_isSingleCharSoSpanCoversIt() {
        // DashboardListAdapter colours index 0..1 only.
        assertEquals(1, Tournament.CHECK.length());
        assertEquals(1, Tournament.DOT.length());
    }

    // Parcel is a stub in JVM tests (no Robolectric), so guard the order in the source:
    // registered is written last and read last, as a byte, in both places.
    @Test public void parcelWritesAndReadsRegisteredLastInSameOrder() throws Exception {
        Path p = Paths.get("src/main/java/be/submanifold/pentelive/Tournament.java");
        if (!Files.exists(p)) p = Paths.get("app").resolve(p);
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replaceAll("\\s+", " ");
        assertTrue(s.contains("date = in.readString(); registered = in.readByte() != 0; }"));
        assertTrue(s.contains("dest.writeString(date); dest.writeByte((byte) (registered ? 1 : 0)); }"));
    }
}
