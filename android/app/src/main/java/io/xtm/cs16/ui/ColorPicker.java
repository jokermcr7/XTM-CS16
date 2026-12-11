package io.xtm.cs16.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import io.xtm.cs16.core.ProfileCodec;

/** Full-spectrum ARGB picker: hue/saturation field, R G B A sliders, hex input and saved swatches. */
public final class ColorPicker {
    public interface Done { void picked(int argb); }

    private static final String[] BUILT_IN = {"#FF8738", "#55DFFF", "#FFFFFF", "#FF0000"};

    private int color;
    private final Context context;
    private LinearLayout sliders;
    private View preview;
    private EditText hex;

    private ColorPicker(Context c, int initial) {
        context = c;
        color = initial;
    }

    public static void show(Context c, String title, int initial, Done done) {
        ColorPicker p = new ColorPicker(c, initial);
        new AlertDialog.Builder(c, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setView(Ui.scroll(p.build()))
                .setPositiveButton("تأیید", (d, w) -> {
                    Integer typed = ProfileCodec.parseColor(p.hex.getText().toString());
                    done.picked(typed != null ? typed : p.color);
                })
                .setNegativeButton("لغو", null)
                .show();
    }

    private View build() {
        LinearLayout root = Ui.column(context);
        preview = new View(context);
        root.addView(preview, new LinearLayout.LayoutParams(-1, Ui.dp(context, 28)));
        root.addView(new Spectrum(context), new LinearLayout.LayoutParams(-1, Ui.dp(context, 120)));
        hex = Ui.input(context, "#AARRGGBB", "");
        root.addView(hex);
        Ui.add(root, Ui.button(context, "اعمال HEX", false, () -> {
            Integer v = ProfileCodec.parseColor(hex.getText().toString());
            if (v != null) set(v);
        }), false);
        sliders = Ui.column(context);
        root.addView(sliders);
        SharedPreferences prefs = context.getSharedPreferences("colors", Context.MODE_PRIVATE);
        LinearLayout swatches = Ui.row(context);
        android.widget.HorizontalScrollView strip = new android.widget.HorizontalScrollView(context);
        strip.addView(swatches);
        root.addView(strip);
        String saved = prefs.getString("saved", "");
        for (String s : BUILT_IN) swatch(swatches, s);
        for (String s : saved.split(",")) if (!s.isEmpty()) swatch(swatches, s);
        Ui.add(root, Ui.button(context, "ذخیره این رنگ", false, () -> {
            String h = ProfileCodec.hex(color);
            String old = prefs.getString("saved", "");
            if (old.contains(h) || old.split(",").length >= 24) return;
            prefs.edit().putString("saved", old + h + ",").apply();
            swatch(swatches, h);
        }), false);
        set(color);
        return root;
    }

    private void swatch(LinearLayout parent, String value) {
        Integer v = ProfileCodec.parseColor(value);
        if (v == null) return;
        View s = new View(context);
        s.setBackground(Ui.shape(context, v, Ui.MUTED));
        s.setOnClickListener(x -> set(v));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(context, 34), Ui.dp(context, 34));
        p.setMargins(6, 6, 6, 6);
        parent.addView(s, p);
    }

    private void set(int argb) {
        color = argb;
        refresh();
        sliders.removeAllViews();
        String[] names = {"Alpha", "Red", "Green", "Blue"};
        for (int i = 0; i < 4; i++) {
            int shift = 24 - i * 8;
            sliders.addView(Ui.slider(context, names[i], 0, 255, 1, (color >>> shift) & 255, v -> {
                color = (color & ~(255 << shift)) | (Math.round(v) << shift);
                refresh();
            }));
        }
    }

    private void refresh() {
        preview.setBackgroundColor(color);
        hex.setText(ProfileCodec.hex(color));
    }

    /** X = hue, Y = white -> pure colour -> black. */
    private final class Spectrum extends View {
        private final Paint paint = new Paint();

        Spectrum(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas canvas) {
            int[] hues = new int[7];
            for (int i = 0; i < 7; i++) hues[i] = Color.HSVToColor(new float[]{(i % 6) * 60, 1, 1});
            paint.setShader(new LinearGradient(0, 0, getWidth(), 0, hues, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setShader(new LinearGradient(0, 0, 0, getHeight(), new int[]{0xFFFFFFFF, 0x00FFFFFF, 0x00000000, 0xFF000000},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float x = Math.max(0, Math.min(1, e.getX() / getWidth()));
            float y = Math.max(0, Math.min(1, e.getY() / getHeight()));
            float s = Math.min(1, y * 2), v = Math.min(1, (1 - y) * 2);
            int rgb = Color.HSVToColor(new float[]{x * 359.9f, s, v});
            if (e.getActionMasked() == MotionEvent.ACTION_UP) set((color & 0xFF000000) | (rgb & 0xFFFFFF));
            else {
                color = (color & 0xFF000000) | (rgb & 0xFFFFFF);
                refresh();
            }
            return true;
        }
    }
}
