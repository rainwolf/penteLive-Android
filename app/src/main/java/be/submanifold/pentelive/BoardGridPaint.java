package be.submanifold.pentelive;

import android.graphics.Paint;

/** Board grid look: 1dp lines at about 70% of the board's black, a 2dp border, filled star points. */
public final class BoardGridPaint {
    private BoardGridPaint() {
    }

    public static final int LINE_ALPHA = 0xB3;

    public static int lineColor(int base) {
        return (base & 0x00FFFFFF) | (LINE_ALPHA << 24);
    }

    public static float lineWidthPx(float density) {
        return Math.max(1f, density);
    }

    public static float borderWidthPx(float density) {
        return 2 * lineWidthPx(density);
    }

    public static float starRadius(float step) {
        return step / 6f;
    }

    public static Paint line(int color, float density) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(lineColor(color));
        p.setStrokeWidth(lineWidthPx(density));
        return p;
    }

    public static Paint border(int color, float density) {
        Paint p = line(color, density);
        p.setStrokeWidth(borderWidthPx(density));
        return p;
    }

    public static Paint star(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(lineColor(color));
        return p;
    }
}
