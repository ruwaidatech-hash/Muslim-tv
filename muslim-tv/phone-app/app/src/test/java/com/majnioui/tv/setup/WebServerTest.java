package com.majnioui.tv.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class WebServerTest {
    private int changed;
    private WebServer web;

    @Before
    public void open() throws Exception {
        web = new WebServer("nonsense", (method, path, body) -> {
            if (path.equals("/boom")) throw new IllegalStateException("secret detail");
            return WebServer.Reply.json(method + " " + path + " " + body);
        }, () -> changed++);
        web.start(0);
    }

    @After
    public void close() {
        web.stop();
    }

    private String ask(String raw) throws Exception {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), web.port())) {
            s.setSoTimeout(5000);
            s.getOutputStream().write(raw.getBytes(StandardCharsets.UTF_8));
            s.getOutputStream().flush();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            InputStream in = s.getInputStream();
            for (int c; (c = in.read()) >= 0; ) out.write(c);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String get(String path) throws Exception {
        return ask("GET " + path + " HTTP/1.1\r\nHost: tv\r\n\r\n");
    }

    @Test
    public void answersOnlyBehindTheKey() throws Exception {
        assertTrue(get("/" + web.key()).endsWith("\r\n\r\nGET / "));
        assertTrue(get("/" + web.key() + "/city?q=London").endsWith("GET /city?q=London "));
        assertTrue(get("/").startsWith("HTTP/1.1 404"));
        assertTrue(get("/state").startsWith("HTTP/1.1 404"));
        assertTrue(get("/" + web.key() + "9/state").startsWith("HTTP/1.1 404"));
    }

    @Test
    public void readsABodyInUtf8() throws Exception {
        String b = "{\"name\":\"\u09a2\u09be\u0995\u09be\"}";
        String r = ask("POST /" + web.key() + "/start HTTP/1.1\r\ncontent-length: " + b.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + b);
        assertTrue(r, r.endsWith("POST /start " + b));
    }

    @Test
    public void aNewKeyAfterTenDifferentWrongOnes() throws Exception {
        String key = web.key();
        int n = Integer.parseInt(key);
        for (int i = 0; i < 20; i++) get("/favicon.ico");
        assertEquals("a browser's own requests don't count", 0, changed);
        for (int i = 0; i < 30; i++) get("/" + other(n, 1) + "/state");
        assertEquals("one old page asking again and again is no guessing", key, web.key());
        for (int i = 2; i <= 9; i++) get("/" + other(n, i));
        assertEquals(key, web.key());
        get("/" + other(n, 10));
        assertEquals(1, changed);
        assertNotEquals(key, web.key());
        assertTrue(get("/" + key).startsWith("HTTP/1.1 404"));
    }

    private static String other(int key, int i) {
        return String.format(java.util.Locale.ROOT, "%06d", (key + i) % 1000000);
    }

    @Test
    public void keepsTheKeyItWasGiven() {
        assertTrue(web.key().matches("[0-9]{6}"));
        assertEquals("012345", new WebServer("012345", null, null).key());
    }

    @Test
    public void refusesWhatItCannotRead() throws Exception {
        assertTrue(ask("POST /" + web.key() + "/start HTTP/1.1\r\nContent-Length: 99999999\r\n\r\n").startsWith("HTTP/1.1 404"));
        assertTrue(ask("\r\n\r\n").startsWith("HTTP/1.1 404"));
        String r = get("/" + web.key() + "/boom");
        assertTrue(r.startsWith("HTTP/1.1 500") && !r.contains("secret"));
        assertTrue("still answering", get("/" + web.key()).startsWith("HTTP/1.1 200"));
    }
}
