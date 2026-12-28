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
 * a command. Instrumentation arguments: code (the six digits) and address (the IP address & Port as shown).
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
        int found = AdbTv.connectByPorts(tv, host, port);
        android.util.Log.i("PairByAddressTest", "connection port found in " + (System.currentTimeMillis() - t) + " ms");
        assertTrue("connection port found", found > 0);
        assertEquals("hello", tv.sh("echo hello").trim());
        tv.close();
    }
}
