package com.majnioui.tv.setup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Looper;

import com.majnioui.tv.setup.engine.City;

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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Where the TV is, for its prayer times: the phone's approximate location (coarse, asked once, used only for this
 * and sent only to the TV), or a typed city looked up with Open-Meteo's free geocoding, as the computer setups do.
 */
final class Locate {
    private Locate() {
    }

    /** The phone's approximate location named as a city, or null. Blocks: call it off the main thread. */
    @SuppressLint("MissingPermission")
    static City here(Context c) throws InterruptedException {
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        Location best = null;
        for (String p : lm.getProviders(true)) {
            Location l = lm.getLastKnownLocation(p);
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        if (best == null || System.currentTimeMillis() - best.getTime() > 24 * 3600_000L) {
            final Location[] got = {null};
            CountDownLatch done = new CountDownLatch(1);
            String provider = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER
                    : LocationManager.GPS_PROVIDER;
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, c.getMainExecutor(), l -> {
                    got[0] = l;
                    done.countDown();
                });
            } else {
                lm.requestSingleUpdate(provider, new android.location.LocationListener() {
                    @Override
                    public void onLocationChanged(Location l) {
                        got[0] = l;
                        done.countDown();
                    }

                    @Override
                    public void onStatusChanged(String s, int i, android.os.Bundle b) {
                    }

                    @Override
                    public void onProviderEnabled(String s) {
                    }

                    @Override
                    public void onProviderDisabled(String s) {
                    }
                }, Looper.getMainLooper());
            }
            done.await(20, TimeUnit.SECONDS);
            if (got[0] != null) best = got[0];
        }
        if (best == null) return null;
        return named(c, best.getLatitude(), best.getLongitude());
    }

    /** lat, lon with a city name from the phone's own geocoder, else the numbers as the name. */
    @SuppressWarnings("deprecation")
    static City named(Context c, double lat, double lon) {
        try {
            if (Geocoder.isPresent()) {
                List<Address> a = new Geocoder(c, Locale.ENGLISH).getFromLocation(lat, lon, 1);
                if (a != null && !a.isEmpty()) {
                    Address x = a.get(0);
                    StringBuilder n = new StringBuilder();
                    for (String part : new String[] {x.getSubLocality() == null ? x.getLocality() : x.getLocality(),
                            x.getAdminArea(), x.getCountryName()}) {
                        if (part != null && !part.isEmpty() && n.indexOf(part) < 0) {
                            if (n.length() > 0) n.append(", ");
                            n.append(part);
                        }
                    }
                    if (n.length() > 0) return new City(lat, lon, x.getCountryCode(), n.toString());
                }
            }
        } catch (Exception ignored) {
            // no geocoder (or no internet): the numbers will do
        }
        return new City(lat, lon, "", String.format(Locale.ROOT, "%.3f, %.3f", lat, lon));
    }

    /** Up to 6 places for a typed name, from Open-Meteo's geocoding (no key). Blocks. */
    static List<City> search(String name) throws Exception {
        URL u = new URL("https://geocoding-api.open-meteo.com/v1/search?count=6&format=json&language=en&name="
                + URLEncoder.encode(name.trim(), "UTF-8"));
        HttpURLConnection h = (HttpURLConnection) u.openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(10000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = h.getInputStream()) {
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        } finally {
            h.disconnect();
        }
        return parse(out.toString("UTF-8"));
    }

    static List<City> parse(String json) throws Exception {
        List<City> found = new ArrayList<>();
        JSONArray r = new JSONObject(json).optJSONArray("results");
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.getJSONObject(i);
            StringBuilder n = new StringBuilder(o.optString("name"));
            for (String k : new String[] {"admin1", "country"}) {
                String v = o.optString(k);
                if (!v.isEmpty() && n.indexOf(v) < 0) n.append(", ").append(v);
            }
            boolean seen = false;
            for (City f : found) seen |= f.name.contentEquals(n);  // the same place listed twice
            if (!seen) found.add(new City(o.getDouble("latitude"), o.getDouble("longitude"), o.optString("country_code"),
                    n.toString()));
        }
        return found;
    }
}
