package be.submanifold.pentelive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.TextPaint;

import org.junit.Test;

/** Unit tests have no real graphics, so this counts draw calls instead of looking at pixels. */
public class NameEffectDrawableTest {

    private static class CountingCanvas extends Canvas {
        int names;
        int letters;
        int shapes;

        @Override
        public void drawText(String text, float x, float y, Paint paint) {
            assertEquals("ann", text);
            names++;
        }

        @Override
        public void drawText(String text, int start, int end, float x, float y, Paint paint) {
            letters++;
        }

        @Override
        public void drawCircle(float cx, float cy, float radius, Paint paint) {
            shapes++;
        }

        @Override
        public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry, Paint paint) {
            shapes++;
        }

        @Override
        public void drawPath(Path path, Paint paint) {
            shapes++;
        }
    }

    private static CountingCanvas draw(int effect, float part) {
        CountingCanvas canvas = new CountingCanvas();
        new NameEffectDrawable(null, "ann", effect, 0xff0000ff, false)
                .draw(canvas, part * NameEffectTracker.duration(effect, 3), 10, 60, 30, new TextPaint(), 2);
        return canvas;
    }

    @Test
    public void everyEffectDrawsAtEveryMoment() {
        for (int effect = 1; effect <= 6; effect++) {
            for (float part : new float[]{.1f, .3f, .5f, .7f, .95f}) {
                CountingCanvas canvas = draw(effect, part);
                assertTrue("effect " + effect + " at " + part, canvas.names + canvas.letters + canvas.shapes > 0);
            }
        }
    }

    @Test
    public void theLastMomentIsTheWholeName() {
        for (int effect = 1; effect <= 6; effect++) {
            CountingCanvas canvas = draw(effect, 1);
            assertEquals("effect " + effect, effect == NameEffectTracker.STONE_DROP ? 0 : 1, canvas.names);
            assertEquals("effect " + effect, effect == NameEffectTracker.STONE_DROP ? 3 : 0, canvas.letters);
            assertEquals("effect " + effect, 0, canvas.shapes);
        }
    }
}
