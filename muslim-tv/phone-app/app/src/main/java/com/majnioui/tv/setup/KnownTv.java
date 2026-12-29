package com.majnioui.tv.setup;

import android.content.Context;
import android.content.SharedPreferences;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * The TV this phone last set up, kept on this phone only: its IP address and the phone's own network (a.b.c.) at
 * that time. The IP is offered again only on that same network, so another home's Wi-Fi never gets it. The Port is
 * not kept: the TV picks a new one each time Wireless debugging starts, and the phone asks the TV for it.
 */
final class KnownTv {
    private KnownTv() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("known_tv", Context.MODE_PRIVATE);
    }

    static void save(Context c, String host) {
        String net = network();
        if (host == null || net == null || !host.startsWith(net)) return;
        prefs(c).edit().putString("host", host).putString("net", net).apply();
    }

    /** The Islamic date a day after Saudi Arabia's, as chosen last time: an update without a city keeps it. */
    static boolean hijriLater(Context c) {
        return prefs(c).getBoolean("hijri_later", false);
    }

    static void saveHijriLater(Context c, boolean later) {
        prefs(c).edit().putBoolean("hijri_later", later).apply();
    }

    /** The hadith language picked last time, so an update keeps it; null before the first setup. */
    static String hadithLang(Context c) {
        return prefs(c).getString("hadith_lang", null);
    }

    static void saveHadithLang(Context c, String lang) {
        prefs(c).edit().putString("hadith_lang", lang).apply();
    }

    /** The saved TV's IP address when the phone is on the same network as then, else null. */
    static String here(Context c) {
        SharedPreferences p = prefs(c);
        String host = p.getString("host", null), net = p.getString("net", null);
        return host != null && net != null && net.equals(network()) ? host : null;
    }

    /** The phone's own home-network address up to its last part ("192.168.1."), or null off Wi-Fi. */
    static String network() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements(); ) {
                NetworkInterface ni = e.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (Enumeration<InetAddress> a = ni.getInetAddresses(); a.hasMoreElements(); ) {
                    InetAddress ip = a.nextElement();
                    if (ip instanceof Inet4Address && ip.isSiteLocalAddress()) {
                        String s = ip.getHostAddress();
                        return s.substring(0, s.lastIndexOf('.') + 1);
                    }
                }
            }
        } catch (Exception ignored) {
            // no network: nothing to offer
        }
        return null;
    }
}
