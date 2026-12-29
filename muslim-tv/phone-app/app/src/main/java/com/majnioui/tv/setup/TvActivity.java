package com.majnioui.tv.setup;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.Map;

/**
 * This app opened on a TV: a QR code for the phone's camera. The questions are answered on the phone (see
 * WebSetupService); this screen opens the TV's settings pages, so nobody has to look for them.
 */
public class TvActivity extends Activity implements WebSetupService.Screen {
    static final int BG = 0xFF071A14, GOLD = 0xFFE8C468, TEXT = 0xFFFFFFFF, SOFT = 0xFFB9CBC3, GREEN = 0xFF7FD6B0;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private String shown = "";
    private volatile boolean front;
    private boolean sentToAbout;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        startForegroundService(new Intent(this, WebSetupService.class));
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        front = true;
        WebSetupService.screen = this;
        if (WebSetupService.running == null) startForegroundService(new Intent(this, WebSetupService.class));
        WebSetupService s = WebSetupService.running;
        if (s != null) s.startOver();
        // Back from the About page with the developer menu now on: straight on to that menu.
        if (sentToAbout && s != null && s.developer()) {
            sentToAbout = false;
            openSettings();
        }
        look.run();
    }

    @Override
    protected void onPause() {
        super.onPause();
        front = false;
        ui.removeCallbacks(look);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (WebSetupService.screen == this) WebSetupService.screen = null;
        // Closed with Back before anything started: nothing keeps running.
        WebSetupService s = WebSetupService.running;
        if (isFinishing() && s != null && !s.working()) stopService(new Intent(this, WebSetupService.class));
    }

    /** The TV's address can change, or the Wi-Fi can come up late. */
    private final Runnable look = new Runnable() {
        @Override
        public void run() {
            refresh();
            ui.postDelayed(this, 3000);
        }
    };

    @Override
    public boolean front() {
        return front;
    }

    @Override
    public void openSettings() {
        if (!front) return;
        WebSetupService s = WebSetupService.running;
        boolean dev = s != null && s.developer();
        sentToAbout = !dev;
        for (String a : dev
                ? new String[] {Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_SETTINGS}
                : new String[] {Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS}) {
            try {
                startActivity(new Intent(a));
                return;
            } catch (Exception missing) {
                // this TV has no such page: its main settings instead
            }
        }
    }

    @Override
    public void refresh() {
        if (isDestroyed()) return;
        WebSetupService s = WebSetupService.running;
        String url = s == null ? null : s.url();
        String now = s == null ? "wait" : url == null ? "offline" : s.working() ? "working" : s.stopped() ? "stopped" : s.finished() ? "finished"
                : !s.connecting() ? "choosing" : s.asking() ? "asking" : s.phoneSeen() ? "phone " + s.developer() + url : url;
        if (now.equals(shown)) return;
        shown = now;
        if (now.equals("wait")) message("One moment...", "", null);
        else if (now.equals("offline")) message("This TV is not on the Wi-Fi", "Connect the TV to your Wi-Fi in its Settings, then come back here.", null);
        else if (now.equals("working")) message("Setting up your TV", "Follow it on your phone. Keep the TV on.", null);
        else if (now.equals("stopped")) message("The setup stopped", "Your phone says why, and lets you try again.", null);
        else if (now.equals("finished")) message(s.removed() ? "\u2713  The TV is back as it was" : "\u2713  Muslim TV is ready",
                "Press Home on the remote, then restart the TV once.", null);
        else if (now.equals("choosing")) message("\u2713  Connected", "Now answer the questions on your phone.", null);
        else if (now.equals("asking")) message("Allow USB debugging?",
                "Tick \"Always allow\" and choose Allow or OK. If the TV shows no question, tap \"The TV isn't asking\" on your phone.", null);
        else if (s.phoneSeen()) message("\u2713  Your phone is connected",
                    "The next page opens by itself. Follow the steps on your phone.", "Open it now");
        else qr(url);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String t, float sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.15f);
        return v;
    }

    private void message(String title, String body, String button) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setBackgroundColor(BG);
        p.setPadding(dp(90), dp(40), dp(90), dp(40));
        TextView t = text(title, 34, title.startsWith("\u2713") ? GREEN : TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        p.addView(t);
        TextView b = text(body, 20, SOFT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(14), 0, dp(26));
        p.addView(b);
        View focus = null;
        if (button != null) {
            TextView go = text(button, 20, 0xFF10231C);
            go.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            GradientDrawable g = new GradientDrawable();
            g.setColor(GOLD);
            g.setCornerRadius(dp(14));
            go.setBackground(g);
            go.setPadding(dp(30), dp(14), dp(30), dp(14));
            go.setDefaultFocusHighlightEnabled(false);
            go.setFocusable(true);
            go.setFocusableInTouchMode(true);
            go.setOnClickListener(v -> openSettings());
            go.setOnFocusChangeListener((v, on) -> v.animate().scaleX(on ? 1.06f : 1f).scaleY(on ? 1.06f : 1f).setDuration(120));
            p.addView(go, new LinearLayout.LayoutParams(-2, -2));
            focus = go;
        }
        setContentView(p);
        if (focus != null) focus.requestFocus();
    }

    private void row(LinearLayout p, String n, String t) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(9), 0, dp(9));
        TextView c = text(n, 18, 0xFF10231C);
        c.setGravity(Gravity.CENTER);
        c.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(GOLD);
        c.setBackground(g);
        r.addView(c, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView x = text(t, 21, TEXT);
        x.setPadding(dp(16), 0, 0, 0);
        r.addView(x);
        p.addView(r);
    }

    private void qr(String url) {
        LinearLayout all = new LinearLayout(this);
        all.setGravity(Gravity.CENTER_VERTICAL);
        all.setBackgroundColor(BG);
        all.setPadding(dp(64), dp(36), dp(64), dp(36));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_wide);
        logo.setScaleType(ImageView.ScaleType.FIT_START);
        left.addView(logo, new LinearLayout.LayoutParams(dp(210), dp(70)));
        TextView t = text("Set up this TV with your iPhone", 32, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(0, dp(14), 0, dp(12));
        left.addView(t);
        row(left, "1", "Open the Camera on your phone");
        row(left, "2", "Point it at the square code");
        row(left, "3", "Tap the link that appears");
        TextView or = text("The phone must be on the same Wi-Fi as the TV. Any phone or computer works: you can also type\n" + url, 15, SOFT);
        or.setPadding(0, dp(18), 0, 0);
        left.addView(or);
        all.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView code = new ImageView(this);
        code.setImageBitmap(square(url, dp(290)));
        code.setContentDescription(url);
        GradientDrawable white = new GradientDrawable();
        white.setColor(Color.WHITE);
        white.setCornerRadius(dp(20));
        code.setBackground(white);
        code.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(310), dp(310));
        cl.leftMargin = dp(44);
        all.addView(code, cl);
        setContentView(all);
    }

    static Bitmap square(String text, int px) {
        try {
            BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 3));
            int w = m.getWidth(), h = m.getHeight();
            int[] c = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) c[y * w + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
            return Bitmap.createBitmap(c, w, h, Bitmap.Config.ARGB_8888);
        } catch (Exception e) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        }
    }
}
