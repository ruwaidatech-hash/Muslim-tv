package com.majnioui.tv.prayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Today's weather for the home screen's prayer line ("-2°, feels like -7° · Wind 15 km/h NW · Cloudy"), from Open-Meteo for the chosen city's
 * coordinates. No key, no account. Fetched at most every 30 minutes, in the background; the line shows the
 * last value meanwhile and is redrawn when a new one arrives.
 */
final class HomeWeather {
    private static final String TAG = "HomeWeather";
    private static final long MAX_AGE_MS = 30 * 60_000L;
    private static volatile boolean fetching;

    private HomeWeather() {
    }

    /** The last weather text, or "" if none yet; starts a refresh when it is older than 30 minutes. */
    static String get(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE);
        String text = p.getString("wx2_text", "");
        long at = p.getLong("wx2_at", 0);
        if (System.currentTimeMillis() - at > MAX_AGE_MS && !fetching) refresh(ctx.getApplicationContext());
        return text;
    }

    /** Forget the kept weather, after the city changes. */
    static void clear(Context ctx) {
        ctx.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit().remove("wx2_text").remove("wx2_at").apply();
    }

    private static void refresh(Context app) {
        fetching = true;
        new Thread(() -> {
            try {
                Place where = Place.get(app);
                if (where == null) return;
                // Fahrenheit and mph where people use them (the United States, Liberia, Myanmar).
                boolean us = "US".equals(where.country) || "LR".equals(where.country) || "MM".equals(where.country);
                URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + where.latText()
                        + "&longitude=" + where.lonText() + "&current=temperature_2m,apparent_temperature,wind_speed_10m,wind_direction_10m,weather_code"
                        + (us ? "&temperature_unit=fahrenheit&wind_speed_unit=mph" : "&wind_speed_unit=kmh") + "&timezone=auto");
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setConnectTimeout(10_000);
                c.setReadTimeout(10_000);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[4096];
                    int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                } finally {
                    c.disconnect();
                }
                JSONObject cur = new JSONObject(out.toString("UTF-8")).getJSONObject("current");
                long temp = Math.round(cur.getDouble("temperature_2m"));
                long feels = Math.round(cur.optDouble("apparent_temperature", temp));
                long wind = Math.round(cur.optDouble("wind_speed_10m", 0));
                String sky = describe(cur.optInt("weather_code", -1));
                StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%d°", temp));
                if (feels != temp) b.append(String.format(Locale.ROOT, ", feels like %d°", feels));
                b.append(String.format(Locale.ROOT, "  \u00B7  Wind %d %s", wind, us ? "mph" : "km/h"));
                if (wind > 0) b.append(' ').append(compass(cur.optDouble("wind_direction_10m", -1)));
                if (!sky.isEmpty()) b.append("  \u00B7  ").append(sky);
                String text = b.toString().trim();
                app.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit()
                        .putString("wx2_text", text.trim()).putLong("wx2_at", System.currentTimeMillis()).apply();
                HomeLineProvider.changed(app);
            } catch (Exception e) {
                Log.w(TAG, "weather: " + e);
                // Try again in a few minutes rather than at once.
                app.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit()
                        .putLong("wx2_at", System.currentTimeMillis() - MAX_AGE_MS + 5 * 60_000L).apply();
            } finally {
                fetching = false;
            }
        }).start();
    }

    /** Where the wind comes from, as N, NE, E ... (Open-Meteo gives degrees). */
    private static String compass(double deg) {
        if (deg < 0) return "";
        String[] d = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return d[(int) Math.round(deg / 45.0) % 8];
    }

    /** WMO weather codes, as Open-Meteo gives them, in a word or two. */
    private static String describe(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code == 85 || code == 86) return "Snow showers";
        if (code >= 95) return "Thunderstorm";
        return "";
    }
}
