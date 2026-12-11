package io.xtm.cs16.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Built-in game actions. A press command starting with '+' is released with '-'. "ui:" opens an XTM panel. */
public final class Actions {
    public static final class Action {
        public final String id, label, command, behavior;
        Action(String id, String label, String command, String behavior) {
            this.id = id; this.label = label; this.command = command; this.behavior = behavior;
        }
    }

    private static final Map<String, Action> ALL = new LinkedHashMap<>();

    private static void add(String id, String label, String command, String behavior) {
        ALL.put(id, new Action(id, label, command, behavior));
    }

    static {
        add("forward", "W", "+forward", "hold");
        add("back", "S", "+back", "hold");
        add("moveleft", "A", "+moveleft", "hold");
        add("moveright", "D", "+moveright", "hold");
        add("jump", "JUMP", "+jump", "hold");
        add("duck", "DUCK", "+duck", "hold");
        add("walk", "WALK", "+speed", "hold");
        add("use", "USE", "+use", "hold");
        add("fire", "FIRE", "+attack", "hold");
        add("fire2", "ALT/ZOOM", "+attack2", "hold");
        add("reload", "RELOAD", "+reload", "hold");
        add("invprev", "PREV", "invprev", "tap");
        add("invnext", "NEXT", "invnext", "tap");
        add("lastinv", "LAST", "lastinv", "tap");
        add("drop", "DROP", "drop", "tap");
        add("turnleft", "TURN L", "+left", "hold");
        add("turnright", "TURN R", "+right", "hold");
        for (int i = 1; i <= 5; i++) add("slot" + i, "W" + i, "slot" + i, "tap");
        add("score", "SCORE", "+showscores", "hold");
        add("chat", "CHAT", "messagemode", "tap");
        add("teamchat", "TEAM", "messagemode2", "tap");
        add("console", "CON", "toggleconsole", "tap");
        add("buy", "BUY", "ui:buy", "tap");
        add("radio", "RADIO", "ui:radio", "tap");
        add("numpad", "0-9", "ui:numpad", "tap");
        add("voice", "MIC", "+voicerecord", "hold");
        add("flashlight", "LIGHT", "impulse 100", "tap");
        add("spray", "SPRAY", "impulse 201", "tap");
        add("nightvision", "NVG", "nightvision", "tap");
        add("screenshot", "SHOT", "screenshot", "tap");
        add("menu", "MENU", "escape", "tap");
        add("team", "TEAMS", "chooseteam", "tap");
        add("edit", "EDIT", "ui:edit", "tap");
    }

    public static Map<String, Action> all() { return Collections.unmodifiableMap(ALL); }

    public static Action get(String id) { return ALL.get(id); }

    /** Buy panel: category -> {label, server command}. Commands are handled by ReGameDLL / GoldSrc servers. */
    public static final String[][][] BUY = {
        {{"Pistols"}, {"Glock", "glock"}, {"USP", "usp"}, {"P228", "p228"}, {"Deagle", "deagle"}, {"Elites", "elites"}, {"Five-SeveN", "fn57"}},
        {{"Shotguns"}, {"M3", "m3"}, {"XM1014", "xm1014"}},
        {{"SMGs"}, {"MAC-10", "mac10"}, {"TMP", "tmp"}, {"MP5", "mp5"}, {"UMP45", "ump45"}, {"P90", "p90"}},
        {{"Rifles"}, {"Galil", "galil"}, {"FAMAS", "famas"}, {"AK-47", "ak47"}, {"M4A1", "m4a1"}, {"SG552", "sg552"}, {"AUG", "aug"}, {"Scout", "scout"}, {"AWP", "awp"}, {"G3SG1", "g3sg1"}, {"SG550", "sg550"}},
        {{"Machine Gun"}, {"M249", "m249"}},
        {{"Equipment"}, {"Kevlar", "vest"}, {"Kevlar+Helmet", "vesthelm"}, {"Defuse Kit", "defuser"}, {"NVG", "nvgs"}, {"Shield", "shield"}},
        {{"Grenades"}, {"HE", "hegren"}, {"Flash", "flash"}, {"Smoke", "sgren"}},
        {{"Ammo"}, {"Primary", "primammo"}, {"Secondary", "secammo"}, {"Auto Buy", "autobuy"}, {"Rebuy", "rebuy"}, {"Game Menu", "buy"}},
    };
}
