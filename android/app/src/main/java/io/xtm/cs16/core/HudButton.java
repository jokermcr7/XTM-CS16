package io.xtm.cs16.core;

/** One on-screen control. x,y = centre as fraction of screen; w,h = fraction of screen height. */
public final class HudButton {
    public static final String[] TYPES = {"action", "key", "mouse", "command"};
    public static final String[] BEHAVIORS = {"hold", "tap", "toggle", "repeat"};
    public static final String[] LABEL_MODES = {"text", "icon", "both", "none"};

    public String id = "b", label = "BTN", type = "action", value = "jump", behavior = "hold";
    public float x = .5f, y = .5f, w = .13f, h = .13f, rotation = 0;
    public boolean visible = true, locked = false, lookDrag = false;
    public int repeatMs = 120;

    // appearance; colours are ARGB
    public int color = 0xFFFF8738, textColor = 0xFFFFFFFF, borderColor = 0xFF55DFFF, bgColor = 0xB0111A24;
    public int fontWeight = 700;
    public float alpha = .85f, borderWidth = 1.5f, radius = 1f, shadow = 0, glow = 0, glowIntensity = .5f;
    public float fontSize = .28f, padding = .08f, hitScale = 1.1f;
    public String labelMode = "text", icon = "", image = "";

    public HudButton copy() {
        HudButton c = new HudButton();
        for (java.lang.reflect.Field f : HudButton.class.getFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            try { f.set(c, f.get(this)); } catch (IllegalAccessException e) { throw new AssertionError(e); }
        }
        return c;
    }
}
