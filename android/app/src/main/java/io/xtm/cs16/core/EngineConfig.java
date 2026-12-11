package io.xtm.cs16.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Graphics/audio options. Each one is a real engine or CS16Client cvar. */
public final class EngineConfig {
    public static final class Option {
        public final String cvar, title, group;
        public final float min, max, step, def;
        Option(String group, String cvar, String title, float min, float max, float step, float def) {
            this.group = group; this.cvar = cvar; this.title = title;
            this.min = min; this.max = max; this.step = step; this.def = def;
        }
        public float clamp(float v) { return Float.isNaN(v) ? def : Math.max(min, Math.min(max, v)); }
    }

    public static final Option[] OPTIONS = {
        new Option("graphics", "fps_max", "محدودیت FPS", 30, 240, 10, 90),
        new Option("graphics", "gl_vsync", "VSync (0/1)", 0, 1, 1, 0),
        new Option("graphics", "gl_texture_nearest", "فیلتر پیکسلی (0/1)", 0, 1, 1, 0),
        new Option("graphics", "gl_anisotropy", "Anisotropic filtering", 0, 16, 1, 4),
        new Option("graphics", "gamma", "Gamma", 1.8f, 3.0f, .1f, 2.5f),
        new Option("graphics", "brightness", "Brightness", 0, 3, .1f, 0),
        new Option("graphics", "hud_scale", "مقیاس HUD بازی (0 = خودکار)", 0, 4, .25f, 0),
        new Option("audio", "volume", "صدای بازی و افکت‌ها", 0, 1, .05f, .7f),
        new Option("audio", "MP3Volume", "صدای موسیقی", 0, 1, .05f, .5f),
        new Option("audio", "ambient_level", "صدای محیط (آب و باد)", 0, 1, .05f, .3f),
        new Option("audio", "voice_scale", "صدای گفت‌وگوی بازیکنان", 0, 2, .1f, 1),
    };

    public static String command(String cvar, float value) {
        return cvar + " " + (value == Math.rint(value) ? Integer.toString((int) value) : String.format(Locale.US, "%.2f", value));
    }

    /**
     * Online launch. goldsrc selects the engine's GoldSrc protocol ("connect addr gs"); broker is the optional
     * address of FWGS steam-broker, needed for servers that demand a Steam ticket.
     */
    public static String[] connectArgs(String server, boolean goldsrc, String broker) {
        if (ServerQuery.parse(server) == null) throw new IllegalArgumentException("Invalid server address");
        List<String> a = new ArrayList<>();
        a.add("-log");
        a.add("-console");
        if (goldsrc && broker != null && !broker.trim().isEmpty()) {
            if (ServerQuery.parse(broker) == null) throw new IllegalArgumentException("Invalid broker address");
            a.add("+cl_ticket_generator");
            a.add("steam");
            a.add("+cl_steam_broker_addr");
            a.add(broker.trim());
        }
        a.add("+connect");
        a.add(server.trim());
        if (goldsrc) a.add("gs");
        return a.toArray(new String[0]);
    }

    /** Arguments are passed as an array, never re-split, so values cannot inject extra commands. */
    public static String[] launchArgs(String map, boolean bots, int maxPlayers) {
        List<String> a = new ArrayList<>();
        a.add("-log");
        a.add("-console");
        a.add("-dll");
        a.add(bots ? "@yapb" : "@cs"); // YaPB wraps ReGameDLL ("cs"); both are shipped inside the APK
        if (map != null) {
            if (!GameData.validMapName(map)) throw new IllegalArgumentException("Invalid map name");
            a.add("+maxplayers");
            a.add(Integer.toString(Math.max(1, Math.min(32, maxPlayers))));
            a.add("+map");
            a.add(map);
        }
        return a.toArray(new String[0]);
    }
}
