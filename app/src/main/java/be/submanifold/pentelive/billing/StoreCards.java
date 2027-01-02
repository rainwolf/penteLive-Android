package be.submanifold.pentelive.billing;

import java.util.concurrent.TimeUnit;

/** Which parts of the store screen show, from the server's {@link StoreInfo} (spec 3.4). */
public final class StoreCards {

    private static final long PLAN_END_MARGIN_MILLIS = TimeUnit.DAYS.toMillis(3);

    /**
     * Header "Subscribed until <date>": the entitlement ends in the future, and not just with the
     * plan, whose card shows the store's own date.
     */
    public final boolean showSubscribedUntil;
    /**
     * Month pass card: only when tiers are sold and no plan renews, or may renew, in any store.
     * A pass bought while a plan renews would be used up alongside it.
     */
    public final boolean showMonthPass;
    /** Month pass note: the pass starts after the current entitlement ends. */
    public final boolean showMonthPassStacksNote;
    /** Vacation cards: only when the server allows buying vacation days now. */
    public final boolean showVacation;
    /** "Manage subscription": hidden when the only plan is in another store, which Google's page cannot change. */
    public final boolean showManage;

    private StoreCards(boolean showSubscribedUntil, boolean showMonthPass, boolean showMonthPassStacksNote,
                       boolean showVacation, boolean showManage) {
        this.showSubscribedUntil = showSubscribedUntil;
        this.showMonthPass = showMonthPass;
        this.showMonthPassStacksNote = showMonthPassStacksNote;
        this.showVacation = showVacation;
        this.showManage = showManage;
    }

    public static StoreCards of(StoreInfo info, long nowMillis) {
        boolean entitled = info.subscribedUntil != null && info.subscribedUntil > nowMillis;
        boolean showMonthPass = !info.tiers.isEmpty() && info.otherStore == null && willNotRenew(info.subscription);
        return new StoreCards(
                entitled && !endsWithPlan(info),
                showMonthPass,
                showMonthPass && entitled,
                info.vacationAllowed,
                info.subscription != null || info.otherStore == null);
    }

    /** Whether the plan is the only paid time; the server's year ends up to 2 days after the store's. */
    private static boolean endsWithPlan(StoreInfo info) {
        return info.subscription != null
                && info.subscribedUntil - info.subscription.expires <= PLAN_END_MARGIN_MILLIS;
    }

    /** Whether there is no subscription, or one that surely ends; an unknown renewal (null) counts as renewing. */
    private static boolean willNotRenew(StoreInfo.Subscription subscription) {
        return subscription == null
                || (subscription.state == StoreInfo.Subscription.State.ACTIVE
                && Boolean.FALSE.equals(subscription.willRenew)
                && subscription.renewsAs == null);
    }

    /** Google Play's page for the player's subscription; {@code info} may be null. */
    public static String manageUrl(StoreInfo info) {
        String productId = info == null || info.subscription == null
                ? Products.YEARLY : info.subscription.productId;
        return "https://play.google.com/store/account/subscriptions?sku=" + productId
                + "&package=be.submanifold.pentelive";
    }

    /**
     * Whether a buy button is enabled: the server info and the Play products have both
     * loaded, Play Billing is available, and Play returned this product.
     */
    public static boolean buyEnabled(boolean infoLoaded, boolean productsLoaded, boolean billingAvailable,
                                     boolean productFound) {
        return infoLoaded && productsLoaded && billingAvailable && productFound;
    }
}
