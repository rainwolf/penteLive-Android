package be.submanifold.pentelive.db.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableStringBuilder;
import android.text.style.ImageSpan;

import androidx.core.content.ContextCompat;

import be.submanifold.pentelive.R;
import be.submanifold.pentelive.db.CaptureIcons;

/** Toolbar subtitle: game name plus the two capture icons with their counts. */
public final class CaptureSpans {
    private CaptureSpans() {
    }

    public static SpannableStringBuilder build(Context context, String gameName,
                                               CaptureIcons.Counts caps, int lineHeight) {
        SpannableStringBuilder sb = new SpannableStringBuilder(gameName == null ? "" : gameName);
        if (caps == null || !caps.visible) {
            return sb;
        }
        int size = lineHeight * 4 / 5;
        if (sb.length() > 0) {
            sb.append("  ");
        }
        append(sb, context, R.drawable.white_nobg, caps.p1Fill, size);
        sb.append(" x ").append(String.valueOf(caps.p1Count)).append("  ");
        append(sb, context, R.drawable.black_nobg, caps.p2Fill, size);
        sb.append(" x ").append(String.valueOf(caps.p2Count));
        return sb;
    }

    private static void append(SpannableStringBuilder sb, Context context, int res, int tint, int size) {
        Drawable base = ContextCompat.getDrawable(context, res);
        if (base == null) {
            return;
        }
        Drawable icon = base.mutate();
        if (res == R.drawable.black_nobg) {
            icon.setColorFilter(tint, PorterDuff.Mode.SRC_ATOP);
        }
        Drawable shown = icon;
        int ringColor = ContextCompat.getColor(context, R.color.db_capture_ring);
        // Night mode only: a light ring keeps the black stone visible on a dark surface; light mode is untouched.
        if (res == R.drawable.black_nobg && Color.alpha(ringColor) != 0) {
            int stroke = Math.max(1, size / 12);
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Color.TRANSPARENT);
            ring.setStroke(stroke, ringColor);
            LayerDrawable layers = new LayerDrawable(new Drawable[]{ring, icon});
            layers.setLayerInset(1, stroke, stroke, stroke, stroke);
            shown = layers;
        }
        shown.setBounds(0, 0, size, size);
        sb.append(" ");
        sb.setSpan(new ImageSpan(shown, ImageSpan.ALIGN_BASELINE), sb.length() - 1, sb.length(), 0);
    }
}
