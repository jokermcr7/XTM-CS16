package io.xtm.cs16.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Multi-touch state machine, independent of Android. Every pointer has exactly one role for its whole life
 * (button, movement stick, camera), so a button touch never rotates the camera unless the button asks for it.
 * Presses are reference counted: an input is released only when nothing holds it.
 */
public final class TouchRouter {
    public interface Sink {
        void command(String command);
        void key(int key, boolean down);
        void look(float yawDegrees, float pitchDegrees);
        void move(float forward, float side);
        void panel(String name);
        void haptic();
    }

    private static final int NONE = 0, BUTTON = 1, STICK = 2, LOOK = 3;
    private static final int TAP_MS = 60;

    private static final class Pointer {
        int role = NONE;
        HudButton button;
        float lastX, lastY, originX, originY;
        long lastTime, nextRepeat;
        boolean pulseDown;
    }

    private final Sink sink;
    private HudProfile profile;
    private float width = 1, height = 1;
    private final Map<Integer, Pointer> pointers = new HashMap<>();
    private final Map<String, Integer> held = new HashMap<>();
    private final Map<String, Long> pendingTapRelease = new HashMap<>();
    private final Map<String, HudButton> tapButtons = new HashMap<>();
    private final Set<String> toggled = new HashSet<>();

    public TouchRouter(Sink sink, HudProfile profile) {
        this.sink = sink;
        this.profile = profile;
    }

    public void setProfile(HudProfile p) {
        cancelAll();
        profile = p;
    }

    public void setSize(float w, float h) {
        if (w == width && h == height) return;
        cancelAll();
        width = Math.max(1, w);
        height = Math.max(1, h);
    }

    public boolean isActive(HudButton b) {
        if (toggled.contains(b.id)) return true;
        for (Pointer p : pointers.values()) if (p.role == BUTTON && p.button == b) return true;
        return false;
    }

    /** Topmost button under the point; exact rectangles win over enlarged hit boxes. */
    public HudButton hit(float x, float y) {
        for (int i = profile.buttons.size() - 1; i >= 0; i--) {
            HudButton b = profile.buttons.get(i);
            if (b.visible && inside(b, x, y, 1f)) return b;
        }
        HudButton best = null;
        double bestDist = Double.MAX_VALUE;
        for (HudButton b : profile.buttons) {
            if (!b.visible || !inside(b, x, y, b.hitScale)) continue;
            double d = Math.hypot(x - b.x * width, y - b.y * height);
            if (d < bestDist) { best = b; bestDist = d; }
        }
        return best;
    }

    private boolean inside(HudButton b, float x, float y, float scale) {
        return inside(b, x, y, scale, width, height);
    }

    public static boolean inside(HudButton b, float x, float y, float scale, float width, float height) {
        double a = Math.toRadians(-b.rotation);
        float dx = x - b.x * width, dy = y - b.y * height;
        double rx = dx * Math.cos(a) - dy * Math.sin(a);
        double ry = dx * Math.sin(a) + dy * Math.cos(a);
        return Math.abs(rx) <= b.w * height * scale / 2 && Math.abs(ry) <= b.h * height * scale / 2;
    }

    public void down(int id, float x, float y, long time) {
        if (pointers.containsKey(id)) up(id, time); // a lost UP must not leave anything held
        Pointer p = new Pointer();
        p.lastX = p.originX = x;
        p.lastY = p.originY = y;
        p.lastTime = time;
        pointers.put(id, p);
        HudButton b = hit(x, y);
        if (b != null) {
            p.role = BUTTON;
            p.button = b;
            press(p, b, time);
        } else if (x <= width * profile.moveZone && y > height * .25f && !roleTaken(STICK)) {
            p.role = STICK;
        } else if (x >= width * (1 - profile.lookZone) && !roleTaken(LOOK)) {
            p.role = LOOK;
        }
    }

    public void move(int id, float x, float y, long time) {
        Pointer p = pointers.get(id);
        if (p == null) return;
        if (p.role == BUTTON && isDirection(p.button)) {
            HudButton b = hit(x, y);
            if (b != null && b != p.button && isDirection(b)) { // slide between W A S D
                release(p, p.button, time);
                p.button = b;
                press(p, b, time);
            }
        } else if (p.role == LOOK || (p.role == BUTTON && p.button.lookDrag)) {
            look(x - p.lastX, y - p.lastY, Math.max(1, time - p.lastTime));
        } else if (p.role == STICK) {
            stick(x - p.originX, y - p.originY);
        }
        p.lastX = x;
        p.lastY = y;
        p.lastTime = time;
    }

    public void up(int id, long time) {
        Pointer p = pointers.remove(id);
        if (p == null) return;
        if (p.role == BUTTON) release(p, p.button, time);
        else if (p.role == STICK) sink.move(0, 0);
    }

    /** Drives repeat buttons and delayed tap releases; call once per frame. */
    public void tick(long time) {
        for (Pointer p : pointers.values()) {
            if (p.role != BUTTON || !p.button.behavior.equals("repeat") || time < p.nextRepeat) continue;
            if (p.pulseDown) output(p.button, false);
            else output(p.button, true);
            p.pulseDown = !p.pulseDown;
            p.nextRepeat = time + p.button.repeatMs / 2;
        }
        for (String key : pendingTapRelease.keySet().toArray(new String[0])) {
            if (time >= pendingTapRelease.get(key)) {
                pendingTapRelease.remove(key);
                output(tapButtons.remove(key), false);
            }
        }
    }

    /** Releases everything: called on cancel, pause, focus loss, resize and menu changes. */
    public void cancelAll() {
        for (Pointer p : pointers.values()) {
            if (p.role == BUTTON) {
                String beh = p.button.behavior;
                if (beh.equals("hold") || (beh.equals("repeat") && p.pulseDown)) output(p.button, false);
            }
        }
        pointers.clear();
        for (HudButton b : tapButtons.values()) output(b, false);
        tapButtons.clear();
        pendingTapRelease.clear();
        for (String id : toggled) {
            HudButton b = profile.find(id);
            if (b != null) output(b, false);
        }
        toggled.clear();
        held.clear();
        sink.move(0, 0);
    }

    private boolean roleTaken(int role) {
        for (Pointer p : pointers.values()) if (p.role == role) return true;
        return false;
    }

    private static boolean isDirection(HudButton b) {
        return b.type.equals("action") && (b.value.equals("forward") || b.value.equals("back")
                || b.value.equals("moveleft") || b.value.equals("moveright"));
    }

    private void press(Pointer p, HudButton b, long time) {
        if (profile.vibrate) sink.haptic();
        switch (b.behavior) {
            case "toggle":
                if (toggled.remove(b.id)) output(b, false);
                else { toggled.add(b.id); output(b, true); }
                break;
            case "repeat":
                output(b, true);
                p.pulseDown = true;
                p.nextRepeat = time + b.repeatMs / 2;
                break;
            case "tap":
                if (!pendingTapRelease.containsKey(b.id)) output(b, true);
                tapButtons.put(b.id, b);
                pendingTapRelease.put(b.id, time + TAP_MS);
                break;
            default:
                output(b, true);
        }
    }

    private void release(Pointer p, HudButton b, long time) {
        if (b.behavior.equals("hold")) output(b, false);
        else if (b.behavior.equals("repeat") && p.pulseDown) { output(b, false); p.pulseDown = false; }
    }

    private void output(HudButton b, boolean down) {
        if (b == null) return;
        String command = null;
        int key = 0;
        switch (b.type) {
            case "action": {
                Actions.Action a = Actions.get(b.value);
                if (a == null) return;
                if (a.command.equals("escape")) key = KeyCodes.code("escape");
                else command = a.command;
                break;
            }
            case "mouse": key = KeyCodes.mouse(b.value); break;
            case "key": key = KeyCodes.code(b.value); break;
            default:
                if (CommandValidator.check(b.value) != null) return;
                command = b.value;
        }
        if (command != null && command.startsWith("ui:")) {
            if (down) sink.panel(command.substring(3));
            return;
        }
        boolean holdable = key != 0 || (command.startsWith("+") && command.indexOf(';') < 0);
        if (!holdable) {
            if (down) for (String part : command.split(";")) sink.command(part.trim());
            return;
        }
        String token = key != 0 ? "k" + key : command;
        int count = held.containsKey(token) ? held.get(token) : 0;
        if (down) {
            held.put(token, count + 1);
            if (count > 0) return;
        } else {
            if (count == 0) return;
            if (count > 1) { held.put(token, count - 1); return; }
            held.remove(token);
        }
        if (key != 0) sink.key(key, down);
        else sink.command(down ? command : "-" + command.substring(1));
    }

    private void look(float dx, float dy, long dt) {
        float nx = dx / height, ny = dy / height;
        double speed = Math.hypot(nx, ny) / dt * 1000; // screen heights per second
        float boost = 1 + profile.acceleration * (float) Math.min(1, speed / 3);
        float yaw = -nx * 180 * profile.lookSens * profile.sensX * boost;
        float pitch = ny * 120 * profile.lookSens * profile.sensY * boost;
        sink.look(yaw, profile.invertY ? -pitch : pitch);
    }

    private void stick(float dx, float dy) {
        float r = profile.stickRadius * height;
        float nx = dx / r, ny = dy / r;
        float len = (float) Math.hypot(nx, ny);
        if (len <= profile.deadZone) { sink.move(0, 0); return; }
        float scaled = Math.min(1, (len - profile.deadZone) / (1 - profile.deadZone) * profile.moveSens);
        sink.move(-ny / len * scaled, nx / len * scaled);
    }
}
