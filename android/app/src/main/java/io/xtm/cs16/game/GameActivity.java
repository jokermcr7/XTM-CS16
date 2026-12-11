package io.xtm.cs16.game;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.Log;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import io.xtm.cs16.core.Actions;
import io.xtm.cs16.core.EngineConfig;
import io.xtm.cs16.core.HudProfile;
import io.xtm.cs16.core.KeyCodes;
import io.xtm.cs16.core.ProfileStore;
import io.xtm.cs16.core.TouchRouter;
import io.xtm.cs16.ui.Ui;

/**
 * Hosts the Xash3D engine (SDL) with the XTM touch overlay on top. Runs in its own process because the engine
 * keeps global state and has to be torn down with System.exit().
 * The private JNI methods below are looked up by name from engine/platform/android and filesystem/android.c.
 */
public class GameActivity extends SDLActivity implements TouchRouter.Sink, HudEditor.Host, Choreographer.FrameCallback {
    private static final String TAG = "XtmGame";
    private static final int PICK_IMAGE = 41;

    private volatile float[] insets = new float[4];
    private ProfileStore store;
    private HudProfile profile;
    private TouchRouter router;
    private HudView hud;
    private HudEditor editor;
    private LinearLayout panel;
    private TextView escape, status;
    private int lastDest = -1, lastState = -1;
    private long statusHideAt;
    private boolean resumed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (mBrokenLibraries || mLayout == null) return; // SDL already shows the load error

        if (Build.VERSION.SDK_INT >= 28 && mSurface != null) {
            mSurface.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateInsets(v, v.getRootWindowInsets()));
        }
        store = new ProfileStore(new File(getFilesDir(), "profiles"));
        profile = store.active();
        router = new TouchRouter(this, profile);
        hud = new HudView(this, profile);
        hud.setRouter(router);
        mLayout.addView(hud, new android.widget.RelativeLayout.LayoutParams(-1, -1));

        escape = Ui.text(this, "  ✕ ESC  ", 16, Ui.TEXT);
        escape.setBackground(Ui.shape(this, 0xC0111A24, Ui.ORANGE));
        escape.setOnClickListener(v -> tapKey(KeyCodes.code("escape")));
        escape.setVisibility(View.GONE);
        status = Ui.text(this, "", 13, Ui.BLUE);
        addTop(escape, Gravity.TOP | Gravity.RIGHT);
        addTop(status, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    }

    private void addTop(View v, int gravity) {
        android.widget.RelativeLayout.LayoutParams p = new android.widget.RelativeLayout.LayoutParams(-2, -2);
        p.addRule((gravity & Gravity.RIGHT) == Gravity.RIGHT ? android.widget.RelativeLayout.ALIGN_PARENT_RIGHT
                : android.widget.RelativeLayout.CENTER_HORIZONTAL);
        p.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), 0);
        mLayout.addView(v, p);
    }

    // ---- engine start-up -------------------------------------------------

    @Override
    protected String[] getLibraries() { return new String[]{"SDL2", "xash"}; }

    @Override
    protected String[] getArguments() {
        File crashes = new File(getFilesDir(), "crashes");
        crashes.mkdirs();
        nativeSetenv("XASH3D_CRASH_DIR", crashes.getAbsolutePath());
        nativeSetenv("XASH3D_GAME", "cstrike");
        nativeSetenv("XASH3D_BASEDIR", io.xtm.cs16.ui.MainActivity.gameRoot(this).getAbsolutePath());
        nativeSetenv("XASH3D_GAMELIBDIR", getApplicationInfo().nativeLibraryDir);
        nativeSetenv("XASH3D_RODIR", new File(getFilesDir(), "gamelibs").getAbsolutePath());
        File extras = new File(getFilesDir(), "xtm_extras.pk3");
        try {
            copyAsset("xtm_extras.pk3", extras);
            nativeSetenv("XASH3D_EXTRAS_PAK2", extras.getAbsolutePath());
        } catch (IOException e) {
            Log.e(TAG, "Cannot unpack CS16Client extras", e);
        }
        String[] args = getIntent().getStringArrayExtra("args");
        return args != null ? args : EngineConfig.launchArgs(null, true, 16);
    }

    private void copyAsset(String name, File target) throws IOException {
        File tmp = new File(target.getPath() + ".tmp");
        try (InputStream in = getAssets().open(name); OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        if (!tmp.renameTo(target)) throw new IOException("rename failed");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String[] args = intent.getStringArrayExtra("args");
        if (args == null || router == null) return;
        for (int i = 0; i + 1 < args.length; i++) { // values were validated by EngineConfig
            if (args[i].equals("+connect")) {
                boolean gs = i + 2 < args.length && args[i + 2].equals("gs");
                XtmBridge.nativeCommand("connect " + args[i + 1] + (gs ? " gs" : ""));
            }
            if (args[i].equals("+map")) XtmBridge.nativeCommand("map " + args[i + 1]);
        }
    }

    // ---- JNI callbacks used by the engine --------------------------------

    @SuppressLint("HardwareIds")
    private String getAndroidID() { return Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID); }

    @SuppressLint("ApplySharedPref")
    private void saveAndroidID(String id) { getSharedPreferences("engine", MODE_PRIVATE).edit().putString("id", id).commit(); }

    private String loadAndroidID() { return getSharedPreferences("engine", MODE_PRIVATE).getString("id", ""); }

    private float[] getWindowInsets() { return insets; }

    private AssetManager getAssets(boolean engine) { return getAssets(); }

    private String[] getAssetsList(boolean engine, String path) {
        try {
            return getAssets().list(path);
        } catch (IOException e) {
            return new String[0];
        }
    }

    @Override
    public String getCallingPackage() { return getPackageName(); }

    private void updateInsets(View surface, WindowInsets wi) {
        if (Build.VERSION.SDK_INT < 28 || wi == null || surface.getWidth() <= 0 || surface.getHeight() <= 0) return;
        DisplayCutout c = wi.getDisplayCutout();
        if (c == null) return;
        float w = surface.getWidth(), h = surface.getHeight();
        insets = new float[]{c.getSafeInsetLeft() / w, c.getSafeInsetTop() / h, c.getSafeInsetRight() / w, c.getSafeInsetBottom() / h};
    }

    // ---- lifecycle -------------------------------------------------------

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (router != null) Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onPause() {
        resumed = false;
        releaseAll();
        Choreographer.getInstance().removeFrameCallback(this);
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) releaseAll();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        System.exit(0);
    }

    private void releaseAll() {
        if (router == null) return;
        router.cancelAll();
        XtmBridge.nativeReleaseAll();
        hud.invalidate();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int k = event.getKeyCode();
        if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!resumed) return;
        Choreographer.getInstance().postFrameCallback(this);
        long now = SystemClock.uptimeMillis();
        router.tick(now);
        int s;
        try {
            s = XtmBridge.nativeStatus();
        } catch (UnsatisfiedLinkError e) {
            return;
        }
        int dest = s & 7, state = (s >> 4) & 15;
        if (dest != lastDest) {
            if (dest != XtmBridge.KEY_DEST_GAME) releaseAll();
            if (dest == XtmBridge.KEY_DEST_GAME || dest == XtmBridge.KEY_DEST_MENU) {
                if (lastDest < XtmBridge.KEY_DEST_GAME) applySettings();
            }
            lastDest = dest;
            updateVisibility();
        }
        if (state != lastState) {
            if (state == XtmBridge.CA_ACTIVE) {
                applySettings();
                showStatus("متصل شد", 2000);
            } else if (state >= XtmBridge.CA_CONNECTING && state < XtmBridge.CA_ACTIVE) {
                showStatus("در حال اتصال / بارگذاری…", 60000);
            } else if (lastState > XtmBridge.CA_DISCONNECTED) {
                showStatus("اتصال قطع شد", 4000);
            }
            lastState = state;
        }
        if (statusHideAt != 0 && now > statusHideAt) {
            status.setText("");
            statusHideAt = 0;
        }
    }

    private void showStatus(String text, long ms) {
        status.setText(text);
        statusHideAt = SystemClock.uptimeMillis() + ms;
    }

    /** Game controls are shown only while the engine reads game input; menus and console get raw touches. */
    private void updateVisibility() {
        boolean inGame = lastDest == XtmBridge.KEY_DEST_GAME;
        hud.setVisibility(inGame && editor == null ? View.VISIBLE : View.GONE);
        escape.setVisibility(!inGame && editor == null ? View.VISIBLE : View.GONE);
        if (!inGame) closePanel();
    }

    private void applySettings() {
        SharedPreferences p = getSharedPreferences("xtm", MODE_PRIVATE);
        XtmBridge.nativeCommand("touch_enable 0");
        XtmBridge.nativeCommand("hud_fastswitch 1");
        for (EngineConfig.Option o : EngineConfig.OPTIONS) {
            XtmBridge.nativeCommand(EngineConfig.command(o.cvar, o.clamp(p.getFloat("cvar_" + o.cvar, o.def))));
        }
        XtmBridge.nativeCommand("cl_yawspeed " + Math.round(profile.turnSpeed));
        XtmBridge.nativeSetScopeScale(profile.scopeSens);
        String nick = p.getString("nick", "").replaceAll("[^\\p{L}\\p{N} _.\\-\\[\\]]", "");
        if (!nick.isEmpty()) XtmBridge.nativeCommand("name \"" + nick + "\"");
    }

    // ---- TouchRouter.Sink ------------------------------------------------

    @Override
    public void command(String c) {
        if (c.equals("+voicerecord") && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
            return;
        }
        XtmBridge.nativeCommand(c);
    }

    @Override public void key(int key, boolean down) { XtmBridge.nativeKey(key, down); }
    @Override public void look(float yaw, float pitch) { XtmBridge.nativeLook(yaw, pitch); }
    @Override public void move(float forward, float side) { XtmBridge.nativeMove(forward, side); }

    @Override
    @SuppressWarnings("deprecation")
    public void haptic() {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(profile.vibrateMs, VibrationEffect.DEFAULT_AMPLITUDE));
        else v.vibrate(profile.vibrateMs);
    }

    @Override
    public void panel(String name) {
        if (name.equals("edit")) {
            hud.post(this::openEditor); // not while the touch event is still being dispatched
            return;
        }
        boolean same = panel != null && name.equals(panel.getTag());
        closePanel();
        if (!same) openPanel(name);
    }

    private void tapKey(int key) {
        XtmBridge.nativeKey(key, true);
        hud.postDelayed(() -> XtmBridge.nativeKey(key, false), 50);
    }

    // ---- buy / radio / number panels --------------------------------------

    private void closePanel() {
        if (panel != null) mLayout.removeView(panel);
        panel = null;
    }

    private void openPanel(String name) {
        panel = Ui.column(this);
        panel.setTag(name);
        panel.setBackground(Ui.shape(this, 0xE00D121A, Ui.BLUE));
        if (name.equals("buy")) {
            for (String[][] category : Actions.BUY) {
                LinearLayout row = row(panel, category[0][0]);
                for (int i = 1; i < category.length; i++) {
                    String cmd = category[i][1];
                    small(row, category[i][0], () -> XtmBridge.nativeCommand(cmd));
                }
            }
        } else {
            if (name.equals("radio")) {
                LinearLayout row = row(panel, "Radio");
                for (int i = 1; i <= 3; i++) {
                    String cmd = "radio" + i;
                    small(row, "Menu " + i, () -> XtmBridge.nativeCommand(cmd));
                }
            }
            LinearLayout row = row(panel, "#");
            for (int i = 1; i <= 10; i++) {
                String cmd = "slot" + i;
                small(row, Integer.toString(i % 10), () -> XtmBridge.nativeCommand(cmd));
            }
        }
        small(row(panel, ""), "بستن", this::closePanel);
        android.widget.RelativeLayout.LayoutParams p = new android.widget.RelativeLayout.LayoutParams(-2, -2);
        p.addRule(android.widget.RelativeLayout.CENTER_HORIZONTAL);
        p.topMargin = Ui.dp(this, 48);
        mLayout.addView(panel, p);
    }

    private LinearLayout row(LinearLayout parent, String title) {
        LinearLayout row = Ui.row(this);
        TextView t = Ui.text(this, title, 11, Ui.ORANGE);
        row.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, 72), -2));
        android.widget.HorizontalScrollView s = new android.widget.HorizontalScrollView(this);
        LinearLayout items = Ui.row(this);
        s.addView(items);
        row.addView(s);
        parent.addView(row);
        return items;
    }

    private void small(LinearLayout row, String label, Runnable r) {
        android.widget.Button b = Ui.button(this, label, false, r);
        b.setTextSize(11);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(Ui.dp(this, 30));
        b.setMinimumHeight(Ui.dp(this, 30));
        Ui.add(row, b, false);
    }

    // ---- in-game editor ---------------------------------------------------

    private void openEditor() {
        if (editor != null) return;
        releaseAll();
        closePanel();
        editor = new HudEditor(this, store, profile, this);
        mLayout.addView(editor, new android.widget.RelativeLayout.LayoutParams(-1, -1));
        updateVisibility();
    }

    @Override
    public void editorClosed(HudProfile p) {
        mLayout.removeView(editor);
        editor = null;
        router.setProfile(p);
        updateVisibility();
        hud.invalidate();
    }

    @Override
    public void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        startActivityForResult(i, PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_IMAGE || result != RESULT_OK || data == null || editor == null) return;
        try {
            editor.imagePicked(Images.importImage(this, data.getData()));
        } catch (IOException | SecurityException e) {
            Toast.makeText(this, "تصویر باز نشد", Toast.LENGTH_SHORT).show();
        }
    }
}
