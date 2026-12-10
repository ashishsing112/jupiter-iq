package com.jupiteriq.app;

import android.content.Context;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;

/** Small view helpers shared by the app's screens. */
final class Ui {
    // The Mix look (7 Dec 2026 redesign), in dark and light. Each accent has one job: teal is live and riding, coral is
    // streaks and achievements, lime is milestones and money, amber is problems. Light mode darkens the accents so they
    // read on white, and fills (lime card, coral strip, teal band) carry white text instead of near-black.
    static int BG, CARD, CARD_HI, BAR, INK, MUTED, SECONDARY, TEAL, ON_TEAL, CORAL, ON_CORAL, LIME, ON_LIME, AMBER,
            /** Warning cards, and chart grid lines. */
            WARN_BG, WARN_INK, GRID;
    /** True while the dark palette is in use. */
    static boolean dark;
    static final String PREF_THEME = "theme_mode";
    static final int THEME_SYSTEM = 0, THEME_LIGHT = 1, THEME_DARK = 2;
    static final String[] THEME_NAMES = {"System", "Light", "Dark"};

    static { palette(true); }

    /** The rider's choice in Settings: system, light or dark. */
    static int themeChoice(Context c) { return c.getSharedPreferences("jupiter", Context.MODE_PRIVATE).getInt(PREF_THEME, THEME_SYSTEM); }

    /** Whether screens should be dark now: the rider's choice, or the phone's setting when it is System. */
    static boolean wantsDark(Context c) {
        int choice = themeChoice(c);
        if (choice != THEME_SYSTEM) return choice == THEME_DARK;
        return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** Picks the palette every screen is about to be built with. */
    static void applyTheme(Context c) { palette(wantsDark(c)); }

    private static void palette(boolean useDark) {
        dark = useDark;
        if (useDark) {
            BG = 0xFF0D1017; CARD = 0xFF161B24; CARD_HI = 0xFF1D2430; BAR = 0xFF2A3240; INK = 0xFFF2F4F8; MUTED = 0xFF8C95A6;
            TEAL = 0xFF2EE6C5; ON_TEAL = 0xFF06231E; CORAL = 0xFFFF6B4A; ON_CORAL = 0xFF1A0F0B; LIME = 0xFFC6F24E; ON_LIME = 0xFF10140A;
            AMBER = 0xFFFFB547; WARN_BG = 0xFF2A1F0E; WARN_INK = 0xFFFFD9A0; GRID = 0xFF262C33;
        } else {
            BG = 0xFFF3F4F7; CARD = 0xFFFFFFFF; CARD_HI = 0xFFECEEF2; BAR = 0xFFDCE0E7; INK = 0xFF12161F; MUTED = 0xFF5F6878;
            TEAL = 0xFF00876F; ON_TEAL = 0xFFFFFFFF; CORAL = 0xFFE0482B; ON_CORAL = 0xFFFFFFFF; LIME = 0xFF548300; ON_LIME = 0xFFFFFFFF;
            AMBER = 0xFFA85F00; WARN_BG = 0xFFFFF1DC; WARN_INK = 0xFF6B3E00; GRID = 0xFFE3E6EB;
        }
        SECONDARY = MUTED;
    }

    /** {@code colour} at {@code alpha} (0–255). */
    static int alpha(int colour, int alpha) { return (colour & 0x00FFFFFF) | (alpha << 24); }

    static final android.graphics.Typeface NUMBERS = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL),
            LABELS = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL);

    private Ui() {}

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    /** The installed version name from build.gradle, such as "0.13.0-dashboard", so no other file repeats it. */
    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "unknown"; }
    }

    /** A rounded card behind a group of views. */
    static void card(View v) {
        v.setBackground(rounded(v.getContext(), CARD, 22));
        int pad = dp(v.getContext(), 16); v.setPadding(pad, dp(v.getContext(), 12), pad, dp(v.getContext(), 12));
    }

    /** A screen's heading: big and heavy, in sentence case. */
    static TextView title(Context c, String s) { TextView t = number(c, s, 32, INK); t.setIncludeFontPadding(true); return t; }

    /**
     * The frame every main screen shares: the page scrolls above, and for the five tab screens the tab bar stays at
     * the bottom. {@code activeTab} -1 leaves the bar out.
     */
    static View screen(android.app.Activity a, View content, int activeTab) {
        LinearLayout frame = column(a); frame.setBackgroundColor(BG);
        padForSystemBars(frame, dp(a, 20));
        ScrollView scroll = new ScrollView(a); scroll.setVerticalScrollBarEnabled(false); scroll.addView(content);
        frame.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (activeTab >= 0) frame.addView(navBar(a, activeTab), below(a, 12));
        return frame;
    }

    /** The extra a tab screen is opened with: which tab the rider came from, so the highlight can slide from there. */
    static final String EXTRA_FROM_TAB = "from_tab";

    /**
     * Home, Rides, Stats, Navigate, More, as icons (a scooter for Rides), with the selected tab's word beside its icon.
     * Screens change with a cut, and the highlight slides along the bar from the tab the rider left to the one they
     * picked, in that direction. Home is the bottom of the back stack, so moving between
     * the other four replaces the screen instead of piling them up.
     */
    @SuppressWarnings("deprecation")
    static Segmented navBar(android.app.Activity a, int active) {
        Class<?>[] targets = {MainActivity.class, HistoryActivity.class, StatsActivity.class, NavigateActivity.class, MoreActivity.class};
        int[] icons = {R.drawable.ic_tab_home, R.drawable.ic_tab_rides, R.drawable.ic_tab_stats, R.drawable.ic_tab_navigate, R.drawable.ic_tab_more};
        Segmented bar = new Segmented(a, new String[]{"Home", "Rides", "Stats", "Navigate", "More"}, icons, active, CARD, 48, index -> {
            android.content.Intent go = new android.content.Intent(a, targets[index]).putExtra(EXTRA_FROM_TAB, active);
            if (index == 0) go.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            a.startActivity(go);
            if (!(a instanceof MainActivity)) a.finish();
            a.overridePendingTransition(0, 0);
        });
        return bar.slideFrom(a.getIntent().getIntExtra(EXTRA_FROM_TAB, -1));
    }

    static android.graphics.drawable.GradientDrawable rounded(Context c, int colour, float radiusDp) {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(colour); bg.setCornerRadius(dp(c, radiusDp)); return bg;
    }

    /** A rounded block of colour behind a view, padded inside. */
    static <T extends View> T box(T v, int colour, float radiusDp, float padDp) {
        v.setBackground(rounded(v.getContext(), colour, radiusDp));
        int p = dp(v.getContext(), padDp); v.setPadding(p, p, p, p);
        return v;
    }

    /** Big heavy figures: speeds, distances, the streak. */
    static TextView number(Context c, CharSequence s, float sp, int colour) {
        TextView t = text(c, s, sp, colour); t.setTypeface(NUMBERS); t.setIncludeFontPadding(false); return t;
    }

    static TextView label(Context c, CharSequence s, float sp, int colour) { TextView t = text(c, s, sp, colour); t.setTypeface(LABELS); return t; }

    static LinearLayout column(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    static LinearLayout row(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); return l; }

    /** Width-sharing layout params for a row, with a gap before every cell but the first. */
    static LinearLayout.LayoutParams share(Context c, boolean first) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); if (!first) p.leftMargin = dp(c, 10); return p;
    }

    static LinearLayout.LayoutParams below(Context c, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(c, topDp); return p;
    }

    /** A caption over a figure, on its own rounded tile. */
    static LinearLayout tile(Context c, String caption, CharSequence value, int background, int valueColour, int captionColour) {
        LinearLayout t = box(column(c), background, 20, 14);
        t.addView(label(c, caption, 12, captionColour));
        TextView v = number(c, value, 22, valueColour); v.setPadding(0, dp(c, 4), 0, 0); t.addView(v);
        return t;
    }

    /**
     * Rounded bars with a label under each, one highlighted. Heights follow the square root, so one long day doesn't
     * flatten the rest.
     */
    static LinearLayout bars(Context c, double[] values, String[] labels, int highlight, int highlightColour, float heightDp) {
        return bars(c, values, labels, highlight, highlightColour, heightDp, null);
    }

    /** {@link #bars} where tapping a bar reports its index, for charts the rider can explore. */
    static LinearLayout bars(Context c, double[] values, String[] labels, int highlight, int highlightColour, float heightDp,
                             java.util.function.IntConsumer onTap) {
        LinearLayout row = row(c); row.setGravity(Gravity.BOTTOM);
        double max = 0; for (double v : values) max = Math.max(max, v);
        for (int i = 0; i < values.length; i++) {
            LinearLayout col = column(c); col.setGravity(Gravity.BOTTOM);
            View bar = new View(c);
            int h = Math.max(dp(c, 6), (int) Math.round(max <= 0 ? 0 : Math.sqrt(values[i] / max) * dp(c, heightDp)));
            bar.setBackground(rounded(c, i == highlight ? highlightColour : BAR, 8));
            col.addView(bar, new LinearLayout.LayoutParams(-1, h));
            TextView l = label(c, labels[i], 12, i == highlight ? INK : MUTED); l.setGravity(Gravity.CENTER); l.setPadding(0, dp(c, 6), 0, 0);
            col.addView(l, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); if (i > 0) p.leftMargin = dp(c, 8);
            if (onTap != null) { final int index = i; col.setOnClickListener(v -> onTap.accept(index)); }
            row.addView(col, p);
        }
        return row;
    }

    static TextView text(Context c, CharSequence s, float sp, int colour) {
        TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); if (colour != 0) t.setTextColor(colour); return t;
    }

    /** Pads a screen's root view clear of the status and navigation bars. */
    static void padForSystemBars(View root, int pad) {
        root.setPadding(pad, pad, pad, pad);
        root.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(pad + x.left, pad + x.top, pad + x.right, pad + x.bottom); return i;
        });
    }

    /** A small grey caption above a larger value. */
    static LinearLayout stat(Context c, String caption, CharSequence value) {
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(0, dp(c, 8), dp(c, 8), dp(c, 8));
        box.addView(label(c, caption, 12, MUTED)); TextView v = number(c, value, 20, INK); v.setPadding(0, dp(c, 4), 0, 0); box.addView(v);
        return box;
    }

    /**
     * A tappable card: a title, an optional line beneath, and a chevron when it opens another screen. The lists on
     * More, Settings and Advanced are made of these; {@code detail} is the caller's, so it can change later.
     */
    static LinearLayout navRow(Context c, String title, TextView detail, boolean chevron, Runnable onTap) {
        return navRow(c, title, INK, detail, chevron, onTap);
    }

    /** {@link #navRow} with the title in a colour of its own, amber for Stop and exit. */
    static LinearLayout navRow(Context c, String title, int titleColour, TextView detail, boolean chevron, Runnable onTap) {
        LinearLayout row = box(row(c), CARD, 22, 16); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(alpha(INK, 0x22)), null, rounded(c, INK, 22)));
        LinearLayout words = column(c);
        words.addView(label(c, title, 16, titleColour));
        if (detail != null) { detail.setPadding(0, dp(c, 2), 0, 0); words.addView(detail); }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (chevron) row.addView(label(c, "›", 24, MUTED));
        row.setOnClickListener(v -> onTap.run());
        return row;
    }

    /**
     * Figures side by side, each over its label, split by hairlines: Home's trip card and Stats' totals. Each column is
     * a third of the card, so without the hairlines a short first figure left a gap that looked misaligned. The first
     * figure lines up with the card's edge; the others clear their hairline.
     */
    static LinearLayout figureRow(Context c, String[] values, String[] labels, int[] colours) {
        LinearLayout row = row(c);
        for (int i = 0; i < values.length; i++) {
            if (i > 0) row.addView(hairline(c), new LinearLayout.LayoutParams(dp(c, 1), -1));
            LinearLayout col = column(c);
            if (i > 0) col.setPadding(dp(c, 14), 0, 0, 0);
            TextView v = number(c, values[i], 24, colours[i]); v.setSingleLine(true); col.addView(v);
            TextView l = label(c, labels[i], 13, MUTED); l.setPadding(0, dp(c, 4), 0, 0); col.addView(l);
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return row;
    }

    /** A one-pixel rule in the card's lighter shade, across a card or between figures. */
    static View hairline(Context c) { View v = new View(c); v.setBackgroundColor(CARD_HI); return v; }

    /** The muted line under a row's title. */
    static TextView detail(Context c, CharSequence s) { return label(c, s, 13, MUTED); }

    /** A small heading over a group of rows. */
    static TextView section(Context c, String s) {
        TextView t = label(c, s, 13, MUTED); t.setPadding(dp(c, 4), dp(c, 22), 0, dp(c, 8)); return t;
    }

    /** Lays stats out two to a row. */
    static void statGrid(LinearLayout parent, View... stats) {
        for (int i = 0; i < stats.length; i += 2) {
            LinearLayout row = new LinearLayout(parent.getContext()); row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(stats[i], new LinearLayout.LayoutParams(0, -2, 1));
            if (i + 1 < stats.length) row.addView(stats[i + 1], new LinearLayout.LayoutParams(0, -2, 1));
            else row.addView(new View(parent.getContext()), new LinearLayout.LayoutParams(0, 0, 1));
            parent.addView(row);
        }
    }

    /** "■ label" keys in their colours, for chart and map legends. */
    static CharSequence legend(int[] colours, String[] labels) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int i = 0; i < colours.length; i++) {
            if (i > 0) b.append("   ");
            int start = b.length(); b.append("■ ");
            b.setSpan(new ForegroundColorSpan(colours[i]), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.append(labels[i]);
        }
        return b;
    }
}
