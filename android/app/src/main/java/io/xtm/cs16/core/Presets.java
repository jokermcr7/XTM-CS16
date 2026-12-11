package io.xtm.cs16.core;

/** Starting layouts. Every button stays fully editable. */
public final class Presets {
    public static final String[] NAMES = {"Classic CS", "Compact", "Competitive", "Sniper", "Two Finger",
            "Three Finger", "Four Finger", "Five Finger", "COD Inspired", "Custom"};

    public static HudProfile create(String name) {
        HudProfile p = new HudProfile();
        p.name = name;
        // system row, shared by every layout
        add(p, "menu", .035f, .07f, .10f);
        add(p, "score", .105f, .07f, .10f);
        add(p, "edit", .175f, .07f, .10f);
        if (name.equals("Custom")) {
            add(p, "fire", .88f, .66f, .20f);
            add(p, "jump", .93f, .40f, .13f);
            return p;
        }
        add(p, "chat", .245f, .07f, .10f);
        add(p, "buy", .36f, .07f, .11f);
        add(p, "radio", .43f, .07f, .11f);
        add(p, "numpad", .50f, .07f, .10f);

        add(p, "fire", .87f, .66f, .21f).lookDrag = true;
        add(p, "fire2", .945f, .46f, .13f);
        add(p, "jump", .945f, .84f, .14f);
        add(p, "duck", .85f, .90f, .13f);
        add(p, "reload", .76f, .87f, .12f);
        add(p, "use", .76f, .68f, .11f);
        add(p, "invprev", .60f, .92f, .11f);
        add(p, "invnext", .68f, .92f, .11f);

        switch (name) {
            case "Classic CS":
                // discrete W A S D instead of the floating stick
                add(p, "forward", .13f, .58f, .15f);
                add(p, "back", .13f, .87f, .15f);
                add(p, "moveleft", .057f, .73f, .15f);
                add(p, "moveright", .203f, .73f, .15f);
                add(p, "walk", .29f, .90f, .11f);
                add(p, "drop", .93f, .22f, .10f);
                add(p, "flashlight", .86f, .22f, .10f);
                p.moveZone = .1f;
                break;
            case "Compact":
                for (HudButton b : p.buttons) { b.w *= .8f; b.h *= .8f; b.alpha = .6f; }
                break;
            case "Competitive":
                add(p, "lastinv", .52f, .92f, .11f);
                add(p, "walk", .27f, .62f, .11f).behavior = "toggle";
                add(p, "drop", .93f, .25f, .09f);
                p.deadZone = .08f;
                break;
            case "Sniper":
                add(p, "fire2", .78f, .45f, .17f);
                add(p, "lastinv", .52f, .92f, .12f);
                p.scopeSens = .3f;
                break;
            case "Two Finger":
                p.find("b8").lookDrag = true;
                add(p, "fire", .07f, .30f, .15f);
                break;
            case "Three Finger":
                add(p, "fire", .07f, .30f, .17f);
                break;
            case "Four Finger":
                add(p, "fire", .07f, .27f, .17f);
                add(p, "fire2", .93f, .25f, .14f);
                break;
            case "Five Finger":
                add(p, "fire", .07f, .27f, .16f);
                add(p, "fire2", .93f, .24f, .14f);
                add(p, "jump", .75f, .25f, .13f);
                add(p, "duck", .24f, .27f, .13f);
                break;
            case "COD Inspired":
                add(p, "fire", .07f, .42f, .15f);
                add(p, "walk", .13f, .46f, .10f).behavior = "toggle";
                for (HudButton b : p.buttons) {
                    b.bgColor = 0x80000000; b.borderColor = 0xA0FFFFFF; b.color = 0xFFFFC040; b.radius = 1f;
                }
                break;
            default:
                throw new IllegalArgumentException("Unknown preset " + name);
        }
        return p;
    }

    private static HudButton add(HudProfile p, String action, float x, float y, float size) {
        HudButton b = new HudButton();
        Actions.Action a = Actions.get(action);
        b.id = p.freeButtonId();
        b.value = action;
        b.label = a.label;
        b.behavior = a.behavior;
        b.x = x;
        b.y = y;
        b.w = b.h = size;
        if (a.label.length() > 4) b.fontSize = .20f;
        p.buttons.add(b);
        return b;
    }
}
