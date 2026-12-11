package be.submanifold.pentelive;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

public class VisualContrastSourceTest {
    private static String slurp(String p) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/" + p)), StandardCharsets.UTF_8);
    }

    @Test public void noSharedPaintMutationInBoards() throws Exception {
        for (String f : new String[]{"BoardView.java", "MMAIBoardView.java", "DBBoardView.java", "liveGameRoom/LiveBoardView.java"}) {
            String s = slurp("java/be/submanifold/pentelive/" + f);
            assertFalse(f, s.contains("Paint linePaint = blackPaint;"));
            assertFalse(f, s.contains("setStrokeWidth(2)"));
        }
    }

    @Test public void noHardcodedMintRows() throws Exception {
        String s = slurp("java/be/submanifold/pentelive/DashboardListAdapter.java");
        assertFalse(s.contains("Color.rgb(222, 236, 222)"));
        assertFalse(s.contains("Color.rgb(242, 249, 222)"));
        assertTrue(s.contains("R.color.row_highlight"));
    }

    @Test public void greenToolbarsUseDarkOverlay() throws Exception {
        for (String l : new String[]{"store", "tb_notes", "invite_ai", "login", "settings", "gdpr", "send_message",
                "invitation", "kid_detail", "kid_accounts", "blocked_players"}) {
            String x = slurp("res/layout/activity_" + l + ".xml");
            assertTrue(l, x.contains("ThemeOverlay.AppCompat.Dark.ActionBar"));
        }
    }

    @Test public void headerHasNoShadow() throws Exception {
        assertFalse(slurp("res/layout/dashboardgroup_layout.xml").contains("shadowColor"));
    }
}
