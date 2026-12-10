package com.jupiteriq.app;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Locale;

/**
 * Draws a ride's GPS route, coloured by GPS speed and left blank across gaps in the recording, optionally over darkened
 * OpenStreetMap tiles (only tiles for the area in view are requested; the route itself never leaves the phone). The
 * full-size view pans and pinch-zooms.
 */
public final class RouteView extends View {
    private static final int START = 0xFF66BB6A;
    /** Fixed when the view is built; a theme change rebuilds the screen. */
    private final int[] bands = bandColours();

    /** Route colours by speed band, darker in the light theme so they read on a light map. */
    static int[] bandColours() {
        return Ui.dark ? new int[]{0xFF8FA3B8, 0xFF4FC3F7, 0xFFFFB74D, 0xFFEF5350} : new int[]{0xFF7A8899, 0xFF0288D1, 0xFFEF6C00, 0xFFD32F2F};
    }

    private static int background() { return Ui.dark ? 0xFF15191E : 0xFFE8EBF0; }
    private static int end() { return Ui.dark ? 0xFFFFFFFF : Ui.INK; }
    private static int scaleColour() { return Ui.dark ? 0xFFB8C2CC : Ui.MUTED; }
    private static final float MAX_ZOOM = 40f;

    private final boolean interactive;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaler;
    private final GestureDetector gestures;
    private RouteGeometry route;
    private float zoom = 1f, panX, panY, insetDp = -1;
    // OpenStreetMap under the route, when the maps switch is on; thumbnails never ask for tiles.
    private boolean map;
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF tileRect = new RectF();
    private float[] px = new float[0], py = new float[0];

    public RouteView(Context context, boolean interactive) {
        super(context);
        this.interactive = interactive;
        line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        label.setColor(scaleColour()); label.setTextSize(dp(12));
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

    /** Lays OpenStreetMap under the route. */
    public void setMap(boolean on) { map = on; tilePaint.setColorFilter(on && Ui.dark ? MapTiles.darkFilter() : null); invalidate(); }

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
        canvas.drawColor(background());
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
        if (map) drawTiles(canvas, scale, cx, cy, midX, midY);

        line.setStrokeWidth(interactive ? dp(4) : dp(2));
        for (int i = 1; i < n; i++) {
            if (!route.joined(i)) continue;
            line.setColor(bands[RouteGeometry.speedBand(route.speedKmh[i])]);
            canvas.drawLine(px[i - 1], py[i - 1], px[i], py[i], line);
        }
        fill.setColor(bands[0]);
        for (int[] s : route.segments()) if (s[0] == s[1]) canvas.drawCircle(px[s[0]], py[s[0]], line.getStrokeWidth() / 2, fill);

        float r = interactive ? dp(7) : dp(3);
        fill.setColor(background()); canvas.drawCircle(px[0], py[0], r + dp(2), fill); canvas.drawCircle(px[n - 1], py[n - 1], r + dp(2), fill);
        fill.setColor(START); canvas.drawCircle(px[0], py[0], r, fill);
        fill.setColor(end()); canvas.drawCircle(px[n - 1], py[n - 1], r, fill);
        if (interactive) drawScaleBar(canvas, scale);
    }

    /** The tiles covering the view, each placed by its corners in the route's own km grid. */
    private void drawTiles(Canvas canvas, float scale, float cx, float cy, double midX, double midY) {
        MapTiles tiles = MapTiles.get(getContext());
        int z = MapTiles.zoomFor(scale, route.lat0, getResources().getDisplayMetrics().density);
        double westKm = midX - cx / scale, eastKm = midX + (getWidth() - cx) / scale;
        double northKm = midY + cy / scale, southKm = midY - (getHeight() - cy) / scale;
        int last = (1 << z) - 1;
        int x0 = Math.max(0, (int) Math.floor(MapTiles.tileX(route.lon(westKm), z))), x1 = Math.min(last, (int) Math.floor(MapTiles.tileX(route.lon(eastKm), z)));
        int y0 = Math.max(0, (int) Math.floor(MapTiles.tileY(route.lat(northKm), z))), y1 = Math.min(last, (int) Math.floor(MapTiles.tileY(route.lat(southKm), z)));
        if ((x1 - x0 + 1) * (y1 - y0 + 1) > 64) return; // never a flood of requests
        for (int tx = x0; tx <= x1; tx++) for (int ty = y0; ty <= y1; ty++) {
            Bitmap b = tiles.tile(z, tx, ty, this::invalidate);
            if (b == null) continue;
            double w = route.xKm(MapTiles.lon(tx, z)), e = route.xKm(MapTiles.lon(tx + 1, z));
            double north = route.yKm(MapTiles.lat(ty, z)), south = route.yKm(MapTiles.lat(ty + 1, z));
            tileRect.set(cx + (float) ((w - midX) * scale), cy - (float) ((north - midY) * scale), cx + (float) ((e - midX) * scale), cy - (float) ((south - midY) * scale));
            canvas.drawBitmap(b, null, tileRect, tilePaint);
        }
        label.setTextAlign(Paint.Align.RIGHT);
        float textSize = label.getTextSize(); label.setTextSize(dp(10));
        canvas.drawText(MapTiles.ATTRIBUTION, getWidth() - dp(10), dp(16), label);
        label.setTextSize(textSize);
    }

    private void drawScaleBar(Canvas canvas, float pxPerKm) {
        double km = RouteGeometry.scaleBarKm(getWidth() * 0.3 / pxPerKm);
        float len = (float) (km * pxPerKm), x = dp(14), y = getHeight() - dp(14);
        line.setColor(scaleColour()); line.setStrokeWidth(dp(2));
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

    static int gridColour() { return Ui.GRID; }
}
