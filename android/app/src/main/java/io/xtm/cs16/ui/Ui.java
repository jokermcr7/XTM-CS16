package io.xtm.cs16.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** Dark widgets built in code so the app needs no layout resources or support libraries. */
public final class Ui {
    public static final int BG = 0xFF05070B, SURFACE = 0xFF0D121A, SURFACE2 = 0xFF111A24,
            ORANGE = 0xFFFF8738, BLUE = 0xFF55DFFF, TEXT = 0xFFE8EEF6, MUTED = 0xFF8493A6;

    public interface FloatChange { void set(float value); }

    public static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    public static GradientDrawable shape(Context c, int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, 10));
        if (stroke != 0) g.setStroke(dp(c, 1), stroke);
        return g;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static ScrollView scroll(View child) {
        ScrollView s = new ScrollView(child.getContext());
        s.addView(child);
        return s;
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        return t;
    }

    public static TextView title(Context c, String s) {
        TextView t = text(c, s, 20, ORANGE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static Button button(Context c, String label, boolean primary, Runnable action) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(primary ? BG : TEXT);
        b.setBackground(shape(c, primary ? ORANGE : SURFACE2, primary ? 0 : 0x5055DFFF));
        b.setMinHeight(dp(c, 42));
        b.setMinimumHeight(dp(c, 42));
        b.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> {
            v.setAlpha(.5f);
            v.animate().alpha(1).setDuration(180);
            action.run();
        });
        return b;
    }

    /** Adds with a small margin; width is ViewGroup.LayoutParams.MATCH_PARENT or WRAP_CONTENT. */
    public static <T extends View> T add(LinearLayout parent, T view, boolean fill) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                fill ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        int m = dp(parent.getContext(), 4);
        p.setMargins(m, m, m, m);
        parent.addView(view, p);
        return view;
    }

    public static View slider(Context c, String name, float min, float max, float step, float value, FloatChange change) {
        LinearLayout box = column(c);
        TextView label = text(c, "", 13, TEXT);
        SeekBar bar = new SeekBar(c);
        int steps = Math.max(1, Math.round((max - min) / step));
        bar.setMax(steps);
        bar.setProgress(Math.round((value - min) / step));
        label.setText(name + ": " + format(value));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                float v = min + progress * step;
                label.setText(name + ": " + format(v));
                change.set(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(label);
        box.addView(bar);
        return box;
    }

    private static String format(float v) {
        return Math.abs(v - Math.round(v)) < .001f ? Integer.toString(Math.round(v)) : String.format(java.util.Locale.US, "%.2f", v);
    }

    public static EditText input(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        return e;
    }
}
