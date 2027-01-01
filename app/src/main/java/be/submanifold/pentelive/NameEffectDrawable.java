package be.submanifold.pentelive;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.TextPaint;
import android.text.style.StyleSpan;
import android.widget.TextView;

/** Draws one moment of a name effect, the name included, over the name's place in a TextView. */
final class NameEffectDrawable extends Drawable {

    private static final float[][] SPARKLES = {{.06f, .25f}, {.3f, .8f}, {.52f, .12f}, {.73f, .72f}, {.95f, .3f}};
    private static final float[][] SPARKLE_SHAPE = {{50, 0}, {57, 43}, {100, 50}, {57, 57}, {50, 100}, {43, 57}, {0, 50}, {43, 43}};

    private final TextView view;
    private final String name;
    private final int effect;
    private final int color;
    private final boolean dark;
    private float elapsed;

    NameEffectDrawable(TextView view, String name, int effect, int color, boolean dark) {
        this.view = view;
        this.name = name;
        this.effect = effect;
        this.color = color;
        this.dark = dark;
    }

    void setElapsed(float elapsed) {
        this.elapsed = elapsed;
    }

    @Override
    public void draw(Canvas canvas) {
        Layout layout = view.getLayout();
        if (layout == null) {
            return;
        }
        TextPaint paint = new TextPaint(view.getPaint());
        new StyleSpan(Typeface.BOLD).updateDrawState(paint); // as the label itself draws the name
        paint.setColor(color);
        draw(canvas, elapsed, view.getTotalPaddingLeft() + layout.getPrimaryHorizontal(0), paint.measureText(name),
                view.getTotalPaddingTop() + layout.getLineBaseline(0), paint, view.getResources().getDisplayMetrics().density);
    }

    // t in ms since the start; x and w: left edge and width of the name; d: pixels per dp
    void draw(Canvas c, float t, float x, float w, float base, TextPaint p, float d) {
        float top = base + p.ascent(), h = p.descent() - p.ascent();
        switch (effect) {
            case NameEffectTracker.GLEAM:
                band(c, p, new int[]{color, mix(color, Color.WHITE, .8f), color}, .24f * w, t / 1200, x, top, w, h, base);
                break;
            case NameEffectTracker.COMET:
                comet(c, t, x, top, w, h, base, p, d);
                break;
            case NameEffectTracker.FIVE_IN_A_ROW:
                fiveInARow(c, t, x, top, w, h, base, p, d);
                break;
            case NameEffectTracker.STONE_DROP:
                stoneDrop(c, t, x, top, h, base, p);
                break;
            case NameEffectTracker.SPARKLE:
                sparkle(c, t, x, top, w, h, base, p);
                break;
            case NameEffectTracker.COLOUR_WAVE:
                band(c, p, new int[]{color, mix(color, 0xffff2fa0, .65f), mix(color, 0xffffb000, .65f), mix(color, 0xff00c8b4, .65f), color},
                        .48f * w, t / 1900, x, top, w, h, base);
                break;
            default:
                break;
        }
    }

    private void band(Canvas c, TextPaint p, int[] colors, float half, float f, float x, float top, float w, float h, float base) {
        float cx = x - .5f * w + 2 * w * ease(f);
        p.setShader(new LinearGradient(cx - half, top, cx + half, top + h * .3f, colors, null, Shader.TileMode.CLAMP));
        c.drawText(name, x, base, p);
    }

    private void comet(Canvas c, float t, float x, float top, float w, float h, float base, TextPaint p, float d) {
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        float k = h / 19, flight = 1100, f = Math.min(1, t / flight);
        float headX = x - 12 * d + (w + 12 * d + 14 * k) * f, headY = top + h * (.62f - .24f * f);
        int core = dark ? Color.WHITE : color;
        if (f < 1) {
            // The name appears behind the head.
            int layer = c.saveLayer(x - 2, top, x + w + 2, top + h, null);
            c.drawText(name, x, base, p);
            q.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            q.setShader(new LinearGradient(headX - 14 * k, 0, headX, 0, 0xff000000, 0, Shader.TileMode.CLAMP));
            c.drawRect(x - 2, top, x + w + 2, top + h, q);
            c.restoreToCount(layer);
            q = new Paint(Paint.ANTI_ALIAS_FLAG);
        } else {
            c.drawText(name, x, base, p);
        }
        float size = (float) Math.sqrt(k / d) * d;
        for (int i = 0; i < 200; i++) {
            float born = i / 200f * flight, age = t - born, life = 350 + random(i, 1) * 540;
            if (age < 0 || age >= life) {
                continue;
            }
            float u = born / flight, r = (.5f + random(i, 2) * 1.1f) * size;
            q.setColor(alpha(r > 1.1f * size ? core : color, (1 - age / life) * .85f));
            c.drawCircle(x - 12 * d + (w + 12 * d + 14 * k) * u - random(i, 3) * 6 * d - (.012f + random(i, 4) * .03f) * age * d,
                    top + h * (.62f - .24f * u) + (random(i, 5) - .5f) * h * .55f + (random(i, 6) - .3f) * .016f * age * d, r, q);
        }
        if (f < 1) {
            float tail = 30 * k;
            Path path = new Path();
            path.moveTo(headX - tail, headY + 3 * k);
            path.lineTo(headX, headY - 2.4f * k);
            path.lineTo(headX, headY + 2.4f * k);
            path.close();
            q.setColor(Color.WHITE);
            q.setShader(new LinearGradient(headX - tail, 0, headX, 0, alpha(color, 0), alpha(color, .7f), Shader.TileMode.CLAMP));
            c.drawPath(path, q);
            q.setShader(new RadialGradient(headX, headY, 8 * k, alpha(color, .55f), alpha(color, 0), Shader.TileMode.CLAMP));
            c.drawCircle(headX, headY, 8 * k, q);
            q.setShader(null);
            q.setColor(core);
            c.drawCircle(headX, headY, 2.4f * k, q);
        }
    }

    private void fiveInARow(Canvas c, float t, float x, float top, float w, float h, float base, TextPaint p, float d) {
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        float mid = top + h / 2, size = Math.min(h * .62f, w / 6);
        p.setColor(alpha(color, ease(segment(t, 1000, 1350))));
        c.drawText(name, x, base, p);
        float line = segment(t, 740, 1028), lineAlpha = 1 - segment(t, 1028, 1220);
        if (line > 0 && lineAlpha > 0) {
            q.setColor(alpha(color, lineAlpha));
            c.drawRoundRect(x, mid - 1.5f * d, x + w * line, mid + 1.5f * d, 1.5f * d, 1.5f * d, q);
        }
        for (int n = 0; n < 5; n++) {
            float in = segment(t, n * 140, n * 140 + 170), out = segment(t, 980 + n * 30, 1360 + n * 30);
            if (in <= 0 || out >= 1) {
                continue;
            }
            float s = (1.9f - .9f * in * in) * (1 + .5f * out), a = in * (1 - out);
            q.setShader(new RadialGradient(-size * .15f, -size * .2f, size * .6f, alpha(mix(color, Color.WHITE, .65f), a), alpha(color, a), Shader.TileMode.CLAMP));
            c.save();
            c.translate(x + w * (n + .5f) / 5, mid);
            c.scale(s, s);
            q.setAlpha(255);
            c.drawCircle(0, 0, size / 2, q);
            c.restore();
        }
    }

    private void stoneDrop(Canvas c, float t, float x, float top, float h, float base, TextPaint p) {
        float mid = top + h / 2;
        for (int n = 0; n < name.length(); n++) {
            float f = segment(t, n * 70, n * 70 + 420);
            if (f <= 0) {
                continue;
            }
            float left = p.getRunAdvance(name, 0, name.length(), 0, name.length(), false, n), width = p.measureText(name, n, n + 1);
            float sx = 1, sy = 1, dy = 0, a = 1;
            if (f < .6f) {
                float u = f / .6f;
                u *= u;
                sx = sy = 1.7f - .7f * u;
                dy = -.9f * p.getTextSize() * (1 - u);
                a = u;
            } else if (f < .75f) {
                float u = (f - .6f) / .15f;
                sx = 1 + .14f * u;
                sy = 1 - .16f * u;
            } else {
                float u = (f - .75f) / .25f;
                sx = 1.14f - .14f * u;
                sy = .84f + .16f * u;
            }
            c.save();
            c.translate(x + left + width / 2, mid + dy);
            c.scale(sx, sy);
            p.setColor(alpha(color, a));
            c.drawText(name, n, n + 1, -width / 2, base - mid, p);
            c.restore();
        }
    }

    private void sparkle(Canvas c, float t, float x, float top, float w, float h, float base, TextPaint p) {
        c.drawText(name, x, base, p);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(dark ? Color.WHITE : mix(color, 0xffffb400, .75f));
        for (int n = 0; n < 5; n++) {
            float f = segment(t, n * 190, n * 190 + 650);
            if (f <= 0 || f >= 1) {
                continue;
            }
            boolean up = f < .5f;
            float s = h * (n % 2 == 1 ? .55f : .8f), k = ease(up ? f * 2 : 2 - f * 2);
            Path path = new Path();
            for (int i = 0; i < 8; i++) {
                float px = (SPARKLE_SHAPE[i][0] / 100 - .5f) * s, py = (SPARKLE_SHAPE[i][1] / 100 - .5f) * s;
                if (i == 0) {
                    path.moveTo(px, py);
                } else {
                    path.lineTo(px, py);
                }
            }
            path.close();
            c.save();
            c.translate(x + w * SPARKLES[n][0], top + h * SPARKLES[n][1]);
            c.rotate(up ? -30 + 40 * k : 45 - 35 * k);
            c.scale(k, k);
            c.drawPath(path, q);
            c.restore();
        }
    }

    private static float segment(float t, float from, float to) {
        return Math.min(1, Math.max(0, (t - from) / (to - from)));
    }

    private static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    private static int mix(int a, int b, float f) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    private static int alpha(int color, float a) {
        return (color & 0xffffff) | ((int) (255 * Math.min(1, Math.max(0, a))) << 24);
    }

    // Repeatable, so a spark keeps its path from frame to frame.
    private static float random(int i, int k) {
        double v = Math.sin(i * 127 + k * 311 + .5) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
