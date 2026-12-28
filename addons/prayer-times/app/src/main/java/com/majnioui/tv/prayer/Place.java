package com.majnioui.tv.prayer;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Where the prayer times are for: the city the owner picked on the TV ("Change city", searched with
 * Open-Meteo's geocoding, no key), or until then the coordinates in res/values/config.xml. Those are empty
 * in this build, so a new TV has no place until its owner picks one: get() returns null until then.
 */
public final class Place {
    private static final String TAG = "PrayerPlace";
    private static final String PREFS = "place_prefs";

    public final double lat, lon;
    public final String name;
    /** manual (picked on the TV) or config. */
    public final String source;
    /** ISO country code ("BD", "CA"), upper case; empty when unknown. Picks the calculation method. */
    public final String country;

    Place(double lat, double lon, String name, String source, String country) {
        this.lat = lat;
        this.lon = lon;
        this.name = name;
        this.source = source;
        this.country = country == null ? "" : country.toUpperCase(Locale.ROOT);
    }

    public String latText() {
        return String.format(Locale.ROOT, "%.4f", lat);
    }

    public String lonText() {
        return String.format(Locale.ROOT, "%.4f", lon);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The picked city, or the build default; null when neither is set (a new TV before "Choose your city"). */
    public static Place get(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (p.getBoolean("manual", false)) {
            return new Place(p.getFloat("m_lat", 0), p.getFloat("m_lon", 0), p.getString("m_name", ""), "manual",
                    p.getString("m_cc", ""));
        }
        return fromConfig(ctx);
    }

    /** The place's name for cards and notifications, or "" before one is picked. */
    public static String name(Context ctx) {
        Place p = get(ctx);
        return p == null ? "" : p.name;
    }

    public static boolean picked(Context ctx) {
        return prefs(ctx).getBoolean("manual", false);
    }

    /** A city sent by the setup, or null when a value is missing or out of range. */
    static Place fromSetup(String lat, String lon, String cc, String name) {
        if (lat == null || lon == null || name == null || name.trim().isEmpty() || name.length() > 120) return null;
        double la, lo;
        try {
            la = Double.parseDouble(lat);
            lo = Double.parseDouble(lon);
        } catch (NumberFormatException e) {
            return null;
        }
        if (Double.isNaN(la) || Double.isNaN(lo) || la < -90 || la > 90 || lo < -180 || lo > 180) return null;
        String c = cc == null ? "" : cc.trim().toUpperCase(java.util.Locale.ROOT);
        if (!c.matches("[A-Z]{2}")) c = "";
        return new Place(la, lo, name.trim(), "manual", c);
    }

    public static void setManual(Context ctx, Place place) {
        prefs(ctx).edit().putBoolean("manual", true).putFloat("m_lat", (float) place.lat)
                .putFloat("m_lon", (float) place.lon).putString("m_name", place.name)
                .putString("m_cc", place.country).apply();
    }

    private static Place fromConfig(Context ctx) {
        String lat = ctx.getString(R.string.latitude).trim(), lon = ctx.getString(R.string.longitude).trim();
        if (lat.isEmpty() || lon.isEmpty()) return null;
        try {
            return new Place(Double.parseDouble(lat), Double.parseDouble(lon), ctx.getString(R.string.place), "config",
                    ctx.getString(R.string.country));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** City search for "Change city", from Open-Meteo's geocoding (no key). */
    public static List<Place> search(String query) throws Exception {
        String url = "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json&name="
                + URLEncoder.encode(query.trim(), "UTF-8");
        JSONObject j = new JSONObject(fetch(url));
        List<Place> out = new ArrayList<>();
        JSONArray results = j.optJSONArray("results");
        if (results == null) return out;
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.getJSONObject(i);
            String region = r.optString("admin1", "");
            String label = r.optString("name") + (region.isEmpty() ? "" : ", " + region)
                    + ", " + r.optString("country", "");
            out.add(new Place(r.getDouble("latitude"), r.getDouble("longitude"), label, "manual",
                    r.optString("country_code", "")));
        }
        return out;
    }

    static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "PrayerTimesTV/1.0");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
