package com.majnioui.tv.setup.adb;

import android.content.Context;

import java.net.InetAddress;

import io.github.muntashirakon.adb.android.AdbMdns;

/**
 * Finds the TV's wireless debugging on the home network, as `adb mdns services` does: the pairing port while
 * "Pair device with pairing code" is open, and the connection port.
 */
public final class Finder {
    public interface Found {
        void found(String host, int port);
    }

    private final AdbMdns pairing, connect;

    public Finder(Context context, Found onPairing, Found onConnect) {
        pairing = new AdbMdns(context, AdbMdns.SERVICE_TYPE_TLS_PAIRING, (InetAddress a, int p) -> {
            if (a != null && p > 0) onPairing.found(a.getHostAddress(), p);
        });
        connect = new AdbMdns(context, AdbMdns.SERVICE_TYPE_TLS_CONNECT, (InetAddress a, int p) -> {
            if (a != null && p > 0) onConnect.found(a.getHostAddress(), p);
        });
    }

    public void start() {
        pairing.start();
        connect.start();
    }

    public void stop() {
        pairing.stop();
        connect.stop();
    }
}
