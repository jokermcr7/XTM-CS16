package io.xtm.cs16.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** JSON <-> HudProfile. Decoding validates every field; numbers are clamped, bad actions are rejected. */
public final class ProfileCodec {
    public static final int VERSION = 1;
    public static final int MAX_BUTTONS = 80;

    public static String encode(HudProfile p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("format", "xtm-hud");
        m.put("version", VERSION);
        m.put("name", p.name);
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("lookSens", p.lookSens); s.put("sensX", p.sensX); s.put("sensY", p.sensY);
        s.put("scopeSens", p.scopeSens); s.put("moveSens", p.moveSens); s.put("turnSpeed", p.turnSpeed);
        s.put("deadZone", p.deadZone); s.put("acceleration", p.acceleration); s.put("opacity", p.opacity);
        s.put("moveZone", p.moveZone); s.put("lookZone", p.lookZone); s.put("stickRadius", p.stickRadius);
        s.put("invertY", p.invertY); s.put("vibrate", p.vibrate); s.put("vibrateMs", p.vibrateMs);
        m.put("settings", s);
        List<Object> list = new ArrayList<>();
        for (HudButton b : p.buttons) {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("id", b.id); o.put("label", b.label); o.put("type", b.type); o.put("value", b.value);
            o.put("behavior", b.behavior); o.put("repeatMs", b.repeatMs);
            o.put("x", b.x); o.put("y", b.y); o.put("w", b.w); o.put("h", b.h); o.put("rotation", b.rotation);
            o.put("visible", b.visible); o.put("locked", b.locked); o.put("lookDrag", b.lookDrag);
            o.put("color", hex(b.color)); o.put("textColor", hex(b.textColor));
            o.put("borderColor", hex(b.borderColor)); o.put("bgColor", hex(b.bgColor));
            o.put("alpha", b.alpha); o.put("borderWidth", b.borderWidth); o.put("radius", b.radius);
            o.put("shadow", b.shadow); o.put("glow", b.glow); o.put("glowIntensity", b.glowIntensity);
            o.put("labelMode", b.labelMode); o.put("fontSize", b.fontSize); o.put("fontWeight", b.fontWeight);
            o.put("icon", b.icon); o.put("image", b.image); o.put("padding", b.padding); o.put("hitScale", b.hitScale);
            list.add(o);
        }
        m.put("buttons", list);
        return Json.write(m);
    }

    public static HudProfile decode(String json) {
        Map<?, ?> m = object(Json.parse(json), "profile");
        if (!"xtm-hud".equals(m.get("format"))) throw new IllegalArgumentException("Not an XTM HUD file");
        if ((int) num(m, "version", 0, 0, 1000) != VERSION) throw new IllegalArgumentException("Unsupported HUD file version");
        HudProfile p = new HudProfile();
        p.name = str(m, "name", p.name, 40);
        if (m.get("settings") != null) {
            Map<?, ?> s = object(m.get("settings"), "settings");
            p.lookSens = num(s, "lookSens", p.lookSens, .05f, 6); p.sensX = num(s, "sensX", p.sensX, .05f, 4);
            p.sensY = num(s, "sensY", p.sensY, .05f, 4); p.scopeSens = num(s, "scopeSens", p.scopeSens, .05f, 4);
            p.moveSens = num(s, "moveSens", p.moveSens, .2f, 3); p.turnSpeed = num(s, "turnSpeed", p.turnSpeed, 30, 720);
            p.deadZone = num(s, "deadZone", p.deadZone, 0, .6f); p.acceleration = num(s, "acceleration", p.acceleration, 0, 2);
            p.opacity = num(s, "opacity", p.opacity, .1f, 1); p.moveZone = num(s, "moveZone", p.moveZone, .1f, .6f);
            p.lookZone = num(s, "lookZone", p.lookZone, .2f, .9f); p.stickRadius = num(s, "stickRadius", p.stickRadius, .06f, .4f);
            p.invertY = bool(s, "invertY", p.invertY); p.vibrate = bool(s, "vibrate", p.vibrate);
            p.vibrateMs = (int) num(s, "vibrateMs", p.vibrateMs, 1, 100);
        }
        Object raw = m.get("buttons");
        if (!(raw instanceof List)) throw new IllegalArgumentException("Missing button list");
        List<?> list = (List<?>) raw;
        if (list.size() > MAX_BUTTONS) throw new IllegalArgumentException("Too many buttons");
        Set<String> ids = new HashSet<>();
        for (Object item : list) {
            Map<?, ?> o = object(item, "button");
            HudButton b = new HudButton();
            b.id = str(o, "id", "", 32);
            if (!b.id.matches("[A-Za-z0-9_\\-]+") || !ids.add(b.id)) throw new IllegalArgumentException("Bad or duplicate button id");
            b.label = str(o, "label", b.label, 24);
            b.type = oneOf(o, "type", b.type, HudButton.TYPES);
            b.value = str(o, "value", "", 160);
            String err = checkTarget(b.type, b.value);
            if (err != null) throw new IllegalArgumentException("Button '" + b.label + "': " + err);
            b.behavior = oneOf(o, "behavior", b.behavior, HudButton.BEHAVIORS);
            b.repeatMs = (int) num(o, "repeatMs", b.repeatMs, 40, 2000);
            b.x = num(o, "x", b.x, 0, 1); b.y = num(o, "y", b.y, 0, 1);
            b.w = num(o, "w", b.w, .04f, 1); b.h = num(o, "h", b.h, .04f, 1);
            b.rotation = num(o, "rotation", 0, -180, 180);
            b.visible = bool(o, "visible", true); b.locked = bool(o, "locked", false); b.lookDrag = bool(o, "lookDrag", false);
            b.color = color(o, "color", b.color); b.textColor = color(o, "textColor", b.textColor);
            b.borderColor = color(o, "borderColor", b.borderColor); b.bgColor = color(o, "bgColor", b.bgColor);
            b.alpha = num(o, "alpha", b.alpha, .05f, 1); b.borderWidth = num(o, "borderWidth", b.borderWidth, 0, 12);
            b.radius = num(o, "radius", b.radius, 0, 1); b.shadow = num(o, "shadow", 0, 0, 24);
            b.glow = num(o, "glow", 0, 0, 24); b.glowIntensity = num(o, "glowIntensity", b.glowIntensity, 0, 1);
            b.labelMode = oneOf(o, "labelMode", b.labelMode, HudButton.LABEL_MODES);
            b.fontSize = num(o, "fontSize", b.fontSize, .08f, .8f); b.fontWeight = (int) num(o, "fontWeight", 700, 100, 900);
            b.icon = str(o, "icon", "", 4);
            b.image = str(o, "image", "", 64);
            if (!b.image.isEmpty() && !b.image.matches("[A-Za-z0-9_\\-]+\\.(png|jpg)")) b.image = "";
            b.padding = num(o, "padding", b.padding, 0, .4f); b.hitScale = num(o, "hitScale", b.hitScale, .8f, 2);
            p.buttons.add(b);
        }
        return p;
    }

    public static String checkTarget(String type, String value) {
        switch (type) {
            case "action": return Actions.get(value) == null ? "unknown action" : null;
            case "mouse": return Arrays.asList("left", "right", "wheelup", "wheeldown").contains(value) ? null : "unknown mouse button";
            case "key": return KeyCodes.code(value) > 0 ? null : "unknown key";
            case "command": return CommandValidator.check(value);
            default: return "unknown type";
        }
    }

    public static String hex(int argb) { return String.format("#%08X", argb); }

    /** Accepts #RRGGBB or #RRGGBBAA-style input as #AARRGGBB; returns null if malformed. */
    public static Integer parseColor(String s) {
        if (s == null) return null;
        String h = s.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (!h.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) return null;
        long v = Long.parseLong(h, 16);
        if (h.length() == 6) v |= 0xFF000000L;
        return (int) v;
    }

    private static int color(Map<?, ?> m, String k, int def) {
        Object v = m.get(k);
        Integer c = v instanceof String ? parseColor((String) v) : null;
        return c == null ? def : c;
    }

    private static Map<?, ?> object(Object o, String what) {
        if (!(o instanceof Map)) throw new IllegalArgumentException("Bad " + what);
        return (Map<?, ?>) o;
    }

    private static float num(Map<?, ?> m, String k, float def, float min, float max) {
        Object v = m.get(k);
        if (!(v instanceof Number)) return def;
        return Math.max(min, Math.min(max, ((Number) v).floatValue()));
    }

    private static boolean bool(Map<?, ?> m, String k, boolean def) {
        Object v = m.get(k);
        return v instanceof Boolean ? (Boolean) v : def;
    }

    private static String str(Map<?, ?> m, String k, String def, int max) {
        Object v = m.get(k);
        if (!(v instanceof String)) return def;
        String s = ((String) v).replaceAll("\\p{Cntrl}", "");
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String oneOf(Map<?, ?> m, String k, String def, String[] allowed) {
        String v = str(m, k, def, 32);
        return Arrays.asList(allowed).contains(v) ? v : def;
    }
}
