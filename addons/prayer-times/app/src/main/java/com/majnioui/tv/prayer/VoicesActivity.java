package com.majnioui.tv.prayer;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Azan voices (Settings, Azan voices): the prayers on the left with the voice each one plays, the voices for the
 * prayer in focus on the right, and the azan volume below. OK on a voice plays it to try it, OK again on the one
 * playing saves it for that prayer; the first line goes back to the sound that came with the app (Fajr, Dhuhr to
 * Isha) or to the shared Dhuhr-to-Isha voice (one prayer). Left and Right on the volume change it in tens.
 */
public class VoicesActivity extends Activity {
    private static final int GOLD = 0xFFE9C46A;
    private static final int INK = 0xFF1B1608;
    private static final int[] SLOT_NAMES = {R.string.voice_slot_fajr, R.string.voice_slot_all,
            R.string.voice_slot_dhuhr, R.string.voice_slot_asr, R.string.voice_slot_maghrib, R.string.voice_slot_isha};

    private final Handler main = new Handler(Looper.getMainLooper());
    private Typeface font;
    private int accent, soft;
    private LinearLayout slotList, voiceList;
    private TextView title, volumeText;
    private View volumeFill;
    private LinearLayout volumeRow;
    private final View[] slotRows = new View[Voices.SLOTS.length];
    private final TextView[] slotVoice = new TextView[Voices.SLOTS.length];
    /** The slot whose voices are on the right. */
    private int slot = -1;
    /** The voices on the right, {file, label}; index 0 is the "built in / same as" line (file null). */
    private String[][] shown;
    private TextView[] voiceIcon, voiceState;
    private View[] voiceProgress;
    /** A voice being saved, so OK is not taken twice. */
    private boolean saving;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateStates();
            main.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        font = getResources().getFont(R.font.outfit);
        accent = getColor(R.color.accent);
        soft = MainActivity.blend(accent, 0xFFFFFFFF, 0.55f);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(MainActivity.blend(accent, 0xFF070D0B, 0.9f));

        // Left: the prayers.
        slotList = new LinearLayout(this);
        slotList.setOrientation(LinearLayout.VERTICAL);
        slotList.setPadding(dp(34), dp(46), dp(34), dp(30));
        slotList.setBackgroundColor(MainActivity.blend(accent, 0xFF0B1512, 0.8f));
        TextView each = text(15, 500, soft);
        each.setLetterSpacing(0.25f);
        each.setText(getString(R.string.voices_each));
        each.setPadding(dp(16), 0, 0, dp(18));
        slotList.addView(each);
        for (int i = 0; i < Voices.SLOTS.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(16), dp(10), dp(16), dp(10));
            row.setId(View.generateViewId());
            row.setFocusable(true);
            TextView name = text(19, 500, 0xFFFFFFFF);
            name.setText(getString(SLOT_NAMES[i]));
            row.addView(name);
            TextView voice = text(13, 400, 0xFFA9C9BB);
            voice.setPadding(0, dp(3), 0, 0);
            voice.setMaxLines(1);
            voice.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(voice);
            row.setOnFocusChangeListener((v, has) -> {
                if (has) showSlot(index);
                paintSlots();
            });
            row.setOnClickListener(v -> focusVoices());
            slotRows[i] = row;
            slotVoice[i] = voice;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            slotList.addView(row, lp);
        }
        root.addView(slotList, new LinearLayout.LayoutParams(dp(330), -1));

        // Right: the voices, then the volume.
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(dp(40), dp(44), dp(56), dp(30));
        title = text(28, 300, 0xFFFFFFFF);
        right.addView(title);
        TextView hint = text(14, 400, 0xFF8FA79C);
        hint.setText(getString(R.string.voices_hint));
        hint.setPadding(0, dp(6), 0, dp(14));
        right.addView(hint);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, dp(4), 0, dp(10));
        voiceList = new LinearLayout(this);
        voiceList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(voiceList, new FrameLayout.LayoutParams(-1, -2));
        right.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        volumeRow = new LinearLayout(this);
        volumeRow.setOrientation(LinearLayout.HORIZONTAL);
        volumeRow.setGravity(Gravity.CENTER_VERTICAL);
        volumeRow.setPadding(dp(18), dp(12), dp(18), dp(12));
        volumeRow.setFocusable(true);
        volumeRow.setId(View.generateViewId());
        TextView vl = text(15, 400, 0xFF9FB5AA);
        vl.setText(getString(R.string.voices_volume));
        volumeRow.addView(vl);
        FrameLayout track = new FrameLayout(this);
        track.setBackground(round(0x1FFFFFFF, dp(4)));
        volumeFill = new View(this);
        volumeFill.setBackground(round(soft, dp(4)));
        track.addView(volumeFill, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, dp(6), 1f);
        tl.setMargins(dp(16), 0, dp(16), 0);
        volumeRow.addView(track, tl);
        volumeText = text(15, 500, 0xFFFFFFFF);
        volumeRow.addView(volumeText, new LinearLayout.LayoutParams(dp(110), -2));
        volumeText.setGravity(Gravity.END);
        volumeRow.setOnFocusChangeListener((v, has) -> paintVolume());
        volumeRow.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            int step = code == KeyEvent.KEYCODE_DPAD_RIGHT ? 10 : code == KeyEvent.KEYCODE_DPAD_LEFT ? -10 : 0;
            if (step == 0) return false;
            int vol = Math.max(0, Math.min(100, Choices.azanVolume(this) + step));
            Choices.setAzanVolume(this, vol);
            Voices.setPreviewVolume(vol);
            paintVolume();
            return true;
        });
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(10);
        right.addView(volumeRow, vp);
        root.addView(right, new LinearLayout.LayoutParams(0, -1, 1f));

        setContentView(root);
        for (int i = 0; i < slotVoice.length; i++) slotVoice[i].setText(voiceLabel(Voices.SLOTS[i]));
        paintVolume();
        slotRows[0].requestFocus();
        showSlot(0);
        paintSlots();
    }

    @Override
    protected void onResume() {
        super.onResume();
        main.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(tick);
        Voices.stopPreview();
        updateStates();
    }

    /** The voice a slot plays, as the left side and the first line say it. */
    private String voiceLabel(String s) {
        String v = Voices.chosen(this, s);
        if (v != null) return Voices.label(v);
        return getString(isOnePrayer(s) ? R.string.voice_same : R.string.voice_built_in);
    }

    private static boolean isOnePrayer(String s) {
        return "dhuhr asr maghrib isha".contains(s);
    }

    private void showSlot(int index) {
        if (index == slot) return;
        slot = index;
        Voices.stopPreview();
        String s = Voices.SLOTS[index];
        String name = getString(SLOT_NAMES[index]);
        String full = getString(R.string.voices_for, name);
        SpannableString t = new SpannableString(full);
        int at = full.lastIndexOf(name);
        if (at >= 0) t.setSpan(new ForegroundColorSpan(GOLD), at, at + name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(t);

        String[][] voices = Voices.list(s, getString(R.string.voices_group_fajr), getString(R.string.voices_group_regular),
                getString(R.string.voices_group_shia));
        shown = new String[voices.length + 1][];
        shown[0] = new String[] {null, getString(isOnePrayer(s) ? R.string.voice_same : R.string.voice_built_in)};
        System.arraycopy(voices, 0, shown, 1, voices.length);
        voiceList.removeAllViews();
        voiceIcon = new TextView[shown.length];
        voiceState = new TextView[shown.length];
        voiceProgress = new View[shown.length];
        View last = null;
        for (int i = 0; i < shown.length; i++) {
            final int vi = i;
            if (Voices.heading(shown[i])) {
                // A group's heading: not focusable, so the remote moves past it.
                TextView h = text(13, 600, GOLD);
                h.setText(shown[i][1].toUpperCase(java.util.Locale.getDefault()));
                h.setLetterSpacing(0.12f);
                h.setPadding(dp(14), dp(i == 1 ? 4 : 14), 0, dp(6));
                voiceList.addView(h, new LinearLayout.LayoutParams(-1, -2));
                continue;
            }
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setFocusable(true);
            wrap.setId(View.generateViewId());
            wrap.setNextFocusLeftId(slotRows[index].getId());
            wrap.setPadding(dp(14), dp(8), dp(18), dp(5));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView icon = text(13, 500, 0xFFFFFFFF);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
            TextView label = text(18, 400, 0xFFFFFFFF);
            label.setText(shown[i][1]);
            label.setPadding(dp(14), 0, dp(10), 0);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView st = text(14, 400, 0xFF7E9489);
            row.addView(st);
            wrap.addView(row);
            FrameLayout bar = new FrameLayout(this);
            bar.setBackground(round(0x1FFFFFFF, dp(2)));
            View fill = new View(this);
            fill.setBackground(round(GOLD, dp(2)));
            bar.addView(fill, new FrameLayout.LayoutParams(0, -1));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(3));
            bl.setMargins(dp(48), dp(4), 0, 0);
            bar.setVisibility(View.INVISIBLE);   // keeps its room, so a row does not grow when it plays
            wrap.addView(bar, bl);
            wrap.setOnFocusChangeListener((v, has) -> updateStates());
            wrap.setOnClickListener(v -> press(vi));
            // While a voice plays, Right and Left move it on or back, so a long azan can be heard to its end.
            wrap.setOnKeyListener((v, code, e) -> {
                if (e.getAction() != KeyEvent.ACTION_DOWN || vi == 0 || !shown[vi][0].equals(Voices.previewing())) return false;
                int by = code == KeyEvent.KEYCODE_DPAD_RIGHT ? Voices.SKIP_MS : code == KeyEvent.KEYCODE_DPAD_LEFT ? -Voices.SKIP_MS : 0;
                if (by == 0 || !Voices.seekPreview(by)) return false;
                updateStates();
                return true;
            });
            voiceIcon[i] = icon;
            voiceState[i] = st;
            voiceProgress[i] = fill;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            voiceList.addView(wrap, lp);
            last = wrap;
        }
        if (last != null) {
            last.setNextFocusDownId(volumeRow.getId());
            volumeRow.setNextFocusUpId(last.getId());
        }
        volumeRow.setNextFocusLeftId(slotRows[index].getId());
        updateStates();
    }

    private void focusVoices() {
        if (voiceList.getChildCount() > 0) voiceList.getChildAt(Math.max(0, chosenIndex())).requestFocus();  // 0 is never a heading
    }

    /** The line of the voice the slot plays now. */
    private int chosenIndex() {
        String now = Voices.chosen(this, Voices.SLOTS[slot]);
        if (now == null) return 0;
        if ("fajr-2".equals(now)) now = "fajr";
        for (int i = 1; i < shown.length; i++) if (now.equals(shown[i][0])) return i;
        return 0;
    }

    /** OK on a voice: try it, or save the one playing; the first line saves at once. */
    private void press(int i) {
        if (saving) return;
        String s = Voices.SLOTS[slot];
        if (i == 0) {
            Voices.stopPreview();
            Voices.useBuiltIn(this, s);
            Toast.makeText(this, R.string.voice_saved, Toast.LENGTH_SHORT).show();
            refreshChosen();
            return;
        }
        String file = shown[i][0];
        if (!file.equals(Voices.previewing())) {
            Voices.preview(this, file);
            updateStates();
            return;
        }
        Voices.stopPreview();
        saving = true;
        voiceState[i].setText(getString(R.string.voice_saving));
        Voices.choose(this, file, s, ok -> {
            saving = false;
            if (isFinishing()) return;
            Toast.makeText(this, ok ? R.string.voice_saved : R.string.voice_failed,
                    ok ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
            refreshChosen();
        });
    }

    private void refreshChosen() {
        for (int i = 0; i < slotVoice.length; i++) slotVoice[i].setText(voiceLabel(Voices.SLOTS[i]));
        updateStates();
    }

    /** Icons, the ✓ of the voice in use, "1:22 / 3:58" and the bar of the one playing, the focus outline. */
    private void updateStates() {
        if (shown == null || voiceIcon == null) return;
        String playing = Voices.previewing();
        int[] at = Voices.previewProgress();
        int chosen = chosenIndex();
        for (int i = 0; i < shown.length; i++) {
            if (Voices.heading(shown[i])) continue;
            View wrap = voiceList.getChildAt(i);
            boolean focus = wrap.hasFocus() || wrap.isFocused();
            boolean play = i > 0 && shown[i][0].equals(playing);
            GradientDrawable bg = round(focus ? 0x24E9C46A : 0x00000000, dp(14));
            if (focus) bg.setStroke(dp(2), GOLD);
            wrap.setBackground(bg);
            voiceIcon[i].setText(i == 0 ? "\u2261" : play ? "\u275A\u275A" : "\u25B6");
            voiceIcon[i].setTextColor(focus ? INK : 0xFFFFFFFF);
            voiceIcon[i].setBackground(oval(focus ? GOLD : 0x14FFFFFF));
            View bar = (View) voiceProgress[i].getParent();
            String state = i == chosen ? "\u2713" : "";
            if (play && at != null && at[1] > 0) {
                state = clock(at[0]) + " / " + clock(at[1]) + "  \u00B7  " + getString(R.string.voices_choose_now);
                bar.setVisibility(View.VISIBLE);
                int w = bar.getWidth();
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) voiceProgress[i].getLayoutParams();
                lp.width = w <= 0 ? 0 : (int) ((long) w * Math.min(at[0], at[1]) / at[1]);
                voiceProgress[i].setLayoutParams(lp);
            } else {
                if (play) state = getString(R.string.voices_loading);
                bar.setVisibility(play ? View.VISIBLE : View.INVISIBLE);
            }
            if (!saving) {
                voiceState[i].setText(state);
                voiceState[i].setTextColor(i == chosen && !play ? accent : 0xFF9FB5AA);
            }
        }
    }

    private void paintSlots() {
        for (int i = 0; i < slotRows.length; i++) {
            boolean on = i == slot;
            boolean focus = slotRows[i].isFocused();
            GradientDrawable bg = round(on ? GOLD : 0x00000000, dp(14));
            if (focus && !on) bg.setStroke(dp(2), GOLD);
            slotRows[i].setBackground(bg);
            ((TextView) ((LinearLayout) slotRows[i]).getChildAt(0)).setTextColor(on ? INK : 0xFFFFFFFF);
            slotVoice[i].setTextColor(on ? 0xFF4A3C10 : 0xFFA9C9BB);
        }
    }

    private void paintVolume() {
        int vol = Choices.azanVolume(this);
        boolean focus = volumeRow.isFocused();
        volumeText.setText(focus ? "\u25C0 " + vol + "% \u25B6" : vol + "%");
        GradientDrawable bg = round(focus ? 0x24E9C46A : 0x0FFFFFFF, dp(14));
        if (focus) bg.setStroke(dp(2), GOLD);
        volumeRow.setBackground(bg);
        View track = (View) volumeFill.getParent();
        track.post(() -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) volumeFill.getLayoutParams();
            lp.width = track.getWidth() * vol / 100;
            volumeFill.setLayoutParams(lp);
        });
    }

    private static String clock(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private static GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private TextView text(float sp, int weight, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(Build.VERSION.SDK_INT >= 28 ? Typeface.create(font, weight, false) : font);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
