package io.xtm.cs16.core;

import java.util.Locale;

/** Key names to Xash3D key numbers (engine/keydefs.h). */
public final class KeyCodes {
    public static int code(String name) {
        if (name == null) return 0;
        String n = name.toLowerCase(Locale.ROOT);
        if (n.length() == 1) {
            char c = n.charAt(0);
            return c > 32 && c < 127 && c != '"' && c != ';' ? c : 0;
        }
        switch (n) {
            case "tab": return 9;
            case "enter": return 13;
            case "escape": return 27;
            case "space": return 32;
            case "backspace": return 127;
            case "up": return 128;
            case "down": return 129;
            case "left": return 130;
            case "right": return 131;
            case "alt": return 132;
            case "ctrl": return 133;
            case "shift": return 134;
            default:
                if (n.matches("f([1-9]|1[0-2])")) return 134 + Integer.parseInt(n.substring(1));
                return 0;
        }
    }

    public static int mouse(String name) {
        switch (name) {
            case "left": return 241;
            case "right": return 242;
            case "wheelup": return 240;
            case "wheeldown": return 239;
            default: return 0;
        }
    }
}
