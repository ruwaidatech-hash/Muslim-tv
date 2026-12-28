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
    EditText addressBox;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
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
        numbered(c, 1, "Settings > System > About. Press OK on \"Android TV OS build\" 7 times, until it says you are a developer.");
        numbered(c, 2, "Back to Settings > System > Developer options. Turn on Wireless debugging.");
        numbered(c, 3, "Open Wireless debugging and choose \"Pair device with pairing code\". Leave the code on the screen.");
        page.addView(text("\nNothing is deleted: apps you don't use are switched off, and \"Go back\" brings the TV back as it was.", 14, DIM));
        button("The TV shows a code", true, v -> code());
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

    // ---- 2. Type the code ----
    void code() {
        screen("STEP 2 OF 4", "Type the 6-digit code", "The code the TV shows under \"Pair device with pairing code\".");
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(6)});
        e.setTextSize(32);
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(72));
        lp.topMargin = dp(20);
        page.addView(e, lp);
        // Some home Wi-Fi doesn't pass on the TV's announcement, so the phone can't find it by itself: then the
        // "IP address & Port" the TV shows under the code is typed here. Filled in when the phone finds the TV.
        TextView addrLabel = text("IP address & Port (the TV shows it under the code)", 13, SOFT);
        addrLabel.setPadding(0, dp(16), 0, dp(4));
        page.addView(addrLabel);
        EditText a = new EditText(this);
        a.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        a.setKeyListener(DigitsKeyListener.getInstance("0123456789.:, "));
        a.setTextSize(20);
        a.setGravity(Gravity.CENTER);
        a.setTextColor(TEXT);
        a.setHint("192.168.1.50:37123");
        a.setHintTextColor(0x40FFFFFF);
        GradientDrawable ga = new GradientDrawable();
        ga.setColor(0x14FFFFFF);
        ga.setStroke(dp(1), SOFT);
        ga.setCornerRadius(dp(14));
        a.setBackground(ga);
        page.addView(a, new LinearLayout.LayoutParams(-1, dp(56)));
        addressBox = a;
        status = text("Looking for your TV on the Wi-Fi...", 15, SOFT);
        status.setPadding(0, dp(14), 0, 0);
        page.addView(status);
        if (pairHost != null) a.setText(pairHost + ":" + pairPort);
        if (finder == null) {
            finder = new Finder(this, (h, p) -> {
                pairHost = h;
                pairPort = p;
                ui.post(() -> { if (addressBox != null) addressBox.setText(h + ":" + p); });
                say("Found your TV. Type its code.", GREEN);
            }, (h, p) -> {
                connectHost = h;
                connectPort = p;
                // A TV that already knows this phone (paired before, for an update or Go back) needs no new code.
                work.execute(this::tryKnownTv);
            });
            finder.start();
        } else if (pairHost != null) {
            say("Found your TV. Type its code.", GREEN);
        }
        TextView go = button("Connect", true, v -> {
            String digits = e.getText().toString().trim();
            if (!digits.matches("\\d{6}")) {
                say("The code has 6 digits.", 0xFFFF8A80);
                return;
            }
            String typed = a.getText().toString().trim();
            final String host;
            final int port;
            if (!typed.isEmpty()) {
                Object[] hp = Address.parse(typed);
                if (hp == null) {
                    say("Type the IP address & Port as the TV shows it, for example 192.168.1.50:37123.", 0xFFFF8A80);
                    return;
                }
                host = (String) hp[0];
                port = (Integer) hp[1];
            } else if (pairHost != null) {
                host = pairHost;
                port = pairPort;
            } else {
                // The Wi-Fi didn't pass on the TV's announcement: search for the TV, then ask for its address.
                if (searching) return;
                searching = true;
                say("Searching your Wi-Fi for the TV (up to a minute)...", SOFT);
                work.execute(() -> {
                    try {
                        searchAndLook(digits);
                    } finally {
                        searching = false;
                    }
                });
                return;
            }
            say("Connecting...", SOFT);
            work.execute(() -> pairAndLook(host, port, digits));
        });
        button("Back", false, v -> ready());
    }

    volatile boolean looking, searching;

    void tryKnownTv() {
        if (looking || setup != null || connectHost == null) return;
        try {
            if (tv.connect(connectHost, connectPort)) {
                say("Found your TV. It knows this phone already.", GREEN);
                look();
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
            ui.post(this::choose);
        } finally {
            looking = false;
        }
    }

    void searchAndLook(String code) {
        try {
            for (String h : Address.tvs(Address.neighbours(), 600)) {
                if (pairHost != null) break;  // the announcement arrived after all
                int p = Address.askTv(h, Address.PAIRING, 2000);
                if (p > 0) {
                    ui.post(() -> { if (addressBox != null) addressBox.setText(h + ":" + p); });
                    say("Found your TV at " + h + ". Connecting...", SOFT);
                    pairAndLook(h, p, code);
                    return;
                }
            }
            if (pairHost != null) {
                pairAndLook(pairHost, pairPort, code);
                return;
            }
        } catch (Exception e) {
            // fall through to typing the address
        }
        say("The phone could not find the TV by itself on this Wi-Fi. Type the IP address & Port the TV shows under the code, then press Connect. If the code has changed, type the new one too.", 0xFFFF8A80);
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
                say("Paired. Looking for the TV's connection: this can take up to 3 minutes on some Wi-Fi. Keep the TV on Wireless debugging.", SOFT);
                int found = AdbTv.connectByPorts(tv, host, port);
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
        screen("STEP 3 OF 4", "Choose", null);
        LinearLayout tvCard = card();
        tvCard.addView(text(name.isEmpty() ? "Your TV" : name, 17, TEXT));
        tvCard.addView(text("Android SDK " + about.sdk + (about.hasLauncherX ? " · Google TV" : "") + "  ✓ connected", 13, DIM));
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
        Spinner what = new Spinner(this);
        List<String> modes = new ArrayList<>();
        if (about.hasMuslimTv) {
            modes.add("Update Muslim TV (nothing else changes)");
            modes.add("Set up again");
            modes.add("Go back to the old TV");
        } else {
            modes.add("Set up Muslim TV");
        }
        what.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, modes));
        if (about.hasMuslimTv) page.addView(what);

        boolean sure = about.matches.get(0).strong();
        page.addView(text(sure ? "\nYour TV" : "\nWhich TV is this? Pick yours: each list is tested on that model", 14, sure ? DIM : GOLD));
        Spinner list = new Spinner(this);
        List<String> names = new ArrayList<>();
        if (!sure) names.add("Choose your TV...");
        for (Lists.Match m : about.matches) names.add(m.tv + (m.os.isEmpty() ? "" : " (" + m.os + ")"));
        final int offset = sure ? 0 : 1;
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        page.addView(list);

        page.addView(text("\nApps to keep on (the others are switched off, not deleted)", 14, DIM));
        LinearLayout apps = card();
        List<CheckBox> keep = new ArrayList<>();
        Runnable fill = () -> {
            apps.removeAllViews();
            keep.clear();
            try {
                int at = list.getSelectedItemPosition() - offset;
                if (at < 0) return;
                for (Lists.App a : setup.apps(about.matches.get(at).folder)) {
                    keep.add(check(apps, (a.note.isEmpty() ? a.pkg : a.note), false));
                }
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

        page.addView(text("\nHadith pictures: the Arabic, with its meaning in", 14, DIM));
        Spinner lang = new Spinner(this);
        List<String> ln = new ArrayList<>();
        String tvLang = Lists.lang(about.locale);
        int sel = 0;
        for (int i = 0; i < LANGS.length; i++) {
            ln.add(LANGS[i][1]);
            if (LANGS[i][0].equals(tvLang)) sel = i;
        }
        lang.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ln));
        lang.setSelection(sel);
        page.addView(lang);
        LinearLayout opts = card();
        CheckBox google = about.hasLauncherX ? check(opts, "The Google TV way: Google's home stays on in the background, so the remote's Netflix and YouTube buttons keep working (recommended)", true) : null;
        CheckBox behind = check(opts, "Our Hijri date is usually one day behind Saudi Arabia's (common in Bangladesh, Pakistan, India)", false);
        CheckBox cal = check(opts, "Add the Calendar (a month with Islamic days and holidays)", true);
        page.addView(text("\nYour city and the azan voices are chosen later on the TV, in Prayer Times.", 14, DIM));
        what.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                mode[0] = about.hasMuslimTv ? new String[] {"update", "full", "undo"}[pos] : "full";
                int show = mode[0].equals("full") ? View.VISIBLE : View.GONE;
                apps.setVisibility(show);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        button("Start", true, v -> {
            int at = list.getSelectedItemPosition() - offset;
            if (at < 0) {
                android.widget.Toast.makeText(this, "Pick your TV from the list first.", android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            Setup.Choices c = new Setup.Choices();
            c.folder = about.matches.get(at).folder;
            for (int i = 0; i < keep.size(); i++) if (keep.get(i).isChecked()) c.keep.add(i + 1);
            c.googleTv = google != null && google.isChecked();
            c.lang = LANGS[lang.getSelectedItemPosition()][0];
            c.hijriOffset = behind.isChecked() ? -1 : 0;
            c.calendar = cal.isChecked();
            c.update = mode[0].equals("update");
            install(c, mode[0].equals("undo"));
        });
    }

    // ---- 4. Installing, then Done ----
    ProgressBar bar;
    TextView details;
    final Progress progress = new Progress() {
        @Override
        public void step(int number, int total, String title) {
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
                setup.closeDebugging();
                ui.post(() -> done(undo));
            } catch (Exception e) {
                String why = e.getMessage() == null ? e.toString() : e.getMessage();
                ui.post(() -> {
                    say("Stopped: " + why, 0xFFFF8A80);
                    button("Try again", true, v -> ready());
                });
            }
        });
    }

    void installScreen(boolean undo) {
        screen("STEP 4 OF 4", undo ? "Going back" : "Installing", "About 5 minutes. Keep the TV on and don't touch its remote until it's done.");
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
        card().addView(details);
    }

    void done(boolean undo) {
        if (undo) {
            screen("DONE", "The TV is back as it was", "Its own home screen is back and the apps it came with are on again. Wireless debugging was switched off.");
            LinearLayout c = card();
            numbered(c, 1, "Restart the TV once.");
            numbered(c, 2, "Check on the TV: Settings > System > Developer options > Wireless debugging is off.");
            button("Close", true, v -> finish());
            return;
        }
        screen("DONE", "Muslim TV is on your TV", "Wireless debugging was switched off, so nothing can reach the TV this way any more.");
        LinearLayout c = card();
        numbered(c, 1, "Press Home. For each new app choose \"Show card\" (or \"Keep hidden\").");
        numbered(c, 2, "Open Prayer Times and pick your city. Open Weather once and pick it there too.");
        numbered(c, 3, "Try the real remote: Home, Back, the app buttons.");
        numbered(c, 4, "Restart the TV once.");
        page.addView(text("\nTo undo it all later: open this app, turn Wireless debugging on again on the TV, connect, and choose \"Go back to the old TV\". This phone keeps the record of what was switched off.", 14, DIM));
        button("Close", true, v -> finish());
    }
}
