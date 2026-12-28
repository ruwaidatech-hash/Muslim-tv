package com.majnioui.tv.setup;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;

import androidx.test.platform.app.InstrumentationRegistry;

import com.majnioui.tv.setup.engine.City;
import com.majnioui.tv.setup.engine.Lists;
import com.majnioui.tv.setup.engine.Progress;
import com.majnioui.tv.setup.engine.Setup;
import com.majnioui.tv.setup.engine.Store;
import com.majnioui.tv.setup.engine.Tv;

import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * One pretend-TV case run ON ANDROID: the app's own setup engine and assets on the emulator, the pretend Sony on
 * the PC behind faketv/bridge.py (10.0.2.2). The PC prepares the TV, runs this with -e case/-e mode/-e from, then
 * checks the TV with check_tv.py, as the PC round does. Android-only failures (its stricter regex, its file and
 * network classes) show up here and not in the PC round.
 */
public class PretendTvOnAndroidTest {
    static final int PORT = 47001;

    static byte[] ask(String op, String kase, String path, byte[] body) throws IOException {
        try (Socket s = new Socket("10.0.2.2", PORT)) {
            s.setSoTimeout(300000);
            JSONObject h = new JSONObject();
            try {
                h.put("op", op).put("case", kase).put("len", body.length);
                if (path != null) h.put("path", path);
            } catch (Exception e) {
                throw new IOException(e);
            }
            OutputStream o = s.getOutputStream();
            o.write((h + "\n").getBytes(StandardCharsets.UTF_8));
            o.write(body);
            o.flush();
            s.shutdownOutput();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            InputStream in = s.getInputStream();
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    static void copy(File from, File to) throws IOException {
        if (from.isDirectory()) {
            to.mkdirs();
            String[] names = from.list();
            if (names != null) for (String n : names) copy(new File(from, n), new File(to, n));
        } else if (from.isFile()) {
            Files.copy(from.toPath(), to.toPath());
        }
    }

    static void rm(File f) {
        File[] c = f.listFiles();
        if (c != null) for (File x : c) rm(x);
        f.delete();
    }

    @Test
    public void oneCase() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        String kase = args.getString("case"), mode = args.getString("mode", "full"), from = args.getString("from", "");
        assertTrue("give -e case", kase != null);
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File runs = new File(app.getFilesDir(), "android-runs");
        File phone = new File(runs, kase);
        rm(phone);
        if (!from.isEmpty()) copy(new File(runs, from), phone);
        phone.mkdirs();
        Store store = new Store() {
            @Override
            public String read(String name) throws IOException {
                File f = new File(phone, name);
                return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
            }

            @Override
            public void write(String name, String text) throws IOException {
                File f = new File(phone, name);
                f.getParentFile().mkdirs();
                Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            }
        };
        Tv tv = new Tv() {
            @Override
            public String sh(String command) throws IOException {
                return new String(ask("sh", kase, null, command.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
            }

            @Override
            public void write(String remotePath, byte[] data) throws IOException {
                ask("push", kase, remotePath, data);
            }
        };
        Progress quiet = new Progress() {
            @Override
            public void step(int number, int total, String title) {
            }

            @Override
            public void line(String text) {
            }
        };
        HadithArt art = new HadithArt(app);
        Setup s = new Setup(tv, AppFiles.assets(app), store, quiet, lang -> art.all(lang, null));
        long t0 = System.currentTimeMillis();
        JSONObject result = new JSONObject();
        try {
            Setup.About a = s.look();
            if (mode.equals("undo")) {
                s.goBack(a.matches.isEmpty() ? null : a.matches.get(0).folder);
            } else {
                Setup.Choices ch = new Setup.Choices();
                ch.folder = a.matches.isEmpty() ? "sony-bravia-vu31" : a.matches.get(0).folder;
                ch.googleTv = a.hasLauncherX;
                ch.lang = "bn";
                // As the new setup screen does: a city picked on the phone, its Islamic date from its country.
                ch.city = new City(23.7104, 90.4074, "BD", "Dhaka, Bangladesh");
                ch.hijriOffset = ch.city.hijriOffset();
                ch.update = mode.equals("update");
                s.run(ch);
            }
            result.put("ok", true);
        } catch (Exception e) {
            result.put("ok", false);
            result.put("why", String.valueOf(e));
        }
        result.put("seconds", (System.currentTimeMillis() - t0) / 1000);
        ask("result", kase, null, result.toString().getBytes(StandardCharsets.UTF_8));
        assertTrue(result.toString(), result.getBoolean("ok"));
    }
}
