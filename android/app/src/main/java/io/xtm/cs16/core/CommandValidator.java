package io.xtm.cs16.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Allow-list for user-defined and imported console commands. Anything that can load files, rebind keys,
 * change servers, send rcon or quit is rejected, because layouts are shared between people.
 */
public final class CommandValidator {
    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
        ("+forward +back +moveleft +moveright +jump +duck +speed +use +attack +attack2 +reload +showscores +voicerecord +left +right "
        + "slot1 slot2 slot3 slot4 slot5 slot6 slot7 slot8 slot9 slot10 invprev invnext lastinv drop impulse nightvision screenshot "
        + "messagemode messagemode2 toggleconsole escape chooseteam jointeam joinclass menuselect radio1 radio2 radio3 buy autobuy rebuy "
        + "glock usp p228 deagle elites fn57 m3 xm1014 mac10 tmp mp5 ump45 p90 galil famas ak47 m4a1 sg552 aug scout awp g3sg1 sg550 m249 "
        + "vest vesthelm defuser nvgs shield hegren flash sgren primammo secammo say say_team yb weapon_knife weapon_hegrenade "
        + "weapon_flashbang weapon_smokegrenade weapon_c4 weapon_awp weapon_ak47 weapon_m4a1 weapon_deagle spec_mode +commandmenu").split(" ")));

    /** Returns null when the command line is safe, otherwise a reason. */
    public static String check(String line) {
        if (line == null || line.trim().isEmpty()) return "empty command";
        if (line.length() > 160) return "command is too long";
        for (char c : line.toCharArray()) {
            if (c < 0x20 || c == '"' || c == '$' || c == '\\' || c == 0x7f) return "forbidden character";
        }
        for (String part : line.split(";", -1)) {
            String[] t = part.trim().split(" +");
            String name = t[0].toLowerCase(Locale.ROOT);
            if (name.isEmpty()) return "empty command";
            if (!ALLOWED.contains(name)) return "command not allowed: " + name;
            if (name.equals("say") || name.equals("say_team")) continue;
            for (int i = 1; i < t.length; i++) {
                if (!t[i].matches("[A-Za-z0-9_.\\-]{1,32}")) return "forbidden argument";
            }
        }
        return null;
    }
}
