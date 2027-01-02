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
    private static final long DAY = 24L * 60 * 60 * 1000;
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

    private static StoreCards cardsUntil(long subscribedUntil, StoreInfo.Subscription sub) {
        return StoreCards.of(new StoreInfo("1.a", true, subscribedUntil, BOTH, sub, null), NOW);
    }

    /** The server's year ends a day or two after the store's own; the plan's card already names that end. */
    @Test
    public void untilHiddenWhenThePlanIsTheOnlyPaidTime() {
        StoreInfo.Subscription plan = sub(ACTIVE, false, null);
        assertFalse(cardsUntil(plan.expires + 2 * DAY, plan).showSubscribedUntil);
        assertFalse(cardsUntil(plan.expires + 3 * DAY, plan).showSubscribedUntil);
        assertTrue(cardsUntil(plan.expires + 3 * DAY + 1, plan).showSubscribedUntil);
        assertTrue(cardsUntil(plan.expires + 30 * DAY, plan).showSubscribedUntil);
        assertTrue(cardsUntil(NOW + 2 * DAY, null).showSubscribedUntil);
        // the month pass still starts after the plan
        assertTrue(cardsUntil(plan.expires + 2 * DAY, plan).showMonthPassStacksNote);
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
