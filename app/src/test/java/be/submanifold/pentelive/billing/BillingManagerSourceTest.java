package be.submanifold.pentelive.billing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** Reads the source of BillingManager, because Play's ProductDetails cannot be built in a JVM test. */
public class BillingManagerSourceTest {

    private final String source;

    public BillingManagerSourceTest() throws IOException {
        source = read("src/main/java/be/submanifold/pentelive/billing/BillingManager.java");
    }

    /** The deprecated setter numbers the modes differently: its 5 charges the full price. */
    @Test
    public void deprecatedModeSetterIsNotUsed() {
        assertFalse(source.contains("setSubscriptionReplacementMode"));
        assertEquals(1, count(source, ".setSubscriptionProductReplacementParams("));
        assertEquals(1, count(source, ".setOldPurchaseToken("));
        assertEquals(1, count(source, ".setReplacementMode("));
    }

    @Test
    public void everyFlowCarriesTheAccountId() {
        assertEquals(1, count(source, "client.launchBillingFlow("));
        assertEquals(1, count(source, ".setObfuscatedAccountId("));
    }

    @Test
    public void plansCountSuspendedSubscriptions() {
        assertEquals(1, count(source, ".includeSuspendedSubscriptions(true)"));
        assertEquals(1, count(source, "PlanPurchase.decide("));
    }

    // ---- helpers ----

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
    }

    private static int count(String text, String needle) {
        int count = 0;
        for (int i = text.indexOf(needle); i >= 0; i = text.indexOf(needle, i + needle.length())) {
            count++;
        }
        return count;
    }
}
