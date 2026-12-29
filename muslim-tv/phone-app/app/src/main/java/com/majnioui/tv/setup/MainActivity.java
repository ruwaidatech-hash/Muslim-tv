package com.majnioui.tv.setup;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.majnioui.tv.setup.adb.Address;
import com.majnioui.tv.setup.adb.AdbTv;
import com.majnioui.tv.setup.adb.Finder;
import com.majnioui.tv.setup.engine.City;
import com.majnioui.tv.setup.engine.Lists;
import com.majnioui.tv.setup.engine.Progress;
import com.majnioui.tv.setup.engine.Setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Muslim TV's setup from a phone, in four screens: get the TV ready, type the code it shows, choose, and the
 * install with its Done page. The steps on the TV are the same as the Windows setup's (muslim-tv/setup.sh).
 */
public class MainActivity extends Activity {
    static final int BG = 0xFF0B1F18, GOLD = 0xFFE9C46A, INK = 0xFF1B1608, TEXT = 0xFFF4F1EA, SOFT = 0xFFB5C7BE,
            DIM = 0xFF8FA79C, GREEN = 0xFF2BB673;
    static final String[][] LANGS = {{"en", "English"}, {"bn", "Bangla"}, {"ur", "Urdu"}, {"ar", "Arabic only"},
            {"id", "Indonesian"}, {"tr", "Turkish"}, {"fr", "French"}};

    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService work = Executors.newSingleThreadExecutor();
    AdbTv tv;
    Finder finder;
    volatile String pairHost, connectHost;
    volatile int pairPort, connectPort;
    Setup setup;
    Setup.About about;
    LinearLayout page;
    TextView status;
    EditText addressBox, portBox;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        // Opened on a TV (a TV has no use for this phone screen): the QR code for a phone instead.
        if (getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)) {
            startActivity(new android.content.Intent(this, TvActivity.class));
            finish();
            return;
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (getClass() == MainActivity.class) ready();
    }

    @Override
    protected void onDestroy() {
        if (finder != null) finder.stop();
        work.shutdownNow();
        super.onDestroy();
    }

    // ---- building blocks ----
    int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    LinearLayout screen(String step, String title, String body) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(28), dp(24), dp(28));
        sv.addView(page);
        TextView s = text(step, 12, 0xFF9FD8BE);
        s.setLetterSpacing(0.25f);
        page.addView(s);
        TextView h = text(title, 28, TEXT);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setPadding(0, dp(6), 0, dp(8));
        page.addView(h);
        if (body != null) page.addView(text(body, 16, SOFT));
        setContentView(sv);
        return page;
    }

    EditText box(String hint, String digits) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setKeyListener(DigitsKeyListener.getInstance(digits));
        e.setTextSize(20);
        e.setGravity(Gravity.CENTER);
        e.setTextColor(TEXT);
        e.setHint(hint);
        e.setHintTextColor(0x40FFFFFF);
        e.setSingleLine(true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x14FFFFFF);
        g.setStroke(dp(1), SOFT);
        g.setCornerRadius(dp(14));
        e.setBackground(g);
        return e;
    }

    void showAddress(String host, int port) {
        ui.post(() -> {
            if (addressBox != null) addressBox.setText(host);
            if (portBox != null) portBox.setText(String.valueOf(port));
        });
    }

    TextView text(String t, float sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.25f);
        return v;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(12), dp(18), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x0FFFFFFF);
        g.setStroke(dp(1), 0x1AFFFFFF);
        g.setCornerRadius(dp(20));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(14);
        page.addView(c, lp);
        return c;
    }

    void numbered(LinearLayout card, int n, String t) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(8), 0, dp(8));
        TextView b = text(String.valueOf(n), 13, INK);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(GOLD);
        b.setBackground(g);
        row.addView(b, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView v = text(t, 15.5f, 0xFFE4ECE8);
        v.setPadding(dp(14), 0, 0, 0);
        row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(row);
    }

    TextView button(String t, boolean main, View.OnClickListener click) {
        TextView b = text(t, main ? 18 : 16, main ? INK : 0xFFE4ECE8);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(29));
        if (main) g.setColor(GOLD);
        else g.setStroke(dp(1.5f), 0x40FFFFFF);
        b.setBackground(g);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(main ? 56 : 50));
        lp.topMargin = dp(main ? 22 : 12);
        page.addView(b, lp);
        return b;
    }

    CheckBox check(LinearLayout parent, String t, boolean on) {
        CheckBox c = new CheckBox(this);
        c.setText(t);
        c.setChecked(on);
        c.setTextColor(0xFFE4ECE8);
        c.setTextSize(15.5f);
        c.setButtonTintList(android.content.res.ColorStateList.valueOf(GOLD));
        c.setPadding(dp(6), dp(8), 0, dp(8));
        parent.addView(c);
        return c;
    }

    void say(String t, int color) {
        ui.post(() -> {
            if (status != null) {
                status.setText(t);
                status.setTextColor(color);
            }
        });
    }

    // ---- 1. Get the TV ready ----
    void ready() {
        viaUsb = false;
        screen("STEP 1 OF 4", "Get the TV ready", "Do this once on the TV with its remote. The phone and the TV must be on the same Wi-Fi.");
        // The Muslim TV logo above the first step, kept to its own shape (muslim-tv/brand).
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_wide);
        logo.setAdjustViewBounds(true);
        logo.setScaleType(ImageView.ScaleType.FIT_START);
        logo.setContentDescription("Muslim TV");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(220), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(-dp(8), 0, 0, dp(18));
        page.addView(logo, 0, lp);
        LinearLayout c = card();
        numbered(c, 1, "Settings > System > About (older TVs: Settings > Device Preferences > About). Press OK on \"Android TV OS build\" or \"Build\" 7 times, until it says you are a developer.");
        numbered(c, 2, "Press Back once and open Developer options.");
        numbered(c, 3, "Look for Wireless debugging in that list. Most TVs with Android 13 or newer have it.");
        TextView which = text("Does your TV have Wireless debugging?", 17, TEXT);
        which.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        which.setPadding(0, dp(22), 0, 0);
        page.addView(which);
        button("Yes", true, v -> code());
        button("No, only USB debugging", false, v -> usb());
        page.addView(text("\nNothing is deleted: apps you don't use are switched off. Already have Muslim TV? Do the same steps to update it or remove it.", 14, DIM));
        TextView ver = text("\nVersion " + BuildConfig.VERSION_NAME, 13, DIM);
        page.addView(ver);
        work.execute(() -> {
            String newer = newerVersion();
            if (newer != null) ui.post(() -> {
                ver.setText("\nVersion " + newer + " is out (this is " + BuildConfig.VERSION_NAME + "). Tap here to download it.");
                ver.setTextColor(GOLD);
                ver.setOnClickListener(x -> startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(BuildConfig.RELEASES))));
            });
        });
        try {
            if (tv == null) tv = new AdbTv(this);
        } catch (IOException e) {
            page.addView(text(e.getMessage(), 14, 0xFFFF8A80));
        }
    }

    /** The newest release's version when it is newer than this app's, else null. Asks GitHub once, quietly. */
    static String newerVersion() {
        try {
            java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(
                    "https://api.github.com/repos/ruwaidatech-hash/Muslim-tv/releases/latest").openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = h.getInputStream()) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            }
            String tag = new org.json.JSONObject(b.toString("UTF-8")).optString("tag_name", "").replaceFirst("^[vV]", "");
            return isNewer(tag, BuildConfig.VERSION_NAME) ? tag : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** True when version a (such as 1.2) is newer than b (such as 1.1.3). */
    static boolean isNewer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        try {
            for (int i = 0; i < Math.max(x.length, y.length); i++) {
                int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
                if (p != q) return p > q;
            }
        } catch (NumberFormatException e) {
            return false;
        }
        return false;
    }

    // ---- 2. Copy the numbers from the TV ----
    // One screen with the three numbers the TV shows, in the TV's own order, so nobody types the code and then waits
    // to be asked for more. The phone looks for the TV as soon as this opens and fills in the IP address and Port
    // when it finds it, so usually only the code is typed.
    void code() {
        viaUsb = false;
        screen("STEP 2 OF 4", "Copy the numbers from the TV", "The TV shows them under \"Pair device with pairing code\". Type them in the same order.");
        LinearLayout how = card();
        how.addView(text("How to get them", 12, GOLD));
        numbered(how, 1, "On the TV: Settings > System > Developer options. Turn on Wireless debugging, then open it.");
        numbered(how, 2, "Choose \"Pair device with pairing code\". The TV shows the code, and under it the IP address & Port, like 192.168.1.50:37123.");
        numbered(how, 3, "Type the code in box \u2460. Boxes \u2461 and \u2462 fill in by themselves when the phone finds the TV. If they stay empty, copy them: the number before the \":\" is the IP address, the one after it is the Port.");

        page.addView(label("\u2460  Pairing code (6 digits)"));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(6)});
        e.setTextSize(30);
        e.setLetterSpacing(0.5f);
        e.setGravity(Gravity.CENTER);
        e.setTextColor(TEXT);
        e.setHint("000000");
        e.setHintTextColor(0x40FFFFFF);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x14FFFFFF);
        g.setStroke(dp(1.5f), GOLD);
        g.setCornerRadius(dp(14));
        e.setBackground(g);
        page.addView(e, new LinearLayout.LayoutParams(-1, dp(64)));

        // Two boxes, so no ":" is needed: phone number pads (Samsung's among them) have none.
        LinearLayout labels = new LinearLayout(this);
        TextView ipLabel = label("\u2461  IP address"), portLabel = label("\u2462  Port");
        labels.addView(ipLabel, new LinearLayout.LayoutParams(0, -2, 2f));
        labels.addView(portLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(labels);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        EditText a = box("192.168.1.50", "0123456789.,");
        EditText pt = box("37123", "0123456789");
        pt.setInputType(InputType.TYPE_CLASS_NUMBER);
        pt.setFilters(new InputFilter[] {new InputFilter.LengthFilter(5)});
        LinearLayout.LayoutParams ipLp = new LinearLayout.LayoutParams(0, dp(56), 2f);
        ipLp.rightMargin = dp(10);
        row.addView(a, ipLp);
        row.addView(pt, new LinearLayout.LayoutParams(0, dp(56), 1f));
        page.addView(row);
        addressBox = a;
        portBox = pt;
        status = text("Looking for your TV on the Wi-Fi: if the phone finds it, boxes \u2461 and \u2462 fill in by themselves.", 14, SOFT);
        status.setPadding(0, dp(14), 0, 0);
        page.addView(status);
        searchBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        searchBar.setMax(1000);
        searchBar.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        searchBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(-1, dp(8));
        sbl.topMargin = dp(10);
        page.addView(searchBar, sbl);
        quickCard = quickPortCard();

        String saved = KnownTv.here(this);
        if (pairHost != null) showAddress(pairHost, pairPort);
        else if (saved != null) a.setText(saved);
        if (finder == null) {
            finder = new Finder(this, (h, p) -> {
                pairHost = h;
                pairPort = p;
                showAddress(h, p);
                say("Found your TV: boxes \u2461 and \u2462 are filled in. Type the code and press Connect.", GREEN);
            }, (h, p) -> {
                connectHost = h;
                connectPort = p;
                // A TV that already knows this phone (paired before, for an update or Go back) needs no new code.
                work.execute(this::tryKnownTv);
            });
            finder.start();
        } else if (pairHost != null) {
            say("Found your TV: boxes \u2461 and \u2462 are filled in. Type the code and press Connect.", GREEN);
        }
        scan(saved);

        connectBtn = button("Connect", true, v -> {
            quickPort = 0;
            String digits = e.getText().toString().trim();
            if (!digits.matches("\\d{6}")) {
                say("Box \u2460: the pairing code has 6 digits.", 0xFFFF8A80);
                return;
            }
            String ipTyped = a.getText().toString().trim().replace(',', '.'), portTyped = pt.getText().toString().trim();
            if (!ipTyped.isEmpty()) {
                String bad = Address.ipProblem(ipTyped);
                if (bad != null) {
                    say("Box \u2461: " + bad, 0xFFFF8A80);
                    return;
                }
                if (portTyped.isEmpty()) {
                    say("Asking the TV at " + ipTyped + " for its Port...", SOFT);
                    connecting(() -> {
                        int asked = Address.askTv(ipTyped, Address.PAIRING, 3000);
                        if (asked > 0) {
                            showAddress(ipTyped, asked);
                            pairAndLook(ipTyped, asked, digits);
                        } else {
                            say("Box \u2462: type the Port, the number after the \":\" on the TV.", 0xFFFF8A80);
                        }
                    });
                    return;
                }
                Object[] hp = Address.parse(ipTyped + ":" + portTyped);
                if (hp == null) {
                    say("Box \u2462: the Port is a number from 1 to 65535, as the TV shows it.", 0xFFFF8A80);
                    return;
                }
                say("Connecting to your TV...", SOFT);
                connecting(() -> pairAndLook((String) hp[0], (Integer) hp[1], digits));
            } else if (pairHost != null) {
                say("Connecting to your TV...", SOFT);
                connecting(() -> pairAndLook(pairHost, pairPort, digits));
            } else if (scanning) {
                say("Still looking for your TV... You can type boxes \u2461 and \u2462 meanwhile.", SOFT);
                connecting(() -> {
                    try {
                        for (int i = 0; i < 240 && scanning && pairHost == null; i++) Thread.sleep(250);
                    } catch (InterruptedException ignored) {
                        return;
                    }
                    if (pairHost != null) pairAndLook(pairHost, pairPort, digits);
                    else say("The phone could not find the TV by itself on this Wi-Fi. Type boxes \u2461 and \u2462 as the TV shows them, then press Connect.", 0xFFFF8A80);
                });
            } else {
                say("The phone could not find the TV by itself on this Wi-Fi. Type boxes \u2461 and \u2462 as the TV shows them, then press Connect.", 0xFFFF8A80);
            }
        });
        button("Back", false, v -> ready());
    }

    // ---- 2b. A TV with only USB debugging ----
    /** Connected through USB debugging (no cable, no code): the TV asks on its own screen instead. */
    volatile boolean viaUsb;
    /** The TV it was used on: the end checks that this one closed its port. */
    volatile String usbHost;

    void usb() {
        viaUsb = true;
        screen("STEP 2 OF 4", "Turn on USB debugging", "No cable is needed. The phone uses the Wi-Fi.");
        LinearLayout how = card();
        numbered(how, 1, "On the TV, in Developer options: turn on USB debugging. If the TV asks, choose OK.");
        numbered(how, 2, "Press Connect below.");
        numbered(how, 3, "The TV asks \"Allow USB debugging?\" Tick \"Always allow\", then choose Allow or OK.");
        page.addView(label("TV's IP address"));
        EditText a = box("192.168.1.50", "0123456789.,");
        page.addView(a, new LinearLayout.LayoutParams(-1, dp(56)));
        addressBox = a;
        portBox = null;
        status = text("Looking for your TV on the Wi-Fi...", 14, SOFT);
        status.setPadding(0, dp(14), 0, 0);
        page.addView(status);
        connectBtn = button("Connect", true, v -> {
            String ip = a.getText().toString().trim().replace(',', '.');
            if (ip.isEmpty()) {
                say("Turn on USB debugging on the TV first: the phone then finds the TV by itself. Or type the address from the TV: Settings > Network & Internet, your Wi-Fi.", 0xFFFF8A80);
                return;
            }
            String bad = Address.ipProblem(ip);
            if (bad != null) {
                say(Character.toUpperCase(bad.charAt(0)) + bad.substring(1), 0xFFFF8A80);
                return;
            }
            say("Connecting to your TV...", SOFT);
            connecting(() -> usbAndLook(ip));
        });
        button("Back", false, v -> ready());
        findUsb(a, KnownTv.here(this));
    }

    /** Fills in the address of the TV with USB debugging on, looking again until it is switched on. */
    void findUsb(EditText box, String saved) {
        new Thread(() -> {
            try {
                while (viaUsb && addressBox == box && !isDestroyed()) {
                    List<String> hosts = new ArrayList<>();
                    if (saved != null) hosts.add(saved);
                    for (String h : Address.neighbours()) if (!hosts.contains(h)) hosts.add(h);
                    List<String> found = Address.answering(hosts, 700, AdbTv.USB_PORT);
                    if (!viaUsb || addressBox != box) return;
                    // The TV this phone set up before wins; else only a single answer is sure to be this TV.
                    boolean sure = found.size() == 1 || (saved != null && found.contains(saved));
                    if (sure) {
                        ui.post(() -> {
                            if (addressBox != box || box.getText().length() > 0) return;
                            box.setText(found.get(0));
                            say("Found your TV. Press Connect.", GREEN);
                        });
                        return;
                    }
                    if (!found.isEmpty()) {
                        say("More than one TV answers. Type the address of this one: on the TV, Settings > Network & Internet, your Wi-Fi.", SOFT);
                        return;
                    }
                    Thread.sleep(2000);
                }
            } catch (Exception ignored) {
                // the address can still be typed
            }
        }, "find-usb").start();
    }

    void usbAndLook(String ip) {
        try {
            if (!Address.open(ip, AdbTv.USB_PORT, 3000)) {
                throw new IOException("The TV at " + ip + " doesn't answer. Check that USB debugging is on, and that the phone is on the same Wi-Fi as the TV. "
                        + "If Developer options also has \"Network debugging\" or \"ADB over network\", turn that on too. If it still doesn't answer, restart the TV.");
            }
            say("Look at the TV: tick \"Always allow\", then choose Allow or OK.", GOLD);
            if (!AdbTv.connectAsking(tv, ip, 60)) {
                throw new IOException("The TV was not allowed to connect. Press Connect to be asked again.");
            }
            usbHost = connectHost = ip;
            connectPort = AdbTv.USB_PORT;
            say("Looking at your TV...", SOFT);
            look();
        } catch (Exception e) {
            say(e.getMessage() == null ? e.toString() : e.getMessage(), 0xFFFF8A80);
        }
    }

    TextView label(String t) {
        TextView v = text(t, 13, SOFT);
        v.setPadding(0, dp(16), 0, dp(6));
        return v;
    }

    volatile boolean scanning;
    TextView connectBtn;
    ProgressBar searchBar;
    LinearLayout quickCard;
    volatile int quickPort;

    /**
     * Shown while the phone searches for the TV's connection: the TV's own Wireless debugging screen shows that
     * Port, so typing it ends the wait at once. The search goes on meanwhile.
     */
    LinearLayout quickPortCard() {
        LinearLayout c = card();
        c.setVisibility(View.GONE);
        TextView t = text("Don't want to wait?", 16, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        c.addView(t);
        TextView how = text("Press Back once on the TV remote. The TV shows \"IP address & Port\". Type the number after the \":\" here.", 14.5f, SOFT);
        how.setPadding(0, dp(6), 0, dp(10));
        c.addView(how);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText port = box("41235", "0123456789");
        port.setInputType(InputType.TYPE_CLASS_NUMBER);
        port.setFilters(new InputFilter[] {new InputFilter.LengthFilter(5)});
        row.addView(port, new LinearLayout.LayoutParams(0, dp(52), 1f));
        TextView use = text("Use it", 16, INK);
        use.setGravity(Gravity.CENTER);
        use.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(26));
        g.setColor(GOLD);
        use.setBackground(g);
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(dp(110), dp(52));
        ul.leftMargin = dp(10);
        row.addView(use, ul);
        c.addView(row);
        use.setOnClickListener(v -> {
            String typed = port.getText().toString().trim();
            int p = typed.matches("\\d{1,5}") ? Integer.parseInt(typed) : 0;
            if (p < 1 || p > 65535) {
                how.setText("Type the number after the \":\" in \"IP address & Port\" on the TV, for example 41235.");
                how.setTextColor(0xFFFF8A80);
                return;
            }
            quickPort = p;
            how.setText("Trying Port " + p + "...");
            how.setTextColor(SOFT);
        });
        return c;
    }

    /** Shows how far the search for the TV's connection has got, from the ports really tried so far. */
    void searching(int done, int total, int secondsLeft) {
        ui.post(() -> {
            if (searchBar == null) return;
            searchBar.setVisibility(View.VISIBLE);
            if (quickCard != null) quickCard.setVisibility(View.VISIBLE);
            searchBar.setProgress(total <= 0 ? 0 : (int) (1000L * done / total));
            int pct = total <= 0 ? 0 : (int) (100L * done / total);
            String left = secondsLeft < 0 ? "" : secondsLeft < 60 ? ", about " + secondsLeft + " s left"
                    : ", about " + (secondsLeft / 60) + " min " + (secondsLeft % 60) + " s left";
            if (status != null) {
                status.setText("\u2713 Code accepted. Now finding the TV's connection: " + pct + "% checked" + left + ". It usually turns up before the end.");
                status.setTextColor(SOFT);
            }
        });
    }

    void searchDone() {
        ui.post(() -> {
            if (searchBar != null) searchBar.setVisibility(View.GONE);
            if (quickCard != null) quickCard.setVisibility(View.GONE);
        });
    }

    /**
     * Runs one connection attempt. Connect is greyed out and reads "Connecting..." until it ends, so a second press
     * can't start another attempt with a code the TV has already used.
     */
    void connecting(Runnable job) {
        busy(true);
        work.execute(() -> {
            try {
                job.run();
            } finally {
                busy(false);
            }
        });
    }

    void busy(boolean on) {
        ui.post(() -> {
            if (connectBtn == null) return;
            connectBtn.setEnabled(!on);
            connectBtn.setAlpha(on ? 0.5f : 1f);
            connectBtn.setText(on ? "Connecting..." : "Connect");
        });
    }

    /**
     * Looks for the TV while the code is typed: first the TV this phone set up before, then every device on the
     * Wi-Fi with a TV's ports open, asking each for its pairing Port. Fills in boxes 2 and 3 when found.
     */
    void scan(String saved) {
        if (scanning || pairHost != null) return;
        scanning = true;
        new Thread(() -> {
            try {
                List<String> hosts = new ArrayList<>();
                if (saved != null) hosts.add(saved);
                for (String h : Address.tvs(Address.neighbours(), 600)) if (!hosts.contains(h)) hosts.add(h);
                for (String h : hosts) {
                    if (pairHost != null) return;
                    int p = Address.askTv(h, Address.PAIRING, 2000);
                    if (p > 0 && pairHost == null) {
                        pairHost = h;
                        pairPort = p;
                        showAddress(h, p);
                        say("Found your TV: boxes \u2461 and \u2462 are filled in. Type the code and press Connect.", GREEN);
                        return;
                    }
                }
                if (pairHost == null) say("The phone could not find the TV by itself. Type boxes \u2461 and \u2462 as the TV shows them.", SOFT);
            } catch (Exception ignored) {
                // the typed boxes still work
            } finally {
                scanning = false;
            }
        }, "scan").start();
    }

    volatile boolean looking;

    void tryKnownTv() {
        if (viaUsb || looking || setup != null || connectHost == null) return;
        try {
            if (tv.connect(connectHost, connectPort)) {
                busy(true);
                try {
                    say("Found your TV. It knows this phone already.", GREEN);
                    look();
                } finally {
                    busy(false);
                }
            }
        } catch (Exception e) {
            // Not paired with this phone yet: the code is needed.
        }
    }

    void look() throws Exception {
        if (looking) return;
        looking = true;
        try {
            HadithArt art = new HadithArt(this);
            setup = new Setup(tv, AppFiles.assets(this), AppFiles.store(this), progress, lang -> art.all(lang, null));
            about = setup.look();
            KnownTv.save(this, connectHost);
            ui.post(this::choose);
        } finally {
            looking = false;
        }
    }

    /** Pairs with code at host:port (or, with code null, uses a pairing that was just made), connects and looks. */
    void pairAndLook(String host, int port, String code) {
        try {
            try {
                if (code != null && !tv.pair(host, port, code)) throw new IOException("The TV did not accept the code.");
            } catch (java.net.ConnectException | java.net.SocketTimeoutException | java.net.NoRouteToHostException e) {
                throw new IOException("The phone can't reach " + host + ":" + port + ". Check the address on the TV, and that the phone is on the same Wi-Fi as the TV (not mobile data, a guest Wi-Fi or a VPN).");
            }
            for (int i = 0; i < 24 && connectHost == null; i++) Thread.sleep(250);
            if (connectHost != null && !connectHost.equals(host)) connectHost = null;  // announced by another TV
            if (connectHost == null) {
                // The Wi-Fi didn't pass on the TV's connection port either: try the TV's open ports, as adb would.
                searching(0, 1, -1);
                int found;
                try {
                    found = AdbTv.connectByPorts(tv, host, port, new AdbTv.Search() {
                        @Override
                        public void progress(int done, int total, int secondsLeft) {
                            searching(done, total, secondsLeft);
                        }

                        @Override
                        public int typedPort() {
                            return quickPort;
                        }
                    });
                } finally {
                    searchDone();
                }
                if (found > 0) {
                    connectHost = host;
                    connectPort = found;
                }
                if (connectHost == null) throw new IOException("Paired, but the TV did not open its connection. Close and open Wireless debugging on the TV, then try again.");
            } else if (!tv.connect(connectHost, connectPort)) {
                throw new IOException("The TV refused the connection.");
            }
            look();
        } catch (Exception e) {
            String why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            say("Could not connect: " + why + "\nThe code changes each time: get a new one on the TV and type it again.", 0xFFFF8A80);
        }
    }

    // ---- 3. Choose ----
    void choose() {
        String name = (about.brand + " " + about.model).trim();
        screen("STEP 3 OF 4", "Set up your TV", null);
        LinearLayout tvCard = card();
        tvCard.addView(text(name.isEmpty() ? "Your TV" : name, 17, TEXT));
        tvCard.addView(text((about.hasLauncherX ? "Google TV" : "Android TV") + "  \u00B7  \u2713 Connected", 13, GREEN));
        if (!about.isTv) {
            page.addView(text("\nThis is not an Android TV or Google TV, so Muslim TV will not set it up. Nothing was changed.", 16, 0xFFFF8A80));
            button("Close", true, v -> finish());
            return;
        }
        if (about.matches.isEmpty()) {
            page.addView(text("\nThere is no tested list for this TV yet, so Muslim TV cannot set it up safely. Nothing was changed.", 16, 0xFFFF8A80));
            button("Close", true, v -> finish());
            return;
        }
        final String[] mode = {about.hasMuslimTv ? "update" : "full"};
        // Muslim TV is already on this TV: update it, set it up again, or put the TV back as it was before.
        final Runnable[] applyMode = {() -> { }};
        if (about.hasMuslimTv) {
            LinearLayout modeCard = card();
            TextView mt = text("Welcome back! Muslim TV is already on this TV. What would you like to do?", 17, TEXT);
            mt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            mt.setPadding(0, 0, 0, dp(10));
            modeCard.addView(mt);
            String[] modeKeys = {"update", "full", "undo"};
            String[] modeNames = {"Update Muslim TV\nThe newest version. Your apps stay as they are",
                    "Choose my apps again\nPick again which apps are switched off",
                    "Remove Muslim TV\nYour TV goes back to how it was"};
            List<TextView> opts = new ArrayList<>();
            for (int i = 0; i < modeNames.length; i++) {
                TextView o = text(modeNames[i], 15, TEXT);
                o.setGravity(Gravity.CENTER_VERTICAL);
                o.setPadding(dp(16), dp(10), dp(12), dp(10));
                o.setLineSpacing(dp(2), 1f);
                final int at = i;
                o.setOnClickListener(v -> {
                    mode[0] = modeKeys[at];
                    for (int k = 0; k < opts.size(); k++) paintChip(opts.get(k), k == at);
                    applyMode[0].run();
                });
                LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2);
                ol.bottomMargin = dp(8);
                modeCard.addView(o, ol);
                opts.add(o);
            }
            for (int k = 0; k < opts.size(); k++) paintChip(opts.get(k), k == 0);
        }

        boolean sure = about.matches.get(0).strong();
        // Asked only when the phone can't tell which tested TV this is.
        if (!sure) page.addView(text("\nWhich TV is this? Pick yours: each list is tested on that model", 14, GOLD));
        Spinner list = new Spinner(this);
        List<String> names = new ArrayList<>();
        if (!sure) names.add("Choose your TV...");
        for (Lists.Match m : about.matches) names.add(m.tv + (m.os.isEmpty() ? "" : " (" + m.os + ")"));
        final int offset = sure ? 0 : 1;
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        if (!sure) page.addView(list);

        // 1. Where the TV is: its prayer times, and the day the Islamic month starts there.
        LinearLayout where = section(1, "YOUR CITY", "Where is this TV?");
        TextView picked = text(city == null ? "Not chosen yet. Without it, the TV asks for the city later." : "\u2713  " + city.name, 15, city == null ? DIM : GREEN);
        picked.setPadding(0, 0, 0, dp(8));
        where.addView(picked);
        TextView hijri = text("", 13, DIM);
        Runnable showHijri = () -> {
            if (city == null) {
                hijri.setVisibility(View.GONE);
                return;
            }
            hijri.setVisibility(View.VISIBLE);
            hijri.setText(hijriLater
                    ? "Islamic date: one day after Saudi Arabia, as is usual in " + countryOf(city) + ". Tap to change."
                    : "Islamic date: the same day as Saudi Arabia. Tap to change.");
        };
        hijri.setOnClickListener(v -> {
            hijriLater = !hijriLater;
            showHijri.run();
        });
        TextView here = small("Use this phone's location", true, v -> askLocation(picked, showHijri));
        where.addView(here, new LinearLayout.LayoutParams(-1, dp(46)));
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setPadding(0, dp(10), 0, 0);
        EditText typed = new EditText(this);
        typed.setSingleLine(true);
        typed.setHint("Or type your city");
        typed.setHintTextColor(0x60FFFFFF);
        typed.setTextColor(TEXT);
        typed.setTextSize(15);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(0x14FFFFFF);
        tg.setCornerRadius(dp(12));
        typed.setBackground(tg);
        typed.setPadding(dp(12), 0, dp(12), 0);
        searchRow.addView(typed, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        TextView find = small("Search", false, v -> searchCity(typed.getText().toString(), results, picked, showHijri));
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(dp(96), dp(46));
        fl.leftMargin = dp(8);
        searchRow.addView(find, fl);
        where.addView(searchRow);
        where.addView(results);
        hijri.setPadding(0, dp(10), 0, 0);
        where.addView(hijri);
        showHijri.run();

        // 2. The language of the hadith meanings.
        LinearLayout hadithCard = section(2, "HADITH", "Which language should hadith meanings be shown in?");
        // The language chosen on the TV, else the one picked here last time, else the TV's own.
        String saved = about.hadithLang != null ? about.hadithLang : KnownTv.hadithLang(this);
        String tvLang = saved != null ? saved : Lists.lang(about.locale);
        int sel = 0;
        String[] langNames = new String[LANGS.length];
        for (int i = 0; i < LANGS.length; i++) {
            langNames[i] = LANGS[i][1];
            if (LANGS[i][0].equals(tvLang)) sel = i;
        }
        final int[] lang = {sel};
        chips(hadithCard, langNames, sel, i -> lang[0] = i);
        hadithCard.addView(hint("The Arabic is always shown, with its meaning under it."));

        // 3. The Calendar.
        LinearLayout calCard = section(3, "CALENDAR", "Add the Islamic Calendar app?");
        final int[] calOn = {0};
        chips(calCard, new String[] {"Yes", "No"}, 0, i -> calOn[0] = i);
        calCard.addView(hint("A month at a glance, with the Islamic days and holidays."));

        // 4. The apps that are switched off, folded away: most families keep the tested list as it is.
        LinearLayout appsCard = section(4, "UNUSED APPS", "Switch off the apps you don't use?");
        TextView count = hint("");
        appsCard.addView(count);
        LinearLayout apps = new LinearLayout(this);
        apps.setOrientation(LinearLayout.VERTICAL);
        apps.setVisibility(View.GONE);
        TextView open = text("Choose which apps to keep  \u25BE", 14, GOLD);
        open.setPadding(0, dp(10), 0, dp(4));
        open.setOnClickListener(v -> {
            boolean show = apps.getVisibility() != View.VISIBLE;
            apps.setVisibility(show ? View.VISIBLE : View.GONE);
            open.setText(show ? "Hide the list  \u25B4" : "Choose which apps to keep  \u25BE");
        });
        appsCard.addView(open);
        appsCard.addView(apps);
        List<CheckBox> keep = new ArrayList<>();
        Runnable fill = () -> {
            apps.removeAllViews();
            keep.clear();
            try {
                int at = list.getSelectedItemPosition() - offset;
                if (at < 0) {
                    count.setText("Pick your TV above first.");
                    return;
                }
                List<Lists.App> all = setup.apps(about.matches.get(at).folder);
                for (Lists.App a : all) keep.add(check(apps, friendly(a), false));
                count.setText(all.size() + " apps will be switched off, not deleted. Tick any you want to keep. \"Go back\" turns them all on again.");
            } catch (IOException e) {
                apps.addView(text(e.getMessage(), 14, 0xFFFF8A80));
            }
        };
        list.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                fill.run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        fill.run();
        page.addView(hint("The azan voices are chosen later on the TV, in Prayer Times."));
        TextView start = button("Start setup", true, v -> {
            int at = list.getSelectedItemPosition() - offset;
            if (at < 0) {
                android.widget.Toast.makeText(this, "Pick your TV from the list first.", android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            Setup.Choices c = new Setup.Choices();
            c.folder = about.matches.get(at).folder;
            for (int i = 0; i < keep.size(); i++) if (keep.get(i).isChecked()) c.keep.add(i + 1);
            // Google's home stays on in the background, so the remote's Netflix and YouTube buttons keep working.
            c.googleTv = about.hasLauncherX;
            c.lang = LANGS[lang[0]][0];
            if (!mode[0].equals("undo")) KnownTv.saveHadithLang(this, c.lang);
            c.city = city;
            if (city != null) KnownTv.saveHijriLater(this, hijriLater);
            c.hijriOffset = KnownTv.hijriLater(this) ? -1 : 0;
            c.calendar = calOn[0] == 0;
            c.update = mode[0].equals("update");
            if (mode[0].equals("undo")) {
                new android.app.AlertDialog.Builder(this)
                        .setTitle("Remove Muslim TV?")
                        .setMessage("Your TV will look and work the way it did before: its own home screen comes back, and every app that was switched off comes back on. Nothing of yours is lost, and you can add Muslim TV again any time.")
                        .setPositiveButton("Remove", (d, w) -> install(c, true))
                        .setNegativeButton("Cancel", null)
                        .show();
                return;
            }
            install(c, false);
        });
        applyMode[0] = () -> {
            boolean undo = mode[0].equals("undo");
            int ask = undo ? View.GONE : View.VISIBLE;
            where.setVisibility(ask);
            hadithCard.setVisibility(ask);
            calCard.setVisibility(ask);
            appsCard.setVisibility(mode[0].equals("full") ? View.VISIBLE : View.GONE);
            start.setText(undo ? "Remove Muslim TV" : mode[0].equals("update") ? "Update Muslim TV" : "Start setup");
        };
        applyMode[0].run();
    }

    // ---- the city ----
    City city;
    boolean hijriLater;
    static final int LOCATION_ASK = 7;
    Runnable afterLocation;

    void setCity(City c, TextView picked, Runnable showHijri) {
        city = c;
        hijriLater = c.hijriOffset() < 0;
        ui.post(() -> {
            picked.setText("\u2713  " + c.name);
            picked.setTextColor(GREEN);
            showHijri.run();
        });
    }

    void askLocation(TextView picked, Runnable showHijri) {
        afterLocation = () -> {
            picked.setText("Finding this phone's location...");
            picked.setTextColor(SOFT);
            new Thread(() -> {
                City c = null;
                try {
                    c = Locate.here(this);
                } catch (Exception ignored) {
                    // typed city instead
                }
                if (c != null) setCity(c, picked, showHijri);
                else ui.post(() -> {
                    picked.setText("The phone could not tell its location (is Location on?). Type your city instead.");
                    picked.setTextColor(0xFFFF8A80);
                });
            }, "locate").start();
        };
        if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            afterLocation.run();
        } else {
            requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_ASK);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != LOCATION_ASK || afterLocation == null) return;
        if (results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) afterLocation.run();
        else android.widget.Toast.makeText(this, "No problem: type your city instead.", android.widget.Toast.LENGTH_LONG).show();
    }

    void searchCity(String q, LinearLayout results, TextView picked, Runnable showHijri) {
        if (q.trim().length() < 2) return;
        results.removeAllViews();
        results.addView(hint("Searching..."));
        new Thread(() -> {
            List<City> found;
            try {
                found = Locate.search(q);
            } catch (Exception e) {
                found = null;
            }
            final List<City> res = found;
            ui.post(() -> {
                results.removeAllViews();
                if (res == null || res.isEmpty()) {
                    results.addView(hint(res == null ? "The phone needs the internet to search. Try again, or use this phone's location." : "Nothing found. Try another spelling, or a bigger town nearby."));
                    return;
                }
                for (City c : res) {
                    TextView row = text(c.name, 15, TEXT);
                    row.setPadding(dp(4), dp(10), dp(4), dp(10));
                    row.setOnClickListener(v -> {
                        results.removeAllViews();
                        setCity(c, picked, showHijri);
                    });
                    results.addView(row);
                }
            });
        }, "city").start();
    }

    static String countryOf(City c) {
        switch (c.country) {
            case "BD": return "Bangladesh";
            case "PK": return "Pakistan";
            case "IN": return "India";
            default: return "your country";
        }
    }

    /** An app's note in plain words: its first part, before any technical detail. */
    static String friendly(Lists.App a) {
        String n = a.note.isEmpty() ? a.pkg : a.note.split("[;(]")[0].trim();
        return n.isEmpty() ? a.pkg : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    LinearLayout section(int n, String title, String question) {
        LinearLayout c = card();
        TextView t = text(n + "  \u00B7  " + title, 11.5f, GOLD);
        t.setLetterSpacing(0.08f);
        c.addView(t);
        TextView q = text(question, 17, TEXT);
        q.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        q.setPadding(0, dp(4), 0, dp(10));
        c.addView(q);
        return c;
    }

    TextView hint(String t) {
        TextView v = text(t, 13, DIM);
        v.setPadding(0, dp(8), 0, 0);
        return v;
    }

    /** A small button inside a card; main ones are gold. */
    TextView small(String t, boolean main, View.OnClickListener click) {
        TextView b = text(t, 15, main ? INK : TEXT);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(23));
        if (main) g.setColor(GOLD);
        else g.setStroke(dp(1.2f), 0x50FFFFFF);
        b.setBackground(g);
        b.setOnClickListener(click);
        return b;
    }

    /** Buttons in rows of up to 4, one picked at a time. */
    void chips(LinearLayout parent, String[] names, int picked, java.util.function.IntConsumer onPick) {
        List<TextView> all = new ArrayList<>();
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.bottomMargin = dp(8);
                parent.addView(row, rl);
            }
            TextView c = text(names[i], 13.5f, TEXT);
            c.setGravity(Gravity.CENTER);
            c.setSingleLine(true);
            final int at = i;
            c.setOnClickListener(v -> {
                for (int k = 0; k < all.size(); k++) paintChip(all.get(k), k == at);
                onPick.accept(at);
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(40), 1f);
            if (i % 4 != 0) cl.leftMargin = dp(6);
            row.addView(c, cl);
            all.add(c);
        }
        // Keep the last row's buttons the same width as the others.
        for (int i = names.length; i % 4 != 0; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, dp(40), 1f));
        for (int k = 0; k < all.size(); k++) paintChip(all.get(k), k == picked);
    }

    void paintChip(TextView c, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        if (on) g.setColor(GOLD);
        else g.setStroke(dp(1), 0x50FFFFFF);
        c.setBackground(g);
        c.setTextColor(on ? INK : TEXT);
    }

    // ---- 4. Installing, then Done ----
    ProgressBar bar;
    TextView details;
    final Progress progress = new Progress() {
        @Override
        public void step(int number, int total, String title) {
            lastMove = System.currentTimeMillis();
            ui.post(() -> {
                if (bar != null) {
                    bar.setMax(total);
                    bar.setProgress(number);
                }
                say(title, TEXT);
            });
        }

        @Override
        public void line(String t) {
            lastMove = System.currentTimeMillis();
            ui.post(() -> {
                if (details != null) details.append(t + "\n");
            });
        }
    };

    void install(Setup.Choices c, boolean undo) {
        installScreen(undo);
        work.execute(() -> {
            try {
                if (undo) setup.goBack(c.folder);
                else setup.run(c);
                setup.closeDebugging(viaUsb);
                boolean left = viaUsb && Address.staysOpen(usbHost, AdbTv.USB_PORT);
                ui.post(() -> done(undo, left));
            } catch (Exception e) {
                String why = e.getMessage() == null ? e.toString() : e.getMessage();
                ui.post(() -> {
                    say("Stopped: " + why, 0xFFFF8A80);
                    if (details != null && details.getParent() instanceof View) ((View) details.getParent()).setVisibility(View.VISIBLE);
                    button("Try again", true, v -> ready());
                });
            }
        });
    }

    void installScreen(boolean undo) {
        screen("STEP 4 OF 4", undo ? "Removing Muslim TV" : "Installing", "About 5 minutes. The TV goes to its Home screen by itself: keep it on, and put the remote down until it's done.");
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(10));
        lp.topMargin = dp(18);
        page.addView(bar, lp);
        status = text("Starting...", 17, TEXT);
        status.setPadding(0, dp(12), 0, dp(8));
        page.addView(status);
        details = text("", 12.5f, DIM);
        details.setTypeface(Typeface.MONOSPACE);
        // The technical log is for someone helping: hidden until asked for.
        LinearLayout log = card();
        log.addView(details);
        log.setVisibility(View.GONE);
        TextView more = text("Show details", 14, GOLD);
        more.setPadding(0, dp(10), 0, dp(10));
        more.setOnClickListener(v -> {
            boolean show = log.getVisibility() != View.VISIBLE;
            log.setVisibility(show ? View.VISIBLE : View.GONE);
            more.setText(show ? "Hide details" : "Show details");
        });
        page.removeView(log);
        // Shown only if nothing has moved for a minute and a half: the one thing a person can do about it.
        stuck = text("Taking a while? If the TV still shows its settings, press Home on the TV remote once. Otherwise just wait: it carries on by itself.", 14.5f, GOLD);
        stuck.setPadding(0, dp(4), 0, dp(8));
        stuck.setVisibility(View.GONE);
        page.addView(stuck);
        page.addView(more);
        page.addView(log);
        lastMove = System.currentTimeMillis();
        watchStuck();
    }

    TextView stuck;
    volatile long lastMove;

    void watchStuck() {
        ui.postDelayed(() -> {
            if (stuck == null || !stuck.isAttachedToWindow()) return;
            stuck.setVisibility(System.currentTimeMillis() - lastMove > 90_000 ? View.VISIBLE : View.GONE);
            watchStuck();
        }, 5000);
    }

    /** left: the TV still answers although its debugging was switched off, so it has to be switched off by hand. */
    void done(boolean undo, boolean left) {
        String way = viaUsb ? "USB debugging" : "Wireless debugging";
        String off = "Turn " + way + " off on the TV: Settings > System (or Device Preferences) > Developer options. This TV kept it on.";
        if (undo) {
            screen("DONE", "The TV is back as it was", "Its own home screen is back and the apps it came with are on again." + (left ? "" : " " + way + " was switched off."));
            LinearLayout c = card();
            numbered(c, 1, "Restart the TV once.");
            numbered(c, 2, left ? off : "Check on the TV: Settings > System (or Device Preferences) > Developer options > " + way + " is off.");
            button("Close", true, v -> finish());
            return;
        }
        screen("DONE", "Muslim TV is on your TV", left ? "All done, except one thing for safety: see step 5." : "All done. For safety, the phone's connection to the TV has been switched off.");
        LinearLayout c = card();
        numbered(c, 1, "Press Home on the TV remote. If the TV asks about a new app, choose \"Show card\".");
        numbered(c, 2, city != null
                ? "Open Prayer Times and check the times for " + city.name + ". Weather shows the same city."
                : "Open Prayer Times and Weather once and pick your city in each.");
        numbered(c, 3, "Try the real remote: Home, Back, the app buttons.");
        numbered(c, 4, "Restart the TV once.");
        if (left) numbered(c, 5, off);
        page.addView(text("\nWant your old TV back later? Open this app again, do the same steps, and choose \"Remove Muslim TV\". Keep this app on your phone: it remembers what was switched off.", 14, DIM));
        button("Close", true, v -> finish());
    }
}
