package com.jupiteriq.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.ZoneId;

/** Speed through a ride: the scooter's speedometer and GPS on one time axis, broken where readings stop. */
public final class SpeedChartView extends View {
    static int scooterColour() { return Ui.dark ? 0xFF4FC3F7 : 0xFF0288D1; }
    static int gpsColour() { return Ui.dark ? 0xFF7A8794 : 0xFFA3ABB8; }
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), grid = new Paint(), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private SpeedSeries scooter, gps;
    private long fromMs, toMs;
    private final ZoneId zone = ZoneId.systemDefault();
    private final Path path = new Path();

    public SpeedChartView(Context context) {
        super(context);
        line.setStyle(Paint.Style.STROKE); line.setStrokeJoin(Paint.Join.ROUND);
        grid.setColor(RouteView.gridColour()); grid.setStrokeWidth(1);
        label.setColor(Ui.MUTED); label.setTextSize(dp(11));
    }

    public void setData(long fromMs, long toMs, SpeedSeries scooter, SpeedSeries gps) {
        this.fromMs = fromMs; this.toMs = Math.max(toMs, fromMs + 1); this.scooter = scooter; this.gps = gps; invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (scooter == null || gps == null) return;
        float left = dp(34), right = getWidth() - dp(10), top = dp(10), bottom = getHeight() - dp(22);
        float top20 = (float) (Math.ceil(Math.max(20, Math.max(scooter.max(), gps.max())) / 20.0) * 20);
        label.setTextAlign(Paint.Align.RIGHT);
        for (int v = 0; v <= top20; v += 20) {
            float y = bottom - (bottom - top) * v / top20;
            canvas.drawLine(left, y, right, y, grid);
            canvas.drawText(Integer.toString(v), left - dp(6), y + dp(4), label);
        }
        label.setTextAlign(Paint.Align.LEFT); canvas.drawText(RideHistory.clock(fromMs, zone), left, getHeight() - dp(6), label);
        label.setTextAlign(Paint.Align.RIGHT); canvas.drawText(RideHistory.clock(toMs, zone), right, getHeight() - dp(6), label);
        label.setTextAlign(Paint.Align.CENTER); canvas.drawText("km/h", (left + right) / 2, getHeight() - dp(6), label);
        plot(canvas, gps, gpsColour(), dp(1.5f), left, right, top, bottom, top20);
        plot(canvas, scooter, scooterColour(), dp(2), left, right, top, bottom, top20);
    }

    private void plot(Canvas canvas, SpeedSeries s, int colour, float width, float left, float right, float top, float bottom, float maxKmh) {
        path.reset();
        for (int i = 0; i < s.size(); i++) {
            float x = left + (right - left) * (s.timeMs[i] - fromMs) / (float) (toMs - fromMs);
            float y = bottom - (bottom - top) * Math.min(s.kmh[i], maxKmh) / maxKmh;
            if (i == 0 || s.timeMs[i] - s.timeMs[i - 1] > RouteGeometry.MAX_GAP_MS) path.moveTo(x, y); else path.lineTo(x, y);
        }
        line.setColor(colour); line.setStrokeWidth(width);
        canvas.drawPath(path, line);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
}
