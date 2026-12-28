package com.majnioui.tv.setup;

import android.os.Bundle;

import com.majnioui.tv.setup.engine.Lists;
import com.majnioui.tv.setup.engine.Setup;
import com.majnioui.tv.setup.engine.Tv;

/**
 * Debug builds only: am start -n com.majnioui.tv.setup/.DemoActivity --es screen choose|again|install|done. Shows that
 * screen as it looks for a pretend TCL Google TV; nothing is sent anywhere.
 */
public class DemoActivity extends MainActivity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Tv none = new Tv() {
            @Override
            public String sh(String command) {
                return "";
            }

            @Override
            public void write(String remotePath, byte[] data) {
            }
        };
        setup = new Setup(none, AppFiles.assets(this), AppFiles.store(this), progress);
        about = new Setup.About();
        about.brand = "TCL";
        about.model = "43S5K";
        about.sdk = "34";
        about.locale = "en-IN";
        about.hasLauncherX = true;
        about.isTv = true;
        // --es screen again: a TV that already has Muslim TV (Update, Set up again, Go back to the old TV).
        about.hasMuslimTv = "again".equals(getIntent().getStringExtra("screen"));
        try {
            about.matches = Lists.find(AppFiles.assets(this), "TCL 43S5K G13 Google TV", 10);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        String screen = getIntent().getStringExtra("screen");
        if ("install".equals(screen)) {
            installScreen(false);
            progress.step(3, 5, "Prayer Times, Calendar, Weather");
            for (String l : new String[] {"== Backing up the TV, then switching off the apps you don't use",
                    "Backup: 47 apps recorded (1 were already off and stay off on Go back).", "Backup saved on this phone.",
                    "Keeping com.google.android.apps.tv.launcherx on for now: it owns Home.", "Switched off 29 apps (disabled, not deleted).",
                    "== Installing the clean home screen", "Home is now Muslim TV.", "Screensaver: the clock over the wallpapers.",
                    "== Prayer Times, Calendar, Weather", "Installed prayer-times."}) progress.line(l);
        } else if ("done".equals(screen)) {
            done(false);
        } else {
            choose();
        }
    }
}
