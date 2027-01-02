package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** StoreActivity is registered, sells the tiers through buyTier and has every buy button (spec 3.4). */
public class StoreActivityConfigTest {

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
    }

    private static String storeActivity() throws IOException {
        return read("src/main/java/be/submanifold/pentelive/StoreActivity.java");
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) {
            count++;
        }
        return count;
    }

    @Test
    public void manifestRegistersStoreActivity() throws IOException {
        assertTrue(read("src/main/AndroidManifest.xml").contains("android:name=\".StoreActivity\""));
    }

    @Test
    public void layoutHasEveryButtonAndBuyButtonsStartDisabled() throws IOException {
        String layout = read("src/main/res/layout/activity_store.xml");
        String[] ids = {"tierCards", "buyMonthPassButton", "buyVacation10Button", "buyVacation30Button",
                "buyVacation60Button", "manageSubscriptionButton", "privacyPolicyButton", "eulaButton",
                "storeStatus", "subscribedUntilText", "monthPassCard", "monthPassStacksNote", "vacationCard", "vacationNote"};
        for (String id : ids) {
            assertTrue("missing @+id/" + id, layout.contains("@+id/" + id + "\""));
        }
        assertEquals(4, count(layout, "android:enabled=\"false\""));
    }

    @Test
    public void tierItemHasEveryPart() throws IOException {
        String layout = read("src/main/res/layout/item_store_tier.xml");
        String[] ids = {"tierTitle", "tierBenefits", "tierPrice", "tierStatus", "tierWarning", "tierButton",
                "tierNote"};
        for (String id : ids) {
            assertTrue("missing @+id/" + id, layout.contains("@+id/" + id + "\""));
        }
    }

    @Test
    public void aFailedReloadStopsSelling() throws IOException {
        assertFalse(storeActivity().contains("else if (info == null)"));
    }

    /** It names Google Play billing and "Manage subscription", so it shows only together with that button. */
    @Test
    public void renewalDisclosureShowsOnlyWithTheManageButton() throws IOException {
        assertTrue(read("src/main/res/layout/activity_store.xml").matches(
                "(?s).*<TextView\\s+android:id=\"@\\+id/autoRenewDisclosure\"[^>]*@string/store_auto_renew_disclosure\".*"));
        String source = storeActivity();
        assertTrue(source.contains("boolean showManage = cards == null || cards.showManage;"));
        assertTrue(source.contains("showView(R.id.manageSubscriptionButton, showManage);"));
        assertTrue(source.contains("showView(R.id.autoRenewDisclosure, showManage);"));
    }

    @Test
    public void tiersAreBoughtThroughBuyTier() throws IOException {
        String source = storeActivity();
        assertEquals(1, count(source, "buyTier("));
        assertEquals(1, count(source, "TierCards.of("));
        assertFalse(source.contains("Products.YEARLY"));
    }
}
