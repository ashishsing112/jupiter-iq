package com.jupiteriq.app;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;

/**
 * OpenStreetMap's standard tiles under the ride maps, fetched once and kept on the phone. Only the tiles a map shows are
 * requested, never a whole area ahead of time, with the app named in each request and every tile cached for at least
 * a week, as OpenStreetMap's tile policy asks. The tile server sees which map area is in view, nothing about the rides.
 * The maps switch in More turns it off.
 */
final class MapTiles {
    static final String PREF_MAPS = "osm_maps_enabled";
    static final String ATTRIBUTION = "© OpenStreetMap contributors";
    static final int MIN_ZOOM = 3, MAX_ZOOM = 19, TILE_PX = 256;
    private static final long CACHE_MS = 30L * 86_400_000L;
    private static MapTiles shared;

    private final File dir;
    private final String userAgent;
    private final LruCache<String, Bitmap> memory = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap b) { return b.getByteCount(); }
    };
    private final Set<String> pending = Collections.synchronizedSet(new HashSet<>());
    private final ExecutorService fetcher = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    private MapTiles(Context c) {
        dir = new File(c.getCacheDir(), "osm-tiles");
        userAgent = "JupiterIQ/" + Ui.version(c) + " (personal scooter ride log; Android)";
    }

    static synchronized MapTiles get(Context c) { if (shared == null) shared = new MapTiles(c.getApplicationContext()); return shared; }

    static boolean enabled(Context c) { return c.getSharedPreferences("jupiter", Context.MODE_PRIVATE).getBoolean(PREF_MAPS, true); }

    /** The tile if it is at hand; otherwise null, and it is fetched in the background and {@code ready} runs when it arrives. */
    Bitmap tile(int z, int x, int y, Runnable ready) {
        String key = z + "/" + x + "/" + y;
        Bitmap b = memory.get(key);
        if (b != null || !pending.add(key)) return b;
        fetcher.execute(() -> {
            Bitmap loaded = load(z, x, y);
            pending.remove(key);
            if (loaded != null) { memory.put(key, loaded); main.post(ready); }
        });
        return null;
    }

    private Bitmap load(int z, int x, int y) {
        File f = new File(dir, z + "/" + x + "/" + y + ".png");
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < CACHE_MS) {
            Bitmap b = BitmapFactory.decodeFile(f.getPath());
            if (b != null) return b;
        }
        HttpURLConnection http = null;
        try {
            http = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png").openConnection();
            http.setRequestProperty("User-Agent", userAgent);
            http.setConnectTimeout(10_000); http.setReadTimeout(15_000);
            if (http.getResponseCode() != 200) return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
            byte[] png;
            try (InputStream in = http.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16 * 1024]; for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n); png = out.toByteArray();
            }
            File parent = f.getParentFile();
            if (parent != null && (parent.isDirectory() || parent.mkdirs())) try (FileOutputStream out = new FileOutputStream(f)) { out.write(png); }
            return BitmapFactory.decodeByteArray(png, 0, png.length);
        } catch (IOException e) {
            // Offline: an old cached copy is better than a blank map.
            return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
        } finally { if (http != null) http.disconnect(); }
    }

    // ---- Web Mercator tile maths (pure, tested)

    static double tileX(double lon, int z) { return (lon + 180.0) / 360.0 * (1 << z); }

    static double tileY(double lat, int z) {
        double r = Math.toRadians(lat);
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << z);
    }

    static double lon(double tileX, int z) { return tileX / (1 << z) * 360.0 - 180.0; }

    static double lat(double tileY, int z) { return Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * tileY / (1 << z))))); }

    /**
     * The zoom whose tiles, drawn at {@code tilePxPerScreenPx} screen pixels per tile pixel, best match a map showing
     * {@code screenPxPerKm} at latitude {@code lat}.
     */
    static int zoomFor(double screenPxPerKm, double lat, double screenPxPerTilePx) {
        double metresPerTilePxAtZ0 = 156_543.034 * Math.cos(Math.toRadians(lat));
        double metresPerScreenPx = 1000.0 / screenPxPerKm;
        double z = Math.log(metresPerTilePxAtZ0 / (metresPerScreenPx * screenPxPerTilePx)) / Math.log(2);
        return (int) Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, Math.round(z)));
    }

    /**
     * Turns the light standard tiles dark to sit in the app: inverted, hue turned back round so water stays blue and
     * parks green, then dimmed.
     */
    static ColorMatrixColorFilter darkFilter() {
        ColorMatrix invert = new ColorMatrix(new float[]{-1, 0, 0, 0, 255, 0, -1, 0, 0, 255, 0, 0, -1, 0, 255, 0, 0, 0, 1, 0});
        float k = 0.78f;
        ColorMatrix dim = new ColorMatrix(new float[]{k, 0, 0, 0, 0, 0, k, 0, 0, 0, 0, 0, k, 0, 0, 0, 0, 0, 1, 0});
        invert.postConcat(hueRotation()); invert.postConcat(dim);
        return new ColorMatrixColorFilter(invert);
    }

    /** A 180° hue rotation in luminance-preserving form. */
    private static ColorMatrix hueRotation() {
        double cos = -1, sin = 0, lr = 0.213, lg = 0.715, lb = 0.072;
        return new ColorMatrix(new float[]{
                (float) (lr + cos * (1 - lr) + sin * -lr), (float) (lg + cos * -lg + sin * -lg), (float) (lb + cos * -lb + sin * (1 - lb)), 0, 0,
                (float) (lr + cos * -lr + sin * 0.143), (float) (lg + cos * (1 - lg) + sin * 0.140), (float) (lb + cos * -lb + sin * -0.283), 0, 0,
                (float) (lr + cos * -lr + sin * -(1 - lr)), (float) (lg + cos * -lg + sin * lg), (float) (lb + cos * (1 - lb) + sin * lb), 0, 0,
                0, 0, 0, 1, 0});
    }
}
