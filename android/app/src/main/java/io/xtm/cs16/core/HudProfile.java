package io.xtm.cs16.core;

import java.util.ArrayList;
import java.util.List;

/** A named layout plus its control tuning. Button list order is draw order. */
public final class HudProfile {
    public String id = "", name = "Profile";
    public final List<HudButton> buttons = new ArrayList<>();

    public float lookSens = 1f, sensX = 1f, sensY = 1f, scopeSens = .5f, moveSens = 1f;
    public float turnSpeed = 210f, deadZone = .12f, acceleration = 0f, opacity = 1f;
    public float moveZone = .4f, lookZone = .6f, stickRadius = .18f;
    public boolean invertY = false, vibrate = true;
    public int vibrateMs = 15;

    public HudButton find(String buttonId) {
        for (HudButton b : buttons) if (b.id.equals(buttonId)) return b;
        return null;
    }

    public String freeButtonId() {
        int n = 1;
        while (find("b" + n) != null) n++;
        return "b" + n;
    }
}
