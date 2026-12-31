package be.submanifold.pentelive;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.CharacterStyle;
import android.text.style.ForegroundColorSpan;
import android.text.style.UpdateAppearance;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Plays name effects in ordinary TextViews. One instance per host (a list, or the view around the
 * two seats), kept in the host's tag; it listens only while the host is on screen and shows a name
 * with an effect. During an effect the name's characters are transparent and an overlay draws them.
 */
public final class NameEffects implements ViewTreeObserver.OnPreDrawListener,
        View.OnAttachStateChangeListener, DefaultLifecycleObserver {

    private final View host;
    private final Map<TextView, Label> labels = new LinkedHashMap<>();
    private final NameEffectTracker tracker = new NameEffectTracker();
    private boolean listening;
    private boolean stopped;
    private boolean covered;

    private NameEffects(View host) {
        this.host = host;
        host.addOnAttachStateChangeListener(this);
    }

    private static NameEffects of(View host) {
        NameEffects effects = (NameEffects) host.getTag(R.id.name_effects);
        if (effects == null) {
            effects = new NameEffects(host);
            host.setTag(R.id.name_effects, effects);
        }
        return effects;
    }

    /**
     * Sets text, which starts with a name of nameLength characters, on label. The effect plays each
     * time the name comes into view; key tells the name's row from the other rows in host.
     */
    public static void setText(View host, TextView label, SpannableStringBuilder text, int nameLength, int effect, String key) {
        ForegroundColorSpan[] colors = text.getSpans(0, nameLength, ForegroundColorSpan.class);
        int color = colors.length == 0 ? 0 : colors[0].getForegroundColor();
        effect = nameLength == 0 ? 0 : NameEffectTracker.playable(effect, color);
        if (effect == 0) {
            label.setText(text); // a previous effect of this label goes with its old text, see onPreDraw
            return;
        }
        HideSpan hide = new HideSpan();
        text.setSpan(hide, 0, nameLength, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        label.setText(text);
        NameEffects effects = of(host);
        Label old = effects.labels.put(label, new Label(label, key, text.subSequence(0, nameLength).toString(), effect, color, hide));
        if (old != null) {
            old.showPlain();
        }
        effects.listen();
    }

    /** For a host that stays attached and shown under another screen. */
    public static void setCovered(View host, boolean covered) {
        of(host).covered = covered;
        host.invalidate();
    }

    public static void replay(View host, String key) {
        of(host).tracker.forget(key);
        host.invalidate();
    }

    private void listen() {
        listen(host.isAttachedToWindow() && !labels.isEmpty());
    }

    private void listen(boolean listen) {
        if (listen == listening) {
            return;
        }
        listening = listen;
        LifecycleOwner screen = screen(host.getContext());
        if (listen) {
            host.getViewTreeObserver().addOnPreDrawListener(this);
            if (screen != null) {
                stopped = !screen.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED);
                screen.getLifecycle().addObserver(this);
            }
        } else {
            host.getViewTreeObserver().removeOnPreDrawListener(this);
            if (screen != null) {
                screen.getLifecycle().removeObserver(this);
            }
        }
    }

    private static LifecycleOwner screen(Context context) {
        while (!(context instanceof LifecycleOwner) && context instanceof ContextWrapper) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        return context instanceof LifecycleOwner ? (LifecycleOwner) context : null;
    }

    @Override
    public void onViewAttachedToWindow(@NonNull View v) {
        listen();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull View v) {
        reset();
        listen(false); // isAttachedToWindow() is still true in this callback
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        stopped = false;
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        stopped = true;
        reset();
    }

    private void reset() {
        tracker.reset();
        for (Label label : labels.values()) {
            label.showPlain();
        }
    }

    /** The device plays animations, or the player chose in the settings to see the effects anyway. */
    static boolean isMotionAllowed(Context context) {
        return ValueAnimator.areAnimatorsEnabled()
                || PrefUtils.getBooleanFromPrefs(context, PrefUtils.PREFS_NAMEEFFECTSANYWAY_KEY, false);
    }

    // Runs after layout and before every draw, so a label never draws a frame with a stale state.
    @Override
    public boolean onPreDraw() {
        long now = SystemClock.uptimeMillis();
        Map<String, NameEffectTracker.Sight> sights = new HashMap<>();
        for (Iterator<Label> it = labels.values().iterator(); it.hasNext(); ) {
            Label label = it.next();
            if (!label.isCurrent()) {
                label.showPlain();
                it.remove();
                continue;
            }
            label.sight = stopped || covered ? NameEffectTracker.Sight.OUT : label.look();
            NameEffectTracker.Sight other = sights.get(label.key);
            // A recycled view waiting for its next row can still carry the key of a row in view.
            if (other == null || other.compareTo(label.sight) < 0) {
                sights.put(label.key, label.sight);
            }
        }
        tracker.update(sights, isMotionAllowed(host.getContext()), now);
        for (Label label : labels.values()) {
            float elapsed = label.sight == NameEffectTracker.Sight.OUT ? -1
                    : tracker.elapsed(label.key, now, NameEffectTracker.duration(label.effect, label.name.length()));
            if (elapsed >= 0 && !label.isWhole()) {
                tracker.stop(label.key);
                elapsed = -1;
            }
            if (elapsed >= 0) {
                label.play(elapsed, host);
            } else {
                label.showPlain();
            }
        }
        listen();
        return true;
    }

    private static final class HideSpan extends CharacterStyle implements UpdateAppearance {
        boolean hidden;

        @Override
        public void updateDrawState(TextPaint paint) {
            if (hidden) {
                paint.setAlpha(0);
            }
        }
    }

    private static final class Label {
        private static final Rect VISIBLE = new Rect();

        final TextView view;
        final String key;
        final String name;
        final int effect;
        final int color;
        final HideSpan hide;
        NameEffectTracker.Sight sight = NameEffectTracker.Sight.OUT;
        private NameEffectDrawable overlay;

        Label(TextView view, String key, String name, int effect, int color, HideSpan hide) {
            this.view = view;
            this.key = key;
            this.name = name;
            this.effect = effect;
            this.color = color;
            this.hide = hide;
        }

        /** False once the view shows other text. */
        boolean isCurrent() {
            CharSequence text = view.getText();
            return text instanceof Spanned && ((Spanned) text).getSpanStart(hide) == 0;
        }

        NameEffectTracker.Sight look() {
            if (!view.isShown() || !view.getLocalVisibleRect(VISIBLE)) {
                return NameEffectTracker.Sight.OUT;
            }
            return VISIBLE.height() >= view.getHeight() * .6f ? NameEffectTracker.Sight.IN : NameEffectTracker.Sight.PARTLY;
        }

        /** The name is on one line and not cut with an ellipsis. */
        boolean isWhole() {
            Layout layout = view.getLayout();
            return layout != null && layout.getLineForOffset(name.length() - 1) == 0
                    && (layout.getEllipsisCount(0) == 0 || layout.getEllipsisStart(0) >= name.length());
        }

        void play(float elapsed, View host) {
            if (overlay == null) {
                // Stones and sparks also draw a little outside the label.
                for (ViewParent p = view.getParent(); p instanceof ViewGroup; p = p.getParent()) {
                    ((ViewGroup) p).setClipChildren(false);
                    if (p == host) {
                        break;
                    }
                }
                overlay = new NameEffectDrawable(view, name, effect, color, isDark(host));
                view.getOverlay().add(overlay);
                hide.hidden = true;
            }
            overlay.setElapsed(elapsed);
            view.invalidate();
            view.postInvalidateOnAnimation();
        }

        void showPlain() {
            if (overlay != null) {
                view.getOverlay().remove(overlay);
                overlay = null;
                hide.hidden = false;
                view.invalidate();
            }
        }

        private boolean isDark(View host) {
            int background = NameStyle.themeBackground(view.getContext());
            for (View v = view; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
                if (v.getBackground() instanceof ColorDrawable && ((ColorDrawable) v.getBackground()).getAlpha() == 255) {
                    background = ((ColorDrawable) v.getBackground()).getColor();
                    break;
                }
                if (v == host) {
                    break;
                }
            }
            return ColorContrast.luminance(background) < 0.5;
        }
    }
}
