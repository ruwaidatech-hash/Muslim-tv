package com.majnioui.tv.setup;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A tiny web server for one page, on the home network only while the setup is open. Every address starts with a
 * 6-digit key that only the TV's screen shows; after ten different wrong keys the key changes, so it cannot be
 * guessed. A page left open from before asks with one old key over and over: that counts once.
 */
final class WebServer {
    static final int PORT = 8787;
    static final int MAX_BODY = 64 * 1024;
    private static final int WRONG_KEYS = 10;

    /** One answer. */
    static final class Reply {
        final int code;
        final String type;
        final byte[] body;

        Reply(int code, String type, byte[] body) {
            this.code = code;
            this.type = type;
            this.body = body;
        }

        static Reply json(String s) {
            return new Reply(200, "application/json; charset=utf-8", s.getBytes(StandardCharsets.UTF_8));
        }

        static Reply missing() {
            return new Reply(404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
        }
    }

    /** path is what follows the key, "/" for the page itself, with its query. */
    interface Pages {
        Reply answer(String method, String path, String body) throws Exception;
    }

    private final Pages pages;
    private final Runnable keyChanged;
    private final ExecutorService pool = Executors.newFixedThreadPool(6);
    private ServerSocket server;
    private volatile String key;
    private final Set<String> wrong = new HashSet<>();

    /** key: the one used last time, so a page still open on the phone carries on; null for a new one. */
    WebServer(String key, Pages pages, Runnable keyChanged) {
        this.key = key != null && key.matches("[0-9]{6}") ? key : newKey();
        this.pages = pages;
        this.keyChanged = keyChanged;
    }

    static String newKey() {
        return String.format(Locale.ROOT, "%06d", new SecureRandom().nextInt(1000000));
    }

    String key() {
        return key;
    }

    int port() {
        return server.getLocalPort();
    }

    void start(int port) throws IOException {
        server = new ServerSocket(port);
        Thread t = new Thread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    pool.execute(() -> answer(s));
                } catch (Exception closed) {
                    // stopped, or one phone that went away
                }
            }
        }, "web");
        t.setDaemon(true);
        t.start();
    }

    void stop() {
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
            // closing anyway
        }
        pool.shutdown();
    }

    private void answer(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(8000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            String[] first = line(in).split(" ");
            int len = 0;
            for (int i = 0; i < 100; i++) {
                String h = line(in);
                if (h.isEmpty()) break;
                if (h.toLowerCase(Locale.ROOT).startsWith("content-length:")) len = Integer.parseInt(h.substring(15).trim());
            }
            if (first.length < 2 || len < 0 || len > MAX_BODY) {
                send(s, Reply.missing());
                return;
            }
            byte[] body = new byte[len];
            for (int at = 0, n; at < len; at += n) if ((n = in.read(body, at, len - at)) < 0) return;
            Reply r;
            String rest = afterKey(first[1]);
            if (rest == null) {
                r = Reply.missing();
            } else {
                try {
                    r = pages.answer(first[0], rest, new String(body, StandardCharsets.UTF_8));
                } catch (Exception e) {
                    r = new Reply(500, "text/plain", "Something went wrong".getBytes(StandardCharsets.UTF_8));
                }
            }
            send(s, r);
        } catch (Exception gone) {
            // the phone closed the connection
        }
    }

    /** What follows the key in path, or null when the key is wrong. A browser's own favicon requests don't count. */
    private synchronized String afterKey(String path) {
        if (path.equals("/" + key)) return "/";
        if (path.startsWith("/" + key + "/")) return path.substring(key.length() + 1);
        if (path.matches("/[0-9]{6}([/?].*)?") && wrong.add(path.substring(1, 7)) && wrong.size() >= WRONG_KEYS) {
            wrong.clear();
            key = newKey();
            keyChanged.run();
        }
        return null;
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) >= 0 && c != '\n'; ) {
            if (c != '\r') b.write(c);
            if (b.size() > 8192) throw new IOException("line too long");
        }
        return new String(b.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    private static void send(Socket s, Reply r) throws IOException {
        OutputStream o = s.getOutputStream();
        o.write(("HTTP/1.1 " + r.code + (r.code == 200 ? " OK" : " Error") + "\r\nContent-Type: " + r.type
                + "\r\nContent-Length: " + r.body.length + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer"
                + "\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        o.write(r.body);
        o.flush();
    }
}
