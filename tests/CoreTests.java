import io.xtm.cs16.core.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/** Dependency-free tests of the platform-independent logic. Run with scripts/test.sh. */
public class CoreTests {
    static int passed, failed;

    static void check(String name, boolean ok) {
        if (ok) passed++;
        else { failed++; System.out.println("FAIL: " + name); }
    }

    static final class Rec implements TouchRouter.Sink {
        final List<String> log = new ArrayList<>();
        float yaw, pitch, fwd, side;
        int looks;
        public void command(String c) { log.add(c); }
        public void key(int k, boolean d) { log.add((d ? "k+" : "k-") + k); }
        public void look(float y, float p) { yaw += y; pitch += p; looks++; }
        public void move(float f, float s) { fwd = f; side = s; }
        public void panel(String n) { log.add("panel " + n); }
        public void haptic() { }
        int count(String s) { return Collections.frequency(log, s); }
    }

    static final float W = 2400, H = 1080;

    static float[] at(HudProfile p, String action) {
        for (HudButton b : p.buttons) if (b.value.equals(action)) return new float[]{b.x * W, b.y * H};
        throw new AssertionError("no button " + action);
    }

    static TouchRouter router(Rec r, HudProfile p) {
        TouchRouter t = new TouchRouter(r, p);
        t.setSize(W, H);
        r.log.clear();
        return t;
    }

    static void down(TouchRouter t, int id, float[] xy) { t.down(id, xy[0], xy[1], 0); }

    static void touch() {
        HudProfile p = Presets.create("Competitive");
        Rec r = new Rec();
        TouchRouter t = router(r, p);
        // move with stick + fire
        t.down(1, 300, 800, 0);
        t.move(1, 300, 500, 16);
        down(t, 2, at(p, "fire"));
        check("move+fire: moving", r.fwd > .9f && Math.abs(r.side) < .01f);
        check("move+fire: firing", r.count("+attack") == 1);
        check("move+fire: no camera", r.looks == 0);
        // move + look
        t.down(3, 1500, 400, 0);
        t.move(3, 1600, 420, 16);
        check("move+look", r.yaw < 0 && r.pitch > 0 && r.fwd > .9f);
        t.up(1, 20);
        check("stick release stops", r.fwd == 0 && r.side == 0);
        check("fire still held", r.count("-attack") == 0);
        t.up(2, 20);
        check("fire released", r.count("-attack") == 1);
        t.cancelAll();

        r = new Rec(); t = router(r, p);
        down(t, 1, at(p, "jump"));
        down(t, 2, at(p, "fire"));
        down(t, 3, at(p, "duck"));
        t.down(4, 300, 800, 0);
        t.move(4, 450, 800, 16);
        down(t, 5, at(p, "invnext"));
        check("five fingers", r.count("+jump") == 1 && r.count("+attack") == 1 && r.count("+duck") == 1
                && r.side > .5f && r.count("invnext") == 1);
        down(t, 6, at(p, "buy"));
        check("menu while moving", r.count("panel buy") == 1);
        t.cancelAll();
        check("cancel releases all", r.count("-jump") == 1 && r.count("-attack") == 1 && r.count("-duck") == 1 && r.side == 0);
        t.up(1, 1);
        check("no double release after cancel", r.count("-jump") == 1);

        // button drag never rotates the camera unless asked
        r = new Rec(); t = router(r, p);
        float[] j = at(p, "jump");
        down(t, 1, j);
        t.move(1, j[0] - 200, j[1], 16);
        check("button drag no look", r.looks == 0);
        t.up(1, 20);
        check("release after drag off", r.count("-jump") == 1);

        // reused pointer id without UP (lost event)
        r = new Rec(); t = router(r, p);
        down(t, 1, at(p, "duck"));
        t.down(1, 1500, 400, 5);
        check("lost up released", r.count("-duck") == 1);

        // slide W -> A
        HudProfile c = Presets.create("Classic CS");
        r = new Rec(); t = router(r, c);
        down(t, 1, at(c, "forward"));
        float[] a = at(c, "moveleft");
        t.move(1, a[0], a[1], 16);
        check("slide releases W, presses A", r.log.equals(Arrays.asList("+forward", "-forward", "+moveleft")));
        t.up(1, 20);
        check("slide release A", r.count("-moveleft") == 1);

        // two buttons bound to one action
        HudProfile two = Presets.create("Three Finger");
        r = new Rec(); t = router(r, two);
        List<HudButton> fires = new ArrayList<>();
        for (HudButton b : two.buttons) if (b.value.equals("fire")) fires.add(b);
        t.down(1, fires.get(0).x * W, fires.get(0).y * H, 0);
        t.down(2, fires.get(1).x * W, fires.get(1).y * H, 0);
        t.up(1, 5);
        check("refcount keeps firing", r.count("+attack") == 1 && r.count("-attack") == 0);
        t.up(2, 6);
        check("refcount releases", r.count("-attack") == 1);

        // toggle, repeat, tap, key, mouse, command
        HudProfile q = new HudProfile();
        HudButton b = new HudButton(); b.id = "t"; b.value = "walk"; b.behavior = "toggle"; q.buttons.add(b);
        r = new Rec(); t = router(r, q);
        t.down(1, W / 2, H / 2, 0); t.up(1, 10);
        check("toggle on", r.count("+speed") == 1 && r.count("-speed") == 0);
        t.down(1, W / 2, H / 2, 20); t.up(1, 30);
        check("toggle off", r.count("-speed") == 1);
        b.behavior = "repeat"; b.value = "fire"; b.repeatMs = 100;
        r.log.clear();
        t.down(1, W / 2, H / 2, 0);
        for (int ms = 0; ms <= 200; ms += 10) t.tick(ms);
        t.up(1, 210);
        check("repeat pulses", r.count("+attack") >= 2 && r.count("+attack") == r.count("-attack"));
        b.behavior = "tap"; r.log.clear();
        t.down(1, W / 2, H / 2, 0); t.up(1, 5);
        check("tap held briefly", r.count("-attack") == 0);
        t.tick(100);
        check("tap released", r.count("-attack") == 1);
        b.behavior = "hold"; b.type = "key"; b.value = "f1"; r.log.clear();
        t.down(1, W / 2, H / 2, 0); t.up(1, 5);
        check("keyboard key", r.log.equals(Arrays.asList("k+135", "k-135")));
        b.type = "mouse"; b.value = "wheelup"; r.log.clear();
        t.down(1, W / 2, H / 2, 0); t.up(1, 5);
        check("mouse wheel", r.log.equals(Arrays.asList("k+240", "k-240")));
        b.type = "command"; b.value = "quit"; r.log.clear();
        t.down(1, W / 2, H / 2, 0); t.up(1, 5);
        check("unsafe command never sent", r.log.isEmpty());

        // invert Y and dead zone
        q.invertY = true;
        r = new Rec(); t = router(r, q);
        t.down(1, 2000, 200, 0); t.move(1, 2000, 300, 16);
        check("invert Y", r.pitch < 0);
        t.down(2, 200, 800, 0); t.move(2, 205, 800, 16);
        check("dead zone", r.side == 0);
        b.visible = false;
        check("hidden button ignored", t.hit(W / 2, H / 2) == null);
    }

    static boolean rejects(String json) {
        try { ProfileCodec.decode(json); return false; } catch (IllegalArgumentException e) { return true; }
    }

    static void profiles() throws IOException {
        for (String n : Presets.NAMES) {
            HudProfile p = Presets.create(n);
            String s = ProfileCodec.encode(p);
            check("round trip " + n, ProfileCodec.encode(ProfileCodec.decode(s)).equals(s));
            boolean onScreen = true;
            for (HudButton b : p.buttons) onScreen &= b.x > 0 && b.x < 1 && b.y > 0 && b.y < 1;
            check("on screen " + n, onScreen);
        }
        check("reject garbage", rejects("hello") && rejects("") && rejects("{\"format\":\"x\"}") && rejects("[1,2]"));
        check("reject deep nesting", rejects(new String(new char[100000]).replace('\0', '[')));
        String head = "{\"format\":\"xtm-hud\",\"version\":1,\"buttons\":[";
        check("reject rcon", rejects(head + "{\"id\":\"a\",\"type\":\"command\",\"value\":\"rcon x\"}]}"));
        check("reject injection", rejects(head + "{\"id\":\"a\",\"type\":\"command\",\"value\":\"drop;quit\"}]}"));
        check("reject bad id", rejects(head + "{\"id\":\"../a\",\"value\":\"jump\"}]}"));
        HudButton b = ProfileCodec.decode(head + "{\"id\":\"a\",\"value\":\"jump\",\"x\":99,\"w\":-4,\"image\":\"../../x.png\"}]}").buttons.get(0);
        check("clamped", b.x == 1 && b.w == .04f && b.image.isEmpty());
        check("hex", ProfileCodec.parseColor("#FF8738") == 0xFFFF8738 && ProfileCodec.parseColor("80000000") == 0x80000000
                && ProfileCodec.parseColor("red") == null);
        for (String bad : new String[]{"quit", "exec a.cfg", "bind w quit", "alias x quit", "connect 1.2.3.4",
                "say hi\nquit", "drop;;", "say \"a\"", "unbindall"}) check("blocked " + bad, CommandValidator.check(bad) != null);
        for (String good : new String[]{"drop", "impulse 100", "say gg wp", "buy;menuselect 4", "yb add"})
            check("allowed " + good, CommandValidator.check(good) == null);
        boolean actionsSafe = true;
        for (Actions.Action a : Actions.all().values()) if (!a.command.startsWith("ui:")) actionsSafe &= CommandValidator.check(a.command) == null;
        for (String[][] cat : Actions.BUY) for (int i = 1; i < cat.length; i++) actionsSafe &= CommandValidator.check(cat[i][1]) == null;
        check("built-in commands pass validator", actionsSafe);

        File dir = Files.createTempDirectory("xtm").toFile();
        ProfileStore s = new ProfileStore(dir);
        check("presets seeded", s.list().size() == 10);
        HudProfile p = s.add(Presets.create("Custom"));
        s.setActive(p.id);
        p.name = "mine"; s.save(p);
        check("persisted", new ProfileStore(dir).active().name.equals("mine"));
        p.name = "mine2"; s.save(p);
        Files.write(new File(dir, p.id + ".json").toPath(), "{broken".getBytes());
        check("backup recovery", s.load(p.id).name.equals("mine"));
        check("duplicate", s.duplicate(p.id).name.equals("mine copy"));
        int n = s.list().size();
        check("delete", s.delete(p.id) && s.list().size() == n - 1 && s.active() != null);
        check("traversal id", s.load("../x") == null);
    }

    static byte[] zip(String... names) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            for (String n : names) { z.putNextEntry(new ZipEntry(n)); z.write(1); }
        }
        return out.toByteArray();
    }

    static void data() throws IOException {
        File root = Files.createTempDirectory("game").toFile();
        check("missing data", !GameData.validate(root).ok());
        check("nonexistent dir", !GameData.validate(new File(root, "nope")).ok());
        int n = GameData.importZip(new ByteArrayInputStream(zip("Half-Life/valve/halflife.wad", "Half-Life/CStrike/liblist.gam",
                "cstrike/cstrike.wad", "cstrike/maps/de_dust2.bsp", "cstrike/models/player/a.mdl",
                "cstrike/../../evil.txt", "../evil2", "cstrike/dlls/mp.dll", "readme.txt")), root);
        check("zip imported only safe files", n == 5);
        check("no traversal", !new File(root.getParentFile(), "evil.txt").exists());
        GameData.Report r = GameData.validate(root);
        check("valid data", r.ok() && r.maps.equals(Collections.singletonList("de_dust2")));
        new FileOutputStream(new File(root, "cstrike/cstrike.wad")).close();
        check("empty file reported", !GameData.validate(root).ok());
    }

    static void network() throws Exception {
        check("address", ServerQuery.parse("1.2.3.4:27016").getPort() == 27016 && ServerQuery.parse("example.com").getPort() == 27015);
        check("bad address", ServerQuery.parse("a b") == null && ServerQuery.parse("x:99999") == null
                && ServerQuery.parse("1.1.1.1;quit") == null);
        boolean threw = false;
        try { EngineConfig.launchArgs("de_dust2;quit", true, 10); } catch (IllegalArgumentException e) { threw = true; }
        check("bad map rejected", threw);
        check("offline args", Arrays.asList(EngineConfig.launchArgs("de_dust2", true, 10)).contains("@yapb"));
        check("goldsrc connect", String.join(" ", EngineConfig.connectArgs("1.2.3.4:27015", true, "192.168.1.2:27420"))
                .endsWith("+cl_ticket_generator steam +cl_steam_broker_addr 192.168.1.2:27420 +connect 1.2.3.4:27015 gs"));
        check("xash connect", String.join(" ", EngineConfig.connectArgs("1.2.3.4", false, "x")).endsWith("+connect 1.2.3.4"));
        threw = false;
        try { EngineConfig.connectArgs("1.2.3.4;quit", true, ""); } catch (IllegalArgumentException e) { threw = true; }
        check("bad server rejected", threw);
        check("cvar format", EngineConfig.command("gamma", 2.5f).equals("gamma 2.50") && EngineConfig.command("fps_max", 90).equals("fps_max 90"));
        // fake server on loopback with the challenge handshake
        try (DatagramSocket srv = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"))) {
            Thread th = new Thread(() -> {
                try {
                    for (int i = 0; i < 2; i++) {
                        DatagramPacket in = new DatagramPacket(new byte[256], 256);
                        srv.receive(in);
                        ByteArrayOutputStream o = new ByteArrayOutputStream();
                        o.write(new byte[]{-1, -1, -1, -1});
                        if (i == 0) o.write(new byte[]{'A', 1, 2, 3, 4});
                        else {
                            o.write(new byte[]{'I', 48});
                            o.write("Test\0de_dust2\0cstrike\0CS\0".getBytes(StandardCharsets.US_ASCII));
                            o.write(new byte[]{10, 0, 5, 16, 2, 'd', 'l', 0, 0});
                        }
                        srv.send(new DatagramPacket(o.toByteArray(), o.size(), in.getSocketAddress()));
                    }
                } catch (IOException ignored) { }
            });
            th.start();
            ServerQuery.Info i = ServerQuery.query("127.0.0.1:" + srv.getLocalPort(), 2000);
            check("A2S query (loopback fake)", i.name.equals("Test") && i.map.equals("de_dust2") && i.players == 5 && i.maxPlayers == 16);
        }
    }

    public static void main(String[] args) throws Exception {
        touch();
        profiles();
        data();
        network();
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
