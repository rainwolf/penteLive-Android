package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StoneSeatTest {
    @Test public void p1First() {
        assertEquals(1, StoneSeat.moveOrder("white (p1)"));
        assertEquals(1, StoneSeat.moveOrder("black (p1)"));
    }

    @Test public void p2Second() {
        assertEquals(2, StoneSeat.moveOrder("black (p2)"));
    }

    @Test public void unknown() {
        assertEquals(0, StoneSeat.moveOrder("white"));
        assertEquals(0, StoneSeat.moveOrder(null));
    }
}
