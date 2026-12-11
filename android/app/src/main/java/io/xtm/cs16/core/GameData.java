package io.xtm.cs16.core;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Validation and safe import of the user's own game files (valve/ + cstrike/). */
public final class GameData {
    private static final long MAX_TOTAL = 6L << 30;

    public static final class Report {
        public final List<String> errors = new ArrayList<>(), warnings = new ArrayList<>(), maps = new ArrayList<>();
        public boolean ok() { return errors.isEmpty(); }
    }

    public static Report validate(File root) {
        Report r = new Report();
        File valve = child(root, "valve"), cs = child(root, "cstrike");
        if (valve == null) r.errors.add("پوشه valve پیدا نشد");
        if (cs == null) r.errors.add("پوشه cstrike پیدا نشد");
        if (valve != null) {
            requireFile(r, valve, "valve", "halflife.wad");
            if (child(valve, "gfx.wad") == null && child(valve, "pak0.pak") == null)
                r.warnings.add("valve/gfx.wad و valve/pak0.pak هیچ‌کدام پیدا نشد");
        }
        if (cs != null) {
            requireFile(r, cs, "cstrike", "liblist.gam");
            requireFile(r, cs, "cstrike", "cstrike.wad");
            File maps = child(cs, "maps");
            File[] list = maps == null ? null : maps.listFiles();
            if (list != null) {
                for (File f : list) {
                    String n = f.getName();
                    if (!n.toLowerCase(Locale.ROOT).endsWith(".bsp")) continue;
                    String map = n.substring(0, n.length() - 4);
                    if (f.length() == 0) r.warnings.add("نقشه خالی/خراب: " + n);
                    else if (validMapName(map)) r.maps.add(map);
                }
                java.util.Collections.sort(r.maps);
            }
            if (r.maps.isEmpty()) r.errors.add("هیچ نقشه‌ای در cstrike/maps نیست");
            File models = child(cs, "models");
            if (models == null || child(models, "player") == null) r.errors.add("پوشه cstrike/models/player پیدا نشد");
            if (child(cs, "sound") == null) r.warnings.add("پوشه cstrike/sound پیدا نشد");
            if (child(cs, "sprites") == null) r.warnings.add("پوشه cstrike/sprites پیدا نشد");
        }
        return r;
    }

    public static boolean validMapName(String m) { return m != null && m.matches("[A-Za-z0-9_\\-]{1,48}"); }

    private static void requireFile(Report r, File dir, String dirName, String name) {
        File f = child(dir, name);
        if (f == null || !f.isFile()) r.errors.add("فایل " + dirName + "/" + name + " پیدا نشد");
        else if (f.length() == 0) r.errors.add("فایل " + dirName + "/" + name + " خالی است (کپی ناقص)");
    }

    private static File child(File dir, String name) {
        File[] files = dir == null ? null : dir.listFiles();
        if (files != null) for (File f : files) if (f.getName().equalsIgnoreCase(name)) return f;
        return null;
    }

    /**
     * Maps a path from an archive or picked folder to a safe destination inside valve/ or cstrike/.
     * Returns null for anything outside those, for traversal attempts and for desktop executables.
     */
    public static String safeRelative(String path) {
        if (path == null || path.indexOf('\0') >= 0) return null;
        String[] parts = path.replace('\\', '/').split("/");
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..") || part.indexOf(':') >= 0) return null;
            if (out.length() == 0) {
                String top = part.toLowerCase(Locale.ROOT);
                if (top.equals("valve") || top.equals("cstrike")) out.append(top);
                continue; // wrapper folders such as "Half-Life/" are skipped
            }
            out.append('/').append(part);
        }
        String s = out.toString();
        if (s.indexOf('/') < 0) return null;
        String low = s.toLowerCase(Locale.ROOT);
        if (low.endsWith(".exe") || low.endsWith(".dll") || low.endsWith(".so") || low.endsWith(".dylib")) return null;
        return s;
    }

    public static int importZip(InputStream in, File root) throws IOException {
        int count = 0;
        long total = 0;
        byte[] buf = new byte[1 << 16];
        String base = root.getCanonicalPath() + File.separator;
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String rel = e.isDirectory() ? null : safeRelative(e.getName());
                if (rel == null) continue;
                File dst = new File(root, rel);
                if (!dst.getCanonicalPath().startsWith(base)) throw new IOException("Unsafe path in archive");
                File parent = dst.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
                try (OutputStream out = new FileOutputStream(dst)) {
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        total += n;
                        if (total > MAX_TOTAL) throw new IOException("Archive is too large");
                        out.write(buf, 0, n);
                    }
                }
                count++;
            }
        }
        return count;
    }
}
