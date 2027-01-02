package be.submanifold.pentelive.billing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.Arrays;

import org.junit.Test;

import be.submanifold.pentelive.R;

public class TierTest {

    @Test
    public void tiersRunFromLowToHigh() {
        assertEquals(Arrays.asList(Tier.SUPPORTER, Tier.PATRON), Tier.ALL);
        for (int i = 0; i < Tier.ALL.size(); i++) {
            assertEquals(i + 1, Tier.ALL.get(i).rank);
        }
    }

    @Test
    public void tierValues() {
        assertEquals("yearly_subscription", Tier.SUPPORTER.productId);
        assertEquals("yearly", Tier.SUPPORTER.basePlanId);
        assertEquals(R.string.tier_supporter, Tier.SUPPORTER.titleRes);
        assertEquals(R.string.store_benefits, Tier.SUPPORTER.benefitsRes);
        assertEquals("tier2_yearly", Tier.PATRON.productId);
        assertEquals("yearly", Tier.PATRON.basePlanId);
        assertEquals(R.string.tier_patron, Tier.PATRON.titleRes);
        assertEquals(R.string.store_benefits_patron, Tier.PATRON.benefitsRes);
    }

    @Test
    public void byIdFindsKnownTiersOnly() {
        assertSame(Tier.PATRON, Tier.byId("tier2_yearly"));
        assertNull(Tier.byId("tier3_yearly"));
        assertNull(Tier.byId("month_pass"));
        assertNull(Tier.byId(null));
    }
}
