package com.majnioui.tv.setup.adb;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.majnioui.tv.setup.engine.Setup;
import com.majnioui.tv.setup.engine.Tv;

import org.junit.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** TVs before Android 13: found by the port USB debugging answers on, and closed again afterwards. */
public class UsbDebuggingTest {
    @Test
    public void onlyTvsThatAnswerOnThePort() throws Exception {
        try (ServerSocket tv = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.2"))) {
            assertEquals(Collections.singletonList("127.0.0.2"),
                    Address.answering(Arrays.asList("127.0.0.3", "127.0.0.2"), 500, tv.getLocalPort()));
            assertTrue(Address.open("127.0.0.2", tv.getLocalPort(), 500));
            assertFalse(Address.open("127.0.0.3", tv.getLocalPort(), 500));
        }
    }

    @Test
    public void seesWhetherTheTvClosedIt() throws Exception {
        ServerSocket tv = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.2"));
        int port = tv.getLocalPort();
        assertTrue(Address.staysOpen("127.0.0.2", port));
        Thread closing = new Thread(() -> {
            try {
                Thread.sleep(2500);
                tv.close();
            } catch (Exception ignored) {
                // the test ended
            }
        });
        closing.start();
        assertFalse(Address.staysOpen("127.0.0.2", port));
    }

    @Test
    public void switchesOffWhatWasSwitchedOn() {
        List<String> sent = new ArrayList<>();
        Tv tv = new Tv() {
            @Override
            public String sh(String command) {
                sent.add(command);
                return "";
            }

            @Override
            public void write(String remotePath, byte[] data) {
            }
        };
        new Setup(tv, null, null, null).closeDebugging(true);
        new Setup(tv, null, null, null).closeDebugging(false);
        assertEquals(Arrays.asList("settings put global adb_enabled 0", "settings put global adb_wifi_enabled 0"), sent);
    }
}
