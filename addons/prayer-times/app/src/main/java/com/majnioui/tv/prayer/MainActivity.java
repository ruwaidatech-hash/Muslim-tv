package com.majnioui.tv.prayer;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.res.ColorStateList;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Today's prayer times for one city from Aladhan (free, no account or key; only the coordinates and
 * the date are sent), with the calculation method in res/values/config.xml. The next prayer is highlighted
 * with a countdown.
 */
public class MainActivity extends Activity {
    private static final String TAG = "PrayerTimes";
    private static final String[] NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    private static final int[] NAME_RES = {
            R.string.prayer_fajr,
            R.string.prayer_sunrise,
            R.string.prayer_dhuhr,
            R.string.prayer_asr,
            R.string.prayer_maghrib,
            R.string.prayer_isha
    };
    private static final int[] ICONS = {R.drawable.ic_fajr, R.drawable.ic_sunrise, R.drawable.ic_dhuhr,
            R.drawable.ic_asr, R.drawable.ic_maghrib, R.drawable.ic_isha};
    private static final long MINUTE_MS = 60_000L;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Typeface font;
    private int accent;
    private TextView dates, next, status, placeView;
    private LinearLayout rows;
    /** Today's times as minutes after midnight, in NAMES order; null until loaded. */
    private int[] minutes;
    private String[] times;
    /** The masjid's iqamah times in NAMES order, or null without a masjid timetable. */
    private String[] iqamah;
    /** The calculation method's name as Aladhan gives it, for the status line. */
    private String methodName = "";
    /** Set when the TV's time zone is not the chosen city's: the times would be off by the difference. */
    private String zoneWarning = "";
    /** The first-run city prompt opens once per start, so Back leaves the page usable. */
    private boolean askedCity;
    /** The day the times are for (yyyy-MM-dd), to reload after midnight. */
    private String loadedFor;
    private boolean loading;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!today().equals(loadedFor)) load();
            else render();
            main.postDelayed(this, MINUTE_MS);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        font = getResources().getFont(R.font.outfit);
        accent = getColor(R.color.accent);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {(accent & 0x00FFFFFF) | 0x55000000, 0xFF050607, 0xFF050607}));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(80), dp(48), dp(80), dp(40));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        placeView = text(18, 400, 0xB3FFFFFF);
        placeView.setLetterSpacing(0.25f);
        col.addView(placeView);

        next = text(52, 300, 0xFFFFFFFF);
        next.setPadding(0, dp(10), 0, dp(4));
        col.addView(next);
        dates = text(20, 400, 0xB3FFFFFF);
        col.addView(dates);

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        rlp.setMargins(0, dp(36), 0, 0);
        col.addView(rows, rlp);

        status = text(16, 400, 0x80FFFFFF);
        status.setPadding(0, dp(18), 0, 0);
        status.setText(getString(R.string.loading));
        col.addView(status);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Place here = Place.get(this);
        if (here == null) {
            placeView.setText(getString(R.string.choose_city).toUpperCase(Locale.getDefault()));
            status.setText(getString(R.string.choose_city_hint));
            if (!askedCity) {
                askedCity = true;
                main.post(this::askCity);
            }
            return;
        }
        placeView.setText(here.name.toUpperCase(Locale.getDefault()));
        load();
        main.postDelayed(tick, MINUTE_MS);

    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(tick);
    }

    /** Change city: type a name with the remote's keyboard (or voice), pick it from the matches. */
    private void askCity() {
        if (isFinishing()) return;
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.city_hint);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.city_title)
                .setView(input)
                .setPositiveButton(R.string.city_search, (dlg, w) -> searchCity(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        input.setOnEditorActionListener((v, actionId, e) -> {
            d.dismiss();
            searchCity(input.getText().toString());
            return true;
        });
        d.show();
        input.requestFocus();
    }

    private void searchCity(String q) {
        if (q.trim().length() < 2) return;
        status.setText(getString(R.string.city_searching));
        new Thread(() -> {
            java.util.List<Place> found;
            try {
                found = Place.search(q);
            } catch (Exception e) {
                Log.w(TAG, "city search: " + e);
                found = null;
            }
            final java.util.List<Place> res = found;
            main.post(() -> {
                if (isFinishing()) return;
                if (res == null || res.isEmpty()) {
                    status.setText(getString(res == null ? R.string.offline : R.string.city_none));
                    return;
                }
                String[] labels = new String[res.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = res.get(i).name;
                new android.app.AlertDialog.Builder(this)
                        .setTitle(R.string.city_title)
                        .setItems(labels, (dlg, which) -> {
                            Place p = res.get(which);
                            Place.setManual(this, p);
                            HomeWeather.clear(this);
                            placeView.setText(p.name.toUpperCase(Locale.getDefault()));
                            reload();
                        })
                        .show();
            });
        }).start();
    }

    private void reload() {
        loadedFor = null;
        minutes = null;
        load();
    }

    /** Settings, on Menu or Left: the city, the calculation, Asr, the azan delay, the iqamah, Jumu'ah, the voices. */
    private void showSettings() {
        if (isFinishing()) return;
        String auto = getString(R.string.choice_automatic);
        int m = Choices.methodChoice(this), sc = Choices.schoolChoice(this);
        String method = m == Choices.AUTO
                ? auto + " (" + Choices.methodName(Choices.method(this)) + ")" : Choices.methodName(m);
        String asr = sc == Choices.AUTO ? auto + " (" + asrName(Choices.school(this)) + ")" : asrName(sc);
        String[] items = {
                getString(R.string.setting_city, Place.name(this).isEmpty() ? "-" : Place.name(this)),
                getString(R.string.setting_method, method),
                getString(R.string.setting_asr, asr),
                getString(R.string.setting_azan_delay, minutesLabel(Choices.azanDelay(this))),
                getString(R.string.setting_iqamah, Choices.iqamahAfter(this) <= 0 ? getString(R.string.choice_off)
                        : getString(R.string.choice_after_azan, Choices.iqamahAfter(this))),
                getString(R.string.setting_jumuah, Choices.jumuah(this) < 0 ? getString(R.string.choice_jumuah_dhuhr)
                        : clock(Choices.jumuah(this))),
                getString(R.string.setting_voices),
                getString(R.string.setting_test_azan)};
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.settings_title)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: askCity(); break;
                        case 1: pickMethod(); break;
                        case 2: pickAsr(); break;
                        case 3: pickMinutes(R.string.setting_azan_delay_title, new int[] {0, 2, 3, 5, 10, 15},
                                Choices.azanDelay(this), v -> Choices.setAzanDelay(this, v), false); break;
                        case 4: pickMinutes(R.string.setting_iqamah_title, new int[] {0, 5, 10, 15, 20, 25, 30},
                                Choices.iqamahAfter(this), v -> Choices.setIqamahAfter(this, v), true); break;
                        case 5: pickJumuah(); break;
                        case 6: showVoices(); break;
                        default: {
                            String at = PrayerScheduler.testInOneMinute(this);
                            new android.app.AlertDialog.Builder(this).setTitle(R.string.setting_test_azan)
                                    .setMessage(getString(R.string.test_azan_set, at))
                                    .setPositiveButton(android.R.string.ok, null).show();
                            break;
                        }
                    }
                })
                .show();
    }

    /** The voice of a slot ("fajr", "all", or one prayer) for the menu. */
    private String voiceLabel(String slot) {
        String v = Voices.chosen(this, slot);
        if (v != null) return Voices.label(v);
        return getString("dhuhr asr maghrib isha".contains(slot) ? R.string.voice_same : R.string.voice_built_in);
    }

    /** Azan voices: Fajr, Dhuhr to Isha together, then each of those four on its own. */
    private void showVoices() {
        int[] names = {R.string.voice_slot_fajr, R.string.voice_slot_all, R.string.voice_slot_dhuhr,
                R.string.voice_slot_asr, R.string.voice_slot_maghrib, R.string.voice_slot_isha};
        String[] items = new String[Voices.SLOTS.length];
        for (int i = 0; i < items.length; i++) {
            items[i] = getString(names[i]) + ": " + voiceLabel(Voices.SLOTS[i]);
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.setting_voices)
                .setItems(items, (d, which) -> pickVoice(Voices.SLOTS[which], getString(names[which])))
                .show();
    }

    /**
     * The voices for one slot: choosing one plays it (from the internet) to try it; "Use this voice" saves it.
     * The first line is the sound that came with the app, or for one prayer "the same as Dhuhr to Isha".
     */
    private void pickVoice(String slot, String slotName) {
        String[][] voices = Voices.list(slot);
        String[] labels = new String[voices.length + 1];
        labels[0] = getString("dhuhr asr maghrib isha".contains(slot) ? R.string.voice_same : R.string.voice_built_in);
        String now = Voices.chosen(this, slot);
        int checked = 0;
        for (int i = 0; i < voices.length; i++) {
            labels[i + 1] = voices[i][1];
            if (voices[i][0].equals(now)) checked = i + 1;
        }
        final int[] picked = {checked};
        new android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.voice_title, slotName))
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    picked[0] = which;
                    if (which == 0) Voices.stopPreview();
                    else Voices.preview(this, voices[which - 1][0]);
                })
                .setPositiveButton(R.string.voice_use, (d, w) -> {
                    Voices.stopPreview();
                    if (picked[0] == 0) {
                        Voices.useBuiltIn(this, slot);
                        android.widget.Toast.makeText(this, R.string.voice_saved, android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    android.widget.Toast.makeText(this, R.string.voice_saving, android.widget.Toast.LENGTH_SHORT).show();
                    Voices.choose(this, voices[picked[0] - 1][0], slot, ok -> android.widget.Toast.makeText(this,
                            ok ? R.string.voice_saved : R.string.voice_failed, android.widget.Toast.LENGTH_LONG).show());
                })
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener(d -> Voices.stopPreview())
                .show();
    }

    private String asrName(int school) {
        return getString(school == 1 ? R.string.asr_hanafi : R.string.asr_standard);
    }

    private String minutesLabel(int m) {
        return m <= 0 ? getString(R.string.choice_off) : getString(R.string.choice_minutes, m);
    }

    private static String clock(int minutes) {
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private void pickMethod() {
        String[] labels = new String[Choices.METHODS.length + 1];
        labels[0] = getString(R.string.choice_automatic) + " (" + Choices.methodName(Choices.methodFor(
                Place.get(this) == null ? "" : Place.get(this).country)) + ")";
        int checked = 0;
        for (int i = 0; i < Choices.METHODS.length; i++) {
            labels[i + 1] = Choices.METHOD_NAMES[i];
            if (Choices.METHODS[i] == Choices.methodChoice(this)) checked = i + 1;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.setting_method_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Choices.setMethod(this, which == 0 ? Choices.AUTO : Choices.METHODS[which - 1]);
                    d.dismiss();
                    reload();
                })
                .show();
    }

    private void pickAsr() {
        String[] labels = {getString(R.string.choice_automatic), getString(R.string.asr_standard),
                getString(R.string.asr_hanafi)};
        int c = Choices.schoolChoice(this);
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.setting_asr_title)
                .setSingleChoiceItems(labels, c == Choices.AUTO ? 0 : c + 1, (d, which) -> {
                    Choices.setSchool(this, which == 0 ? Choices.AUTO : which - 1);
                    d.dismiss();
                    reload();
                })
                .show();
    }

    private interface IntSetter {
        void set(int value);
    }

    private void pickMinutes(int title, int[] values, int current, IntSetter setter, boolean afterAzan) {
        String[] labels = new String[values.length];
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] <= 0 ? getString(R.string.choice_off) : afterAzan
                    ? getString(R.string.choice_after_azan, values[i]) : getString(R.string.choice_minutes, values[i]);
            if (values[i] == current) checked = i;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    setter.set(values[which]);
                    d.dismiss();
                    reload();
                })
                .show();
    }

    private void pickJumuah() {
        int[] values = {-1, 12 * 60, 12 * 60 + 15, 12 * 60 + 30, 12 * 60 + 45, 13 * 60, 13 * 60 + 15, 13 * 60 + 30,
                13 * 60 + 45, 14 * 60};
        String[] labels = new String[values.length];
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] < 0 ? getString(R.string.choice_jumuah_dhuhr) : clock(values[i]);
            if (values[i] == Choices.jumuah(this)) checked = i;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.setting_jumuah_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Choices.setJumuah(this, values[which]);
                    d.dismiss();
                    reload();
                })
                .show();
    }

    /** OK plays the azan now (or stops it), to try the sound and the volume. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_MENU) {
            if (Place.get(this) == null) askCity();
            else showSettings();
            return true;
        }
        if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
                && getResources().getBoolean(R.bool.azan)) {
            if (AzanService.isPlaying()) AzanService.stop(this);
            else AzanService.play(this, "Dhuhr", true);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
    }

    private void load() {
        if (loading) return;
        loading = true;
        final String day = today();
        final Place where = Place.get(this);
        if (where == null) {
            loading = false;
            return;
        }
        String url = PrayerScheduler.timingsUrl(this, where,
                new SimpleDateFormat("dd-MM-yyyy", Locale.ROOT).format(new Date()));
        new Thread(() -> {
            JSONObject json = null;
            Masjid.refresh(MainActivity.this);
            try {
                json = new JSONObject(fetch(url));
            } catch (Exception e) {
                Log.w(TAG, "fetch: " + e);
            }
            final JSONObject result = json;
            main.post(() -> {
                loading = false;
                if (result == null) {
                    status.setText(getString(R.string.offline));
                    return;
                }
                try {
                    parse(result.getJSONObject("data"));
                    loadedFor = day;
                    if (getResources().getBoolean(R.bool.reminders)) {
                        PrayerScheduler.saveTimingsAndSchedule(MainActivity.this, day, NAMES, times, minutes, where.name);
                    } else {
                        PrayerScheduler.cancel(MainActivity.this);
                    }
                    render();
                } catch (Exception e) {
                    Log.w(TAG, "parse: " + e);
                    status.setText(getString(R.string.unexpected_error));
                }
            });
        }).start();
    }

    private void parse(JSONObject data) throws Exception {
        JSONObject t = data.getJSONObject("timings");
        int[] m = new int[NAMES.length];
        String[] s = new String[NAMES.length];
        for (int i = 0; i < NAMES.length; i++) {
            String v = t.getString(NAMES[i]).trim();
            int sp = v.indexOf(' ');
            if (sp > 0) v = v.substring(0, sp);   // "05:12 (+01)" style suffixes
            s[i] = v;
            m[i] = Integer.parseInt(v.substring(0, 2)) * 60 + Integer.parseInt(v.substring(3, 5));
        }
        PrayerScheduler.saveBeginTimes(this, m.clone());
        iqamah = Masjid.apply(this, s, m);
        minutes = m;
        times = s;
        JSONObject meta = data.optJSONObject("meta");
        JSONObject method = meta != null ? meta.optJSONObject("method") : null;
        methodName = method != null ? method.optString("name", "") : "";
        String zone = meta != null ? meta.optString("timezone", "") : "";
        zoneWarning = "";
        if (!zone.isEmpty()) {
            long now = System.currentTimeMillis();
            java.util.TimeZone city = java.util.TimeZone.getTimeZone(zone);
            if (city.getOffset(now) != java.util.TimeZone.getDefault().getOffset(now)) {
                zoneWarning = getString(R.string.zone_warning, zone);
            }
        }
        JSONObject date = data.getJSONObject("date");
        JSONObject hijri = date.getJSONObject("hijri");
        dates.setText(new SimpleDateFormat("EEEE d MMMM", Locale.ENGLISH).format(new Date()) + "  ·  "
                + hijri.getString("day") + " " + hijri.getJSONObject("month").getString("en") + " "
                + hijri.getString("year") + " AH");
    }

    private void render() {
        if (minutes == null) return;
        Calendar c = Calendar.getInstance();
        int now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int nextIdx = -1;
        for (int i = 0; i < NAMES.length; i++) {
            if (i == 1) continue;   // sunrise is shown but is not a prayer
            if (minutes[i] > now) { nextIdx = i; break; }
        }
        if (nextIdx >= 0) {
            int left = minutes[nextIdx] - now;
            String timeStr = (left >= 60 ? left / 60 + " h " : "") + left % 60 + " min";
            next.setText(getString(R.string.prayer_in, getString(NAME_RES[nextIdx]), timeStr));
        } else {
            next.setText(getString(R.string.prayer_tomorrow, getString(NAME_RES[0])));
        }

        rows.removeAllViews();
        for (int i = 0; i < NAMES.length; i++) {
            boolean hl = i == nextIdx;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(6), dp(12), dp(6), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(22));
            bg.setColor(hl ? accent : 0x14FFFFFF);
            card.setBackground(bg);
            int dim = i == 1 ? 0x80FFFFFF : 0xFFFFFFFF;
            int fg = hl ? 0xFFFFFFFF : dim;
            ImageView icon = new ImageView(this);
            icon.setImageResource(ICONS[i]);
            icon.setImageTintList(ColorStateList.valueOf(hl ? 0xFFFFFFFF : (i == 1 ? 0x80FFFFFF : accent)));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
            ilp.bottomMargin = dp(12);
            card.addView(icon, ilp);
            TextView name = centered(text(24, 500, hl ? 0xE6FFFFFF : (i == 1 ? 0x80FFFFFF : 0xB3FFFFFF)));
            name.setText(getString(NAME_RES[i]));
            name.setPadding(0, 0, 0, dp(14));
            card.addView(name);
            TextView time = centered(text(42, hl ? 500 : 300, fg));
            time.setText(times[i]);
            // Shrink rather than cut "05:10" when the card is narrow.
            time.setMaxLines(1);
            time.setAutoSizeTextTypeUniformWithConfiguration(20, 42, 1, TypedValue.COMPLEX_UNIT_SP);
            card.addView(time, new LinearLayout.LayoutParams(-1, dp(52)));
            if (iqamah != null && iqamah[i] != null) {
                TextView iq = centered(text(16, 400, hl ? 0xE6FFFFFF : 0x99FFFFFF));
                iq.setText(getString(R.string.iqamah, iqamah[i]));
                iq.setPadding(0, dp(6), 0, 0);
                card.addView(iq);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            lp.setMargins(i == 0 ? 0 : dp(8), 0, i == NAMES.length - 1 ? 0 : dp(8), 0);
            rows.addView(card, lp);
        }
        boolean reminders = getResources().getBoolean(R.bool.reminders);
        String updated = getString(R.string.updated_at, new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date()));
        String statusStr = (zoneWarning.isEmpty() ? "" : zoneWarning + " · ") + getString(R.string.city_change_hint) + " · "
                + (Masjid.timetableInUse(this) ? getString(R.string.masjid_name) + " · " : "") + "Aladhan"
                + (methodName.isEmpty() ? "" : " · " + methodName) + " · " + updated;
        if (reminders) {
            statusStr += " · " + getString(R.string.reminders_active);
            if (getResources().getBoolean(R.bool.azan)) statusStr += " · " + getString(R.string.azan_test_hint);
        }
        status.setText(statusStr);
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** Centred on its own line, whatever the script direction. */
    private static TextView centered(TextView t) {
        t.setGravity(Gravity.CENTER);
        t.setTextAlignment(TextView.TEXT_ALIGNMENT_CENTER);
        return t;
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
