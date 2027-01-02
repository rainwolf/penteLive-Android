package be.submanifold.pentelive.billing;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides what buying a tier does: a first purchase, a replacement of the current subscription, or
 * nothing because the subscription on this device and the one the server knows are not the same.
 */
public final class PlanPurchase {

    // Play's per-product replacement modes. The deprecated enum numbers them differently (its 5 charges the full price).
    /** CHARGE_FULL_PRICE: the higher tier starts now. */
    public static final int MODE_UP = 4;
    /** DEFERRED: the lower tier starts at the next renewal. */
    public static final int MODE_DOWN = 5;
    /**
     * WITHOUT_PRORATION: takes a planned move down back. Within one subscription product Play accepts
     * only this and CHARGE_FULL_PRICE, which would charge a second year.
     */
    public static final int MODE_STAY = 3;

    public enum Kind { BUY, REPLACE, OTHER_PENTE_ACCOUNT, OTHER_GOOGLE_ACCOUNT, NOT_OFFERED }

    public enum Change {
        NEW, UP, DOWN, STAY;

        /** THANK_YOU becomes PLAN_CHANGED for DOWN and STAY; every other message is unchanged. */
        public ReplyMessage adjust(ReplyMessage message) {
            boolean thanks = this == NEW || this == UP;
            return message == ReplyMessage.THANK_YOU && !thanks ? ReplyMessage.PLAN_CHANGED : message;
        }
    }

    public static final class Decision {

        public final Kind kind;
        /** NEW for BUY; UP, DOWN or STAY for REPLACE; else null. */
        public final Change change;
        /** The subscription to replace; REPLACE only, else null. */
        public final String oldProductId;
        /** The purchase token to replace; REPLACE only, else null. */
        public final String oldToken;
        /** The replacement mode; REPLACE only, else 0. */
        public final int mode;

        private Decision(Kind kind, Change change, String oldProductId, String oldToken, int mode) {
            this.kind = kind;
            this.change = change;
            this.oldProductId = oldProductId;
            this.oldToken = oldToken;
            this.mode = mode;
        }

        private static Decision refuse(Kind kind) {
            return new Decision(kind, null, null, null, 0);
        }
    }

    private PlanPurchase() {}

    /**
     * What a tap on {@code productId} does. {@code deviceSubs} are all subscriptions of this Google
     * account, including products this app does not know. Nothing is replaced unless its token is the
     * one the server names.
     */
    public static Decision decide(StoreInfo info, String productId, List<PurchaseRecord> deviceSubs) {
        Tier tier = Tier.byId(productId);
        TierCards.Action action = tier == null ? TierCards.Action.NONE : TierCards.actionFor(info, tier);
        List<PurchaseRecord> device = owned(deviceSubs);
        switch (action) {
            case SUBSCRIBE:
                // A subscription here that the server does not count as this player's is someone else's.
                return device.isEmpty()
                        ? new Decision(Kind.BUY, Change.NEW, null, null, 0)
                        : Decision.refuse(Kind.OTHER_PENTE_ACCOUNT);
            case MOVE_UP:
                return replace(info.subscription, device, Change.UP, MODE_UP);
            case MOVE_DOWN:
                return replace(info.subscription, device, Change.DOWN, MODE_DOWN);
            case STAY:
                return replace(info.subscription, device, Change.STAY, MODE_STAY);
            default:
                return Decision.refuse(Kind.NOT_OFFERED);
        }
    }

    private static Decision replace(StoreInfo.Subscription current, List<PurchaseRecord> device,
                                    Change change, int mode) {
        for (PurchaseRecord record : device) {
            if (TokenHash.of(record.purchaseToken).equals(current.tokenHash)) {
                // The server's product id: a purchase with a planned change may list two products.
                return new Decision(Kind.REPLACE, change, current.productId, record.purchaseToken, mode);
            }
        }
        return Decision.refuse(device.isEmpty() ? Kind.OTHER_GOOGLE_ACCOUNT : Kind.OTHER_PENTE_ACCOUNT);
    }

    /** The paid records with a token; a pending purchase is not a subscription yet. */
    private static List<PurchaseRecord> owned(List<PurchaseRecord> records) {
        List<PurchaseRecord> owned = new ArrayList<>();
        for (PurchaseRecord record : records) {
            if (record.purchased && record.purchaseToken != null && !record.purchaseToken.isEmpty()) {
                owned.add(record);
            }
        }
        return owned;
    }
}
