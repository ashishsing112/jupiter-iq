package com.jupiteriq.app;

import android.animation.*;
import android.content.Context;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.function.IntConsumer;

/**
 * A row of tabs on a rounded track, with one pill behind the selected tab. When the selection moves, the pill slides
 * from the old tab to the new one, left or right as the rider moved, and the two labels trade colours as it passes.
 * Used for the app's main tab bar, where a new screen starts the pill on the tab it came from, and for Home's
 * Today / Week / Month.
 */
@android.annotation.SuppressLint("ViewConstructor") // built in code only, never from a layout file
final class Segmented extends FrameLayout {
    static final long SLIDE_MS = 260;
    private final View pill = new View(getContext());
    private final TextView[] tabs;
    private final int active;
    private int from = -1;

    Segmented(Context c, String[] names, int active, int trackColour, float tabHeightDp, IntConsumer onSelect) {
        super(c);
        this.active = active;
        setBackground(Ui.rounded(c, trackColour, 999));
        int pad = Ui.dp(c, 6); setPadding(pad, pad, pad, pad);
        pill.setBackground(Ui.rounded(c, Ui.INK, 999));
        addView(pill, new LayoutParams(0, Ui.dp(c, tabHeightDp)));
        LinearLayout row = Ui.row(c);
        tabs = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            TextView tab = Ui.label(c, names[i], 14, i == active ? Ui.BG : Ui.MUTED); tab.setGravity(Gravity.CENTER);
            if (i == active) tab.setTypeface(Ui.NUMBERS);
            final int index = i;
            if (i != active) tab.setOnClickListener(v -> onSelect.accept(index));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, tabHeightDp), 1); if (i > 0) p.leftMargin = Ui.dp(c, 4);
            row.addView(tab, p);
            tabs[i] = tab;
        }
        addView(row, new LayoutParams(-1, -2));
    }

    /** Starts the pill on tab {@code from} and slides it to the selected tab once laid out; -1 or the same tab, no slide. */
    Segmented slideFrom(int from) {
        this.from = from >= 0 && from < tabs.length && from != active ? from : -1;
        if (isLaidOut()) place();
        return this;
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed) post(this::place);
    }

    private void place() {
        TextView target = tabs[active];
        if (target.getWidth() == 0) return;
        if (pill.getLayoutParams().width != target.getWidth()) { pill.getLayoutParams().width = target.getWidth(); pill.requestLayout(); }
        if (from < 0) { pill.setTranslationX(target.getLeft()); return; }
        TextView start = tabs[from];
        from = -1;
        pill.setTranslationX(start.getLeft());
        // The labels change colour as the pill passes, so the selected word is always dark on light.
        tabs[active].setTextColor(Ui.MUTED); start.setTextColor(Ui.BG);
        ObjectAnimator slide = ObjectAnimator.ofFloat(pill, View.TRANSLATION_X, start.getLeft(), target.getLeft());
        ValueAnimator in = ValueAnimator.ofObject(new ArgbEvaluator(), Ui.MUTED, Ui.BG), out = ValueAnimator.ofObject(new ArgbEvaluator(), Ui.BG, Ui.MUTED);
        in.addUpdateListener(a -> target.setTextColor((int) a.getAnimatedValue()));
        out.addUpdateListener(a -> start.setTextColor((int) a.getAnimatedValue()));
        AnimatorSet set = new AnimatorSet(); set.playTogether(slide, in, out);
        set.setDuration(SLIDE_MS); set.setInterpolator(new DecelerateInterpolator(1.6f)); set.start();
    }
}
