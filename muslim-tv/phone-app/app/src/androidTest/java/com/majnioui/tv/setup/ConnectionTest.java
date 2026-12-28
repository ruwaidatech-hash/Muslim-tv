package com.majnioui.tv.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;

import androidx.test.platform.app.InstrumentationRegistry;

import com.majnioui.tv.setup.adb.AdbTv;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import org.junit.Test;

/**
 * On an emulator showing Settings' "Pair device with pairing code": find its pairing and connection ports the way the
 * app does (mDNS), pair with the code, connect, run a shell command, send a file over sync and read it back.
 * Instrumentation argument: code, the six digits on the screen.
 */
public class ConnectionTest {
    @Test
    public void shellAndFileRoundTrip() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        AdbTv tv = new AdbTv(c);
        final String[] pair = new String[2], conn = new String[2];
        com.majnioui.tv.setup.adb.Finder f = new com.majnioui.tv.setup.adb.Finder(c,
                (h, p) -> { pair[0] = h; pair[1] = String.valueOf(p); },
                (h, p) -> { conn[0] = h; conn[1] = String.valueOf(p); });
        f.start();
        for (int i = 0; i < 120 && (pair[0] == null || conn[0] == null); i++) Thread.sleep(250);
        assertTrue("pairing port found", pair[0] != null);
        assertTrue("connection port found", conn[0] != null);
        assertTrue("paired", tv.pair(pair[0], Integer.parseInt(pair[1]), args.getString("code")));
        f.stop();
        assertTrue("connect", tv.connect(conn[0], Integer.parseInt(conn[1])));
        assertEquals("hello", tv.sh("echo hello").trim());
        byte[] data = new byte[300_000];
        new Random(1).nextBytes(data);
        tv.write("/data/local/tmp/mtv-check.bin", data);
        String size = tv.sh("wc -c < /data/local/tmp/mtv-check.bin").trim();
        assertEquals(String.valueOf(data.length), size);
        String sum = tv.sh("md5sum /data/local/tmp/mtv-check.bin").trim().split("\\s+")[0];
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest(data)) hex.append(String.format("%02x", b));
        assertEquals(hex.toString(), sum);
        tv.write("/data/local/tmp/mtv-check.txt", "two words".getBytes(StandardCharsets.UTF_8));
        assertEquals("two words", tv.sh("cat /data/local/tmp/mtv-check.txt").trim());
        tv.sh("rm -f /data/local/tmp/mtv-check.bin /data/local/tmp/mtv-check.txt");
        tv.close();
    }
}
