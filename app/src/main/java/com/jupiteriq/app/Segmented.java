package com.jupiteriq.app;

import android.animation.*;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.function.IntConsumer;

/**
 * A row of tabs on a rounded track, with one pill behind the selected tab. When the selection moves, the pill slides
 * from the old tab to the new one, left or right as the rider moved, and the tabs trade colours as it passes.
 * Words only for Home's Today / Week / Month and Stats' periods; for the main tab bar, icons, with the selected tab
 * wider and showing its word too, so the bar stays clean but always says where you are. A new screen starts the pill
 * on the tab it came from.
 */
@android.annotation.SuppressLint("ViewConstructor") // built in code only, never from a layout file
final class Segmented extends FrameLayout {
    static final long SLIDE_MS = 260;
    /** How much wider the selected tab is than the others when it carries its word beside its icon. */
    private static final float SELECTED_WEIGHT = 2.2f;
    private final View pill = new View(getContext());
    private final View[] tabs;
    private final TextView[] words;
    private final ImageView[] icons;
    private final int active;
    private int from = -1;

    Segmented(Context c, String[] names, int active, int trackColour, float tabHeightDp, IntConsumer onSelect) {
        this(c, names, null, active, trackColour, tabHeightDp, onSelect);
    }

    /** With {@code iconRes}, each tab is an icon, and the selected one is wider and shows its name beside its icon. */
    Segmented(Context c, String[] names, int[] iconRes, int active, int trackColour, float tabHeightDp, IntConsumer onSelect) {
        super(c);
        this.active = active;
        setBackground(Ui.rounded(c, trackColour, 999));
        int pad = Ui.dp(c, 6); setPadding(pad, pad, pad, pad);
        pill.setBackground(Ui.rounded(c, Ui.INK, 999));
        addView(pill, new LayoutParams(0, Ui.dp(c, tabHeightDp)));
        LinearLayout row = Ui.row(c);
        tabs = new View[names.length]; words = new TextView[names.length]; icons = new ImageView[names.length];
        for (int i = 0; i < names.length; i++) {
            boolean selected = i == active;
            TextView word = Ui.label(c, names[i], 14, selected ? Ui.BG : Ui.MUTED); word.setGravity(Gravity.CENTER);
            if (selected) word.setTypeface(Ui.NUMBERS);
            words[i] = word;
            View tab = word;
            float weight = 1;
            if (iconRes != null) {
                LinearLayout box = Ui.row(c); box.setGravity(Gravity.CENTER);
                ImageView icon = new ImageView(c); icon.setImageResource(iconRes[i]);
                icon.setImageTintList(ColorStateList.valueOf(selected ? Ui.BG : Ui.MUTED));
                box.addView(icon, new LinearLayout.LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24)));
                icons[i] = icon;
                if (selected) { word.setPadding(Ui.dp(c, 6), 0, 0, 0); word.setSingleLine(true); box.addView(word); weight = SELECTED_WEIGHT; }
                box.setContentDescription(names[i]);
                tab = box;
            }
            final int index = i;
            if (!selected) tab.setOnClickListener(v -> onSelect.accept(index));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, tabHeightDp), weight); if (i > 0) p.leftMargin = Ui.dp(c, 4);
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
        View target = tabs[active];
        if (target.getWidth() == 0) return;
        if (from < 0) { setPillWidth(target.getWidth()); pill.setTranslationX(target.getLeft()); return; }
        View start = tabs[from];
        from = -1;
        int startIndex = indexOf(start);
        setPillWidth(start.getWidth()); pill.setTranslationX(start.getLeft());
        // The tabs change colour as the pill passes, so the selected one is always dark on light.
        colour(active, Ui.MUTED); colour(startIndex, Ui.BG);
        ObjectAnimator slide = ObjectAnimator.ofFloat(pill, View.TRANSLATION_X, start.getLeft(), target.getLeft());
        ValueAnimator grow = ValueAnimator.ofInt(start.getWidth(), target.getWidth());
        grow.addUpdateListener(a -> setPillWidth((int) a.getAnimatedValue()));
        ValueAnimator in = ValueAnimator.ofObject(new ArgbEvaluator(), Ui.MUTED, Ui.BG), out = ValueAnimator.ofObject(new ArgbEvaluator(), Ui.BG, Ui.MUTED);
        in.addUpdateListener(a -> colour(active, (int) a.getAnimatedValue()));
        out.addUpdateListener(a -> colour(startIndex, (int) a.getAnimatedValue()));
        AnimatorSet set = new AnimatorSet(); set.playTogether(slide, grow, in, out);
        set.setDuration(SLIDE_MS); set.setInterpolator(new DecelerateInterpolator(1.6f)); set.start();
    }

    private int indexOf(View tab) { for (int i = 0; i < tabs.length; i++) if (tabs[i] == tab) return i; return -1; }

    private void setPillWidth(int width) {
        if (pill.getLayoutParams().width != width) { pill.getLayoutParams().width = width; pill.requestLayout(); }
    }

    private void colour(int tab, int colour) {
        words[tab].setTextColor(colour);
        if (icons[tab] != null) icons[tab].setImageTintList(ColorStateList.valueOf(colour));
    }
}
