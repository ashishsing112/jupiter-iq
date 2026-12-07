package com.jupiteriq.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * The riding screen's speed arc: 270° from 0 to {@link #MAX_KMH}, teal up to the current speed, with a coral dot at
 * the ride's top speed. The arc eases to each new reading instead of jumping, as a needle would.
 */
final class GaugeView extends View {
    static final float MAX_KMH = 80f;
    private static final float START = 135f, SWEEP = 270f;
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), value = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float shown, top;
    private ValueAnimator easing;

    GaugeView(Context c) {
        super(c);
        float stroke = Ui.dp(c, 18);
        for (Paint p : new Paint[]{track, value}) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setStrokeCap(Paint.Cap.ROUND); }
        track.setColor(Ui.CARD_HI); value.setColor(Ui.TEAL); dot.setColor(Ui.CORAL);
    }

    void setSpeed(float kmh, float topKmh) {
        top = Math.max(0, topKmh);
        float target = Math.max(0, Math.min(MAX_KMH, kmh));
        if (easing != null) easing.cancel();
        easing = ValueAnimator.ofFloat(shown, target).setDuration(450);
        easing.setInterpolator(new DecelerateInterpolator());
        easing.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidate(); });
        easing.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        float stroke = track.getStrokeWidth(), size = Math.min(getWidth(), getHeight()) - stroke - Ui.dp(getContext(), 8);
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = size / 2f;
        oval.set(cx - r, cy - r, cx + r, cy + r);
        canvas.drawArc(oval, START, SWEEP, false, track);
        if (shown > 0.5f) canvas.drawArc(oval, START, SWEEP * shown / MAX_KMH, false, value);
        if (top > 0.5f) {
            double a = Math.toRadians(START + SWEEP * Math.min(top, MAX_KMH) / MAX_KMH);
            float x = cx + (float) (r * Math.cos(a)), y = cy + (float) (r * Math.sin(a));
            dot.setColor(Ui.BG); canvas.drawCircle(x, y, Ui.dp(getContext(), 10), dot);
            dot.setColor(Ui.CORAL); canvas.drawCircle(x, y, Ui.dp(getContext(), 7), dot);
        }
    }
}
