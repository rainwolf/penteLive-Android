package be.submanifold.pentelive.billing;

import static org.junit.Assert.assertEquals;

import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.ACTIVE;
import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.PAUSED;
import static be.submanifold.pentelive.billing.StoreInfo.Subscription.State.PAYMENT_PROBLEM;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

public class TierCardsTest {

    private static final String S = "yearly_subscription";
    private static final String P = "tier2_yearly";
    private static final long NOW = 1_798_000_000_000L;
    private static final long END = NOW + 86_400_000L;

    private static StoreInfo.Subscription sub(String productId, int rank, StoreInfo.Subscription.State state,
                                              Boolean willRenew, String renewsAs) {
        return new StoreInfo.Subscription(productId, rank, END, state, willRenew, renewsAs, "h");
    }

    private static StoreInfo info(Long until, StoreInfo.Subscription sub, String otherStore) {
        return new StoreInfo("1.a", true, until, false, Arrays.asList(S, P), sub, otherStore);
    }

    /** "status/action" per card, with "/warn" for the overlap warning. */
    private static String show(StoreInfo info) {
        StringBuilder text = new StringBuilder();
        for (TierCards.Card card : TierCards.of(info, new HashSet<>(Arrays.asList(S, P)), NOW)) {
            text.append(text.length() == 0 ? "" : " ").append(card.status).append('/').append(card.action)
                    .append(card.overlapWarning ? "/warn" : "");
        }
        return text.toString();
    }

    @Test
    public void nothing() {
        assertEquals("NONE/SUBSCRIBE NONE/SUBSCRIBE", show(info(null, null, null)));
    }

    @Test
    public void supporterRenewing() {
        assertEquals("RENEWS_ON/NONE NONE/MOVE_UP", show(info(END, sub(S, 1, ACTIVE, true, null), null)));
    }

    @Test
    public void supporterCancelled() {
        assertEquals("UNTIL/NONE NONE/MOVE_UP", show(info(END, sub(S, 1, ACTIVE, false, null), null)));
    }

    @Test
    public void patronRenewing() {
        assertEquals("NONE/MOVE_DOWN RENEWS_ON/NONE", show(info(END, sub(P, 2, ACTIVE, true, null), null)));
    }

    @Test
    public void patronMovingDown() {
        assertEquals("STARTS_ON/NONE UNTIL/STAY", show(info(END, sub(P, 2, ACTIVE, true, S), null)));
        assertEquals("STARTS_ON/NONE UNTIL/STAY", show(info(END, sub(P, 2, ACTIVE, null, S), null)));
    }

    @Test
    public void patronCancelled() {
        assertEquals("NONE/NONE UNTIL/NONE", show(info(END, sub(P, 2, ACTIVE, false, null), null)));
    }

    @Test
    public void unknownRenewal() {
        assertEquals("UNTIL/NONE NONE/MOVE_UP", show(info(END, sub(S, 1, ACTIVE, null, null), null)));
        assertEquals("NONE/NONE UNTIL/NONE", show(info(END, sub(P, 2, ACTIVE, null, null), null)));
    }

    @Test
    public void paymentProblemAndPause() {
        assertEquals("FIX_PAYMENT/NONE FIX_PAYMENT/NONE",
                show(info(END, sub(S, 1, PAYMENT_PROBLEM, true, null), null)));
        assertEquals("FIX_PAYMENT/NONE FIX_PAYMENT/NONE",
                show(info(END, sub(S, 1, PAYMENT_PROBLEM, true, null), "app_store")));
        assertEquals("PAUSED/NONE PAUSED/NONE", show(info(null, sub(P, 2, PAUSED, true, null), null)));
        assertEquals("PAUSED/NONE PAUSED/NONE", show(info(null, sub(P, 2, PAUSED, true, null), "app_store")));
    }

    @Test
    public void renewingInTheOtherStore() {
        assertEquals("OTHER_STORE/NONE OTHER_STORE/NONE", show(info(END, null, "app_store")));
        assertEquals("OTHER_STORE/NONE OTHER_STORE/NONE", show(info(END, null, "new_store")));
        assertEquals("RENEWS_ON/NONE OTHER_STORE/NONE",
                show(info(END, sub(S, 1, ACTIVE, true, null), "app_store")));
        assertEquals("OTHER_STORE/NONE UNTIL/NONE", show(info(END, sub(P, 2, ACTIVE, true, S), "app_store")));
    }

    @Test
    public void otherPaidTime() {
        assertEquals("NONE/SUBSCRIBE/warn NONE/SUBSCRIBE/warn", show(info(END, null, null)));
        assertEquals("NONE/SUBSCRIBE NONE/SUBSCRIBE", show(info(NOW, null, null)));
    }

    @Test
    public void ownedTierUnknownToThisApp() {
        assertEquals("NONE/MOVE_DOWN NONE/MOVE_DOWN",
                show(info(END, sub("tier3_yearly", 3, ACTIVE, true, null), null)));
    }

    @Test
    public void ownedTierUnknownToThisAppWithTheRankOfAShownTier() {
        assertEquals("NONE/MOVE_DOWN NONE/NONE",
                show(info(END, sub("tier2_monthly", 2, ACTIVE, true, null), null)));
        assertEquals("NONE/NONE NONE/MOVE_UP",
                show(info(END, sub("tier1_monthly", 1, ACTIVE, true, null), null)));
    }

    @Test
    public void cardsNeedServerAndStore() {
        StoreInfo both = info(null, null, null);
        assertEquals(1, TierCards.of(both, Collections.singleton(S), NOW).size());
        assertEquals(0, TierCards.of(both, Collections.<String>emptySet(), NOW).size());
        StoreInfo noTiers = new StoreInfo("1.a", true, null, false, Collections.<String>emptyList(), null, null);
        assertEquals(0, TierCards.of(noTiers, new HashSet<>(Arrays.asList(S, P)), NOW).size());
    }
}
