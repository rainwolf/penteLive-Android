package be.submanifold.pentelive.billing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.ACTIVE;
import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.PAUSED;
import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.PAYMENT_PROBLEM;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class StoreCardsTest {

    private static final long NOW = 1_760_000_000_000L;
    private static final List<String> BOTH = Arrays.asList("yearly_subscription", "tier2_yearly");
    private static final List<String> NO_TIERS = Collections.emptyList();

    private static StoreInfo.Subscription sub(StoreInfo.Subscription.State state, Boolean willRenew, String renewsAs) {
        return new StoreInfo.Subscription("tier2_yearly", 2, NOW + 1, state, willRenew, renewsAs, "h");
    }

    private static boolean pass(StoreInfo.Subscription sub, String otherStore) {
        return StoreCards.of(new StoreInfo("1.a", true, NOW + 1, BOTH, sub, otherStore), NOW).showMonthPass;
    }

    @Test
    public void monthPassOnlyWithoutARenewal() {
        assertTrue(pass(null, null));
        assertTrue(pass(sub(ACTIVE, false, null), null));
        assertFalse(pass(sub(ACTIVE, true, null), null));
        assertFalse(pass(sub(ACTIVE, null, null), null));
        assertFalse(pass(sub(ACTIVE, false, "yearly_subscription"), null));
        assertFalse(pass(sub(PAYMENT_PROBLEM, false, null), null));
        assertFalse(pass(sub(PAUSED, false, null), null));
        assertFalse(pass(null, "app_store"));
        assertFalse(StoreCards.of(new StoreInfo("1.a", true, null, NO_TIERS, null, null), NOW).showMonthPass);
    }

    @Test
    public void passStacksOnlyOnPaidTime() {
        assertTrue(StoreCards.of(new StoreInfo("1.a", true, NOW + 1, BOTH, null, null), NOW).showMonthPassStacksNote);
        assertFalse(StoreCards.of(new StoreInfo("1.a", true, null, BOTH, null, null), NOW).showMonthPassStacksNote);
    }

    @Test
    public void manageLinkNamesTheOwnedProduct() {
        String head = "https://play.google.com/store/account/subscriptions?sku=";
        String tail = "&package=be.submanifold.pentelive";
        assertEquals(head + "yearly_subscription" + tail, StoreCards.manageUrl(null));
        assertEquals(head + "yearly_subscription" + tail,
                StoreCards.manageUrl(new StoreInfo("1.a", true, null, BOTH, null, null)));
        assertEquals(head + "tier2_yearly" + tail,
                StoreCards.manageUrl(new StoreInfo("1.a", true, NOW + 1, BOTH, sub(ACTIVE, true, null), null)));
    }

    @Test
    public void manageHiddenOnlyForAPlanInTheOtherStore() {
        assertFalse(StoreCards.of(new StoreInfo("1.a", true, NOW + 1, BOTH, null, "app_store"), NOW).showManage);
        assertTrue(StoreCards.of(
                new StoreInfo("1.a", true, NOW + 1, BOTH, sub(ACTIVE, false, null), "app_store"), NOW).showManage);
        assertTrue(StoreCards.of(new StoreInfo("1.a", true, null, BOTH, null, null), NOW).showManage);
    }

    @Test
    public void pastOrNowExpiryIsNotEntitled() {
        StoreCards cards = StoreCards.of(new StoreInfo("1.a", true, NOW, BOTH, null, null), NOW);
        assertFalse(cards.showSubscribedUntil);
        assertFalse(cards.showMonthPassStacksNote);
    }

    @Test
    public void vacationOnlyWhenAllowed() {
        assertFalse(StoreCards.of(new StoreInfo("1.a", false, null, BOTH, null, null), NOW).showVacation);
    }

    @Test
    public void buyNeedsEverythingLoaded() {
        assertTrue(StoreCards.buyEnabled(true, true, true, true));
        assertFalse(StoreCards.buyEnabled(false, true, true, true));
        assertFalse(StoreCards.buyEnabled(true, false, true, true));
        assertFalse(StoreCards.buyEnabled(true, true, false, true));
        assertFalse(StoreCards.buyEnabled(true, true, true, false));
    }
}
