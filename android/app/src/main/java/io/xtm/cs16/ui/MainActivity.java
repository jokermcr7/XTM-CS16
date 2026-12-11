package io.xtm.cs16.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

import io.xtm.cs16.core.EngineConfig;
import io.xtm.cs16.core.GameData;
import io.xtm.cs16.core.HudProfile;
import io.xtm.cs16.core.Presets;
import io.xtm.cs16.core.ProfileCodec;
import io.xtm.cs16.core.ProfileStore;
import io.xtm.cs16.core.ServerQuery;
import io.xtm.cs16.game.GameActivity;
import io.xtm.cs16.game.HudEditor;
import io.xtm.cs16.game.Images;

public class MainActivity extends Activity implements HudEditor.Host {
    private static final int PICK_FOLDER = 1, PICK_ZIP = 2, EXPORT = 3, IMPORT = 4, PICK_IMAGE = 5;

    private ProfileStore store;
    private SharedPreferences prefs;
    private LinearLayout content;
    private HudEditor editor;
    private Runnable screen;
    private String exportId;
    private TextView progress;
    private volatile boolean busy;

    /** Game files live in app-specific storage, so no storage permission is needed. */
    public static File gameRoot(Context c) {
        File base = c.getExternalFilesDir(null);
        File root = new File(base != null ? base : c.getFilesDir(), "game");
        root.mkdirs();
        return root;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new ProfileStore(new File(getFilesDir(), "profiles"));
        prefs = getSharedPreferences("xtm", MODE_PRIVATE);
        TextView splash = Ui.text(this, "XTM\nCS16", 44, Ui.ORANGE);
        splash.setGravity(Gravity.CENTER);
        splash.setBackgroundColor(Ui.BG);
        splash.setAlpha(0);
        setContentView(splash);
        splash.animate().alpha(1).setDuration(500);
        splash.postDelayed(this::showMain, 800);
    }

    private void showMain() {
        if (isFinishing() || isDestroyed()) return;
        editor = null;
        LinearLayout root = Ui.row(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);
        LinearLayout nav = Ui.column(this);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        nav.addView(Ui.title(this, "XTM CS16"));
        nav(nav, "خانه", this::home);
        nav(nav, "کتابخانه بازی", this::library);
        nav(nav, "سرورها", this::servers);
        nav(nav, "فایل‌های بازی", this::files);
        nav(nav, "تنظیمات بازی", this::gameSettings);
        nav(nav, "گرافیک", () -> engineOptions("graphics", "تنظیمات گرافیکی"));
        nav(nav, "صدا", () -> engineOptions("audio", "تنظیمات صدا"));
        nav(nav, "کنترل‌ها", this::controls);
        nav(nav, "ویرایشگر HUD", this::openEditor);
        nav(nav, "پروفایل‌ها", this::profiles);
        nav(nav, "گزارش خطا", this::logs);
        nav(nav, "درباره", this::about);
        android.widget.ScrollView side = Ui.scroll(nav);
        side.setBackgroundColor(Ui.SURFACE);
        root.addView(side, new LinearLayout.LayoutParams(Ui.dp(this, 190), -1));
        content = Ui.column(this);
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 24));
        root.addView(Ui.scroll(content), new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);
        show(screen != null ? screen : this::home);
    }

    private void nav(LinearLayout nav, String label, Runnable r) {
        Ui.add(nav, Ui.button(this, label, false, () -> show(r)), true);
    }

    private void show(Runnable r) {
        content.removeAllViews();
        content.setAlpha(0);
        content.animate().alpha(1).setDuration(160);
        r.run();
    }

    private void page(Runnable self, String title) {
        screen = self;
        content.addView(Ui.title(this, title));
    }

    private TextView line(String s) { return Ui.add(content, Ui.text(this, s, 14, Ui.TEXT), true); }

    private void action(String label, boolean primary, Runnable r) {
        Ui.add(content, Ui.button(this, label, primary, r), false);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---- launching ---------------------------------------------------------

    private void play(String map, String server) {
        if (busy) {
            toast("کپی فایل‌ها هنوز تمام نشده");
            return;
        }
        GameData.Report r = GameData.validate(gameRoot(this));
        if (!r.ok()) {
            toast("فایل‌های بازی کامل نیست");
            show(this::files);
            return;
        }
        try {
            String[] args = server != null
                    ? EngineConfig.connectArgs(server, prefs.getBoolean("goldsrc", false), prefs.getString("broker", ""))
                    : EngineConfig.launchArgs(map, prefs.getBoolean("bots", true), prefs.getInt("maxPlayers", 16));
            startActivity(new Intent(this, GameActivity.class).putExtra("args", args));
        } catch (IllegalArgumentException e) {
            toast(e.getMessage());
        }
    }

    // ---- screens -----------------------------------------------------------

    private void home() {
        page(this::home, "آماده نبرد");
        GameData.Report r = GameData.validate(gameRoot(this));
        line(r.ok() ? "✔ فایل‌های بازی آماده است — " + r.maps.size() + " نقشه" : "✖ فایل‌های بازی هنوز وارد نشده یا ناقص است");
        line("پروفایل فعال: " + store.active().name);
        if (!r.ok()) action("آماده‌سازی فایل‌های بازی", true, () -> show(this::files));
        else {
            action("▶ اجرای بازی (منوی موتور)", true, () -> play(null, null));
            action("بازی آفلاین / انتخاب نقشه", false, () -> show(this::library));
            String last = prefs.getString("lastServer", "");
            if (!last.isEmpty()) action("اتصال مجدد به " + last, false, () -> play(null, last));
        }
    }

    private void library() {
        page(this::library, "Counter-Strike — نقشه‌های محلی");
        GameData.Report r = GameData.validate(gameRoot(this));
        if (!r.ok()) {
            line("ابتدا فایل‌های بازی را وارد کنید.");
            return;
        }
        for (String map : r.maps) action("▶ " + map, false, () -> play(map, null));
    }

    private void files() {
        page(this::files, "آماده‌سازی فایل‌های بازی");
        line("فقط فایل‌های نسخه‌ای که قانونی دارید. پوشه Half-Life (شامل valve و cstrike) یا فایل ZIP همان دو پوشه را انتخاب کنید.");
        progress = line("");
        action("انتخاب پوشه", true, () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_FOLDER));
        action("وارد کردن ZIP", false, () -> open(PICK_ZIP, "*/*"));
        line("مقصد: " + gameRoot(this).getAbsolutePath());
        GameData.Report r = GameData.validate(gameRoot(this));
        for (String e : r.errors) Ui.add(content, Ui.text(this, "✖ " + e, 14, 0xFFFF5A5A), true);
        for (String w : r.warnings) Ui.add(content, Ui.text(this, "⚠ " + w, 14, 0xFFFFC040), true);
        if (r.ok()) line("✔ ساختار فایل‌ها معتبر است (" + r.maps.size() + " نقشه).");
    }

    private void gameSettings() {
        page(this::gameSettings, "تنظیمات بازی");
        EditText nick = Ui.input(this, "نام بازیکن", prefs.getString("nick", ""));
        Ui.add(content, nick, true);
        action("ذخیره نام", false, () -> {
            prefs.edit().putString("nick", nick.getText().toString().trim()).apply();
            toast("ذخیره شد");
        });
        boolean bots = prefs.getBoolean("bots", true);
        action("ربات‌ها (YaPB): " + (bots ? "روشن" : "خاموش"), false, () -> {
            prefs.edit().putBoolean("bots", !bots).apply();
            show(this::gameSettings);
        });
        line("در بازی، دکمه سفارشی با دستور «yb add» یک ربات اضافه می‌کند.");
        content.addView(Ui.slider(this, "حداکثر بازیکن", 2, 32, 1, prefs.getInt("maxPlayers", 16),
                v -> prefs.edit().putInt("maxPlayers", (int) v).apply()));
    }

    private void engineOptions(String group, String title) {
        page(() -> engineOptions(group, title), title);
        for (EngineConfig.Option o : EngineConfig.OPTIONS) {
            if (!o.group.equals(group)) continue;
            content.addView(Ui.slider(this, o.title, o.min, o.max, o.step, prefs.getFloat("cvar_" + o.cvar, o.def),
                    v -> prefs.edit().putFloat("cvar_" + o.cvar, v).apply()));
        }
        line("تنظیمات در اجرای بعدی بازی اعمال می‌شود.");
    }

    private interface ProfileSet { void set(float v); }

    private void tune(HudProfile p, String name, float min, float max, float step, float value, ProfileSet set) {
        content.addView(Ui.slider(this, name, min, max, step, value, v -> {
            set.set(v);
            save(p);
        }));
    }

    private void save(HudProfile p) {
        try {
            store.save(p);
        } catch (IOException e) {
            toast("ذخیره نشد: " + e.getMessage());
        }
    }

    private void controls() {
        page(this::controls, "تنظیمات کنترل");
        HudProfile p = store.active();
        line("پروفایل: " + p.name);
        tune(p, "حساسیت دوربین", .1f, 4, .05f, p.lookSens, v -> p.lookSens = v);
        tune(p, "حساسیت افقی", .1f, 3, .05f, p.sensX, v -> p.sensX = v);
        tune(p, "حساسیت عمودی", .1f, 3, .05f, p.sensY, v -> p.sensY = v);
        tune(p, "حساسیت اسکوپ", .1f, 2, .05f, p.scopeSens, v -> p.scopeSens = v);
        tune(p, "حساسیت حرکت", .2f, 3, .1f, p.moveSens, v -> p.moveSens = v);
        tune(p, "سرعت چرخش (دکمه Turn)", 30, 720, 10, p.turnSpeed, v -> p.turnSpeed = v);
        tune(p, "شتاب حرکت انگشت", 0, 2, .1f, p.acceleration, v -> p.acceleration = v);
        tune(p, "Dead Zone", 0, .5f, .02f, p.deadZone, v -> p.deadZone = v);
        tune(p, "شفافیت کنترل‌ها", .1f, 1, .05f, p.opacity, v -> p.opacity = v);
        tune(p, "عرض ناحیه حرکت", .1f, .6f, .05f, p.moveZone, v -> p.moveZone = v);
        tune(p, "عرض ناحیه نگاه", .2f, .9f, .05f, p.lookZone, v -> p.lookZone = v);
        tune(p, "شعاع جوی‌استیک", .06f, .4f, .01f, p.stickRadius, v -> p.stickRadius = v);
        tune(p, "مدت لرزش ms", 1, 100, 1, p.vibrateMs, v -> p.vibrateMs = (int) v);
        action("Invert Y: " + (p.invertY ? "روشن" : "خاموش"), false, () -> {
            p.invertY = !p.invertY;
            save(p);
            show(this::controls);
        });
        action("لرزش لمس: " + (p.vibrate ? "روشن" : "خاموش"), false, () -> {
            p.vibrate = !p.vibrate;
            save(p);
            show(this::controls);
        });
    }

    private void openEditor() {
        editor = new HudEditor(this, store, store.active(), this);
        editor.setBackgroundColor(Ui.BG);
        setContentView(editor);
    }

    private void profiles() {
        page(this::profiles, "پروفایل‌های HUD");
        action("+ پروفایل جدید", true, () -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("طرح آماده")
                .setItems(Presets.NAMES, (d, i) -> {
                    try {
                        store.setActive(store.add(Presets.create(Presets.NAMES[i])).id);
                    } catch (IOException e) {
                        toast(e.getMessage());
                    }
                    show(this::profiles);
                }).show());
        action("Import از فایل", false, () -> open(IMPORT, "*/*"));
        String active = store.active().id;
        for (HudProfile p : store.list()) {
            LinearLayout row = Ui.row(this);
            Ui.add(row, Ui.button(this, (p.id.equals(active) ? "● " : "○ ") + p.name, p.id.equals(active), () -> {
                store.setActive(p.id);
                show(this::profiles);
            }), false);
            Ui.add(row, Ui.button(this, "نام", false, () -> rename(p)), false);
            Ui.add(row, Ui.button(this, "کپی", false, () -> {
                try {
                    store.duplicate(p.id);
                } catch (IOException e) {
                    toast(e.getMessage());
                }
                show(this::profiles);
            }), false);
            Ui.add(row, Ui.button(this, "Export", false, () -> {
                exportId = p.id;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, "xtm-hud-" + p.id + ".json");
                startActivityForResult(i, EXPORT);
            }), false);
            Ui.add(row, Ui.button(this, "حذف", false, () -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setMessage("پروفایل «" + p.name + "» حذف شود؟")
                    .setPositiveButton("حذف", (d, w) -> {
                        store.delete(p.id);
                        show(this::profiles);
                    })
                    .setNegativeButton("لغو", null).show()), false);
            android.widget.HorizontalScrollView s = new android.widget.HorizontalScrollView(this);
            s.addView(row);
            content.addView(s);
        }
    }

    private void rename(HudProfile p) {
        EditText input = Ui.input(this, "نام", p.name);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("تغییر نام")
                .setView(input)
                .setPositiveButton("تأیید", (d, w) -> {
                    String n = input.getText().toString().trim();
                    if (!n.isEmpty()) {
                        p.name = n.length() > 40 ? n.substring(0, 40) : n;
                        save(p);
                    }
                    show(this::profiles);
                })
                .setNegativeButton("لغو", null).show();
    }

    private void servers() {
        page(this::servers, "سرورهای Counter-Strike 1.6");
        EditText address = Ui.input(this, "IP:Port", prefs.getString("lastServer", ""));
        Ui.add(content, address, true);
        action("اتصال", true, () -> connect(address.getText().toString().trim()));
        action("افزودن به علاقه‌مندی‌ها", false, () -> {
            String a = address.getText().toString().trim();
            if (ServerQuery.parse(a) == null) {
                toast("آدرس نامعتبر");
                return;
            }
            String list = prefs.getString("servers", "");
            if (!("\n" + list).contains("\n" + a + "\n")) prefs.edit().putString("servers", list + a + "\n").apply();
            show(this::servers);
        });
        boolean gs = prefs.getBoolean("goldsrc", false);
        action("پروتکل: " + (gs ? "GoldSrc (سرورهای CS 1.6 معمولی)" : "Xash3D"), false, () -> {
            prefs.edit().putBoolean("goldsrc", !gs).apply();
            show(this::servers);
        });
        if (gs) {
            EditText broker = Ui.input(this, "آدرس steam-broker (اختیاری) IP:Port", prefs.getString("broker", ""));
            Ui.add(content, broker, true);
            action("ذخیره broker", false, () -> {
                prefs.edit().putString("broker", broker.getText().toString().trim()).apply();
                toast("ذخیره شد");
            });
            line("سرورهای Steam بدون steam-broker (روی کامپیوتر، با مالکیت Half-Life) اتصال را رد می‌کنند.");
        }
        line("فهرست سرورهای اینترنتی از منوی خود بازی در دسترس است.");
        for (String a : prefs.getString("servers", "").split("\n")) {
            if (a.isEmpty()) continue;
            TextView info = line(a + " — در حال بررسی…");
            query(a, info);
            LinearLayout row = Ui.row(this);
            Ui.add(row, Ui.button(this, "اتصال", false, () -> connect(a)), false);
            Ui.add(row, Ui.button(this, "تازه‌سازی", false, () -> query(a, info)), false);
            Ui.add(row, Ui.button(this, "حذف", false, () -> {
                String list = ("\n" + prefs.getString("servers", "")).replace("\n" + a + "\n", "\n").substring(1);
                prefs.edit().putString("servers", list).apply();
                show(this::servers);
            }), false);
            content.addView(row);
        }
    }

    private void connect(String address) {
        if (ServerQuery.parse(address) == null) {
            toast("آدرس نامعتبر");
            return;
        }
        prefs.edit().putString("lastServer", address).apply();
        play(null, address);
    }

    private void query(String address, TextView out) {
        new Thread(() -> {
            String text;
            try {
                ServerQuery.Info i = ServerQuery.query(address, 2500);
                text = address + " — " + i.name + "\nنقشه: " + i.map + "  بازیکن: " + i.players + "/" + i.maxPlayers
                        + "  Ping: " + i.pingMs + "ms";
            } catch (IOException | RuntimeException e) {
                text = address + " — پاسخی دریافت نشد";
            }
            String result = text;
            runOnUiThread(() -> out.setText(result));
        }).start();
    }

    private void logs() {
        page(this::logs, "گزارش خطا و اجرای موتور");
        StringBuilder all = new StringBuilder();
        appendTail(all, new File(gameRoot(this), "engine.log"));
        File[] crashes = new File(getFilesDir(), "crashes").listFiles();
        if (crashes != null) for (File f : crashes) appendTail(all, f);
        String text = all.length() == 0 ? "هنوز گزارشی ثبت نشده." : all.toString();
        action("اشتراک‌گذاری گزارش", false, () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "گزارش")));
        line(text).setTextIsSelectable(true);
    }

    private static void appendTail(StringBuilder out, File f) {
        if (!f.isFile()) return;
        try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
            byte[] data = new byte[(int) Math.min(in.length(), 12000)];
            in.seek(in.length() - data.length);
            in.readFully(data);
            out.append("===== ").append(f.getName()).append(" =====\n")
                    .append(new String(data, StandardCharsets.UTF_8)).append('\n');
        } catch (IOException ignored) {
            // unreadable logs are skipped
        }
    }

    private void about() {
        page(this::about, "درباره XTM CS16");
        String version = "?";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            // own package always exists
        }
        line("نسخه " + version);
        line("موتور: Xash3D FWGS (GPL-3.0+)\nکلاینت: CS16Client (GPL-2.0+)\nSDL2 (zlib) — ReGameDLL_CS (MIT) — YaPB (Unlicense)");
        line("این برنامه وابسته به Valve نیست و هیچ فایل بازی در آن وجود ندارد.");
    }

    // ---- documents ---------------------------------------------------------

    private void open(int request, String type) {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type), request);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == PICK_FOLDER) importFiles(() -> {
                String id = DocumentsContract.getTreeDocumentId(uri);
                String name = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1);
                return copyTree(uri, id, name, 0);
            });
            else if (request == PICK_ZIP) importFiles(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    return GameData.importZip(in, gameRoot(this));
                }
            });
            else if (request == EXPORT) {
                HudProfile p = store.load(exportId);
                if (p == null) throw new IOException("profile missing");
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(ProfileCodec.encode(p).getBytes(StandardCharsets.UTF_8));
                }
                toast("Export شد");
            } else if (request == IMPORT) {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    store.add(ProfileCodec.decode(ProfileStore.readText(in)));
                }
                toast("Import شد");
                show(this::profiles);
            } else if (request == PICK_IMAGE && editor != null) {
                editor.imagePicked(Images.importImage(this, uri));
            }
        } catch (IOException | RuntimeException e) {
            toast("خطا: " + e.getMessage());
        }
    }

    private interface Importer { int run() throws IOException; }

    private void importFiles(Importer importer) {
        if (busy) return;
        busy = true;
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (progress != null) progress.setText("در حال کپی… برنامه را نبندید");
        new Thread(() -> {
            String message;
            try {
                int n = importer.run();
                message = n == 0 ? "هیچ فایلی از valve یا cstrike پیدا نشد" : n + " فایل کپی شد";
            } catch (IOException | RuntimeException e) {
                message = "کپی ناموفق: " + e.getMessage();
            }
            String result = message;
            runOnUiThread(() -> {
                busy = false;
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                toast(result);
                if (editor == null && content != null) show(this::files);
            });
        }).start();
    }

    private int copyTree(Uri tree, String documentId, String path, int depth) throws IOException {
        if (depth > 12) return 0;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId);
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE};
        int count = 0;
        try (Cursor c = getContentResolver().query(children, columns, null, null, null)) {
            if (c == null) throw new IOException("پوشه خوانده نشد");
            while (c.moveToNext()) {
                String id = c.getString(0), child = path + "/" + c.getString(1);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    // do not walk unrelated folders: below depth 1 only valve/ and cstrike/ matter
                    if (depth < 1 || GameData.safeRelative(child + "/x") != null) count += copyTree(tree, id, child, depth + 1);
                    continue;
                }
                String rel = GameData.safeRelative(child);
                if (rel == null) continue;
                File target = new File(gameRoot(this), rel);
                File parent = target.getParentFile();
                if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
                Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                try (InputStream in = getContentResolver().openInputStream(doc); OutputStream out = new FileOutputStream(target)) {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                count++;
                if (count % 50 == 0) {
                    String shown = rel;
                    runOnUiThread(() -> {
                        if (progress != null) progress.setText("در حال کپی… " + shown);
                    });
                }
            }
        }
        return count;
    }

    // ---- HudEditor.Host ----------------------------------------------------

    @Override
    public void pickImage() { open(PICK_IMAGE, "image/*"); }

    @Override
    public void editorClosed(HudProfile profile) { showMain(); }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (editor != null) showMain();
        else super.onBackPressed();
    }
}
