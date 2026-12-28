package com.majnioui.tv.setup.engine;

import java.io.IOException;
import java.util.Map;

/** Makes the hadith pictures for a language (the phone draws them); name to JPEG bytes. */
public interface Pictures {
    Map<String, byte[]> make(String lang) throws IOException;
}
