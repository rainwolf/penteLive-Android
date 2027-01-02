package be.submanifold.pentelive.billing;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** What the card of each subscription tier shows and what its button does. */
public final class TierCards {

    public enum Status { NONE, RENEWS_ON, UNTIL, STARTS_ON, FIX_PAYMENT, PAUSED, OTHER_STORE }

    public enum Action { NONE, SUBSCRIBE, MOVE_UP, MOVE_DOWN, STAY }

    public static final class Card {

        public final Tier tier;
        public final Status status;
        public final Action action;
        /** Paid time from another channel is still running, so a new period overlaps it. */
        public final boolean overlapWarning;

        private Card(Tier tier, Status status, Action action, boolean overlapWarning) {
            this.tier = tier;
            this.status = status;
            this.action = action;
            this.overlapWarning = overlapWarning;
        }
    }

    private TierCards() {}

    /** Cards from low to high: known to the app, in info.tiers, and returned by Play. */
    public static List<Card> of(StoreInfo info, Set<String> storeProducts, long nowMillis) {
        boolean entitled = info.subscribedUntil != null && info.subscribedUntil > nowMillis;
        List<Card> cards = new ArrayList<>();
        for (Tier tier : Tier.ALL) {
            if (info.tiers.contains(tier.productId) && storeProducts.contains(tier.productId)) {
                Action action = actionFor(info, tier);
                cards.add(new Card(tier, statusFor(info, tier), action, entitled && action == Action.SUBSCRIBE));
            }
        }
        return cards;
    }

    /** The one table of what a tap may do; PlanPurchase asks it again at buy time. */
    public static Action actionFor(StoreInfo info, Tier tier) {
        StoreInfo.Subscription owned = info.subscription;
        if (info.otherStore != null) {
            return Action.NONE;
        }
        if (owned == null) {
            return Action.SUBSCRIBE;
        }
        if (owned.state != StoreInfo.Subscription.State.ACTIVE) {
            return Action.NONE;
        }
        if (tier.productId.equals(owned.productId)) {
            return owned.renewsAs != null ? Action.STAY : Action.NONE;
        }
        if (tier.productId.equals(owned.renewsAs)) {
            return Action.NONE;
        }
        // The server's rank, so the order also holds for an owned tier this app does not know.
        if (tier.rank > owned.rank) {
            return Action.MOVE_UP;
        }
        // An unknown renewal (null) offers no move down: Play defers it to a renewal that may never come.
        if (tier.rank < owned.rank && Boolean.TRUE.equals(owned.willRenew) && owned.renewsAs == null) {
            return Action.MOVE_DOWN;
        }
        return Action.NONE;
    }

    private static Status statusFor(StoreInfo info, Tier tier) {
        StoreInfo.Subscription owned = info.subscription;
        if (owned != null) {
            if (owned.state == StoreInfo.Subscription.State.PAYMENT_PROBLEM) {
                return Status.FIX_PAYMENT;
            }
            if (owned.state == StoreInfo.Subscription.State.PAUSED) {
                return Status.PAUSED;
            }
            if (tier.productId.equals(owned.productId)) {
                boolean renewsAsIs = owned.renewsAs == null && Boolean.TRUE.equals(owned.willRenew);
                return renewsAsIs ? Status.RENEWS_ON : Status.UNTIL;
            }
        }
        if (info.otherStore != null) {
            return Status.OTHER_STORE;
        }
        return owned != null && tier.productId.equals(owned.renewsAs) ? Status.STARTS_ON : Status.NONE;
    }
}
