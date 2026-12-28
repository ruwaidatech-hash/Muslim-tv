package com.majnioui.tv.setup.engine;

import java.io.IOException;

/** Where the phone keeps what Go back needs: the family's list copy, the backup record and the TV backup files. */
public interface Store {
    /** The text saved under this name, or null when there is none. */
    String read(String name) throws IOException;

    void write(String name, String text) throws IOException;
}
