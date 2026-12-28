package com.majnioui.tv.setup;

import android.content.Context;
import android.content.res.AssetManager;

import com.majnioui.tv.setup.engine.Assets;
import com.majnioui.tv.setup.engine.Store;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** The app's packed files (assets/) and its private folder, for the setup engine. */
final class AppFiles {
    private AppFiles() {
    }

    static Assets assets(Context c) {
        AssetManager am = c.getAssets();
        return new Assets() {
            @Override
            public byte[] read(String path) throws IOException {
                try (InputStream in = am.open(path)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                    return out.toByteArray();
                }
            }

            @Override
            public String[] list(String folder) throws IOException {
                String[] n = am.list(folder);
                return n == null ? new String[0] : n;
            }
        };
    }

    static Store store(Context c) {
        File dir = new File(c.getFilesDir(), "tv");
        return new Store() {
            @Override
            public String read(String name) throws IOException {
                File f = new File(dir, name);
                return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
            }

            @Override
            public void write(String name, String text) throws IOException {
                File f = new File(dir, name);
                f.getParentFile().mkdirs();
                Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
            }
        };
    }
}
