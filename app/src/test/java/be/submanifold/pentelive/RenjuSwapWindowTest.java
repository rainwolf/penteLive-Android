package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RenjuSwapWindowTest {
    @Test
    public void threeStonesNoPlaceTen() {
        assertFalse(RenjuSwapWindow.showPlaceTen(3));
        assertEquals(3, RenjuSwapWindow.openingBoxRadius(3));
    }

    @Test
    public void fourStonesPlaceTenAndRadiusFour() {
        assertTrue(RenjuSwapWindow.showPlaceTen(4));
        assertEquals(4, RenjuSwapWindow.openingBoxRadius(4));
    }

    @Test
    public void fiveStonesNoPlaceTenAndFullBoard() {
        assertFalse(RenjuSwapWindow.showPlaceTen(5));
        assertEquals(0, RenjuSwapWindow.openingBoxRadius(5));
    }

    @Test
    public void openingBoxRadiusMatchesServerSquare() {
        for (int n = 1; n <= 4; n++) assertEquals(n, RenjuSwapWindow.openingBoxRadius(n));
        assertEquals(0, RenjuSwapWindow.openingBoxRadius(5));
        assertEquals(0, RenjuSwapWindow.openingBoxRadius(6));
        assertEquals(0, RenjuSwapWindow.openingBoxRadius(20));
    }
}
