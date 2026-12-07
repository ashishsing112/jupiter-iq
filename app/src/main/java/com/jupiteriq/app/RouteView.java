package com.jupiteriq.app;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Locale;

/**
 * Draws a ride's GPS route on its own, with no map tiles, so nothing about the route leaves the phone. The line is
 * coloured by GPS speed and left blank across gaps in the recording. The full-size view pans and pinch-zooms.
 */
public final class RouteView extends View {
    static final int[] BAND_COLOURS = {0xFF8FA3B8, 0xFF4FC3F7, 0xFFFFB74D, 0xFFEF5350};
    private static final int BACKGROUND = 0xFF15191E, START = 0xFF66BB6A, END = 0xFFFFFFFF, GRID = 0xFF262C33;
    private static final float MAX_ZOOM = 40f;

    private final boolean interactive;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaler;
    private final GestureDetector gestures;
    private RouteGeometry route;
    private float zoom = 1f, panX, panY, insetDp = -1;
    private float[] px = new float[0], py = new float[0];

    public RouteView(Context context, boolean interactive) {
        super(context);
        this.interactive = interactive;
        line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        label.setColor(0xFFB8C2CC); label.setTextSize(dp(12));
        scaler = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) { zoomAround(d.getScaleFactor(), d.getFocusX(), d.getFocusY()); return true; }
        });
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                if (zoom <= 1f) return false;
                panX -= dx; panY -= dy; invalidate(); return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (zoom > 1f) { zoom = 1f; panX = panY = 0; invalidate(); } else zoomAround(3f, e.getX(), e.getY());
                return true;
            }
        });
    }

    /** Space kept clear around the route, for a view drawn inside rounded corners. */
    public void setInset(float dp) { insetDp = dp; invalidate(); }

    public void setRoute(RouteGeometry route) {
        this.route = route; zoom = 1f; panX = panY = 0;
        int n = route == null ? 0 : route.size();
        if (px.length < n) { px = new float[n]; py = new float[n]; }
        invalidate();
    }

    private void zoomAround(float factor, float fx, float fy) {
        float next = Math.max(1f, Math.min(MAX_ZOOM, zoom * factor)), f = next / zoom;
        // Keep the point under the fingers still while the scale changes.
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        panX = (fx - cx) - f * (fx - cx - panX); panY = (fy - cy) - f * (fy - cy - panY);
        zoom = next;
        if (zoom == 1f) panX = panY = 0;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(BACKGROUND);
        if (route == null || route.size() == 0) {
            if (interactive) { label.setTextAlign(Paint.Align.CENTER); canvas.drawText("No GPS route was recorded for this ride", getWidth() / 2f, getHeight() / 2f, label); }
            return;
        }
        float pad = insetDp >= 0 ? dp(insetDp) : interactive ? dp(28) : dp(6);
        double spanX = Math.max(route.maxX - route.minX, 0.01), spanY = Math.max(route.maxY - route.minY, 0.01);
        float scale = (float) Math.min((getWidth() - 2 * pad) / spanX, (getHeight() - 2 * pad) / spanY) * zoom;
        float cx = getWidth() / 2f + panX, cy = getHeight() / 2f + panY;
        double midX = (route.minX + route.maxX) / 2, midY = (route.minY + route.maxY) / 2;
        int n = route.size();
        for (int i = 0; i < n; i++) { px[i] = cx + (float) ((route.x[i] - midX) * scale); py[i] = cy - (float) ((route.y[i] - midY) * scale); }

        line.setStrokeWidth(interactive ? dp(4) : dp(2));
        for (int i = 1; i < n; i++) {
            if (!route.joined(i)) continue;
            line.setColor(BAND_COLOURS[RouteGeometry.speedBand(route.speedKmh[i])]);
            canvas.drawLine(px[i - 1], py[i - 1], px[i], py[i], line);
        }
        fill.setColor(BAND_COLOURS[0]);
        for (int[] s : route.segments()) if (s[0] == s[1]) canvas.drawCircle(px[s[0]], py[s[0]], line.getStrokeWidth() / 2, fill);

        float r = interactive ? dp(7) : dp(3);
        fill.setColor(BACKGROUND); canvas.drawCircle(px[0], py[0], r + dp(2), fill); canvas.drawCircle(px[n - 1], py[n - 1], r + dp(2), fill);
        fill.setColor(START); canvas.drawCircle(px[0], py[0], r, fill);
        fill.setColor(END); canvas.drawCircle(px[n - 1], py[n - 1], r, fill);
        if (interactive) drawScaleBar(canvas, scale);
    }

    private void drawScaleBar(Canvas canvas, float pxPerKm) {
        double km = RouteGeometry.scaleBarKm(getWidth() * 0.3 / pxPerKm);
        float len = (float) (km * pxPerKm), x = dp(14), y = getHeight() - dp(14);
        line.setColor(0xFFB8C2CC); line.setStrokeWidth(dp(2));
        canvas.drawLine(x, y, x + len, y, line);
        canvas.drawLine(x, y - dp(5), x, y, line); canvas.drawLine(x + len, y - dp(5), x + len, y, line);
        label.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(km < 1 ? Math.round(km * 1000) + " m" : String.format(Locale.ROOT, "%.0f km", km), x, y - dp(8), label);
        if (zoom == 1f) return;
        label.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("double-tap to reset", getWidth() - dp(14), y, label);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!interactive) return super.onTouchEvent(e);
        // At full view a one-finger drag scrolls the page; zoomed in or with two fingers it moves the map.
        if (e.getPointerCount() > 1 || zoom > 1f) getParent().requestDisallowInterceptTouchEvent(true);
        scaler.onTouchEvent(e);
        gestures.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    static int gridColour() { return GRID; }
}
