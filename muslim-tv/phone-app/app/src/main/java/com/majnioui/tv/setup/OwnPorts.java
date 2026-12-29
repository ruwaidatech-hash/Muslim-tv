package com.majnioui.tv.setup;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The ports this TV's own Wireless debugging is announced on, asked from Android, so nobody types an address or a port.
 * An old announcement can linger beside the live one, so every port is offered, newest first. Other TVs and phones on
 * the Wi-Fi are left out.
 */
final class OwnPorts {
    static final String PAIRING = "_adb-tls-pairing._tcp", CONNECT = "_adb-tls-connect._tcp";

    private final NsdManager nsd;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<NsdManager.DiscoveryListener> running = new ArrayList<>();
    private final Map<String, Integer> ports = new LinkedHashMap<>();
    private final ArrayDeque<Object[]> toResolve = new ArrayDeque<>();
    private WifiManager.MulticastLock lock;
    private boolean resolving;

    OwnPorts(Context c, Runnable changed) {
        nsd = c.getSystemService(NsdManager.class);
        this.changed = changed;
        WifiManager w = c.getApplicationContext().getSystemService(WifiManager.class);
        if (w != null) {
            lock = w.createMulticastLock("muslimtv");
            lock.setReferenceCounted(false);
        }
    }

    void start() {
        if (lock != null) lock.acquire();
        find(PAIRING);
        find(CONNECT);
    }

    void stop() {
        for (NsdManager.DiscoveryListener l : running) {
            try {
                nsd.stopServiceDiscovery(l);
            } catch (Exception ignored) {
                // it never started
            }
        }
        running.clear();
        if (lock != null) lock.release();
    }

    /** Newest first. */
    synchronized List<Integer> of(String type) {
        List<Integer> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : ports.entrySet()) if (e.getKey().startsWith(type)) out.add(e.getValue());
        Collections.reverse(out);
        return out;
    }

    private void find(String type) {
        NsdManager.DiscoveryListener l = new NsdManager.DiscoveryListener() {
            @Override
            public void onServiceFound(NsdServiceInfo i) {
                main.post(() -> {
                    toResolve.add(new Object[] {type, i, 0});
                    next();
                });
            }

            @Override
            public void onServiceLost(NsdServiceInfo i) {
                synchronized (OwnPorts.this) {
                    ports.remove(type + " " + i.getServiceName());
                }
                changed.run();
            }

            @Override
            public void onDiscoveryStarted(String t) {
            }

            @Override
            public void onDiscoveryStopped(String t) {
            }

            @Override
            public void onStartDiscoveryFailed(String t, int e) {
            }

            @Override
            public void onStopDiscoveryFailed(String t, int e) {
            }
        };
        running.add(l);
        nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, l);
    }

    /** One at a time: before Android 14 a second question while one is open is refused. */
    @SuppressWarnings("deprecation")
    private void next() {
        if (resolving || toResolve.isEmpty()) return;
        resolving = true;
        Object[] job = toResolve.poll();
        String type = (String) job[0];
        NsdServiceInfo info = (NsdServiceInfo) job[1];
        int tries = (int) job[2];
        nsd.resolveService(info, new NsdManager.ResolveListener() {
            @Override
            public void onServiceResolved(NsdServiceInfo r) {
                if (mine(r.getHost()) && r.getPort() > 0) {
                    synchronized (OwnPorts.this) {
                        ports.remove(type + " " + info.getServiceName());
                        ports.put(type + " " + info.getServiceName(), r.getPort());
                    }
                    changed.run();
                }
                main.post(this::free);
            }

            @Override
            public void onResolveFailed(NsdServiceInfo r, int e) {
                main.postDelayed(() -> {
                    if (tries < 4) toResolve.add(new Object[] {type, info, tries + 1});
                    free();
                }, 300);
            }

            private void free() {
                resolving = false;
                next();
            }
        });
    }

    static boolean mine(InetAddress a) {
        try {
            return a != null && NetworkInterface.getByInetAddress(a) != null;
        } catch (Exception e) {
            return false;
        }
    }
}
