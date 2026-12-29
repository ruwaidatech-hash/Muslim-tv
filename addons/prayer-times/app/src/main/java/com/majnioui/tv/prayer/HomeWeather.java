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
 * coordinates. No key, no account. The Weather add-on (addons/weather, Forecast.java) shows the same place on its own
 * page, so this asks for the same model, turns rain into snow by the same rule, rounds the same way and uses the same
 * words: change them together. Open-Meteo moves on every 15 minutes; the line asks once in each of those, only while
 * the home screen reads it, and shows the last value until the new one arrives.
 */
final class HomeWeather {
    private static final String TAG = "HomeWeather";
    /** Open-Meteo's "current" weather changes on the quarter hour. */
    static final long STEP_MS = 15 * 60_000L;
    private static final long RETRY_MS = 5 * 60_000L;
    private static volatile boolean fetching;

    private HomeWeather() {
    }

    /** The last weather text, or "" if none yet; starts a refresh when Open-Meteo has a newer one. */
    static String get(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE);
        if (due(System.currentTimeMillis(), p.getLong("wx3_next", 0)) && !fetching) refresh(ctx.getApplicationContext());
        return p.getString("wx2_text", "");
    }

    /** When to ask again: at the next quarter hour. */
    static long next(long now) {
        return (now / STEP_MS + 1) * STEP_MS;
    }

    /** Whether it is time; also when the clock was set back, so an old time can't hold the weather. */
    static boolean due(long now, long next) {
        return now >= next || next - now > STEP_MS;
    }

    /** Forget the kept weather, after the city changes. */
    static void clear(Context ctx) {
        ctx.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit().remove("wx2_text").remove("wx3_next").apply();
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
                        + "&longitude=" + where.lonText() + "&models=icon_seamless"
                        + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,wind_direction_10m"
                        + "&timezone=auto");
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
                double tempC = cur.getDouble("temperature_2m");
                String text = line(tempC, cur.optDouble("apparent_temperature", tempC), cur.optDouble("wind_speed_10m", 0),
                        cur.optDouble("wind_direction_10m", -1),
                        snowIfCold(cur.optInt("weather_code", -1), tempC, cur.optDouble("relative_humidity_2m", 100)),
                        cur.optInt("is_day", 1) == 1, us);
                app.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit()
                        .putString("wx2_text", text).putLong("wx3_next", next(System.currentTimeMillis())).apply();
                HomeLineProvider.changed(app);
            } catch (Exception e) {
                Log.w(TAG, "weather: " + e);
                // Try again in a few minutes rather than at once.
                app.getSharedPreferences("prayer_prefs", Context.MODE_PRIVATE).edit()
                        .putLong("wx3_next", System.currentTimeMillis() + RETRY_MS).apply();
            } finally {
                fetching = false;
            }
        }).start();
    }

    /** "-2°, feels like -7° · Wind 15 km/h NW · Cloudy", from degrees Celsius and km/h as read. */
    static String line(double tempC, double feelsC, double windKmh, double windFrom, int code, boolean day, boolean us) {
        long temp = degrees(tempC, us), feels = degrees(feelsC, us), kmh = Math.round(windKmh);
        long wind = us ? Math.round(kmh / 1.609344) : kmh;
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%d°", temp));
        if (feels != temp) b.append(String.format(Locale.ROOT, ", feels like %d°", feels));
        b.append(String.format(Locale.ROOT, "  \u00B7  Wind %d %s", wind, us ? "mph" : "km/h"));
        if (wind > 0) b.append(' ').append(compass(windFrom));
        String sky = describe(code, day);
        if (!sky.isEmpty()) b.append("  \u00B7  ").append(sky);
        return b.toString().trim();
    }

    private static long degrees(double celsius, boolean fahrenheit) {
        return Math.round(fahrenheit ? celsius * 9 / 5 + 32 : celsius);
    }

    /** As Forecast.snowIfCold in the Weather add-on: at a wet-bulb temperature of 1 °C or below, rain falls as snow. */
    static int snowIfCold(int code, double tempC, double humidity) {
        if (wetBulb(tempC, humidity) > 1.0) return code;
        switch (code) {
            case 51: case 53: case 61: case 80: return 71;
            case 55: case 63: case 81: return 73;
            case 65: case 82: return 75;
            default: return code;
        }
    }

    /** Stull (2011), from the air temperature in °C and the relative humidity in %. */
    private static double wetBulb(double t, double rh) {
        return t * Math.atan(0.151977 * Math.sqrt(rh + 8.313659)) + Math.atan(t + rh) - Math.atan(rh - 1.676331)
                + 0.00391838 * Math.pow(rh, 1.5) * Math.atan(0.023101 * rh) - 4.686035;
    }

    /** Where the wind comes from, as N, NE, E ... (Open-Meteo gives degrees). */
    private static String compass(double deg) {
        if (deg < 0) return "";
        String[] d = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return d[(int) Math.round(deg / 45.0) % 8];
    }

    /** WMO weather codes in the words of the Weather add-on's page (its sky_ strings). */
    static String describe(int code, boolean day) {
        switch (code) {
            case 0: return day ? "Sunny" : "Clear";
            case 1: return day ? "Mostly sunny" : "Mostly clear";
            case 2: return "Partly cloudy";
            case 3: return "Cloudy";
            case 45: case 48: return "Fog";
            case 51: case 53: case 55: return "Drizzle";
            case 56: case 57: return "Freezing drizzle";
            case 61: return "Light rain";
            case 63: return "Rain";
            case 65: return "Heavy rain";
            case 66: case 67: return "Freezing rain";
            case 71: return "Light snow";
            case 73: return "Snow";
            case 75: return "Heavy snow";
            case 77: return "Snow grains";
            case 80: case 81: case 82: return "Showers";
            case 85: case 86: return "Snow showers";
            default: return code >= 95 ? "Thunderstorm" : "";
        }
    }
}
