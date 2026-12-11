package io.xtm.cs16.game;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.xtm.cs16.core.Actions;
import io.xtm.cs16.core.HudButton;
import io.xtm.cs16.core.HudProfile;
import io.xtm.cs16.core.ProfileCodec;
import io.xtm.cs16.core.ProfileStore;
import io.xtm.cs16.ui.ColorPicker;
import io.xtm.cs16.ui.Ui;

/** Layout editor used both from the menu and on top of the running game. Every change is saved at once. */
public class HudEditor extends FrameLayout implements HudView.EditListener {
    public interface Host {
        void pickImage();
        void editorClosed(HudProfile profile);
    }

    private final Host host;
    private final ProfileStore store;
    private final HudProfile profile;
    private final HudView view;
    private final ScrollView inspector;

    public HudEditor(Context c, ProfileStore store, HudProfile profile, Host host) {
        super(c);
        this.host = host;
        this.store = store;
        this.profile = profile;
        view = new HudView(c, profile);
        view.setEditor(this);
        addView(view, new LayoutParams(-1, -1));

        LinearLayout bar = Ui.row(c);
        tool(bar, "✓ پایان", () -> host.editorClosed(profile));
        tool(bar, "+ دکمه", this::addButton);
        tool(bar, "کپی", () -> withSelection(b -> {
            if (full()) return;
            HudButton n = b.copy();
            n.id = profile.freeButtonId();
            n.x = Math.min(1, n.x + .04f);
            n.y = Math.min(1, n.y + .06f);
            n.locked = false;
            profile.buttons.add(n);
            view.select(n);
        }));
        tool(bar, "حذف", () -> withSelection(b -> {
            profile.buttons.remove(b);
            view.select(null);
        }));
        tool(bar, "قفل/باز", () -> withSelection(b -> {
            b.locked = !b.locked;
            toast(b.locked ? "قفل شد" : "باز شد");
        }));
        tool(bar, "مخفی/نمایش", () -> withSelection(b -> b.visible = !b.visible));
        tool(bar, "جلو", () -> withSelection(b -> {
            profile.buttons.remove(b);
            profile.buttons.add(b);
        }));
        tool(bar, "عقب", () -> withSelection(b -> {
            profile.buttons.remove(b);
            profile.buttons.add(0, b);
        }));
        HorizontalScrollView strip = new HorizontalScrollView(c);
        strip.setBackgroundColor(0xE00D121A);
        strip.addView(bar);
        addView(strip, new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));

        inspector = new ScrollView(c);
        inspector.setBackgroundColor(0xF00D121A);
        inspector.setVisibility(GONE);
        addView(inspector, new LayoutParams(Ui.dp(c, 250), -1, Gravity.RIGHT));
    }

    private interface OnButton { void run(HudButton b); }

    private void withSelection(OnButton action) {
        HudButton b = view.selected();
        if (b == null) {
            toast("اول یک دکمه را انتخاب کنید");
            return;
        }
        action.run(b);
        onChanged();
    }

    private void tool(LinearLayout bar, String label, Runnable r) {
        Ui.add(bar, Ui.button(getContext(), label, false, r), false);
    }

    private void toast(String s) { Toast.makeText(getContext(), s, Toast.LENGTH_SHORT).show(); }

    private boolean full() {
        if (profile.buttons.size() < ProfileCodec.MAX_BUTTONS) return false;
        toast("حداکثر تعداد دکمه");
        return true;
    }

    private void addButton() {
        if (full()) return;
        HudButton b = new HudButton();
        b.id = profile.freeButtonId();
        b.label = "JUMP";
        profile.buttons.add(b);
        view.select(b);
        onChanged();
    }

    public void imagePicked(String name) {
        withSelection(b -> b.image = name);
        view.invalidate();
    }

    @Override
    public void onChanged() {
        view.invalidate();
        try {
            store.save(profile);
        } catch (IOException e) {
            toast("ذخیره نشد: " + e.getMessage());
        }
    }

    @Override
    public void onSelected(HudButton b) {
        int y = inspector.getScrollY();
        inspector.removeAllViews();
        if (b == null) {
            inspector.setVisibility(GONE);
            return;
        }
        // dock the panel on the side away from the selected button
        LayoutParams lp = (LayoutParams) inspector.getLayoutParams();
        lp.gravity = b.x > .5f ? Gravity.LEFT : Gravity.RIGHT;
        inspector.setLayoutParams(lp);
        inspector.setVisibility(VISIBLE);
        inspector.addView(panel(b));
        inspector.post(() -> inspector.scrollTo(0, y));
    }

    private LinearLayout panel(HudButton b) {
        Context c = getContext();
        LinearLayout p = Ui.column(c);
        p.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 60));
        Ui.add(p, Ui.button(c, "بستن پنل", false, () -> view.select(null)), true);
        Ui.add(p, Ui.button(c, "متن: " + b.label, false, () -> ask("متن دکمه", b.label, 24, s -> {
            b.label = s;
            changed(b);
        })), true);
        choice(p, "نوع", b.type, HudButton.TYPES, v -> {
            b.type = v;
            b.value = v.equals("action") ? "jump" : v.equals("mouse") ? "left" : v.equals("key") ? "space" : "drop";
        }, b);
        Ui.add(p, Ui.button(c, "عملکرد: " + b.value, false, () -> pickValue(b)), true);
        choice(p, "رفتار", b.behavior, HudButton.BEHAVIORS, v -> b.behavior = v, b);
        slider(p, "فاصله تکرار ms", 40, 1000, 10, b.repeatMs, v -> b.repeatMs = (int) v);
        Ui.add(p, Ui.button(c, "چرخش دوربین با کشیدن: " + (b.lookDrag ? "روشن" : "خاموش"), false, () -> {
            b.lookDrag = !b.lookDrag;
            changed(b);
        }), true);
        slider(p, "X %", 0, 100, .5f, b.x * 100, v -> b.x = v / 100);
        slider(p, "Y %", 0, 100, .5f, b.y * 100, v -> b.y = v / 100);
        slider(p, "اندازه %", 4, 60, 1, Math.max(b.w, b.h) * 100, v -> {
            float k = v / 100 / Math.max(b.w, b.h);
            b.w = Math.max(.04f, b.w * k);
            b.h = Math.max(.04f, b.h * k);
        });
        slider(p, "عرض %", 4, 100, 1, b.w * 100, v -> b.w = v / 100);
        slider(p, "ارتفاع %", 4, 100, 1, b.h * 100, v -> b.h = v / 100);
        slider(p, "چرخش", -180, 180, 5, b.rotation, v -> b.rotation = v);
        color(p, "رنگ اصلی (فشرده)", b.color, v -> b.color = v, b);
        color(p, "رنگ متن", b.textColor, v -> b.textColor = v, b);
        color(p, "رنگ حاشیه", b.borderColor, v -> b.borderColor = v, b);
        color(p, "رنگ پس‌زمینه", b.bgColor, v -> b.bgColor = v, b);
        slider(p, "شفافیت", .05f, 1, .05f, b.alpha, v -> b.alpha = v);
        slider(p, "ضخامت حاشیه", 0, 12, .5f, b.borderWidth, v -> b.borderWidth = v);
        slider(p, "گردی گوشه", 0, 1, .05f, b.radius, v -> b.radius = v);
        slider(p, "سایه", 0, 24, 1, b.shadow, v -> b.shadow = v);
        slider(p, "Glow", 0, 24, 1, b.glow, v -> b.glow = v);
        slider(p, "شدت Glow", 0, 1, .05f, b.glowIntensity, v -> b.glowIntensity = v);
        choice(p, "نمایش متن", b.labelMode, HudButton.LABEL_MODES, v -> b.labelMode = v, b);
        choice(p, "آیکون", b.icon, new String[]{"", "●", "◎", "▲", "▼", "◀", "▶", "✚", "⟳", "★", "✖", "☰"}, v -> b.icon = v, b);
        slider(p, "اندازه فونت", .08f, .8f, .02f, b.fontSize, v -> b.fontSize = v);
        slider(p, "ضخامت فونت", 100, 900, 100, b.fontWeight, v -> b.fontWeight = (int) v);
        slider(p, "فاصله داخلی", 0, .4f, .02f, b.padding, v -> b.padding = v);
        slider(p, "حساسیت لمس (ناحیه)", .8f, 2, .05f, b.hitScale, v -> b.hitScale = v);
        Ui.add(p, Ui.button(c, "انتخاب تصویر پس‌زمینه", false, host::pickImage), true);
        Ui.add(p, Ui.button(c, "حذف تصویر", false, () -> {
            b.image = "";
            changed(b);
        }), true);
        return p;
    }

    private void changed(HudButton b) {
        onChanged();
        onSelected(b);
    }

    private void slider(LinearLayout p, String name, float min, float max, float step, float value, Ui.FloatChange set) {
        p.addView(Ui.slider(getContext(), name, min, max, step, value, v -> {
            HudButton b = view.selected();
            if (b == null || b.locked && (name.startsWith("X") || name.startsWith("Y"))) return;
            set.set(v);
            onChanged();
        }));
    }

    private interface IntSet { void set(int v); }
    private interface TextSet { void set(String v); }

    private void color(LinearLayout p, String name, int current, IntSet set, HudButton b) {
        android.widget.Button button = Ui.button(getContext(), name, false, () ->
                ColorPicker.show(getContext(), name, current, v -> {
                    set.set(v);
                    changed(b);
                }));
        button.setBackground(Ui.shape(getContext(), Ui.SURFACE2, current | 0xFF000000));
        Ui.add(p, button, true);
    }

    private void choice(LinearLayout p, String name, String current, String[] options, TextSet set, HudButton b) {
        Ui.add(p, Ui.button(getContext(), name + ": " + current, false, () -> list(name, options, v -> {
            set.set(v);
            changed(b);
        })), true);
    }

    private void list(String title, String[] options, TextSet set) {
        new AlertDialog.Builder(getContext(), android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setItems(options, (d, i) -> set.set(options[i]))
                .show();
    }

    private void pickValue(HudButton b) {
        switch (b.type) {
            case "action": {
                List<String> ids = new ArrayList<>(Actions.all().keySet());
                list("عملکرد", ids.toArray(new String[0]), v -> {
                    b.value = v;
                    b.label = Actions.get(v).label;
                    b.behavior = Actions.get(v).behavior;
                    changed(b);
                });
                break;
            }
            case "mouse":
                list("موس", new String[]{"left", "right", "wheelup", "wheeldown"}, v -> {
                    b.value = v;
                    changed(b);
                });
                break;
            default:
                ask(b.type.equals("key") ? "نام کلید (a, space, ctrl, f1 …)" : "دستور مجاز کنسول", b.value, 160, v -> {
                    String error = ProfileCodec.checkTarget(b.type, v);
                    if (error != null) toast(error);
                    else {
                        b.value = v;
                        changed(b);
                    }
                });
        }
    }

    private void ask(String title, String value, int max, TextSet set) {
        EditText input = Ui.input(getContext(), title, value);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        new AlertDialog.Builder(getContext(), android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setView(input)
                .setPositiveButton("تأیید", (d, w) -> set.set(input.getText().toString().trim()))
                .setNegativeButton("لغو", null)
                .show();
    }
}
