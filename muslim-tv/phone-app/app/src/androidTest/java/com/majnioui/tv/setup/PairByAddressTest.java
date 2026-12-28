package com.majnioui.tv.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;

import androidx.test.platform.app.InstrumentationRegistry;

import com.majnioui.tv.setup.adb.AdbTv;
import com.majnioui.tv.setup.adb.Address;

import org.junit.Test;

/**
 * As on Wi-Fi that doesn't pass on the TV's announcements: no mDNS at all. Pair with the "IP address & Port" read
 * off Settings' "Pair device with pairing code", find the connection port by trying the open ports, connect and run
 * a command. Instrumentation arguments: code (the six digits), address (the IP address & Port as shown) and,
 * optionally, typed (the Port from "IP address & Port" on the main Wireless debugging screen, as typed in the quick box).
 */
public class PairByAddressTest {
    @Test
    public void pairsByTypedAddressAndFindsTheConnection() throws Exception {
        Bundle args = InstrumentationRegistry.getArguments();
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Object[] hp = Address.parse(args.getString("address"));
        assertTrue("address read", hp != null);
        String host = (String) hp[0];
        int port = (Integer) hp[1];
        AdbTv tv = new AdbTv(c);
        assertTrue("paired", tv.pair(host, port, args.getString("code")));
        long t = System.currentTimeMillis();
        int[] calls = {0};
        int typed = Integer.parseInt(args.getString("typed", "0"));
        int found = AdbTv.connectByPorts(tv, host, port, new AdbTv.Search() {
            @Override
            public void progress(int done, int total, int secondsLeft) {
                calls[0]++;
                if (calls[0] % 10 == 1) android.util.Log.i("PairByAddressTest", done + "/" + total + ", " + secondsLeft + " s left");
            }

            @Override
            public int typedPort() {
                return typed;
            }
        });
        if (typed > 0) assertEquals("the typed Port is used", typed, found);
        android.util.Log.i("PairByAddressTest", "connection port found in " + (System.currentTimeMillis() - t) + " ms");
        assertTrue("connection port found", found > 0);
        assertEquals("hello", tv.sh("echo hello").trim());
        tv.close();
    }
}
