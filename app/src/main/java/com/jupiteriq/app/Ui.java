package com.jupiteriq.app;

import android.content.Context;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;

/** Small view helpers shared by the app's screens. */
final class Ui {
    static final int SECONDARY = 0xFF8C95A6;
    // The Mix look (7 Dec 2026 redesign): dark ground, and each accent has one job. Teal is live and riding, coral is
    // streaks and achievements, lime is milestones and money, amber is problems.
    static final int BG = 0xFF0D1017, CARD = 0xFF161B24, CARD_HI = 0xFF1D2430, BAR = 0xFF2A3240, INK = 0xFFF2F4F8, MUTED = 0xFF8C95A6,
            TEAL = 0xFF2EE6C5, ON_TEAL = 0xFF06231E, CORAL = 0xFFFF6B4A, ON_CORAL = 0xFF1A0F0B, LIME = 0xFFC6F24E, ON_LIME = 0xFF10140A,
            AMBER = 0xFFFFB547;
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
     * The frame every main screen shares: the page scrolls above, and for the four tab screens the tab bar stays at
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

    /**
     * Home, History, Navigate, More. Home is the bottom of the back stack, so moving between the other three replaces
     * the screen instead of piling them up.
     */
    static View navBar(android.app.Activity a, int active) {
        LinearLayout bar = box(row(a), CARD, 999, 6);
        String[] names = {"Home", "History", "Navigate", "More"};
        Class<?>[] targets = {MainActivity.class, HistoryActivity.class, NavigateActivity.class, MoreActivity.class};
        for (int i = 0; i < names.length; i++) {
            TextView tab = label(a, names[i], 14, i == active ? BG : MUTED); tab.setGravity(Gravity.CENTER);
            if (i == active) { tab.setTypeface(NUMBERS); tab.setBackground(rounded(a, INK, 999)); }
            final int index = i; final Class<?> target = targets[i];
            if (i != active) tab.setOnClickListener(v -> {
                if (index == 0) a.startActivity(new android.content.Intent(a, target).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP));
                else a.startActivity(new android.content.Intent(a, target));
                if (!(a instanceof MainActivity)) a.finish();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(a, 48), 1); if (i > 0) p.leftMargin = dp(a, 4);
            bar.addView(tab, p);
        }
        return bar;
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
