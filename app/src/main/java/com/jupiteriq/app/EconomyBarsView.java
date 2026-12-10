package com.jupiteriq.app;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * The scooter's fuel economy at each speed, one bar per 10 km/h, the best in lime. Bars start from a little below the
 * worst band rather than zero, so a 46 to 57 km/l difference reads as one. Tap a bar for its figures.
 */
@SuppressLint("ViewConstructor") // built in code only
final class EconomyBarsView extends View {
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), value = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int[] bands;
    private final double[] kmpl;
    private final int best;
    private final IntConsumer onTap;
    private final boolean mini;
    private int selected = -1;
    private float progress;

    private EconomyBarsView(Context c, RidingProfile p, IntConsumer onTap) {
        super(c);
        this.onTap = onTap; this.mini = onTap == null;
        List<Integer> shown = new ArrayList<>();
        for (int b = 1; b < RidingProfile.ECONOMY_BANDS; b++) if (p.economy(b) != null) shown.add(b);
        bands = new int[shown.size()]; kmpl = new double[shown.size()];
        for (int i = 0; i < bands.length; i++) { bands[i] = shown.get(i); kmpl[i] = p.economy(bands[i]); }
        best = p.bestBand();
        value.setTypeface(Ui.NUMBERS); value.setTextSize(Ui.dp(c, 15)); value.setTextAlign(Paint.Align.CENTER);
        label.setTypeface(Ui.LABELS); label.setTextSize(Ui.dp(c, 12)); label.setTextAlign(Paint.Align.CENTER);
        ValueAnimator grow = ValueAnimator.ofFloat(0f, 1f).setDuration(700);
        grow.setInterpolator(new DecelerateInterpolator());
        grow.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        grow.start();
    }

    /** The bars alone, without figures or labels, for Stats' headline card. */
    static EconomyBarsView mini(Context c, RidingProfile p) { return new EconomyBarsView(c, p, null); }

    /** A card with the bars and what they say, or null when no speed has enough economy readings. */
    static LinearLayout card(Context c, RidingProfile p, String title) {
        String takeaway = p.economyTakeaway();
        if (takeaway == null) return null;
        LinearLayout card = Ui.box(Ui.column(c), Ui.CARD, 24, 16);
        card.addView(Ui.label(c, title, 13, Ui.MUTED));
        TextView caption = Ui.label(c, takeaway, 14, Ui.INK);
        EconomyBarsView bars = new EconomyBarsView(c, p, band -> caption.setText(band < 0 ? takeaway
                : String.format(Locale.ROOT, "At %s: %.0f km/l, from %,d readings.", RidingProfile.economyBandRange(band), p.economy(band), p.readings(band))));
        card.addView(bars, new LinearLayout.LayoutParams(-1, Ui.dp(c, 150)));
        caption.setPadding(0, Ui.dp(c, 10), 0, 0); card.addView(caption);
        TextView note = Ui.label(c, "km/l by speed in km/h, from the scooter's own economy reading. Tap a bar.", 12, Ui.MUTED);
        note.setPadding(0, Ui.dp(c, 4), 0, 0); card.addView(note);
        return card;
    }

    @SuppressLint("ClickableViewAccessibility") // the card's caption carries the same figures for every bar
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (bands.length == 0 || mini) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        int i = (int) Math.max(0, Math.min(bands.length - 1, e.getX() / (getWidth() / (float) bands.length)));
        selected = selected == i ? -1 : i;
        onTap.accept(selected < 0 ? -1 : bands[selected]);
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (bands.length == 0) return;
        float valueRoom = mini ? 0 : Ui.dp(getContext(), 26), labelRoom = mini ? 0 : Ui.dp(getContext(), 24), gap = Ui.dp(getContext(), mini ? 4 : 8);
        float top = valueRoom, bottom = getHeight() - labelRoom, slot = getWidth() / (float) bands.length;
        double max = 0, min = Double.MAX_VALUE;
        for (double k : kmpl) { max = Math.max(max, k); min = Math.min(min, k); }
        double floor = Math.max(0, min - Math.max(8, (max - min) * 0.6));
        for (int i = 0; i < bands.length; i++) {
            boolean isBest = bands[i] == best, isSelected = i == selected;
            float h = (float) ((kmpl[i] - floor) / (max - floor)) * (bottom - top) * progress;
            float left = i * slot + gap / 2, right = (i + 1) * slot - gap / 2;
            rect.set(left, bottom - Math.max(h, Ui.dp(getContext(), 6)), right, bottom);
            bar.setColor(isBest ? Ui.LIME : isSelected ? Ui.TEAL : Ui.BAR);
            float r = Ui.dp(getContext(), mini ? 4 : 8);
            canvas.drawRoundRect(rect, r, r, bar);
            if (mini) continue;
            value.setColor(isBest ? Ui.LIME : isSelected ? Ui.TEAL : Ui.INK);
            value.setAlpha(Math.round(255 * progress));
            canvas.drawText(String.format(Locale.ROOT, "%.0f", kmpl[i]), (left + right) / 2, rect.top - Ui.dp(getContext(), 7), value);
            label.setColor(isBest || isSelected ? Ui.INK : Ui.MUTED);
            canvas.drawText(RidingProfile.economyBandLabel(bands[i]), (left + right) / 2, getHeight() - Ui.dp(getContext(), 4), label);
        }
    }
}
