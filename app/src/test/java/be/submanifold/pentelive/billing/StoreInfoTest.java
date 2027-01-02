package be.submanifold.pentelive.billing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class StoreInfoTest {

    @Test
    public void parsesFullReply() {
        StoreInfo info = StoreInfo.parse("{\"accountId\":\"22.0123456789abcdef0123456789abcdef01234567\","
                + "\"vacationAllowed\":true,\"subscribedUntil\":1791763200000,\"autoRenewing\":true}");
        assertEquals("22.0123456789abcdef0123456789abcdef01234567", info.accountId);
        assertTrue(info.vacationAllowed);
        assertEquals(Long.valueOf(1791763200000L), info.subscribedUntil);
        assertTrue(info.autoRenewing);
    }

    @Test
    public void nullSubscribedUntilAndMissingBooleans() {
        StoreInfo info = StoreInfo.parse("{\"accountId\":\"7.abc\",\"subscribedUntil\":null}");
        assertEquals("7.abc", info.accountId);
        assertNull(info.subscribedUntil);
        assertFalse(info.vacationAllowed);
        assertFalse(info.autoRenewing);
    }

    @Test
    public void rejectsBodiesWithoutUsableAccountId() {
        assertNull(StoreInfo.parse(null));
        assertNull(StoreInfo.parse(""));
        assertNull(StoreInfo.parse("{}"));
        assertNull(StoreInfo.parse("{\"accountId\":\"   \"}"));
        assertNull(StoreInfo.parse("{\"accountId\":\"" + new String(new char[65]).replace('\0', 'a') + "\"}"));
        assertNull(StoreInfo.parse("<html><body>Please log in</body></html>"));
        assertNull(StoreInfo.parse("{\"accountId\":"));
        assertNull(StoreInfo.parse("[1,2]"));
    }

    @Test
    public void acceptsSixtyFourCharacterAccountId() {
        String id = new String(new char[64]).replace('\0', 'a');
        assertEquals(id, StoreInfo.parse("{\"accountId\":\"" + id + "\"}").accountId);
    }

    private static String reply(String more) { return "{\"accountId\":\"7.abc\"," + more + "}"; }

    @Test
    public void parsesTiersAndSubscription() {
        StoreInfo info = StoreInfo.parse(reply("\"tiers\":[\"yearly_subscription\",\"tier2_yearly\"],"
            + "\"subscription\":{\"productId\":\"tier2_yearly\",\"rank\":2,\"expires\":1798000000000,"
            + "\"state\":\"active\",\"willRenew\":true,\"renewsAs\":\"yearly_subscription\",\"tokenHash\":\"ab12\"},"
            + "\"otherStore\":null"));
        assertEquals(Arrays.asList("yearly_subscription", "tier2_yearly"), info.tiers);
        assertEquals("tier2_yearly", info.subscription.productId);
        assertEquals(2, info.subscription.rank);
        assertEquals(1798000000000L, info.subscription.expires);
        assertEquals(StoreInfo.Subscription.State.ACTIVE, info.subscription.state);
        assertEquals(Boolean.TRUE, info.subscription.willRenew);
        assertEquals("yearly_subscription", info.subscription.renewsAs);
        assertEquals("ab12", info.subscription.tokenHash);
        assertNull(info.otherStore);
    }

    private static StoreInfo.Subscription sub(String more) {
        return StoreInfo.parse(reply("\"subscription\":{\"productId\":\"tier2_yearly\",\"rank\":2,\"expires\":5,"
            + more + "}")).subscription;
    }

    @Test
    public void statesAndUnknownRenewal() {
        assertEquals(StoreInfo.Subscription.State.PAYMENT_PROBLEM, sub("\"state\":\"payment_problem\"").state);
        assertEquals(StoreInfo.Subscription.State.PAUSED, sub("\"state\":\"paused\"").state);
        assertEquals(StoreInfo.Subscription.State.PAYMENT_PROBLEM, sub("\"state\":\"something_new\"").state);
        assertNull(sub("\"state\":\"active\",\"willRenew\":null").willRenew);
        assertNull(sub("\"state\":\"active\"").willRenew);
        assertEquals(Boolean.FALSE, sub("\"state\":\"active\",\"willRenew\":false").willRenew);
        assertNull(sub("\"state\":\"active\",\"renewsAs\":\"tier2_yearly\"").renewsAs);
        assertNull(sub("\"state\":\"active\"").tokenHash);
    }

    @Test
    public void malformedSubscriptionRejectsTheWholeReply() {
        assertNull(StoreInfo.parse(reply("\"subscription\":{}")));
        assertNull(StoreInfo.parse(reply("\"subscription\":{\"productId\":\"tier2_yearly\",\"rank\":2,\"state\":\"active\"}")));
        assertNull(StoreInfo.parse(reply("\"subscription\":{\"productId\":\"tier2_yearly\",\"rank\":2,\"expires\":5}")));
        assertNull(StoreInfo.parse(reply("\"subscription\":\"tier2_yearly\"")));
    }

    @Test
    public void subscriptionWithoutRankRejectsTheWholeReply() {
        assertNull(StoreInfo.parse(reply("\"subscription\":{\"productId\":\"tier2_yearly\",\"expires\":5,\"state\":\"active\"}")));
    }

    @Test
    public void subscriptionWithoutProductIdRejectsTheWholeReply() {
        assertNull(StoreInfo.parse(reply("\"subscription\":{\"rank\":2,\"expires\":5,\"state\":\"active\"}")));
    }

    @Test
    public void oldServerReplyOffersNoTiers() {
        StoreInfo info = StoreInfo.parse(reply("\"autoRenewing\":true"));
        assertTrue(info.tiers.isEmpty());
        assertNull(info.subscription);
        assertNull(info.otherStore);
    }

    @Test
    public void otherStoreIsKept() {
        assertEquals("app_store", StoreInfo.parse(reply("\"otherStore\":\"app_store\"")).otherStore);
        assertEquals("new_store", StoreInfo.parse(reply("\"otherStore\":\"new_store\"")).otherStore);
    }

    @Test
    public void nullTiersAreDroppedAndBlankTextsReadAsNull() {
        StoreInfo info = StoreInfo.parse(reply("\"tiers\":[null,\"tier2_yearly\"],\"otherStore\":\" \""));
        assertEquals(Arrays.asList("tier2_yearly"), info.tiers);
        assertNull(info.otherStore);
        assertTrue(StoreInfo.parse(reply("\"tiers\":null")).tiers.isEmpty());
        assertNull(sub("\"state\":\"active\",\"renewsAs\":\"\"").renewsAs);
        assertNull(sub("\"state\":\"active\",\"tokenHash\":\"\"").tokenHash);
    }
}
