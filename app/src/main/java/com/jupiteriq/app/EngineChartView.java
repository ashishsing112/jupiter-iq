package com.jupiteriq.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.ZoneId;

/**
 * A ride's engine RPM (teal, scale on the left) and throttle opening (coral, 0–100 % on the right) on one time axis,
 * broken where readings stop. The Jupiter's CVT shows as RPM levelling off while speed keeps rising.
 */
public final class EngineChartView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final ZoneId zone = ZoneId.systemDefault();
    private SpeedSeries rpm, throttle;
    private long fromMs, toMs;

    public EngineChartView(Context context) {
        super(context);
        line.setStyle(Paint.Style.STROKE); line.setStrokeJoin(Paint.Join.ROUND);
        grid.setColor(RouteView.gridColour()); grid.setStrokeWidth(1);
        label.setColor(Ui.MUTED); label.setTextSize(dp(11));
    }

    public void setData(long fromMs, long toMs, SpeedSeries rpm, SpeedSeries throttle) {
        this.fromMs = fromMs; this.toMs = Math.max(toMs, fromMs + 1); this.rpm = rpm; this.throttle = throttle; invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF15191E);
        if (rpm == null || rpm.size() == 0) {
            label.setTextAlign(Paint.Align.CENTER); canvas.drawText("No engine readings for this ride", getWidth() / 2f, getHeight() / 2f, label);
            return;
        }
        float left = dp(42), right = getWidth() - dp(34), top = dp(10), bottom = getHeight() - dp(22);
        float topRpm = (float) (Math.ceil(Math.max(2000, rpm.max()) / 2000.0) * 2000);
        for (int v = 0; v <= topRpm; v += 2000) {
            float y = bottom - (bottom - top) * v / topRpm;
            canvas.drawLine(left, y, right, y, grid);
            label.setTextAlign(Paint.Align.RIGHT); canvas.drawText(v == 0 ? "0" : (v / 1000) + "k", left - dp(6), y + dp(4), label);
            label.setTextAlign(Paint.Align.LEFT); canvas.drawText(Math.round(100f * v / topRpm) + "%", right + dp(6), y + dp(4), label);
        }
        label.setTextAlign(Paint.Align.LEFT); canvas.drawText(RideHistory.clock(fromMs, zone), left, getHeight() - dp(6), label);
        label.setTextAlign(Paint.Align.RIGHT); canvas.drawText(RideHistory.clock(toMs, zone), right, getHeight() - dp(6), label);
        label.setTextAlign(Paint.Align.CENTER); canvas.drawText("RPM  ·  throttle %", (left + right) / 2, getHeight() - dp(6), label);
        plot(canvas, throttle, Ui.CORAL, dp(1.5f), left, right, top, bottom, 100f);
        plot(canvas, rpm, Ui.TEAL, dp(2), left, right, top, bottom, topRpm);
    }

    private void plot(Canvas canvas, SpeedSeries s, int colour, float width, float left, float right, float top, float bottom, float max) {
        path.reset();
        for (int i = 0; i < s.size(); i++) {
            float x = left + (right - left) * (s.timeMs[i] - fromMs) / (float) (toMs - fromMs);
            float y = bottom - (bottom - top) * Math.min(s.kmh[i], max) / max;
            if (i == 0 || s.timeMs[i] - s.timeMs[i - 1] > RouteGeometry.MAX_GAP_MS) path.moveTo(x, y); else path.lineTo(x, y);
        }
        line.setColor(colour); line.setStrokeWidth(width);
        canvas.drawPath(path, line);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
}
