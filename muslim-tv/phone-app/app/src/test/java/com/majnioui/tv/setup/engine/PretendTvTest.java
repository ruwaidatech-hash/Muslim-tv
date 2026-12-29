package com.majnioui.tv.setup.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.json.JSONObject;
import org.junit.Test;

/**
 * The whole setup against the pretend TVs of the Windows checks (scratchpad faketv): a Sony with Google TV in six cases,
 * a stock TV set up, a TV set up from a PC updated, updated again, set up again, then both sent back, and a plain Android TV 9. Each must end
 * with check_tv.py's 0 problems and 0 shell errors. Runs only when -Dfaketv=<that folder> is given.
 */
public class PretendTvTest {
    static final String FAKE = System.getProperty("faketv", "");
    static final String REPO = new File("../../..").getAbsolutePath();

    static String run(List<String> cmd, byte[] in, Map<String, String> env) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().putAll(env);
        Process p = pb.start();
        try (OutputStream o = p.getOutputStream()) {
            if (in != null) o.write(in);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream i = p.getInputStream()) {
            byte[] b = new byte[65536];
            for (int n; (n = i.read(b)) > 0; ) out.write(b, 0, n);
        }
        try {
            p.waitFor();
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    static final class FakeTv implements Tv {
        final Map<String, String> env;
        final String py;

        FakeTv(File dir, String py) {
            this.py = py;
            env = Map.of("FAKETV_DIR", dir.getPath(), "FAKETV_PY", py, "FAKETV_SELF", FAKE,
                    "FAKETV_BASH", "C:/Program Files/Git/usr/bin/bash.exe");
        }

        @Override
        public String sh(String command) throws IOException {
            return run(List.of(py, FAKE + "/stdin_shell.py", "shell"), command.getBytes(StandardCharsets.UTF_8), env);
        }

        @Override
        public void write(String remotePath, byte[] data) throws IOException {
            run(List.of(py, FAKE + "/stdin_shell.py", "push", remotePath), data, env);
        }
    }

    static final class DirAssets implements Assets {
        final Map<String, File> roots;

        DirAssets(Map<String, File> roots) {
            this.roots = roots;
        }

        File file(String path) {
            String top = path.split("/", 2)[0];
            File root = roots.get(top);
            if (root == null) return new File("/nonexistent");
            return path.contains("/") ? new File(root, path.split("/", 2)[1]) : root;
        }

        @Override
        public byte[] read(String path) throws IOException {
            return Files.readAllBytes(file(path).toPath());
        }

        @Override
        public String[] list(String folder) {
            String[] n = file(folder).list();
            return n == null ? new String[0] : n;
        }
    }

    static final class DirStore implements Store {
        final File dir;

        DirStore(File dir) {
            this.dir = dir;
        }

        @Override
        public String read(String name) throws IOException {
            File f = new File(dir, name);
            return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
        }

        @Override
        public void write(String name, String text) throws IOException {
            File f = new File(dir, name);
            f.getParentFile().mkdirs();
            Files.write(f.toPath(), (text).getBytes(StandardCharsets.UTF_8));
        }
    }

    static final Progress QUIET = new Progress() {
        @Override
        public void step(int number, int total, String title) {
            System.out.println("  step " + number + "/" + total + ": " + title);
        }

        @Override
        public void line(String text) {
            System.out.println("    " + text);
        }
    };

    static void copy(File from, File to) throws IOException {
        if (from.isDirectory()) {
            to.mkdirs();
            for (String n : from.list()) copy(new File(from, n), new File(to, n));
        } else {
            Files.copy(from.toPath(), to.toPath());
        }
    }

    static void rm(File f) {
        File[] c = f.listFiles();
        if (c != null) for (File x : c) rm(x);
        f.delete();
    }

    /** One case: name, where the TV comes from, what is done, what the family should then see. */
    static String one(String name, String from, String mode, String expect) throws Exception {
        String py = REPO + "/tools/venv/Scripts/python.exe";
        File runs = new File(FAKE, "phone-runs");
        File c = new File(runs, name);
        rm(c);
        c.mkdirs();
        File tvDir = new File(c, "tv");
        File phone = new File(c, "phone");
        if (from.startsWith("keep:")) {
            copy(new File(runs, from.substring(5) + "/tv"), tvDir);
            copy(new File(runs, from.substring(5) + "/phone"), phone);
            Files.write(new File(tvDir, "commands.log").toPath(), new byte[0]);
        } else {
            run(List.of(py, FAKE + "/make_state.py", tvDir.getPath(), from), null, Map.of());
            phone.mkdirs();
        }
        if (name.equals("K")) {
            // As many lists are: the TV's own home screen is not named in it, and the record is gone too.
            File list = new File(phone, Setup.MY_LIST);
            String t = new String(Files.readAllBytes(list.toPath()), StandardCharsets.UTF_8);
            assertTrue(t.contains("# Stock launcher:"));
            Files.write(list.toPath(), t.replace("# Stock launcher:", "# Home:").getBytes(StandardCharsets.UTF_8));
            assertTrue(new File(phone, Setup.RECORD).delete());
        }
        String scratch = new File(FAKE).getParent();
        Assets assets = new DirAssets(Map.of("examples", new File(REPO, "examples"),
                "prebuilt", new File(scratch, "win/out/prebuilt"), "hadith", new File(scratch, "phone-assets/hadith")));
        Setup s = new Setup(new FakeTv(tvDir, py), assets, new DirStore(phone), QUIET);
        long t0 = System.currentTimeMillis();
        JSONObject result = new JSONObject();
        try {
            Setup.About a = s.look();
            boolean sony = a.hasLauncherX;
            assertTrue("the pretend TV is a TV", a.isTv);
            assertTrue("its own list is a strong match", !a.matches.isEmpty() && a.matches.get(0).strong()
                    && a.matches.get(0).folder.equals(sony ? "sony-bravia-vu31" : "tcl-50ep660"));
            if (mode.equals("undo")) {
                // As the Choose screen does: the TV's list, used when this phone has no record of its own.
                s.goBack(a.matches.isEmpty() ? null : a.matches.get(0).folder);
            } else {
                Setup.Choices ch = new Setup.Choices();
                ch.folder = a.matches.isEmpty() ? "sony-bravia-vu31" : a.matches.get(0).folder;
                ch.googleTv = a.hasLauncherX;
                ch.lang = Lists.lang(a.locale);
                ch.update = mode.equals("update");
                // Case A picks a city, as the City question does: Prayer Times and Weather both get it.
                if (name.equals("A")) ch.city = new City(51.5074, -0.1278, "GB", "London");
                s.run(ch);
                if (ch.city != null) {
                    String log = new String(Files.readAllBytes(new File(tvDir, "commands.log").toPath()), StandardCharsets.UTF_8);
                    assertTrue("Weather got the city", log.contains("io.github.sumyabazar1.weather/.WeatherActivity --es city_lat 51.5074"));
                    assertTrue("the TV was taken to Home first", log.indexOf("input keyevent KEYCODE_HOME") >= 0
                            && log.indexOf("input keyevent KEYCODE_HOME") < log.indexOf("pm disable-user"));
                }
            }
            result.put("ok", true);
        } catch (IOException e) {
            result.put("ok", false);
            result.put("why", e.getMessage());
        }
        result.put("seconds", (System.currentTimeMillis() - t0) / 1000);
        File rj = new File(c, "result.json");
        Files.write(rj.toPath(), (result.toString()).getBytes(StandardCharsets.UTF_8));
        String verdict = run(List.of(py, FAKE + "/check_tv.py", tvDir.getPath(), expect, rj.getPath()), null, Map.of()).trim();
        System.out.println(name + ": " + verdict);
        return verdict;
    }

    static void clean(String verdict) throws Exception {
        JSONObject v = new JSONObject(verdict.substring(verdict.lastIndexOf("\n") + 1));
        assertEquals(verdict, 0, v.getJSONArray("problems").length());
        assertEquals(verdict, 0, v.getInt("shell_errors"));
    }

    @Test
    public void googleTvCasesEndClean() throws Exception {
        run(new String[][][] {
                {{"A", "stock", "full", "installed"}, {"D", "keep:A", "full", "installed"}, {"F", "keep:D", "undo", "stock"}},
                {{"B", "olduser", "update", "installed"}, {"C", "keep:B", "update", "installed"}, {"E", "keep:C", "undo", "stock"}}});
    }

    /** A plain Android TV 9, with Android TV's own home screen instead of Google TV's. */
    @Test
    public void plainAndroidTvCasesEndClean() throws Exception {
        run(new String[][][] {
                {{"G", "atv9", "full", "installed"}, {"H", "keep:G", "update", "installed"}, {"I", "keep:H", "full", "installed"},
                        {"J", "keep:I", "undo", "stock"}, {"K", "keep:I", "undo", "stock"}}});
    }

    /** The TVs side by side; on each, one case starts from what the one before it left. */
    private void run(String[][][] tvs) throws Exception {
        assumeTrue("set -Dfaketv=<pretend TV folder> to run", !FAKE.isEmpty());
        ExecutorService pool = Executors.newFixedThreadPool(tvs.length);
        List<Future<List<String>>> running = new ArrayList<>();
        for (String[][] tv : tvs) {
            running.add(pool.submit(() -> {
                List<String> verdicts = new ArrayList<>();
                for (String[] c : tv) verdicts.add(one(c[0], c[1], c[2], c[3]));
                return verdicts;
            }));
        }
        pool.shutdown();
        for (Future<List<String>> f : running) for (String v : f.get()) clean(v);
    }
}
