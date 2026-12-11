package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BoardGridPaintTest {
    @Test public void oneDp() { assertEquals(3f, BoardGridPaint.lineWidthPx(3f), 0f); assertEquals(1f, BoardGridPaint.lineWidthPx(0.75f), 0f); }
    @Test public void twoDpBorder() { assertEquals(6f, BoardGridPaint.borderWidthPx(3f), 0f); assertEquals(2f, BoardGridPaint.borderWidthPx(1f), 0f); }
    @Test public void seventyPercentBlack() {
        assertEquals(0xB3000000, BoardGridPaint.lineColor(0xFF000000));
        assertEquals(0xB3123456, BoardGridPaint.lineColor(0xFF123456));
    }
    @Test public void starRadius() { assertEquals(10f, BoardGridPaint.starRadius(60f), 0.001f); }
}
