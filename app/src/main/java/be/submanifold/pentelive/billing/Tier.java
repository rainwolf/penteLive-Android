package be.submanifold.pentelive.billing;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import be.submanifold.pentelive.R;

/** A subscription tier pente.org sells. Play-free so it can be unit tested. */
public final class Tier {

    public final String productId;
    public final String basePlanId;
    /** Higher rank includes everything a lower one has. */
    public final int rank;
    public final int titleRes;
    public final int benefitsRes;

    public static final Tier SUPPORTER = new Tier(Products.YEARLY, Products.YEARLY_BASE_PLAN, 1,
            R.string.tier_supporter, R.string.store_benefits);
    public static final Tier PATRON = new Tier(Products.TIER2, Products.YEARLY_BASE_PLAN, 2,
            R.string.tier_patron, R.string.store_benefits_patron);

    /** Every tier, low to high. */
    public static final List<Tier> ALL = Collections.unmodifiableList(Arrays.asList(SUPPORTER, PATRON));

    private Tier(String productId, String basePlanId, int rank, int titleRes, int benefitsRes) {
        this.productId = productId;
        this.basePlanId = basePlanId;
        this.rank = rank;
        this.titleRes = titleRes;
        this.benefitsRes = benefitsRes;
    }

    /** The tier sold as {@code productId}, or null when unknown. */
    public static Tier byId(String productId) {
        for (Tier tier : ALL) {
            if (tier.productId.equals(productId)) {
                return tier;
            }
        }
        return null;
    }
}
