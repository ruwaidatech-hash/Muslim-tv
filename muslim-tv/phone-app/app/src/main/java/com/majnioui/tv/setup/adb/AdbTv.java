package com.majnioui.tv.setup.adb;

import android.content.Context;
import android.os.Build;

import com.majnioui.tv.setup.engine.Tv;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.conscrypt.Conscrypt;

import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbConnection;
import io.github.muntashirakon.adb.AdbPairingRequiredException;
import io.github.muntashirakon.adb.AdbStream;

/**
 * The TV over Android's wireless debugging: pairing with the 6-digit code, the connection, a shell and file sending
 * (ADB's sync protocol). The phone keeps one key, in its private storage, so a TV paired once knows it again.
 */
public final class AdbTv extends AbsAdbConnectionManager implements Tv {
    private static boolean tlsReady;

    /** TLS 1.3 for pairing and the connection, from Conscrypt, on every phone from Android 8. Once per app run. */
    static synchronized void tls() {
        if (!tlsReady) {
            Security.insertProviderAt(Conscrypt.newProvider(), 1);
            tlsReady = true;
        }
    }

    private final PrivateKey key;
    private final Certificate cert;

    public AdbTv(Context context) throws IOException {
        tls();
        File dir = new File(context.getFilesDir(), "adbkey");
        File keyFile = new File(dir, "key.pk8");
        File certFile = new File(dir, "cert.der");
        try {
            if (!keyFile.isFile() || !certFile.isFile()) {
                dir.mkdirs();
                KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
                g.initialize(2048);
                KeyPair kp = g.generateKeyPair();
                X509v3CertificateBuilder b = new JcaX509v3CertificateBuilder(new X500Name("CN=Muslim TV Setup"),
                        BigInteger.valueOf(System.currentTimeMillis()), new Date(System.currentTimeMillis() - 86400000L),
                        new Date(System.currentTimeMillis() + 30L * 365 * 86400000L), new X500Name("CN=Muslim TV Setup"), kp.getPublic());
                Certificate c = new JcaX509CertificateConverter()
                        .getCertificate(b.build(new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate())));
                Files.write(keyFile.toPath(), kp.getPrivate().getEncoded());
                Files.write(certFile.toPath(), c.getEncoded());
            }
            key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Files.readAllBytes(keyFile.toPath())));
            try (InputStream in = Files.newInputStream(certFile.toPath())) {
                cert = CertificateFactory.getInstance("X.509").generateCertificate(in);
            }
        } catch (Exception e) {
            throw new IOException("The phone could not make its key for the TV: " + e.getMessage(), e);
        }
        setApi(Build.VERSION.SDK_INT);
        setTimeout(20, TimeUnit.SECONDS);
    }

    /** What the screen shows and offers while the phone looks for the TV's connection. */
    public interface Search {
        /** done of total ports tried, and about how many seconds are left at the speed so far. */
        void progress(int done, int total, int secondsLeft);

        /** A Port the person typed from the TV's Wireless debugging screen ("IP address & Port"), or 0. */
        int typedPort();
    }

    /**
     * When the Wi-Fi doesn't pass on the TV's connection port: after pairing, try at once a Port typed from the TV, ask
     * the TV for it directly every few seconds, and try each open port of the TV in the range Android picks from
     * (the pairing port aside) the moment it answers. Returns the port that is Wireless debugging and leaves tv
     * connected to it, or returns 0 once every port was tried. A port that isn't Wireless debugging fails within a few seconds.
     */
    public static int connectByPorts(AdbTv tv, String host, int pairingPort, Search search) throws InterruptedException {
        java.util.concurrent.BlockingQueue<Integer> open = new java.util.concurrent.LinkedBlockingQueue<>();
        java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean(), done =
                new java.util.concurrent.atomic.AtomicBoolean();
        long start = System.currentTimeMillis();
        // Every port is knocked on in the background; each open one is tried straight away, while the TV is
        // asked again every few seconds and a Port typed from the TV is used the moment it is typed.
        Thread sweeper = new Thread(() -> {
            try {
                Address.sweep(host, Address.FIRST, Address.LAST, pairingPort, 1500, new Address.Sweep() {
                    @Override
                    public void open(int port) {
                        open.add(port);
                    }

                    @Override
                    public void progress(int d, int total) {
                        long ms = System.currentTimeMillis() - start;
                        int left = d <= 0 ? -1 : (int) Math.max(1, ms * (total - d) / d / 1000);
                        search.progress(d, total, left);
                    }

                    @Override
                    public boolean stop() {
                        return stop.get();
                    }
                });
            } catch (InterruptedException ignored) {
                // stopped
            } finally {
                done.set(true);
            }
        }, "sweep");
        sweeper.start();
        java.util.Set<Integer> tried = new java.util.HashSet<>();
        long nextAsk = 0;
        try {
            while (true) {
                int typed = search.typedPort();
                if (typed > 0 && tried.add(typed) && tryPort(tv, host, typed)) return typed;
                if (System.currentTimeMillis() >= nextAsk) {
                    int asked = Address.askTv(host, Address.CONNECT, 1200);
                    nextAsk = System.currentTimeMillis() + 3000;
                    if (asked > 0 && tried.add(asked) && tryPort(tv, host, asked)) return asked;
                }
                Integer p = open.poll(300, TimeUnit.MILLISECONDS);
                if (p != null && tried.add(p) && tryPort(tv, host, p)) return p;
                if (p == null && done.get() && open.isEmpty()) return 0;
            }
        } finally {
            stop.set(true);
            sweeper.interrupt();
            tv.setTimeout(20, TimeUnit.SECONDS);
        }
    }

    /** Where a TV with USB debugging on answers over the network. Most TVs before Android 13 have only this. */
    public static final int USB_PORT = 5555;

    /**
     * Connects to a TV whose USB debugging is on. There is no code: the TV asks "Allow USB debugging?" on its own
     * screen, and this waits for the answer. True once it is allowed (at once when the TV remembers this key), false
     * when nobody answered in time or the connection ended. Each call makes the TV ask again.
     */
    public static boolean connectAsking(AdbTv tv, String host, int seconds) throws InterruptedException {
        tv.setTimeout(seconds, TimeUnit.SECONDS);
        boolean ok = false;
        try {
            ok = tv.connect(host, USB_PORT);
        } catch (InterruptedException e) {
            throw e;
        } catch (Exception e) {
            android.util.Log.i("AdbTv", "not allowed: " + e);
        } finally {
            tv.setTimeout(20, TimeUnit.SECONDS);
            if (!ok) {
                try {
                    tv.disconnect();
                } catch (Exception ignored) {
                    // ready for the next try either way
                }
            }
        }
        return ok;
    }

    /** For the TV itself: connects tv to one of its own ports, with the usual time limit afterwards. */
    public static boolean connectTo(AdbTv tv, String host, int port) {
        try {
            return tryPort(tv, host, port);
        } finally {
            tv.setTimeout(20, TimeUnit.SECONDS);
        }
    }

    /** Connects to host:port if it is the TV's Wireless debugging, else leaves it, ready for the next one. */
    static boolean tryPort(AdbTv tv, String host, int port) {
        tv.setTimeout(6, TimeUnit.SECONDS);
        try {
            if (tv.connect(host, port)) return true;
        } catch (Exception notAdb) {
            // another service of the TV
        }
        try {
            tv.disconnect();
        } catch (Exception ignored) {
            // ready for the next port either way
        }
        return false;
    }

    @Override
    protected PrivateKey getPrivateKey() {
        return key;
    }

    @Override
    protected Certificate getCertificate() {
        return cert;
    }

    @Override
    protected String getDeviceName() {
        return "MuslimTVSetup";
    }

    /** How long the TV may take to answer that a command or file transfer is open. */
    private static final long OPEN_SECONDS = 60;

    /**
     * libadb 3.1.1 asks the TV to open a stream and only then starts to wait for the answer. An answer that is already
     * there by then is missed, and the wait never ends: often when the TV sets itself up, seldom over Wi-Fi. So while
     * one is being opened, a stream that has its answer is woken again, and a TV that never answers is an error.
     * Not through openStream(): that keeps the manager locked while it waits, so nobody could reach the connection to
     * wake it, or disconnect.
     */
    private AdbStream open(String destination) throws IOException, InterruptedException {
        AdbConnection connection = getAdbConnection();
        if (connection == null || !connection.isConnected()) throw new IOException("The TV is not connected any more.");
        synchronized (opening) {
            return open(connection, destination);
        }
    }

    /** One stream is opened at a time: libadb numbers them without a lock. */
    private final Object opening = new Object();

    private static AdbStream open(AdbConnection connection, String destination) throws IOException, InterruptedException {
        Object lock = new Object();
        boolean[] done = {false}, late = {false};
        Thread me = Thread.currentThread();
        Thread watch = new Thread(() -> {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(OPEN_SECONDS);
            while (true) {
                synchronized (lock) {
                    try {
                        if (!done[0]) lock.wait(25);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (done[0]) return;
                    if (System.nanoTime() > end) {
                        late[0] = true;
                        me.interrupt();
                        return;
                    }
                }
                wakeAnswered(connection);
            }
        }, "adb-open");
        watch.setDaemon(true);
        watch.start();
        try {
            return connection.open(destination);
        } catch (AdbPairingRequiredException e) {
            throw new IOException("The TV asks to be paired again.", e);
        } catch (InterruptedException e) {
            if (late[0]) throw new IOException("The TV stopped answering. Check that it is on, then try again.", e);
            throw e;
        } finally {
            synchronized (lock) {
                done[0] = true;
                lock.notifyAll();
                if (late[0]) Thread.interrupted();
            }
        }
    }

    /** Wakes whoever waits on a stream that the TV has answered. A wake-up too many does no harm: writers check again. */
    private static void wakeAnswered(AdbConnection c) {
        try {
            java.lang.reflect.Field streams = AdbConnection.class.getDeclaredField("mOpenedStreams");
            java.lang.reflect.Field ready = AdbStream.class.getDeclaredField("mWriteReady");
            streams.setAccessible(true);
            ready.setAccessible(true);
            for (Object s : ((java.util.Map<?, ?>) streams.get(c)).values()) {
                if (((java.util.concurrent.atomic.AtomicBoolean) ready.get(s)).get()) {
                    synchronized (s) {
                        s.notifyAll();
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            android.util.Log.w("AdbTv", "libadb changed: " + e);
        }
    }

    static final String END = "__MUSLIMTV_END__";

    /**
     * libadb 3.1.1 can miss the end of a command's output: a close that arrives together with the last data is held
     * as "pending" and never turned into the end, so the next read waits for ever. So every command ends with a
     * marker line, and the pending close is checked before each read as well.
     */
    static boolean pendingEnd(AdbStream s) {
        try {
            java.lang.reflect.Field f = AdbStream.class.getDeclaredField("mPendingClose");
            f.setAccessible(true);
            return f.getBoolean(s) && s.available() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String sh(String command) throws IOException {
        try (AdbStream s = open("shell:" + command + "\necho " + END)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            InputStream in = s.openInputStream();
            byte[] b = new byte[16384];
            byte[] marker = END.getBytes(StandardCharsets.US_ASCII);
            while (true) {
                if (endsWithMarker(out.toByteArray(), marker) || pendingEnd(s)) break;
                int n;
                try {
                    n = in.read(b);
                } catch (IOException e) {
                    if (s.isClosed()) break;   // the end of the output, as libadb reports it
                    throw e;
                }
                if (n < 0) break;
                out.write(b, 0, n);
            }
            String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
            int at = text.lastIndexOf(END);
            if (at >= 0) text = text.substring(0, at);
            return text;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Stopped while the TV was answering.", e);
        }
    }

    /** Whether the output so far ends with the marker (output without a final newline runs straight into it). */
    static boolean endsWithMarker(byte[] got, byte[] marker) {
        int end = got.length;
        while (end > 0 && (got[end - 1] == '\n' || got[end - 1] == '\r')) end--;
        if (end == got.length || end < marker.length) return false;
        for (int i = 1; i <= marker.length; i++) if (got[end - i] != marker[marker.length - i]) return false;
        return true;
    }

    static byte[] header(String id, int value) {
        return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).put(id.getBytes(StandardCharsets.US_ASCII)).putInt(value).array();
    }

    static void readFully(InputStream in, byte[] b) throws IOException {
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n <= 0) throw new IOException("The TV closed the file transfer.");
            off += n;
        }
    }

    /** ADB sync SEND: the path with mode 0644, the data in 64 KB pieces, DONE, then the TV's OKAY or FAIL. */
    @Override
    public void write(String remotePath, byte[] data) throws IOException {
        try (AdbStream s = open("sync:")) {
            OutputStream out = s.openOutputStream();
            InputStream in = s.openInputStream();
            byte[] spec = (remotePath + ",420").getBytes(StandardCharsets.UTF_8);
            out.write(header("SEND", spec.length));
            out.write(spec);
            for (int off = 0; off < data.length; off += 65536) {
                int n = Math.min(65536, data.length - off);
                out.write(header("DATA", n));
                out.write(data, off, n);
            }
            out.write(header("DONE", (int) (System.currentTimeMillis() / 1000)));
            out.flush();
            byte[] h = new byte[8];
            readFully(in, h);
            String id = new String(h, 0, 4, StandardCharsets.US_ASCII);
            if (!id.equals("OKAY")) {
                int len = ByteBuffer.wrap(h, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
                byte[] msg = new byte[Math.max(0, Math.min(len, 4096))];
                readFully(in, msg);
                throw new IOException("The TV did not take " + remotePath + ": " + new String(msg, StandardCharsets.UTF_8));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Stopped while sending a file to the TV.", e);
        }
    }
}
