package com.majnioui.tv.prayer;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class PrayerAlertActivity extends Activity {
    // Ultra-compact card dimensions: sleek, narrow, and unobtrusive for TV watching
    private static final int CARD_WIDTH_DP = 285;
    private static final int MARGIN_RIGHT_DP = 24;
    private static final int MARGIN_TOP_DP = 20;
    private static final int TIMEOUT_SECONDS = 10;
    private static final int BOX_WIDTH_DP = 440;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int secondsRemaining = TIMEOUT_SECONDS;
    private TextView timerView;
    /** While the azan plays the card stays up; its end closes the card. Not mandatory: any key stops it. */
    private boolean azanMode;
    /** Mandatory azan: a centred box over the blurred picture; it comes back if something other than the remote pushes it away. */
    private boolean mandatory;
    private boolean azanEnded;
    /** A button already going down when the card came up was meant for the film: it does not stop the azan. */
    private static final long SETTLE_MS = 1000;
    private long shownAt;
    private final BroadcastReceiver azanDone = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            azanEnded = true;
            finish();
        }
    };

    private final Runnable countdownRunnable = new Runnable() {
        @Override
        public void run() {
            if (azanMode && AzanService.isPlaying()) {
                handler.postDelayed(this, 1000);
                return;
            }
            secondsRemaining--;
            if (secondsRemaining <= 0) {
                finish();
            } else {
                if (timerView != null) {
                    timerView.setText(getString(R.string.prayer_alert_dismiss, secondsRemaining));
                }
                handler.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        String rawName = getIntent().getStringExtra(PrayerScheduler.EXTRA_PRAYER_NAME);
        String time = getIntent().getStringExtra(PrayerScheduler.EXTRA_PRAYER_TIME);
        String place = getIntent().getStringExtra(PrayerScheduler.EXTRA_PLACE);
        if (rawName == null) rawName = "Fajr";
        if (time == null) time = "";
        if (place == null) place = Place.name(this);

        int idx = PrayerScheduler.getPrayerIndex(rawName);
        String displayName = idx >= 0 ? getString(PrayerScheduler.NAME_RES[idx]) : rawName;
        int iconRes = idx >= 0 ? PrayerScheduler.ICONS[idx] : R.drawable.icon;
        String arabicText = "";   // English names only on this TV

        shownAt = SystemClock.uptimeMillis();
        azanMode = getResources().getBoolean(R.bool.azan);
        mandatory = azanMode && AzanService.mandatory(this);
        if (azanMode) {
            // Safety net: if the receiver could not start the service, start it from here (we are visible now).
            if (!AzanService.isPlaying()) AzanService.play(this, rawName);
            IntentFilter f = new IntentFilter(AzanService.ACTION_FINISHED);
            // The flags overload exists since API 26; older releases ignore the flag.
            registerReceiver(azanDone, f, Context.RECEIVER_NOT_EXPORTED);
        }

        Typeface font = getResources().getFont(R.font.outfit);
        int accent = getColor(R.color.accent);

        if (mandatory) {
            showBox(displayName, time, iconRes, font, accent);
            return;
        }

        // Compact Slim Notification Card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(10), dp(14), dp(10));

        // Dark acrylic translucent background (frameless / borderless)
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF212161A); // 95% opacity dark slate
        bg.setCornerRadius(dp(14));
        card.setBackground(bg);

        // 1. Mini Prayer Icon container (frameless)
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        int boxSize = dp(38);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(boxSize, boxSize);
        blp.rightMargin = dp(11);
        iconBox.setLayoutParams(blp);
        GradientDrawable iconBoxBg = new GradientDrawable();
        iconBoxBg.setColor(0x282BB673);
        iconBoxBg.setCornerRadius(dp(10));
        iconBox.setBackground(iconBoxBg);

        ImageView iconView = new ImageView(this);
        iconView.setImageResource(iconRes);
        iconView.setImageTintList(ColorStateList.valueOf(accent));
        iconBox.addView(iconView, new LinearLayout.LayoutParams(dp(22), dp(22)));
        card.addView(iconBox);

        // 2. Text Column (Title + Prayer Info)
        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        infoCol.setLayoutParams(clp);

        // Row 1: Prayer Name + Arabic script
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameView = new TextView(this);
        nameView.setText(getString(R.string.prayer_alert_title, displayName));
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        nameView.setTextColor(Color.WHITE);
        nameView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 700, false) : font);
        titleRow.addView(nameView);

        if (!arabicText.isEmpty()) {
            TextView arabicView = new TextView(this);
            arabicView.setText(arabicText);
            arabicView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            arabicView.setTextColor(0xCC2BB673);
            arabicView.setPadding(dp(6), 0, 0, 0);
            titleRow.addView(arabicView);
        }

        infoCol.addView(titleRow);

        // Row 2: Time · Place
        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        subRow.setGravity(Gravity.CENTER_VERTICAL);
        subRow.setPadding(0, dp(1), 0, 0);

        TextView timeView = new TextView(this);
        timeView.setText(time);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        timeView.setTextColor(0xFF4ADE80); // soft vibrant green
        timeView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 600, false) : font);
        subRow.addView(timeView);

        TextView dot = new TextView(this);
        dot.setText(" · ");
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        dot.setTextColor(0x66FFFFFF);
        subRow.addView(dot);

        TextView placeView = new TextView(this);
        placeView.setText(place);
        placeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        placeView.setTextColor(0xB3FFFFFF);
        placeView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 400, false) : font);
        subRow.addView(placeView);

        infoCol.addView(subRow);
        card.addView(infoCol);

        // 3. Mini Countdown Pill on the right
        timerView = new TextView(this);
        timerView.setText(azanMode ? getString(R.string.azan_press_to_stop)
                : getString(R.string.prayer_alert_dismiss, secondsRemaining));
        timerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        timerView.setTextColor(0x80FFFFFF);
        timerView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 400, false) : font);
        timerView.setPadding(dp(8), 0, 0, 0);
        card.addView(timerView);

        ViewGroup.LayoutParams vlp = new ViewGroup.LayoutParams(dp(CARD_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT);
        setContentView(card, vlp);

        applyWindowPosition();
    }

    /**
     * The mandatory azan's card: a centred box. Behind it the paused picture is blurred where the TV allows
     * window blur, otherwise dimmed. Apps pause because the azan holds the sound (transient audio focus).
     */
    private void showBox(String name, String time, int iconRes, Typeface font, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(56), dp(40), dp(56), dp(32));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEB12171B);
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), 0x26FFFFFF);
        box.setBackground(bg);

        // Icon in a soft green ring
        LinearLayout ring = new LinearLayout(this);
        ring.setGravity(Gravity.CENTER);
        GradientDrawable ringBg = new GradientDrawable();
        ringBg.setShape(GradientDrawable.OVAL);
        ringBg.setColor(0x1F2BB673);
        ringBg.setStroke(dp(1.5f), 0x662BB673);
        ring.setBackground(ringBg);
        ImageView iconView = new ImageView(this);
        iconView.setImageResource(iconRes);
        iconView.setImageTintList(ColorStateList.valueOf(accent));
        ring.addView(iconView, new LinearLayout.LayoutParams(dp(28), dp(28)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(62), dp(62));
        rlp.bottomMargin = dp(18);
        box.addView(ring, rlp);

        TextView badge = new TextView(this);
        badge.setText(getString(R.string.prayer_alert_badge));
        badge.setGravity(Gravity.CENTER_HORIZONTAL);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        badge.setLetterSpacing(0.3f);
        badge.setTextColor(accent);
        badge.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 600, false) : font);
        box.addView(badge);

        TextView nameView = new TextView(this);
        nameView.setText(name);
        nameView.setGravity(Gravity.CENTER_HORIZONTAL);
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 60);
        nameView.setTextColor(Color.WHITE);
        nameView.setIncludeFontPadding(false);
        nameView.setPadding(0, dp(8), 0, dp(10));
        nameView.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 700, false) : font);
        box.addView(nameView);

        TextView line = new TextView(this);
        line.setText(time);   // the prayer and its time only, no place name
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        line.setTextColor(0xCCFFFFFF);
        line.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 400, false) : font);
        box.addView(line);

        android.view.View rule = new android.view.View(this);
        rule.setBackgroundColor(0x2EFFFFFF);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(48), dp(1));
        dl.topMargin = dp(26);
        dl.bottomMargin = dp(14);
        box.addView(rule, dl);

        TextView hint = new TextView(this);
        hint.setText(getString(R.string.azan_keys));
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setTextColor(0x73FFFFFF);
        hint.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, 400, false) : font);
        box.addView(hint);

        setContentView(box, new ViewGroup.LayoutParams(dp(BOX_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
        Window window = getWindow();
        if (window != null) {
            window.setGravity(Gravity.CENTER);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = dp(BOX_WIDTH_DP);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            boolean blur = false;
            if (Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled()) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                lp.setBlurBehindRadius(dp(28));
                blur = true;
            }
            // Blur on: a light tint keeps the picture visible. Blur off (many TVs): a deeper tint instead.
            lp.dimAmount = blur ? 0.35f : 0.7f;
            window.setAttributes(lp);
        }
    }

    private void applyWindowPosition() {
        if (mandatory) return;   // the box sets its own centred position
        Window window = getWindow();
        if (window != null) {
            window.setGravity(Gravity.TOP | Gravity.END);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = dp(CARD_WIDTH_DP);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.x = dp(MARGIN_RIGHT_DP);
            lp.y = dp(MARGIN_TOP_DP);
            window.setAttributes(lp);
        }
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyWindowPosition();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyWindowPosition();
        handler.removeCallbacks(countdownRunnable);
        secondsRemaining = TIMEOUT_SECONDS;
        if (timerView != null && !azanMode) {
            timerView.setText(getString(R.string.prayer_alert_dismiss, secondsRemaining));
        }
        handler.postDelayed(countdownRunnable, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(countdownRunnable);
    }

    private static boolean volumeKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // Down time, not event time: a button held since before the card came up keeps repeating.
        if (azanMode && !volumeKey(event.getKeyCode()) && event.getDownTime() < shownAt + SETTLE_MS) return true;
        return super.dispatchKeyEvent(event);
    }

    /** Home or an app button on the remote: stops the azan like any other button. */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (azanMode && SystemClock.uptimeMillis() >= shownAt + SETTLE_MS) stopAzan();
    }

    private void stopAzan() {
        azanEnded = true;   // the service stops a moment later: onStop must not bring the card back
        AzanService.stop(this);
        finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Something pushed the card away while the azan plays, not the remote: bring it back on top.
        if (mandatory && !azanEnded && AzanService.isPlaying() && AzanService.screenOn(this)) {
            try {
                startActivity(new Intent(getIntent()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Volume keys only change the volume; Left and Right skip; any other key stops the azan and closes the card.
        if (volumeKey(keyCode)) return super.onKeyDown(keyCode, event);
        // Right and Left move the azan on or back by 15 seconds; it keeps playing.
        if (azanMode && (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_LEFT)
                && AzanService.seek(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? Voices.SKIP_MS : -Voices.SKIP_MS)) {
            return true;
        }
        if (azanMode) {
            stopAzan();
            return true;   // Pause or Play stops the azan only; it is not passed on to the film
        }
        finish();
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (azanMode) {
            try {
                unregisterReceiver(azanDone);
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
