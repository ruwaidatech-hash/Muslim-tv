package com.majnioui.tv.setup.engine;

import java.io.IOException;

/**
 * The TV, as the setup sees it: a shell command and a file sent to it. On the phone this is the wireless debugging
 * connection ({@code AdbTv}); in the tests it is the pretend TV. Both answer the same way as {@code tools/tv.py}.
 */
public interface Tv {
    /** Runs one shell command on the TV and returns what it printed (stdout and stderr together). */
    String sh(String command) throws IOException;

    /** Sends a file to the TV, as {@code adb push} does. */
    void write(String remotePath, byte[] data) throws IOException;
}
