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
 * dashed in amber. Stats overlays recent rides' first minutes; a ride's details show its whole ride.
 */
@SuppressLint("ViewConstructor") // built in code only
final class WarmUpChartView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), warm = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean filled;
    private boolean mini;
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

    /**
     * The last ten rides' first 15 minutes, oldest drawn first: grey, then coral for rides that ended before warming
     * up, then the latest in teal on top. {@code mini} leaves out the scale and labels.
     */
    static WarmUpChartView overlay(Context c, List<WarmUp> newestFirst, boolean mini) {
        List<WarmUp> shown = recent(newestFirst);
        List<WarmUp> drawn = new ArrayList<>();
        for (int i = 1; i < shown.size(); i++) if (!shown.get(i).endedCold()) drawn.add(0, shown.get(i));
        for (int i = 1; i < shown.size(); i++) if (shown.get(i).endedCold()) drawn.add(shown.get(i));
        if (!shown.isEmpty()) drawn.add(shown.get(0));
        int[] colours = new int[drawn.size()]; float[] widths = new float[drawn.size()];
        for (int i = 0; i < drawn.size(); i++) {
            boolean latest = i == drawn.size() - 1, cold = drawn.get(i).endedCold();
            colours[i] = latest ? Ui.TEAL : cold ? Ui.CORAL : 0x668C95A6;
            widths[i] = latest ? 2.5f : cold ? 2f : 1.5f;
        }
        WarmUpChartView chart = new WarmUpChartView(c, false);
        chart.mini = mini;
        chart.setData(drawn, colours, widths, 15);
        return chart;
    }

    private static List<WarmUp> recent(List<WarmUp> newestFirst) { return newestFirst.subList(0, Math.min(10, newestFirst.size())); }

    /** The full card: the overlay, a key and the summary sentence; null without a cold start to describe. */
    static LinearLayout card(Context c, List<WarmUp> newestFirst) {
        String summary = WarmUp.summary(newestFirst);
        if (summary == null) return null;
        boolean anyCold = false;
        for (WarmUp w : recent(newestFirst)) anyCold |= w.endedCold();
        LinearLayout card = Ui.box(Ui.column(c), Ui.CARD, 24, 16);
        card.addView(Ui.label(c, "Engine warm-up", 13, Ui.MUTED));
        card.addView(overlay(c, newestFirst, false), new LinearLayout.LayoutParams(-1, Ui.dp(c, 170)));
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
        float left = Ui.dp(getContext(), mini ? 2 : 34), right = getWidth() - Ui.dp(getContext(), mini ? 2 : 8),
                top = Ui.dp(getContext(), mini ? 4 : 10), bottom = getHeight() - Ui.dp(getContext(), mini ? 4 : 22);
        label.setTextAlign(Paint.Align.RIGHT);
        for (int v = 0; v <= topC && !mini; v += 40) {
            float y = bottom - (bottom - top) * v / topC;
            if (v != WarmUp.WARM_C) canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(v + "°", left - Ui.dp(getContext(), 6), y + Ui.dp(getContext(), 4), label);
        }
        float warmY = bottom - (bottom - top) * WarmUp.WARM_C / topC;
        canvas.drawLine(left, warmY, right, warmY, warm);
        if (!mini) drawAxis(canvas, left, right);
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

    private void drawAxis(Canvas canvas, float left, float right) {
        label.setTextAlign(Paint.Align.LEFT); canvas.drawText("0", left, getHeight() - Ui.dp(getContext(), 6), label);
        label.setTextAlign(Paint.Align.CENTER); canvas.drawText("minutes since switched on", (left + right) / 2, getHeight() - Ui.dp(getContext(), 6), label);
        label.setTextAlign(Paint.Align.RIGHT); canvas.drawText(Math.round(maxMinutes) + " min", right, getHeight() - Ui.dp(getContext(), 6), label);
    }
}
