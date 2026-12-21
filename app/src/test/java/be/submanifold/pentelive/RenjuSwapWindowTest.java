package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RenjuSwapWindowTest {
    @Test
    public void threeStonesNoPlaceTen() {
        assertFalse(RenjuSwapWindow.showPlaceTen(3));
        assertEquals(3, RenjuSwapWindow.dontSwapBoxRadius(3));
    }

    @Test
    public void fourStonesPlaceTenAndRadiusFour() {
        assertTrue(RenjuSwapWindow.showPlaceTen(4));
        assertEquals(4, RenjuSwapWindow.dontSwapBoxRadius(4));
    }

    @Test
    public void fiveStonesNoPlaceTenAndFullBoard() {
        assertFalse(RenjuSwapWindow.showPlaceTen(5));
        assertEquals(0, RenjuSwapWindow.dontSwapBoxRadius(5));
    }

    @Test
    public void moveBoxRadiusOnlyAtFourStones() {
        assertEquals(4, RenjuSwapWindow.moveBoxRadius(4));
        assertEquals(0, RenjuSwapWindow.moveBoxRadius(5));
        assertEquals(0, RenjuSwapWindow.moveBoxRadius(6));
        assertEquals(0, RenjuSwapWindow.moveBoxRadius(20));
    }
}
