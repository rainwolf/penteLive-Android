package be.submanifold.pentelive.billing;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The reply of GET /gameServer/googlePlayPurchase:
 * {"accountId": "...", "vacationAllowed": bool, "subscribedUntil": epoch ms or null, "autoRenewing": bool,
 * "tiers": [product ids], "subscription": {@link Subscription} or null, "otherStore": store name or null}.
 */
public final class StoreInfo {

    private static final Gson GSON = new Gson();

    /** Play's obfuscatedAccountId for this player; never blank. */
    public final String accountId;
    public final boolean vacationAllowed;
    /** End of the current entitlement in epoch ms, or null when the player has none. */
    public final Long subscribedUntil;
    /** Whether the player has an active or in-grace Play yearly subscription. */
    public final boolean autoRenewing;
    /** Product ids of the tiers the server sells; unmodifiable, empty for a server without tiers. */
    public final List<String> tiers;
    /** The player's Google Play subscription, or null when there is none. */
    public final Subscription subscription;
    /** The other store with a live subscription: null, "app_store", or a value this app does not know. */
    public final String otherStore;

    public StoreInfo(String accountId, boolean vacationAllowed, Long subscribedUntil, boolean autoRenewing) {
        this(accountId, vacationAllowed, subscribedUntil, autoRenewing,
                Collections.<String>emptyList(), null, null);
    }

    public StoreInfo(String accountId, boolean vacationAllowed, Long subscribedUntil, boolean autoRenewing,
                     List<String> tiers, Subscription subscription, String otherStore) {
        this.accountId = accountId;
        this.vacationAllowed = vacationAllowed;
        this.subscribedUntil = subscribedUntil;
        this.autoRenewing = autoRenewing;
        this.tiers = withoutNulls(tiers);
        this.subscription = subscription;
        this.otherStore = blankToNull(otherStore);
    }

    /** The subscription the server knows for this player in Google Play. */
    public static final class Subscription {

        public enum State { ACTIVE, PAYMENT_PROBLEM, PAUSED }

        public final String productId;
        public final int rank;
        /** End of the paid period in epoch ms. */
        public final long expires;
        public final State state;
        /** Null when the server does not know. */
        public final Boolean willRenew;
        /** The product of the next period when it differs from productId, else null. */
        public final String renewsAs;
        /** {@link TokenHash} of the purchase token, or null when the server sent none. */
        public final String tokenHash;

        public Subscription(String productId, int rank, long expires, State state, Boolean willRenew,
                            String renewsAs, String tokenHash) {
            this.productId = productId;
            this.rank = rank;
            this.expires = expires;
            this.state = state;
            this.willRenew = willRenew;
            String next = blankToNull(renewsAs);
            this.renewsAs = next == null || next.equals(productId) ? null : next;
            this.tokenHash = blankToNull(tokenHash);
        }
    }

    /** Field names match the server's JSON keys. */
    private static final class Wire {
        String accountId;
        Boolean vacationAllowed;
        Long subscribedUntil;
        Boolean autoRenewing;
        List<String> tiers;
        WireSubscription subscription;
        String otherStore;
    }

    private static final class WireSubscription {
        String productId;
        Integer rank;
        Long expires;
        String state;
        Boolean willRenew;
        String renewsAs;
        String tokenHash;

        boolean isComplete() {
            return blankToNull(productId) != null && rank != null && expires != null
                    && blankToNull(state) != null;
        }

        Subscription toSubscription() {
            return new Subscription(productId, rank, expires, parseState(state), willRenew, renewsAs, tokenHash);
        }
    }

    /** An unknown state reads as a payment problem, so that the store sells nothing on top of it. */
    private static Subscription.State parseState(String state) {
        switch (state) {
            case "active":
                return Subscription.State.ACTIVE;
            case "paused":
                return Subscription.State.PAUSED;
            default:
                return Subscription.State.PAYMENT_PROBLEM;
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s;
    }

    private static List<String> withoutNulls(List<String> list) {
        List<String> result = new ArrayList<>();
        if (list != null) {
            for (String s : list) {
                if (s != null) {
                    result.add(s);
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Parses the reply body. Returns null when the body is null, not a JSON object (for
     * example an HTML error page), or has no non-blank accountId or an accountId longer than
     * Play's 64-character limit. Missing booleans read as false. An incomplete subscription also
     * returns null: read as "no subscription" it would let the store sell a second one.
     */
    public static StoreInfo parse(String body) {
        if (body == null) {
            return null;
        }
        Wire wire;
        try {
            wire = GSON.fromJson(body, Wire.class);
        } catch (JsonParseException | IllegalStateException e) {
            return null;
        }
        if (wire == null || wire.accountId == null) {
            return null;
        }
        String accountId = wire.accountId.trim();
        if (accountId.isEmpty() || accountId.length() > 64) {
            return null;
        }
        if (wire.subscription != null && !wire.subscription.isComplete()) {
            return null;
        }
        return new StoreInfo(accountId,
                Boolean.TRUE.equals(wire.vacationAllowed),
                wire.subscribedUntil,
                Boolean.TRUE.equals(wire.autoRenewing),
                wire.tiers,
                wire.subscription == null ? null : wire.subscription.toSubscription(),
                wire.otherStore);
    }
}
