package com.majnioui.tv.setup;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import com.majnioui.tv.setup.adb.AdbTv;
import com.majnioui.tv.setup.adb.Address;
import com.majnioui.tv.setup.engine.City;
import com.majnioui.tv.setup.engine.Lists;
import com.majnioui.tv.setup.engine.Progress;
import com.majnioui.tv.setup.engine.Setup;
import com.majnioui.tv.setup.engine.Tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/**
 * Setting up from an iPhone (or any phone or computer): this runs ON THE TV and serves one page to the phone's
 * browser. The TV pairs with itself through its own Wireless debugging, or on a TV before Android 13 connects through
 * its USB debugging, which asks "Allow USB debugging?" on the TV. Then it runs the same setup as the phone app.
 * The page shows one step at a time and moves on by itself, because the TV can see what was done on it.
 */
public class WebSetupService extends Service implements Progress {
    static final String SELF = "127.0.0.1";
    private static final String TAG = "WebSetup";
    private static final long IDLE_MS = 30 * 60_000;

    /** What TvActivity shows and does for the page. */
    interface Screen {
        void refresh();

        void openSettings();

        /** On the TV's screen now: only then may it open another page. */
        boolean front();
    }

    static volatile WebSetupService running;
    static volatile Screen screen;
    /** The TV the setup works on: this one. The on-device test puts a pretend TV here. */
    static Function<AdbTv, Tv> through = t -> t;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private WebServer web;
    private OwnPorts ports;
    private AdbTv adb;
    private Setup setup;
    private volatile Setup.About about;

    /** connect, choose, install or done. */
    private volatile String phase = "connect";
    private static final int KNOWN_TRIES = 5;
    private volatile boolean busy, bad, phoneSeen, undone, askPort;
    /** Through USB debugging, not Wireless debugging: what TVs before Android 13 have. The page can change it. */
    private volatile boolean usb = Build.VERSION.SDK_INT < 33;
    /** The TV is asking "Allow USB debugging?" now. */
    private volatile boolean asking;
    /** USB debugging is on but the TV answers nothing: since when, or 0. */
    private volatile long closedSince;
    /** After the setup, USB debugging still answers although it was switched off. */
    private volatile boolean leftOpen;
    private Thread asker;
    private volatile String text = "";
    private volatile int step, steps = 5;
    private volatile String cityName = "";
    private volatile long lastMove, lastAsked = System.currentTimeMillis();
    private final StringBuffer log = new StringBuffer();
    private final Map<Integer, Integer> triedKnown = new ConcurrentHashMap<>();

    @Override
    public void onCreate() {
        NotificationManager m = getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("setup", "Setup", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "setup").setContentTitle("Muslim TV Setup is waiting for your phone")
                .setSmallIcon(android.R.drawable.stat_sys_download).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        web = new WebServer(prefs().getString("key", null), this::page, () -> {
            prefs().edit().putString("key", web.key()).apply();
            refresh();
        });
        prefs().edit().putString("key", web.key()).apply();
        try {
            try {
                web.start(WebServer.PORT);
            } catch (java.net.BindException taken) {
                web.start(0);
            }
        } catch (Exception e) {
            Log.w(TAG, "the page can't be served", e);
        }
        ports = new OwnPorts(this, this::portsChanged);
        ports.start();
        running = this;
        refresh();
        main.postDelayed(this::stopWhenIdle, 60_000);
        main.postDelayed(this::watchUsb, 1500);
    }

    /** Nobody has used the page for half an hour: stop serving it. */
    private void stopWhenIdle() {
        if (running != this) return;
        if ((!busy || asking) && System.currentTimeMillis() - lastAsked > IDLE_MS) stopSelf();
        else main.postDelayed(this::stopWhenIdle, 60_000);
    }

    @Override
    public void onDestroy() {
        running = null;
        ports.stop();
        web.stop();
        askAgain();
        work.shutdown();
        if (adb != null) {
            AdbTv a = adb;
            new Thread(() -> {
                try {
                    a.close();
                } catch (Exception ignored) {
                    // closing anyway
                }
            }).start();
        }
        refresh();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    // ---- for the TV's screen ----
    static String address() {
        String other = null;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || n.getName().startsWith("p2p")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    if (n.getName().startsWith("wlan") || n.getName().startsWith("eth")) return a.getHostAddress();
                    other = a.getHostAddress();
                }
            }
        } catch (Exception ignored) {
            // no network
        }
        return other;
    }

    /** The page's address, or null while the TV has no network. */
    String url() {
        String a = address();
        return a == null ? null : "http://" + a + ":" + web.port() + "/" + web.key();
    }

    boolean phoneSeen() {
        return phoneSeen;
    }

    boolean connecting() {
        return phase.equals("connect");
    }

    boolean working() {
        return phase.equals("install") && (busy || !bad);
    }

    /** The setup, or going back to the old TV, is finished. */
    boolean finished() {
        return phase.equals("done");
    }

    boolean removed() {
        return undone;
    }

    boolean stopped() {
        return phase.equals("install") && !busy && bad;
    }

    /** The app was opened again after a finished setup: from the QR code, for an update or to remove Muslim TV. */
    void startOver() {
        if (!phase.equals("done")) return;
        phoneSeen = false;
        again();
    }

    boolean developer() {
        return Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
    }

    boolean usbOn() {
        return Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
    }

    boolean asking() {
        return asking;
    }

    private void refresh() {
        main.post(() -> {
            if (screen != null) screen.refresh();
        });
    }

    // ---- the page ----
    @android.annotation.SuppressLint("ResourceType")  // the logo is a PNG in drawable-nodpi, read as it is
    private WebServer.Reply page(String method, String path, String body) throws Exception {
        lastAsked = System.currentTimeMillis();
        boolean post = method.equals("POST");
        Uri u = Uri.parse(path);
        switch (u.getPath() == null ? "/" : u.getPath()) {
            case "/":
                if (!phoneSeen) {
                    phoneSeen = true;
                    refresh();
                    // The right page opens by itself, a moment after the person has seen that the phone is connected.
                    main.postDelayed(() -> {
                        // With USB debugging already on, the TV's question comes instead of a page.
                        if (screen != null && phase.equals("connect") && !busy && !(usb && usbOn())) screen.openSettings();
                    }, 2500);
                }
                return new WebServer.Reply(200, "text/html; charset=utf-8", asset("web/index.html"));
            case "/logo.png":
                try (InputStream in = getResources().openRawResource(R.drawable.logo_wide)) {
                    return new WebServer.Reply(200, "image/png", all(in));
                }
            case "/state":
                return WebServer.Reply.json(state().toString());
            case "/tv":
                return about == null ? WebServer.Reply.missing() : WebServer.Reply.json(tv().toString());
            case "/apps":
                return WebServer.Reply.json(apps(u.getQueryParameter("folder")).toString());
            case "/city":
                return WebServer.Reply.json(cities(u.getQueryParameter("q")).toString());
            case "/open":
                if (!post) break;
                boolean can = screen != null && screen.front();
                main.post(() -> {
                    if (screen != null) screen.openSettings();
                });
                return WebServer.Reply.json("{\"opened\":" + can + "}");
            case "/way":
                if (!post) break;
                if (!busy && phase.equals("connect")) {
                    usb = new JSONObject(body).optBoolean("usb");
                    closedSince = 0;
                    say("", false);
                }
                return WebServer.Reply.json(state().toString());
            case "/ask":
                if (!post) break;
                askAgain();
                return WebServer.Reply.json(state().toString());
            case "/code":
                if (!post) break;
                code(new JSONObject(body));
                return WebServer.Reply.json(state().toString());
            case "/start":
                if (!post) break;
                start(new JSONObject(body));
                return WebServer.Reply.json(state().toString());
            case "/again":
                if (!post) break;
                again();
                return WebServer.Reply.json(state().toString());
            default:
                break;
        }
        return WebServer.Reply.missing();
    }

    private byte[] asset(String name) throws Exception {
        try (InputStream in = getAssets().open(name)) {
            return all(in);
        }
    }

    private static byte[] all(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        return out.toByteArray();
    }

    private JSONObject state() throws Exception {
        return new JSONObject().put("phase", phase).put("dev", developer()).put("busy", busy).put("bad", bad).put("text", text)
                .put("showing", !ports.of(OwnPorts.PAIRING).isEmpty()).put("askPort", askPort).put("onScreen", screen != null)
                .put("usb", usb).put("usbOn", usbOn()).put("asking", asking).put("closed", closed()).put("leftOpen", leftOpen)
                .put("wireless", Build.VERSION.SDK_INT >= 30)
                .put("step", step).put("steps", steps).put("undone", undone).put("city", cityName)
                .put("quiet", phase.equals("install") ? (System.currentTimeMillis() - lastMove) / 1000 : 0)
                .put("log", phase.equals("install") ? log.toString() : "");
    }

    private void say(String t, boolean isBad) {
        text = t;
        bad = isBad;
    }

    // ---- 1. connect ----
    private SharedPreferences prefs() {
        return getSharedPreferences("websetup", MODE_PRIVATE);
    }

    /**
     * A TV that was set up from here before knows its own key: once Wireless debugging is on, no code is needed. The
     * first try can fail while the TV is still busy starting, so each port gets a few. A code typed meanwhile waits
     * its turn: there is one worker.
     */
    private void portsChanged() {
        if (!phase.equals("connect") || busy || !prefs().getBoolean("paired", false)) return;
        work.execute(() -> {
            boolean more = false;
            for (int p : ports.of(OwnPorts.CONNECT)) {
                if (!phase.equals("connect") || busy) return;
                int tries = triedKnown.merge(p, 1, Integer::sum);
                if (tries > KNOWN_TRIES) continue;
                try {
                    if (AdbTv.connectTo(adb(), SELF, p)) {
                        busy = true;
                        usb = false;  // this is what is switched off at the end
                        try {
                            look();
                        } finally {
                            busy = false;
                        }
                        return;
                    }
                } catch (Exception e) {
                    Log.i(TAG, "not known any more: " + e);
                }
                more |= tries < KNOWN_TRIES;
            }
            if (more) main.postDelayed(this::portsChanged, 2000);
        });
    }

    // ---- 1b. connect through USB debugging ----
    /** USB debugging has been on for a while and the TV still answers nothing: it wants another switch, or a restart. */
    private boolean closed() {
        long t = closedSince;
        return t > 0 && System.currentTimeMillis() - t > 8000;
    }

    /** While the phone shows the USB debugging step: the moment the TV answers, connect, which makes it ask. */
    private void watchUsb() {
        if (running != this) return;
        if (usb && phase.equals("connect") && phoneSeen && !busy && usbOn() && System.currentTimeMillis() - lastAsked < 15_000) {
            busy = true;
            work.execute(this::connectUsb);
        } else if (!usbOn()) {
            closedSince = 0;
        }
        main.postDelayed(this::watchUsb, 1500);
    }

    private void connectUsb() {
        try {
            if (!Address.open(SELF, AdbTv.USB_PORT, 1000)) {
                if (closedSince == 0) closedSince = System.currentTimeMillis();
                return;
            }
            closedSince = 0;
            AdbTv a = adb();
            synchronized (this) {
                asker = Thread.currentThread();
                asking = true;
            }
            refresh();
            boolean ok = false;
            try {
                ok = AdbTv.connectAsking(a, SELF, 90);
            } catch (InterruptedException again) {
                Log.i(TAG, "asking the TV again");
            } finally {
                synchronized (this) {
                    asking = false;
                    asker = null;
                    Thread.interrupted();  // a late "ask again" must not stop what comes next
                }
                refresh();
            }
            if (ok) look();
        } catch (Exception e) {
            Log.w(TAG, "usb", e);
            say("That didn't work: " + (e.getMessage() == null ? e.toString() : e.getMessage()), true);
        } finally {
            busy = false;
        }
    }

    /** The question was closed or cancelled on the TV: a new connection makes the TV ask once more. */
    private synchronized void askAgain() {
        if (asking && asker != null) asker.interrupt();
    }

    private AdbTv adb() throws java.io.IOException {
        if (adb == null) adb = new AdbTv(this);
        return adb;
    }

    private synchronized void code(JSONObject b) {
        String code = b.optString("code");
        if (busy || !phase.equals("connect") || !code.matches("[0-9]{6}")) return;
        int typed = b.optInt("port");
        busy = true;
        say("Checking the code...", false);
        work.execute(() -> {
            try {
                pair(code, typed);
            } catch (Exception e) {
                Log.w(TAG, "pair", e);
                say("That didn't work: " + (e.getMessage() == null ? e.toString() : e.getMessage()) + " Try once more.", true);
            } finally {
                busy = false;
            }
        });
    }

    private void pair(String code, int typed) throws Exception {
        if (!phase.equals("connect")) return;  // the TV was reached without a code meanwhile
        List<Integer> at = ports.of(OwnPorts.PAIRING);
        for (int i = 0; i < 12 && at.isEmpty() && typed <= 0; i++) {
            Thread.sleep(500);
            at = ports.of(OwnPorts.PAIRING);
        }
        if (typed > 0 && !at.contains(typed)) at.add(0, typed);
        if (at.isEmpty()) {
            askPort = true;
            say("The TV isn't showing a code right now. Choose \"Pair device with pairing code\" on the TV and type the new code. If the code is on the screen, type the Port under it too.", true);
            return;
        }
        if (typed <= 0) askPort = false;
        int used = 0;
        for (int p : at) {
            try {
                if (adb().pair(SELF, p, code)) {
                    usb = false;
                    used = p;
                    break;
                }
            } catch (Exception e) {
                Log.i(TAG, "pair " + p + ": " + e);
            }
        }
        if (used == 0) {
            say("That code didn't match. Close the message on the TV, choose \"Pair device with pairing code\" again, and type the new code.", true);
            return;
        }
        prefs().edit().putBoolean("paired", true).apply();
        say("Code accepted. Connecting...", false);
        Map<Integer, Integer> tried = new HashMap<>();
        for (int i = 0; i < 20; i++) {
            for (int p : ports.of(OwnPorts.CONNECT)) {
                if (tried.merge(p, 1, Integer::sum) <= 3 && AdbTv.connectTo(adb(), SELF, p)) {
                    look();
                    return;
                }
            }
            Thread.sleep(500);
        }
        // Android didn't announce it: try the TV's open ports, as the phone app does.
        say("Code accepted. Looking for the TV's connection, up to 3 minutes...", false);
        int found = AdbTv.connectByPorts(adb(), SELF, used, new AdbTv.Search() {
            @Override
            public void progress(int done, int total, int secondsLeft) {
                if (secondsLeft > 0) say("Code accepted. Looking for the TV's connection: about " + secondsLeft + " seconds left.", false);
            }

            @Override
            public int typedPort() {
                return 0;
            }
        });
        if (found > 0) look();
        else say("The code worked, but the TV didn't open its connection. Turn Wireless debugging off and on, then try again.", true);
    }

    private void look() throws Exception {
        say("Looking at your TV...", false);
        HadithArt art = new HadithArt(this);
        setup = new Setup(through.apply(adb()), AppFiles.assets(this), AppFiles.store(this), this, lang -> art.all(lang, null));
        about = setup.look();
        say("", false);
        askPort = false;
        phase = "choose";
        refresh();
    }

    // ---- 2. choose ----
    private JSONObject tv() throws Exception {
        Setup.About a = about;
        String saved = a.hadithLang != null ? a.hadithLang : KnownTv.hadithLang(this);
        JSONArray langs = new JSONArray(), lists = new JSONArray();
        for (String[] l : MainActivity.LANGS) langs.put(new JSONObject().put("id", l[0]).put("name", l[1]));
        for (Lists.Match m : a.matches) lists.put(new JSONObject().put("folder", m.folder).put("name", m.tv + (m.os.isEmpty() ? "" : " (" + m.os + ")")));
        return new JSONObject().put("name", (a.brand + " " + a.model).trim()).put("isTv", a.isTv).put("has", a.hasMuslimTv)
                .put("sure", !a.matches.isEmpty() && a.matches.get(0).strong()).put("lists", lists)
                .put("lang", saved != null ? saved : Lists.lang(a.locale)).put("langs", langs);
    }

    private Lists.Match match(String folder) {
        for (Lists.Match m : about.matches) if (m.folder.equals(folder)) return m;
        return null;
    }

    private JSONArray apps(String folder) throws Exception {
        JSONArray out = new JSONArray();
        if (about != null && match(folder) != null) for (Lists.App a : setup.apps(folder)) out.put(MainActivity.friendly(a));
        return out;
    }

    private JSONArray cities(String q) throws Exception {
        JSONArray out = new JSONArray();
        if (q == null || q.trim().length() < 2) return out;
        for (City c : Locate.search(q)) {
            out.put(new JSONObject().put("name", c.name).put("lat", c.lat).put("lon", c.lon).put("country", c.country)
                    .put("later", c.hijriOffset() < 0));
        }
        return out;
    }

    // ---- 3. install ----
    private synchronized void start(JSONObject b) {
        if (busy || !phase.equals("choose") || !about.isTv) return;
        String mode = b.optString("mode", "full");
        Lists.Match m = match(b.optString("folder"));
        if (m == null || (!mode.equals("full") && !about.hasMuslimTv)) return;
        Setup.Choices c = new Setup.Choices();
        c.folder = m.folder;
        JSONArray keep = b.optJSONArray("keep");
        for (int i = 0; keep != null && i < keep.length(); i++) c.keep.add(keep.optInt(i));
        c.googleTv = about.hasLauncherX;
        for (String[] l : MainActivity.LANGS) if (l[0].equals(b.optString("lang"))) c.lang = l[0];
        JSONObject city = b.optJSONObject("city");
        if (city != null) {
            c.city = new City(city.optDouble("lat"), city.optDouble("lon"), city.optString("country"), city.optString("name"));
            KnownTv.saveHijriLater(this, city.optBoolean("later"));
            cityName = c.city.name;
        }
        c.hijriOffset = KnownTv.hijriLater(this) ? -1 : 0;
        c.calendar = b.optBoolean("calendar", true);
        c.update = mode.equals("update");
        boolean undo = mode.equals("undo");
        if (!undo) KnownTv.saveHadithLang(this, c.lang);
        undone = undo;
        leftOpen = false;
        busy = true;
        step = 0;
        log.setLength(0);
        lastMove = System.currentTimeMillis();
        say("Starting...", false);
        phase = "install";
        refresh();
        work.execute(() -> {
            try {
                if (undo) setup.goBack(c.folder);
                else setup.run(c);
                setup.closeDebugging(usb);
                leftOpen = usb && Address.staysOpen(SELF, AdbTv.USB_PORT);
                say("", false);
                phase = "done";
            } catch (Exception e) {
                Log.w(TAG, "setup", e);
                say(e.getMessage() == null ? e.toString() : e.getMessage(), true);
            } finally {
                busy = false;
                refresh();
            }
        });
    }

    /** After a stop, or to change something later: from the start. A connection that still works is used again. */
    private synchronized void again() {
        if (busy) return;
        triedKnown.clear();
        about = null;
        say("", false);
        phase = "connect";
        refresh();
        if (adb == null || !adb.isConnected()) {
            portsChanged();
            return;
        }
        busy = true;
        work.execute(() -> {
            try {
                look();
            } catch (Exception e) {
                say("", false);
            } finally {
                busy = false;
            }
        });
    }

    @Override
    public void step(int number, int total, String title) {
        step = number;
        steps = total;
        text = title;
        lastMove = System.currentTimeMillis();
    }

    @Override
    public void line(String t) {
        lastMove = System.currentTimeMillis();
        log.append(t).append('\n');
    }
}
