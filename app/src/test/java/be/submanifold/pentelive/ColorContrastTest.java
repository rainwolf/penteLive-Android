package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ColorContrastTest {
    @Test public void blackWhite() { assertEquals(21.0, ColorContrast.contrast(0xFF000000, 0xFFFFFFFF), 0.01); }
    @Test public void orangeHeaderWithBlackText() { assertTrue(ColorContrast.contrast(0xFF000000, 0xFFFF8100) >= 4.5); }
    @Test public void whiteOnNightRowHighlight() { assertTrue(ColorContrast.contrast(0xFFFFFFFF, 0xFF1F3A28) >= 4.5); }
    @Test public void darkGreenNameLiftedOnDark() {
        int out = ColorContrast.readableOn(0xFF006400, 0xFF121212, 4.5);
        assertTrue(ColorContrast.contrast(out, 0xFF121212) >= 4.5);
        assertEquals(0xFF, out >>> 24);
        assertTrue(((out >> 8) & 0xFF) > ((out >> 16) & 0xFF) && ((out >> 8) & 0xFF) > (out & 0xFF));
    }
    @Test public void passingColorUnchanged() { assertEquals(0xFFFFFF00, ColorContrast.readableOn(0xFFFFFF00, 0xFF121212, 4.5)); }
    @Test public void lightColorDarkenedOnLight() {
        assertTrue(ColorContrast.contrast(ColorContrast.readableOn(0xFFFFFF66, 0xFFFFFFFF, 4.5), 0xFFFFFFFF) >= 4.5);
    }
}
