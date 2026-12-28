package com.majnioui.tv.setup.engine;

import java.io.IOException;

/** The files that come with the phone app: the TV lists, the ready-made TV apps and the hadith pictures. */
public interface Assets {
    byte[] read(String path) throws IOException;

    /** The names in a folder, or an empty array when there is none. */
    String[] list(String folder) throws IOException;

    default String text(String path) throws IOException {
        return new String(read(path), java.nio.charset.StandardCharsets.UTF_8);
    }

    default boolean exists(String path) {
        try {
            read(path);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
