package io.xtm.cs16.ui;

import android.app.Application;

import java.io.File;
import java.io.PrintWriter;

/** Records Java crashes (menu and game process) so they can be shown and shared from the log screen. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            File dir = new File(getFilesDir(), "crashes");
            dir.mkdirs();
            try (PrintWriter out = new PrintWriter(new File(dir, "java-crash.txt"), "UTF-8")) {
                error.printStackTrace(out);
            } catch (Exception ignored) {
                // nothing else can be done while crashing
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }
}
