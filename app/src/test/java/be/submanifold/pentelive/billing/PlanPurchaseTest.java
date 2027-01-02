package be.submanifold.pentelive.billing;

import static com.android.billingclient.api.BillingFlowParams.ProductDetailsParams
        .SubscriptionProductReplacementParams.ReplacementMode.*;
import static org.junit.Assert.assertEquals;

import static be.submanifold.pentelive.billing.PlanPurchase.Kind.*;
import static be.submanifold.pentelive.billing.PlanPurchase.decide;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import be.submanifold.pentelive.billing.PlanPurchase.Change;

public class PlanPurchaseTest {

    private static final String S = "yearly_subscription";
    private static final String P = "tier2_yearly";
    private static final long END = 1_798_086_400_000L;
    private static final List<PurchaseRecord> EMPTY = Collections.emptyList();

    private static PurchaseRecord rec(String productId, String token) {
        return new PurchaseRecord(productId, token, true, true);
    }

    private static StoreInfo info(StoreInfo.Subscription subscription) {
        return new StoreInfo("1.a", true, null, false, Arrays.asList(S, P), subscription, null);
    }

    private static StoreInfo none() {
        return info(null);
    }

    private static StoreInfo owns(String productId, int rank, Boolean willRenew, String renewsAs, String token) {
        return info(new StoreInfo.Subscription(productId, rank, END, StoreInfo.Subscription.State.ACTIVE,
                willRenew, renewsAs, token == null ? null : TokenHash.of(token)));
    }

    /** "kind change oldProductId oldToken mode". */
    private static String s(PlanPurchase.Decision d) {
        return d.kind + " " + d.change + " " + d.oldProductId + " " + d.oldToken + " " + d.mode;
    }

    @Test
    public void modesMatchTheNewPlayEnum() {
        assertEquals(CHARGE_FULL_PRICE, PlanPurchase.MODE_UP);
        assertEquals(DEFERRED, PlanPurchase.MODE_DOWN);
        assertEquals(WITHOUT_PRORATION, PlanPurchase.MODE_STAY);
    }

    @Test
    public void firstPurchase() {
        assertEquals("BUY NEW null null 0", s(decide(none(), P, EMPTY)));
    }

    @Test
    public void up() {
        assertEquals("REPLACE UP yearly_subscription tok 4",
                s(decide(owns(S, 1, true, null, "tok"), P, Arrays.asList(rec(S, "tok")))));
        // Cancelled but running.
        assertEquals("REPLACE UP yearly_subscription tok 4",
                s(decide(owns(S, 1, false, null, "tok"), P, Arrays.asList(rec(S, "tok")))));
    }

    @Test
    public void down() {
        assertEquals("REPLACE DOWN tier2_yearly tok 5",
                s(decide(owns(P, 2, true, null, "tok"), S, Arrays.asList(rec(P, "tok")))));
    }

    @Test
    public void stay() {
        // After a planned move down Play returns the new token with the old product.
        assertEquals("REPLACE STAY tier2_yearly tok2 3",
                s(decide(owns(P, 2, true, S, "tok2"), P, Arrays.asList(rec(P, "tok2")))));
    }

    @Test
    public void oldProductIsTheServersNotTheDevices() {
        // A purchase with a planned change may list two products.
        assertEquals("REPLACE STAY tier2_yearly tok2 3",
                s(decide(owns(P, 2, true, S, "tok2"), P, Arrays.asList(rec(S, "tok2")))));
    }

    @Test
    public void matchingTokenWinsOverAnotherPurchase() {
        assertEquals("REPLACE UP yearly_subscription tok 4",
                s(decide(owns(S, 1, true, null, "tok"), P, Arrays.asList(rec(S, "foreign"), rec(S, "tok")))));
    }

    @Test
    public void deviceSubscriptionOfAnotherPenteAccount() {
        assertEquals("OTHER_PENTE_ACCOUNT null null null 0", s(decide(none(), P, Arrays.asList(rec(S, "foreign")))));
        assertEquals(OTHER_PENTE_ACCOUNT, decide(none(), P, Arrays.asList(rec("tier3_yearly", "foreign"))).kind);
        assertEquals(OTHER_PENTE_ACCOUNT,
                decide(owns(S, 1, true, null, "tok"), P, Arrays.asList(rec(S, "foreign"))).kind);
    }

    @Test
    public void subscriptionOfAnotherGoogleAccount() {
        assertEquals("OTHER_GOOGLE_ACCOUNT null null null 0", s(decide(owns(S, 1, true, null, "tok"), P, EMPTY)));
        assertEquals(OTHER_GOOGLE_ACCOUNT, decide(owns(S, 1, true, null, null), P, EMPTY).kind);
    }

    @Test
    public void missingHashNeverReplaces() {
        assertEquals(OTHER_PENTE_ACCOUNT,
                decide(owns(S, 1, true, null, null), P, Arrays.asList(rec(S, "tok"))).kind);
    }

    @Test
    public void pendingAndTokenlessRecordsDoNotCount() {
        List<PurchaseRecord> ignored = Arrays.asList(new PurchaseRecord(S, "tok", false, false),
                rec(S, ""), rec(S, null));
        assertEquals(BUY, decide(none(), P, ignored).kind);
        assertEquals(OTHER_GOOGLE_ACCOUNT, decide(owns(S, 1, true, null, "tok"), P, ignored).kind);
    }

    @Test
    public void notOffered() {
        assertEquals("NOT_OFFERED null null null 0",
                s(decide(owns(S, 1, true, null, "tok"), S, Arrays.asList(rec(S, "tok")))));
        assertEquals(NOT_OFFERED, decide(owns(P, 2, false, null, "tok"), S, Arrays.asList(rec(P, "tok"))).kind);
        assertEquals(NOT_OFFERED, decide(none(), "month_pass", EMPTY).kind);
    }

    @Test
    public void thanksOnlyForNewAndUp() {
        assertEquals(ReplyMessage.THANK_YOU, Change.UP.adjust(ReplyMessage.THANK_YOU));
        assertEquals(ReplyMessage.THANK_YOU, Change.NEW.adjust(ReplyMessage.THANK_YOU));
        assertEquals(ReplyMessage.PLAN_CHANGED, Change.DOWN.adjust(ReplyMessage.THANK_YOU));
        assertEquals(ReplyMessage.PLAN_CHANGED, Change.STAY.adjust(ReplyMessage.THANK_YOU));
        assertEquals(ReplyMessage.NONE, Change.DOWN.adjust(ReplyMessage.NONE));
    }
}
