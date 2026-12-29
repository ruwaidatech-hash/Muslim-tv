package com.majnioui.tv.setup.adb;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Enumeration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * For home networks that don't pass on the TV's announcements (mDNS). First the phone searches by itself: the
 * devices on its Wi-Fi with a TV's ports open, each asked directly (unicast mDNS) for its pairing port. If that
 * finds nothing, the "IP address & Port" the TV shows under its pairing code is typed by hand. Either way the TV's
 * connection port is then asked for the same way, or as a last resort found by trying the ports Android hands out
 * on that TV, slowly enough not to overwhelm the phone.
 */
public final class Address {
    private Address() {}

    /** Ports Linux gives a listening socket that asks for any port: where the TV's Wireless debugging waits. */
    public static final int FIRST = 32768, LAST = 60999;

    /** The most new connections a second, see openPorts. */
    static final int PER_SECOND = 200;

    private static final Pattern IP_PORT = Pattern.compile(
            "^\\s*(\\d{1,3})[.,](\\d{1,3})[.,](\\d{1,3})[.,](\\d{1,3})\\s*[:;, ]\\s*(\\d{1,5})\\s*$");

    /** "192.168.1.50:37123" (a comma for a dot, or a space for the colon, are forgiven) as {host, port}, else null. */
    public static Object[] parse(String typed) {
        if (typed == null) return null;
        Matcher m = IP_PORT.matcher(typed);
        if (!m.matches()) return null;
        StringBuilder host = new StringBuilder();
        for (int i = 1; i <= 4; i++) {
            int b = Integer.parseInt(m.group(i));
            if (b > 255) return null;
            if (i > 1) host.append('.');
            host.append(b);
        }
        int port = Integer.parseInt(m.group(5));
        if (port < 1 || port > 65535) return null;
        return new Object[] {host.toString(), port};
    }

    /** Why typed is not an IP address the TV could show (in plain words), or null when it is one. */
    public static String ipProblem(String typed) {
        String[] parts = typed.trim().split("\\.", -1);
        if (parts.length != 4) return "an IP address has 4 numbers with dots between them, like 192.168.1.50.";
        for (String part : parts) {
            if (!part.matches("\\d{1,3}")) return "an IP address has 4 numbers with dots between them, like 192.168.1.50.";
            if (Integer.parseInt(part) > 255) {
                return typed.trim() + " can't be right: each number in an IP address is 0 to 255. Check it on the TV.";
            }
        }
        return null;
    }

    /** Told about each open port as soon as it answers, and how far the sweep has got. */
    public interface Sweep {
        void open(int port);

        /** done of total ports tried so far. */
        default void progress(int done, int total) {
        }

        /** True to end the sweep early. */
        default boolean stop() {
            return false;
        }
    }

    /** The open TCP ports of host between from and to (both included), skipping skip, smallest first. */
    public static List<Integer> openPorts(String host, int from, int to, int skip, int timeoutMs) throws InterruptedException {
        List<Integer> open = Collections.synchronizedList(new ArrayList<>());
        sweep(host, from, to, skip, timeoutMs, open::add);
        List<Integer> sorted = new ArrayList<>(open);
        Collections.sort(sorted);
        return sorted;
    }

    /**
     * Knocks on every port of host between from and to (both included, skip left out) and tells found about each
     * open one the moment it answers, so the caller can try it while the sweep goes on.
     */
    public static void sweep(String host, int from, int to, int skip, int timeoutMs, Sweep found) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(32);
        long start = System.currentTimeMillis();
        int total = to - from + (skip >= from && skip <= to ? 0 : 1);
        int sent = 0;
        try {
            for (int p = from; p <= to; p++) {
                if (p == skip) continue;
                if (found.stop()) return;
                // Android reports every new connection to its system service; thousands a second overwhelm it and can
                // restart the phone. So no more than PER_SECOND are started each second.
                if (++sent % PER_SECOND == 0) {
                    long ahead = start + 1000L * sent / PER_SECOND - System.currentTimeMillis();
                    if (ahead > 0) Thread.sleep(ahead);
                    found.progress(sent, total);
                }
                final int port = p;
                pool.execute(() -> {
                    try (Socket s = new Socket()) {
                        s.connect(new InetSocketAddress(host, port), timeoutMs);
                        found.open(port);
                    } catch (Exception e) {
                        // closed or no answer
                    }
                });
            }
            pool.shutdown();
            pool.awaitTermination(3, TimeUnit.MINUTES);
            found.progress(total, total);
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Ports every Android TV and Google TV keeps open: Cast (8008, 8009) and the Google TV remote (6466). Only a
     * device on the Wi-Fi with one of them is searched further, so phones, computers and printers are left alone.
     */
    static final int[] TV_PORTS = {8009, 8008, 6466, 5555};

    /** The other addresses of this phone's home networks (a.b.c.1 to a.b.c.254 for each of its own a.b.c.d). */
    public static List<String> neighbours() throws Exception {
        List<String> out = new ArrayList<>();
        for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements(); ) {
            NetworkInterface ni = e.nextElement();
            if (!ni.isUp() || ni.isLoopback()) continue;
            for (Enumeration<InetAddress> a = ni.getInetAddresses(); a.hasMoreElements(); ) {
                InetAddress ip = a.nextElement();
                if (!(ip instanceof Inet4Address) || !ip.isSiteLocalAddress()) continue;
                out.addAll(subnet(ip.getHostAddress()));
            }
        }
        return out;
    }

    /** a.b.c.1 to a.b.c.254 without own (an a.b.c.d address). */
    public static List<String> subnet(String own) {
        List<String> out = new ArrayList<>();
        String base = own.substring(0, own.lastIndexOf('.') + 1);
        for (int i = 1; i <= 254; i++) {
            String h = base + i;
            if (!h.equals(own)) out.add(h);
        }
        return out;
    }

    /** Of hosts, the ones that answer on a TV port, in the order given. */
    public static List<String> tvs(List<String> hosts, int timeoutMs) throws InterruptedException {
        return answering(hosts, timeoutMs, TV_PORTS);
    }

    /** Whether host answers on port. */
    public static boolean open(String host, int port, int timeoutMs) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Whether host still answers on port after a few seconds: a TV takes a moment to close it. */
    public static boolean staysOpen(String host, int port) {
        for (int i = 0; i < 5; i++) {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            if (!open(host, port, 1500)) return false;
        }
        return true;
    }

    /** Of hosts, the ones that answer on one of ports, in the order given. */
    public static List<String> answering(List<String> hosts, int timeoutMs, int... ports) throws InterruptedException {
        List<String> found = Collections.synchronizedList(new ArrayList<>());
        ExecutorService pool = Executors.newFixedThreadPool(64);
        for (String h : hosts) {
            pool.execute(() -> {
                for (int port : ports) {
                    if (open(h, port, timeoutMs)) {
                        found.add(h);
                        return;
                    }
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(2, TimeUnit.MINUTES);
        List<String> ordered = new ArrayList<>();
        for (String h : hosts) if (found.contains(h)) ordered.add(h);
        return ordered;
    }

    public static final String PAIRING = "_adb-tls-pairing._tcp.local", CONNECT = "_adb-tls-connect._tcp.local";

    /**
     * Ask host itself, by a direct (unicast) mDNS question to its port 5353, which port its Wireless debugging
     * service of this type is on (PAIRING while "Pair device with pairing code" is open, CONNECT while Wireless
     * debugging is on). Routers that drop the TV's announcements to everyone still pass a question sent to one
     * address and its answer. Returns the port, or 0 when host doesn't answer.
     */
    public static int askTv(String host, String service, int timeoutMs) {
        try (java.net.DatagramSocket ds = new java.net.DatagramSocket()) {
            ds.setSoTimeout(timeoutMs);
            byte[] q = question(service);
            InetAddress to = InetAddress.getByName(host);
            long end = System.currentTimeMillis() + timeoutMs;
            for (int attempt = 0; attempt < 3 && System.currentTimeMillis() < end; attempt++) {
                ds.send(new java.net.DatagramPacket(q, q.length, to, 5353));
                byte[] buf = new byte[9000];
                long until = Math.min(end, System.currentTimeMillis() + timeoutMs / 3 + 1);
                while (System.currentTimeMillis() < until) {
                    java.net.DatagramPacket r = new java.net.DatagramPacket(buf, buf.length);
                    try {
                        ds.receive(r);
                    } catch (java.net.SocketTimeoutException t) {
                        break;
                    }
                    if (!r.getAddress().equals(to)) continue;
                    int port = srvPort(buf, r.getLength(), service);
                    if (port > 0) return port;
                }
            }
        } catch (Exception e) {
            // no answer
        }
        return 0;
    }

    /** A DNS question for the PTR records of service, asking for a unicast answer. */
    static byte[] question(String service) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        o.write(0); o.write(0);       // id
        o.write(0); o.write(0);       // flags: a standard query
        o.write(0); o.write(1);       // one question
        for (int i = 0; i < 6; i++) o.write(0);
        for (String label : service.split("\\.")) {
            byte[] b = label.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            o.write(b.length);
            o.write(b, 0, b.length);
        }
        o.write(0);
        o.write(0); o.write(12);      // PTR
        o.write(0x80); o.write(1);    // IN, unicast answer wanted
        return o.toByteArray();
    }

    /** The port of the first SRV record in a DNS answer whose name ends with service, else 0. */
    static int srvPort(byte[] m, int len, String service) {
        try {
            int qd = u16(m, 4), records = u16(m, 6) + u16(m, 8) + u16(m, 10);
            int at = 12;
            for (int i = 0; i < qd; i++) at = skipName(m, at) + 4;
            for (int i = 0; i < records && at < len; i++) {
                StringBuilder name = new StringBuilder();
                at = readName(m, at, name);
                int type = u16(m, at), rdlen = u16(m, at + 8);
                int rd = at + 10;
                if (type == 33 && name.toString().toLowerCase(java.util.Locale.ROOT).endsWith(service)) {
                    return u16(m, rd + 4);
                }
                at = rd + rdlen;
            }
        } catch (RuntimeException bad) {
            // a broken answer
        }
        return 0;
    }

    static int u16(byte[] m, int at) {
        return ((m[at] & 0xff) << 8) | (m[at + 1] & 0xff);
    }

    static int skipName(byte[] m, int at) {
        while (true) {
            int n = m[at] & 0xff;
            if (n == 0) return at + 1;
            if ((n & 0xc0) == 0xc0) return at + 2;
            at += n + 1;
        }
    }

    static int readName(byte[] m, int at, StringBuilder out) {
        int next = -1;
        for (int hops = 0; hops < 64; hops++) {
            int n = m[at] & 0xff;
            if (n == 0) return next < 0 ? at + 1 : next;
            if ((n & 0xc0) == 0xc0) {
                if (next < 0) next = at + 2;
                at = ((n & 0x3f) << 8) | (m[at + 1] & 0xff);
                continue;
            }
            if (out.length() > 0) out.append('.');
            out.append(new String(m, at + 1, n, java.nio.charset.StandardCharsets.US_ASCII));
            at += n + 1;
        }
        throw new IllegalArgumentException("name loop");
    }
}
