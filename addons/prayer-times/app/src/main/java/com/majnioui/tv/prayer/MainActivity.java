package com.majnioui.tv.prayer;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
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
import android.view.View;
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
 * the date are sent), with the calculation method in res/values/config.xml. On the left the city, the dates and a
 * ring that fills up to the next prayer with its countdown, a hadith below; on the right the six times, the next
 * one in gold and the ones gone dimmed.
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
    private static final int GOLD = 0xFFE9C46A;
    private static final int INK = 0xFF1B1608;
    private int soft;
    private TextView dateLine, hijriLine, ringLabel, ringTime, ringLeft, hadithText, hadithSource, status, placeView;
    private RingView ring;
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
        soft = blend(accent, 0xFFFFFFFF, 0.55f);

        FrameLayout root = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {
                blend(accent, 0xFF000000, 0.62f), blend(accent, 0xFF000000, 0.82f), 0xFF050807});
        bg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        bg.setGradientCenter(0.15f, 0.2f);
        bg.setGradientRadius(dp(1000));
        root.setBackground(bg);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setPadding(dp(56), dp(50), dp(56), dp(36));
        root.addView(body, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 1f));

        placeView = text(15, 500, soft);
        placeView.setLetterSpacing(0.3f);
        left.addView(placeView);
        dateLine = text(18, 400, 0xFFDDE7E1);
        dateLine.setPadding(0, dp(10), 0, 0);
        left.addView(dateLine);
        hijriLine = text(16, 400, GOLD);
        hijriLine.setPadding(0, dp(4), 0, 0);
        left.addView(hijriLine);

        FrameLayout ringBox = new FrameLayout(this);
        ring = new RingView(this, dp(9), GOLD);
        ringBox.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout inRing = new LinearLayout(this);
        inRing.setOrientation(LinearLayout.VERTICAL);
        inRing.setGravity(Gravity.CENTER);
        ringLabel = centered(text(17, 500, soft));
        ringLabel.setLetterSpacing(0.12f);
        inRing.addView(ringLabel);
        ringTime = centered(text(58, 300, 0xFFFFFFFF));
        ringTime.setPadding(0, dp(6), 0, dp(6));
        inRing.addView(ringTime);
        ringLeft = centered(text(17, 400, GOLD));
        inRing.addView(ringLeft);
        ringBox.addView(inRing, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams rb = new LinearLayout.LayoutParams(dp(236), dp(236));
        rb.topMargin = dp(26);
        left.addView(ringBox, rb);

        left.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout hadith = new LinearLayout(this);
        hadith.setOrientation(LinearLayout.HORIZONTAL);
        View bar = new View(this);
        bar.setBackgroundColor(GOLD);
        hadith.addView(bar, new LinearLayout.LayoutParams(dp(2), -1));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), dp(2), 0, dp(2));
        hadithText = text(14, 400, 0xFFCFE3D8);
        hadithText.setLineSpacing(0, 1.25f);
        hadithText.setMaxLines(3);
        words.addView(hadithText);
        hadithSource = text(12, 500, GOLD);
        hadithSource.setPadding(0, dp(5), 0, 0);
        words.addView(hadithSource);
        hadith.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.rightMargin = dp(40);
        left.addView(hadith, hl);
        showHadith();

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(right, new LinearLayout.LayoutParams(dp(420), -1));

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        // Room for the next prayer's row, drawn a little larger than the others.
        rows.setPadding(dp(10), dp(4), dp(10), dp(4));
        rows.setClipChildren(false);
        rows.setClipToPadding(false);
        right.setClipChildren(false);
        body.setClipChildren(false);
        right.addView(rows, new LinearLayout.LayoutParams(-1, -2));

        status = text(11, 400, 0x80FFFFFF);
        status.setPadding(dp(14), dp(10), dp(10), 0);
        status.setMaxLines(3);
        status.setText(getString(R.string.loading));
        right.addView(status);

        setContentView(root);
    }

    /** One hadith a day from res/values/hadith.xml, in the TV's language where it has a translation. */
    private void showHadith() {
        String[] all;
        switch (Locale.getDefault().getLanguage()) {
            case "ar": all = getResources().getStringArray(R.array.hadith_ar); break;
            case "in": case "id": all = getResources().getStringArray(R.array.hadith_in); break;
            case "bn": all = getResources().getStringArray(R.array.hadith_bn); break;
            case "ur": all = getResources().getStringArray(R.array.hadith_ur); break;
            case "tr": all = getResources().getStringArray(R.array.hadith_tr); break;
            case "fr": all = getResources().getStringArray(R.array.hadith_fr); break;
            default: all = getResources().getStringArray(R.array.hadith);
        }
        String[] from = getResources().getStringArray(R.array.hadith_sources);
        if (all.length == 0) return;
        int i = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % all.length;
        hadithText.setText("\u201C" + all[i] + "\u201D");
        hadithSource.setText(i < from.length ? "\u2014 " + from[i] : "");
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
                        case 6: startActivity(new android.content.Intent(this, VoicesActivity.class)); break;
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
        dateLine.setText(new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(new Date()));
        hijriLine.setText(hijri.getString("day") + " " + hijri.getJSONObject("month").getString("en") + " "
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
        boolean tomorrow = nextIdx < 0;
        int shown = tomorrow ? 0 : nextIdx;
        // The ring fills from the last time on the page (yesterday's Isha before Fajr) to the next prayer.
        int target = tomorrow ? minutes[0] + 24 * 60 : minutes[nextIdx];
        int from = minutes[NAMES.length - 1] - 24 * 60;
        for (int i = 0; i < NAMES.length; i++) if (minutes[i] <= now) from = minutes[i];
        int left = Math.max(0, target - now);
        ring.setProgress(target > from ? (now - from) / (float) (target - from) : 0f);
        ringLabel.setText(getString(R.string.ring_next, getString(NAME_RES[shown]).toUpperCase(Locale.getDefault())));
        ringTime.setText(times[shown]);
        String timeStr = (left >= 60 ? left / 60 + " h " : "") + left % 60 + " min";
        ringLeft.setText(getString(tomorrow ? R.string.ring_tomorrow : R.string.ring_in, timeStr));

        String[] arabic = getString(R.string.prayer_names_ar).split("\\|");
        boolean arabicTv = "ar".equals(Locale.getDefault().getLanguage());
        rows.removeAllViews();
        for (int i = 0; i < NAMES.length; i++) {
            boolean hl = i == shown;
            boolean past = !tomorrow && !hl && minutes[i] <= now;
            int fg = hl ? INK : (i == 1 ? 0xB3FFFFFF : 0xFFFFFFFF);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(20), 0, dp(20), 0);
            GradientDrawable bg = hl
                    ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {GOLD, 0xFFF4D58D})
                    : new GradientDrawable();
            bg.setCornerRadius(dp(14));
            if (!hl) {
                bg.setColor(0x0FFFFFFF);
                bg.setStroke(Math.max(1, dp(1) / 2), 0x1FFFFFFF);
            }
            row.setBackground(bg);
            if (past) row.setAlpha(0.42f);
            if (hl) {
                row.setScaleX(1.04f);
                row.setScaleY(1.04f);
            }

            ImageView icon = new ImageView(this);
            icon.setImageResource(ICONS[i]);
            icon.setImageTintList(ColorStateList.valueOf(hl ? INK : soft));
            row.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView name = text(20, hl ? 600 : 400, fg);
            name.setText(getString(NAME_RES[i]));
            name.setPadding(dp(14), 0, dp(8), 0);
            name.setMaxLines(1);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            if (!arabicTv) {
                TextView ar = text(18, 400, hl ? 0xFF3A2E0B : 0xFFCFE3D8);
                ar.setTypeface(Typeface.DEFAULT);
                ar.setText(arabic[i]);
                ar.setPadding(0, 0, dp(16), 0);
                row.addView(ar);
            }
            if (iqamah != null && iqamah[i] != null) {
                TextView iq = text(12, 400, hl ? 0xFF3A2E0B : 0x99FFFFFF);
                iq.setText(getString(R.string.iqamah, iqamah[i]));
                iq.setPadding(0, 0, dp(12), 0);
                row.addView(iq);
            }
            TextView time = text(26, hl ? 500 : 300, fg);
            time.setText(times[i]);
            time.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            time.setMaxLines(1);
            time.setAutoSizeTextTypeUniformWithConfiguration(14, 26, 1, TypedValue.COMPLEX_UNIT_SP);
            row.addView(time, new LinearLayout.LayoutParams(dp(78), dp(34)));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
            lp.bottomMargin = i == NAMES.length - 1 ? 0 : dp(10);
            rows.addView(row, lp);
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

    /** a mixed with b: t 0 is a, 1 is b. */
    static int blend(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** A faint circle with a gold arc from the top, clockwise, as far as the progress (0 to 1). */
    static final class RingView extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private float progress;

        RingView(android.content.Context c, int stroke, int color) {
            super(c);
            for (Paint p : new Paint[] {track, arc}) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.ROUND);
            }
            track.setColor(0x1AFFFFFF);
            arc.setColor(color);
        }

        void setProgress(float p) {
            progress = Math.max(0f, Math.min(1f, p));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float half = arc.getStrokeWidth() / 2f;
            float size = Math.min(getWidth(), getHeight());
            box.set(half, half, size - half, size - half);
            canvas.drawOval(box, track);
            if (progress > 0f) canvas.drawArc(box, -90f, Math.max(1f, 360f * progress), false, arc);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
