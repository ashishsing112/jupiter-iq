package com.jupiteriq.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.Locale;

/**
 * Where riding time goes: a ring split into stopped, under 20, 20–39 and 40+ km/h, with the stopped share in the
 * middle. In Delhi traffic, stopped is the biggest slice. The ring sweeps round when it first appears.
 */
@android.annotation.SuppressLint("ViewConstructor") // built in code only
final class SpeedDonutView extends View {
    /** Amber is darkened for text in the light theme, too dull for a slice, so the ring keeps a brighter one there. */
    static int[] colours() { return new int[]{Ui.CORAL, Ui.dark ? Ui.AMBER : 0xFFF2A007, Ui.TEAL, Ui.LIME}; }
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), big = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final RidingProfile profile;
    private final boolean mini;
    private float progress;

    private SpeedDonutView(Context c, RidingProfile profile, boolean mini) {
        super(c);
        this.profile = profile; this.mini = mini;
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(Ui.dp(c, mini ? 10 : 16)); ring.setStrokeCap(Paint.Cap.BUTT);
        big.setColor(Ui.INK); big.setTypeface(Ui.NUMBERS); big.setTextSize(Ui.dp(c, 26)); big.setTextAlign(Paint.Align.CENTER);
        small.setColor(Ui.MUTED); small.setTypeface(Ui.LABELS); small.setTextSize(Ui.dp(c, 12)); small.setTextAlign(Paint.Align.CENTER);
        ValueAnimator sweep = ValueAnimator.ofFloat(0f, 1f).setDuration(700);
        sweep.setInterpolator(new DecelerateInterpolator());
        sweep.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        sweep.start();
    }

    /** The ring alone, without the share in the middle, for Stats' headline card. */
    static SpeedDonutView mini(Context c, RidingProfile p) { return new SpeedDonutView(c, p, true); }

    /** A card with the ring and a legend giving each band's time, or null when there are no speedometer readings. */
    static LinearLayout card(Context c, RidingProfile p, String title) {
        if (p.totalMs() < 60_000L) return null;
        LinearLayout card = Ui.box(Ui.column(c), Ui.CARD, 24, 16);
        card.addView(Ui.label(c, title, 13, Ui.MUTED));
        LinearLayout row = Ui.row(c); row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(new SpeedDonutView(c, p, false), new LinearLayout.LayoutParams(Ui.dp(c, 128), Ui.dp(c, 128)));
        LinearLayout legend = Ui.column(c); legend.setPadding(Ui.dp(c, 18), 0, 0, 0);
        for (int b = 0; b < RidingProfile.TIME_BANDS.length; b++) {
            LinearLayout line = Ui.row(c); line.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(c); dot.setBackground(Ui.rounded(c, colours()[b], 4));
            line.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 10), Ui.dp(c, 10)));
            TextView name = Ui.label(c, RidingProfile.TIME_BANDS[b], 13, Ui.INK); name.setPadding(Ui.dp(c, 8), 0, 0, 0);
            line.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            line.addView(Ui.number(c, MainActivity.shortDuration(p.timeMs(b)), 14, Ui.INK));
            legend.addView(line, b == 0 ? new LinearLayout.LayoutParams(-1, -2) : Ui.below(c, 8));
        }
        row.addView(legend, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row, Ui.below(c, 10));
        return card;
    }

    @Override protected void onDraw(Canvas canvas) {
        float stroke = ring.getStrokeWidth(), size = Math.min(getWidth(), getHeight()) - stroke;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        oval.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        ring.setColor(Ui.CARD_HI); canvas.drawArc(oval, 0, 360, false, ring);
        // A thin gap between slices; slices too small to show it are drawn without one.
        float start = -90f, gap = 2f, total = 360f * progress;
        for (int b = 0; b < RidingProfile.TIME_BANDS.length; b++) {
            float sweep = (float) (360.0 * profile.share(b));
            float visible = Math.min(sweep, Math.max(0, total - (start + 90f)));
            if (visible > gap * 2) { ring.setColor(colours()[b]); canvas.drawArc(oval, start + gap / 2, visible - gap, false, ring); }
            start += sweep;
        }
        if (mini) return;
        canvas.drawText(String.format(Locale.ROOT, "%.0f%%", 100 * profile.share(RidingProfile.STOPPED)), cx, cy + Ui.dp(getContext(), 6), big);
        canvas.drawText("stopped", cx, cy + Ui.dp(getContext(), 24), small);
    }
}
