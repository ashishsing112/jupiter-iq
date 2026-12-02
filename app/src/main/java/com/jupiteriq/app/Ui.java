package com.jupiteriq.app;

import android.content.Context;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;

/** Small view helpers shared by the history screens. */
final class Ui {
    static final int SECONDARY = 0xFF9AA5B1;

    private Ui() {}

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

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
        box.addView(text(c, caption, 11, SECONDARY)); box.addView(text(c, value, 17, 0));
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
