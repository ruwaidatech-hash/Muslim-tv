package com.majnioui.tv.setup;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;

import com.majnioui.tv.setup.engine.Tv;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * The setup from an iPhone's browser, on the emulator: the QR screen, the page and the pairing are the real ones;
 * once paired, the pretend TV behind faketv/bridge.py (see PretendTvOnAndroidTest) is set up instead of the emulator.
 * With -e case self the emulator really is set up, over its own connection, and only says that it is a Google TV.
 * It stays open for -e minutes, while the PC drives the page in a browser.
 */
public class WebSetupOnAndroidTest {
    @Test
    public void servesThePage() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String kase = args.getString("case");
        assertTrue("give -e case", kase != null);
        WebSetupService.through = real -> kase.equals("self") ? asTv(manyCommands(real)) : new Tv() {
            @Override
            public String sh(String command) throws IOException {
                return new String(PretendTvOnAndroidTest.ask("sh", kase, null, command.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
            }

            @Override
            public void write(String remotePath, byte[] data) throws IOException {
                PretendTvOnAndroidTest.ask("push", kase, remotePath, data);
            }
        };
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        app.startActivity(new Intent(app, TvActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        long end = SystemClock.elapsedRealtime() + Long.parseLong(args.getString("minutes", "20")) * 60_000;
        while (WebSetupService.running == null && SystemClock.elapsedRealtime() < end) SystemClock.sleep(200);
        while (WebSetupService.running != null && SystemClock.elapsedRealtime() < end) SystemClock.sleep(1000);
    }

    /** Answers from the same device come fast enough to be missed: none of these may be lost or wait for ever. */
    private static Tv manyCommands(Tv real) {
        long from = SystemClock.elapsedRealtime();
        try {
            for (int i = 0; i < 400; i++) {
                String got = real.sh("echo " + i).trim();
                if (!got.equals("" + i)) throw new AssertionError(i + ": " + got);
                if (i % 20 == 0) real.write("/data/local/tmp/muslimtv-test", new byte[200_000]);
            }
            real.sh("rm -f /data/local/tmp/muslimtv-test");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        android.util.Log.i("WebSetup", "400 commands in " + (SystemClock.elapsedRealtime() - from) + " ms");
        return real;
    }

    private static Tv asTv(Tv real) {
        return new Tv() {
            @Override
            public String sh(String command) throws IOException {
                if (command.equals("getprop ro.build.characteristics")) return "tv\n";
                if (command.equals("pm list packages -e com.google.android.apps.tv.launcherx")) return "package:com.google.android.apps.tv.launcherx\n";
                return real.sh(command);
            }

            @Override
            public void write(String remotePath, byte[] data) throws IOException {
                real.write(remotePath, data);
            }
        };
    }
}
