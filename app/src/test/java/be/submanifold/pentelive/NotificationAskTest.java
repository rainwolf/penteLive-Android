package be.submanifold.pentelive;

import org.junit.Test;

import be.submanifold.pentelive.NotificationAsk.Action;

import static be.submanifold.pentelive.NotificationAsk.decide;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public class NotificationAskTest {

    @Test
    public void belowApi33BannerWhenOff() {
        assertEquals(Action.BANNER, decide(32, false, true, false, false));
        assertEquals(Action.BANNER, decide(26, false, true, false, false));
    }

    @Test
    public void belowApi33NeverPrePrompt() {
        assertNotEquals(Action.PRE_PROMPT, decide(32, false, true, false, false));
    }

    @Test
    public void belowApi33NothingWhenOnOrDismissedOrBeforeTrigger() {
        assertEquals(Action.NONE, decide(32, true, true, false, false));
        assertEquals(Action.NONE, decide(32, false, true, false, true));
        assertEquals(Action.NONE, decide(32, false, false, false, false));
    }

    @Test
    public void enabledNever() {
        assertEquals(Action.NONE, decide(33, true, true, false, false));
    }

    @Test
    public void prePromptWhenPending() {
        assertEquals(Action.PRE_PROMPT, decide(33, false, true, false, false));
    }

    @Test
    public void nothingBeforeFirstTrigger() {
        assertEquals(Action.NONE, decide(34, false, false, false, false));
    }

    @Test
    public void bannerAfterDecline() {
        assertEquals(Action.BANNER, decide(33, false, true, true, false));
    }

    @Test
    public void bannerDismissedStaysGone() {
        assertEquals(Action.NONE, decide(33, false, true, true, true));
    }
}
