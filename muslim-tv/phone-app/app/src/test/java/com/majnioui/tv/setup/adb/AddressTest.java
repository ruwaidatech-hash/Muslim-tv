package com.majnioui.tv.setup.adb;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.net.ServerSocket;
import java.util.List;

import org.junit.Test;

/** The "IP address & Port" typed from the TV, and the search for the TV's open ports. */
public class AddressTest {
    @Test
    public void readsTheAddressAsTheTvShowsIt() {
        assertArrayEquals(new Object[] {"192.168.1.50", 37123}, Address.parse("192.168.1.50:37123"));
        assertArrayEquals(new Object[] {"192.168.1.50", 37123}, Address.parse(" 192.168.1.50 : 37123 "));
        assertArrayEquals(new Object[] {"192.168.1.50", 37123}, Address.parse("192,168,1,50:37123"));
        assertArrayEquals(new Object[] {"10.0.0.5", 45001}, Address.parse("10.0.0.5 45001"));
    }

    @Test
    public void refusesWhatIsNotAnAddress() {
        assertNull(Address.parse(""));
        assertNull(Address.parse(null));
        assertNull(Address.parse("192.168.1.50"));
        assertNull(Address.parse("192.168.1.500:37123"));
        assertNull(Address.parse("192.168.1.50:70000"));
        assertNull(Address.parse("123456"));
    }

    @Test
    public void findsOpenPortsAndSkipsThePairingPort() throws Exception {
        try (ServerSocket a = new ServerSocket(0); ServerSocket b = new ServerSocket(0)) {
            int lo = Math.min(a.getLocalPort(), b.getLocalPort()), hi = Math.max(a.getLocalPort(), b.getLocalPort());
            List<Integer> found = Address.openPorts("127.0.0.1", lo, hi, -1, 500);
            assertEquals(lo, (int) found.get(0));
            assertEquals(hi, (int) found.get(found.size() - 1));
            assertEquals(false, Address.openPorts("127.0.0.1", lo, lo, lo, 500).contains(lo));
        }
    }

    @Test
    public void sweepTellsEachOpenPortAtOnceAndCanStop() throws Exception {
        try (ServerSocket a = new ServerSocket(0)) {
            int at = a.getLocalPort(), lo = Math.max(1, at - 300), hi = Math.min(65535, at + 300);
            List<Integer> open = new java.util.ArrayList<>();
            int[] last = {0, 0};
            Address.sweep("127.0.0.1", lo, hi, -1, 300, new Address.Sweep() {
                @Override
                public void open(int port) {
                    synchronized (open) {
                        open.add(port);
                    }
                }

                @Override
                public void progress(int done, int total) {
                    last[0] = done;
                    last[1] = total;
                }
            });
            assertEquals(true, open.contains(at));
            assertEquals(hi - lo + 1, last[1]);
            assertEquals(last[1], last[0]);
            // Stopped straight away: nothing is knocked on.
            List<Integer> none = new java.util.ArrayList<>();
            Address.sweep("127.0.0.1", lo, hi, -1, 300, new Address.Sweep() {
                @Override
                public void open(int port) {
                    none.add(port);
                }

                @Override
                public boolean stop() {
                    return true;
                }
            });
            assertEquals(0, none.size());
        }
    }

    @Test
    public void searchesTheWholeHomeNetworkButItself() {
        List<String> hosts = Address.subnet("192.168.1.37");
        assertEquals(253, hosts.size());
        assertEquals("192.168.1.1", hosts.get(0));
        assertEquals("192.168.1.254", hosts.get(hosts.size() - 1));
        assertEquals(false, hosts.contains("192.168.1.37"));
    }

    @Test
    public void aDeviceWithATvPortIsATvCandidate() throws Exception {
        try (ServerSocket cast = new ServerSocket()) {
            cast.setReuseAddress(true);
            cast.bind(new java.net.InetSocketAddress("127.0.0.1", 8009));
            assertEquals(java.util.Collections.singletonList("127.0.0.1"),
                    Address.tvs(java.util.Arrays.asList("127.0.0.1", "127.0.0.2"), 500));
        }
    }

    @Test
    public void readsThePortFromTheTvsAnswer() throws Exception {
        // An answer as Android sends it: the PTR, then the SRV with the port, with its name compressed.
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] head = {0, 0, (byte) 0x84, 0, 0, 0, 0, 2, 0, 0, 0, 0};
        o.write(head);
        int svc = o.size();
        for (String l : new String[] {"_adb-tls-pairing", "_tcp", "local"}) { o.write(l.length()); o.write(l.getBytes()); }
        o.write(0);
        o.write(new byte[] {0, 12, 0, 1, 0, 0, 0, 120});
        int inst = o.size() + 2;
        byte[] rd = {12, 'a', 'd', 'b', '-', 'x', 'y', 'z', '1', '2', '3', '4', '5', (byte) 0xc0, (byte) svc};
        o.write(0); o.write(rd.length); o.write(rd);
        o.write((byte) 0xc0); o.write((byte) inst);
        o.write(new byte[] {0, 33, (byte) 0x80, 1, 0, 0, 0, 120, 0, 8, 0, 0, 0, 0, (byte) (41234 >> 8), (byte) (41234 & 0xff), (byte) 0xc0, (byte) inst});
        byte[] m = o.toByteArray();
        assertEquals(41234, Address.srvPort(m, m.length, Address.PAIRING));
        assertEquals(0, Address.srvPort(m, m.length, Address.CONNECT));
        byte[] q = Address.question(Address.PAIRING);
        assertEquals(12, q[q.length - 3]);
        assertEquals((byte) 0x80, q[q.length - 2]);
    }

    @Test
    public void ipProblems() {
        org.junit.Assert.assertNull(Address.ipProblem("192.168.1.50"));
        org.junit.Assert.assertTrue(Address.ipProblem("192.168.1.256").contains("0 to 255"));
        org.junit.Assert.assertTrue(Address.ipProblem("10.0.0").contains("4 numbers"));
        org.junit.Assert.assertTrue(Address.ipProblem("192.168.1.50.3").contains("4 numbers"));
        org.junit.Assert.assertTrue(Address.ipProblem("10..0.2").contains("4 numbers"));
    }
}
