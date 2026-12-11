package io.xtm.cs16.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** One JSON file per profile, written atomically with a backup of the previous version. */
public final class ProfileStore {
    private final File dir;

    public ProfileStore(File dir) {
        this.dir = dir;
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException("Cannot create " + dir);
        if (list().isEmpty()) {
            for (String n : Presets.NAMES) {
                try { add(Presets.create(n)); } catch (IOException e) { throw new IllegalStateException(e); }
            }
        }
    }

    public List<HudProfile> list() {
        List<HudProfile> out = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files == null) return out;
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        for (File f : files) {
            if (!f.getName().endsWith(".json")) continue;
            HudProfile p = load(f.getName().substring(0, f.getName().length() - 5));
            if (p != null) out.add(p);
        }
        return out;
    }

    /** Returns null if neither the file nor its backup can be read. */
    public HudProfile load(String id) {
        if (!validId(id)) return null;
        for (File f : new File[]{new File(dir, id + ".json"), new File(dir, id + ".bak")}) {
            try (InputStream in = new FileInputStream(f)) {
                HudProfile p = ProfileCodec.decode(readText(in));
                p.id = id;
                return p;
            } catch (IOException | IllegalArgumentException ignored) {
                // fall through to the backup
            }
        }
        return null;
    }

    public void save(HudProfile p) throws IOException {
        if (!validId(p.id)) throw new IOException("Bad profile id");
        File target = new File(dir, p.id + ".json");
        File tmp = new File(dir, p.id + ".tmp");
        write(tmp, ProfileCodec.encode(p));
        File bak = new File(dir, p.id + ".bak");
        if (target.exists()) {
            bak.delete();
            if (!target.renameTo(bak)) throw new IOException("Cannot back up profile");
        }
        if (!tmp.renameTo(target)) throw new IOException("Cannot save profile");
    }

    public HudProfile add(HudProfile p) throws IOException {
        int n = 1;
        while (new File(dir, id(n) + ".json").exists()) n++;
        p.id = id(n);
        save(p);
        return p;
    }

    public HudProfile duplicate(String id) throws IOException {
        HudProfile p = load(id);
        if (p == null) throw new IOException("Profile not found");
        p.name = p.name + " copy";
        return add(p);
    }

    public boolean delete(String id) {
        if (!validId(id) || list().size() <= 1) return false;
        new File(dir, id + ".bak").delete();
        boolean ok = new File(dir, id + ".json").delete();
        if (id.equals(activeId())) setActive(list().get(0).id);
        return ok;
    }

    public HudProfile active() {
        HudProfile p = load(activeId());
        if (p != null) return p;
        List<HudProfile> all = list();
        return all.isEmpty() ? Presets.create("Classic CS") : all.get(0);
    }

    public String activeId() {
        try (InputStream in = new FileInputStream(new File(dir, "active"))) {
            return readText(in).trim();
        } catch (IOException e) {
            return "";
        }
    }

    public void setActive(String id) {
        try { write(new File(dir, "active"), id); } catch (IOException ignored) { }
    }

    private static String id(int n) { return String.format("p%03d", n); }

    private static boolean validId(String id) { return id != null && id.matches("p\\d{3,6}"); }

    private static void write(File f, String text) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
    }

    /** Reads at most 512 KiB of UTF-8. */
    public static String readText(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > 512 * 1024) throw new IOException("File is too large");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
