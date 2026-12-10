package com.jupiteriq.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Engine temperature against minutes since the scooter was switched on, one line per ride, with the 80 °C mark
 * dashed in amber. History overlays recent rides' first minutes; a ride's details show its whole ride.
 */
@SuppressLint("ViewConstructor") // built in code only
final class WarmUpChartView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), warm = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean filled;
    private List<WarmUp> rides = new ArrayList<>();
    private int[] colours = new int[0];
    private float[] widths = new float[0];
    private float maxMinutes = 1;

    WarmUpChartView(Context c, boolean filled) {
        super(c);
        this.filled = filled;
        line.setStyle(Paint.Style.STROKE); line.setStrokeJoin(Paint.Join.ROUND); line.setStrokeCap(Paint.Cap.ROUND);
        grid.setColor(RouteView.gridColour()); grid.setStrokeWidth(1);
        warm.setColor(Ui.AMBER); warm.setStyle(Paint.Style.STROKE); warm.setStrokeWidth(Ui.dp(c, 1.5f));
        warm.setPathEffect(new DashPathEffect(new float[]{Ui.dp(c, 6), Ui.dp(c, 5)}, 0));
        label.setColor(Ui.MUTED); label.setTextSize(Ui.dp(c, 11));
    }

    /** Draws {@code rides} in order, so the one to stand out goes last; each with its colour and line width in dp. */
    void setData(List<WarmUp> rides, int[] colours, float[] widthsDp, float maxMinutes) {
        this.rides = rides; this.colours = colours; this.maxMinutes = Math.max(1, maxMinutes);
        widths = new float[widthsDp.length]; for (int i = 0; i < widths.length; i++) widths[i] = Ui.dp(getContext(), widthsDp[i]);
        invalidate();
    }

    /** History's card: recent rides' first 15 minutes, the summary sentence and a key; null without engine readings. */
    static LinearLayout card(Context c, List<WarmUp> newestFirst) {
        String summary = WarmUp.summary(newestFirst);
        if (summary == null) return null;
        List<WarmUp> shown = new ArrayList<>(newestFirst.subList(0, Math.min(10, newestFirst.size())));
        java.util.Collections.reverse(shown); // oldest first, so the latest is drawn on top
        int[] colours = new int[shown.size()]; float[] widths = new float[shown.size()];
        boolean anyCold = false;
        for (int i = 0; i < shown.size(); i++) {
            boolean latest = i == shown.size() - 1, cold = shown.get(i).endedCold();
            anyCold |= cold;
            colours[i] = latest ? Ui.TEAL : cold ? Ui.CORAL : 0x668C95A6;
            widths[i] = latest ? 2.5f : cold ? 2f : 1.5f;
        }
        // Draw the coral rides above the grey ones; the latest stays on top.
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < shown.size() - 1; i++) if (colours[i] != Ui.CORAL) order.add(i);
        for (int i = 0; i < shown.size() - 1; i++) if (colours[i] == Ui.CORAL) order.add(i);
        order.add(shown.size() - 1);
        List<WarmUp> drawn = new ArrayList<>(); int[] c2 = new int[order.size()]; float[] w2 = new float[order.size()];
        for (int k = 0; k < order.size(); k++) { drawn.add(shown.get(order.get(k))); c2[k] = colours[order.get(k)]; w2[k] = widths[order.get(k)]; }

        LinearLayout card = Ui.box(Ui.column(c), Ui.CARD, 24, 16);
        card.addView(Ui.label(c, "Engine warm-up", 13, Ui.MUTED));
        WarmUpChartView chart = new WarmUpChartView(c, false);
        chart.setData(drawn, c2, w2, 15);
        card.addView(chart, new LinearLayout.LayoutParams(-1, Ui.dp(c, 170)));
        TextView key = Ui.label(c, anyCold ? Ui.legend(new int[]{Ui.TEAL, Ui.CORAL, Ui.MUTED}, new String[]{"latest ride", "ended before 80 °C", "earlier"})
                : Ui.legend(new int[]{Ui.TEAL, Ui.MUTED}, new String[]{"latest ride", "earlier"}), 12, Ui.MUTED);
        key.setPadding(0, Ui.dp(c, 6), 0, 0); card.addView(key);
        TextView words = Ui.label(c, summary, 14, Ui.INK); words.setPadding(0, Ui.dp(c, 10), 0, 0); card.addView(words);
        return card;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (filled) canvas.drawColor(0xFF15191E);
        if (rides.isEmpty()) return;
        int peak = WarmUp.WARM_C;
        for (WarmUp w : rides) peak = Math.max(peak, w.maxC);
        float topC = Math.max(120, (float) Math.ceil(peak / 20.0) * 20);
        float left = Ui.dp(getContext(), 34), right = getWidth() - Ui.dp(getContext(), 8), top = Ui.dp(getContext(), 10), bottom = getHeight() - Ui.dp(getContext(), 22);
        label.setTextAlign(Paint.Align.RIGHT);
        for (int v = 0; v <= topC; v += 40) {
            float y = bottom - (bottom - top) * v / topC;
            if (v != WarmUp.WARM_C) canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(v + "°", left - Ui.dp(getContext(), 6), y + Ui.dp(getContext(), 4), label);
        }
        float warmY = bottom - (bottom - top) * WarmUp.WARM_C / topC;
        canvas.drawLine(left, warmY, right, warmY, warm);
        label.setTextAlign(Paint.Align.LEFT); canvas.drawText("0", left, getHeight() - Ui.dp(getContext(), 6), label);
        label.setTextAlign(Paint.Align.CENTER); canvas.drawText("minutes since switched on", (left + right) / 2, getHeight() - Ui.dp(getContext(), 6), label);
        label.setTextAlign(Paint.Align.RIGHT); canvas.drawText(Math.round(maxMinutes) + " min", right, getHeight() - Ui.dp(getContext(), 6), label);
        for (int r = 0; r < rides.size(); r++) {
            WarmUp w = rides.get(r);
            path.reset();
            for (int i = 0; i < w.minutes.length && w.minutes[i] <= maxMinutes; i++) {
                float x = left + (right - left) * w.minutes[i] / maxMinutes, y = bottom - (bottom - top) * Math.max(0, Math.min(w.tempC[i], topC)) / topC;
                if (i == 0 || w.minutes[i] - w.minutes[i - 1] > WarmUp.GAP_MINUTES) path.moveTo(x, y); else path.lineTo(x, y);
            }
            line.setColor(colours[r]); line.setStrokeWidth(widths[r]);
            canvas.drawPath(path, line);
        }
    }
}
