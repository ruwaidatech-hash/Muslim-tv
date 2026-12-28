package com.majnioui.tv.prayer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The hadith wallpapers, drawn on the TV when the hadith language changes (the same code the phone app draws them with): a port of muslim-tv/hadith/make_wallpapers.py. The Arabic on top, a
 * short gold rule, the meaning in the chosen language, then the source, in the upper right of a 1920x1080 picture
 * (one of the backgrounds, or a star lattice, a lit arch or a crescent night drawn here). Android joins Arabic,
 * Bangla and Urdu letters itself, so every language comes out whole.
 */
final class HadithArt {
    static final int W = 1920, H = 1080, BOTTOM = 690;
    static final int GOLD = Color.rgb(232, 196, 104), GOLD_LIGHT = Color.rgb(240, 214, 150), TEXT = Color.rgb(246, 240, 226);

    static final Map<String, String[]> BOOKS = new HashMap<>();
    static final Map<String, String> DIGITS = new HashMap<>();

    static {
        String[] keys = {"Sahih al-Bukhari", "Sahih Muslim", "Jami` at-Tirmidhi", "Sunan Abi Dawud", "Sunan Ibn Majah"};
        BOOKS.put("keys", keys);
        BOOKS.put("en", keys);
        BOOKS.put("id", new String[] {"Shahih Bukhari", "Shahih Muslim", "Jami' at-Tirmidzi", "Sunan Abu Dawud", "Sunan Ibnu Majah"});
        BOOKS.put("tr", new String[] {"Buhârî", "Müslim", "Tirmizî", "Ebû Dâvûd", "İbn Mâce"});
        BOOKS.put("fr", new String[] {"Sahih al-Bukhari", "Sahih Muslim", "Jami' at-Tirmidhi", "Sunan Abi Dawud", "Sunan Ibn Majah"});
        BOOKS.put("bn", new String[] {"সহীহ বুখারী", "সহীহ মুসলিম", "জামে আত-তিরমিযী", "সুনান আবু দাউদ", "সুনান ইবনু মাজাহ"});
        BOOKS.put("ur", new String[] {"صحیح بخاری", "صحیح مسلم", "جامع ترمذی", "سنن ابوداؤد", "سنن ابن ماجہ"});
        BOOKS.put("ar", new String[] {"صحيح البخاري", "صحيح مسلم", "جامع الترمذي", "سنن أبي داود", "سنن ابن ماجه"});
        DIGITS.put("bn", "০১২৩৪৫৬৭৮৯");
        DIGITS.put("ur", "۰۱۲۳۴۵۶۷۸۹");
        DIGITS.put("ar", "٠١٢٣٤٥٦٧٨٩");
    }

    static boolean rtl(String lang) {
        return lang.equals("ur") || lang.equals("ar");
    }

    static boolean shaped(String lang) {
        return lang.equals("bn") || rtl(lang);
    }

    final Context context;
    final Typeface naskh, nastaliq, bengali, serif, sans;

    HadithArt(Context c) {
        context = c;
        naskh = Typeface.createFromAsset(c.getAssets(), "art/fonts/NotoNaskhArabic.ttf");
        nastaliq = Typeface.createFromAsset(c.getAssets(), "art/fonts/NotoNastaliqUrdu.ttf");
        bengali = Typeface.createFromAsset(c.getAssets(), "art/fonts/NotoSerifBengali.ttf");
        serif = Typeface.create(Typeface.SERIF, Typeface.ITALIC);
        Typeface o;
        try {
            o = Typeface.createFromAsset(c.getAssets(), "art/fonts/outfit.ttf");
        } catch (RuntimeException e) {
            o = Typeface.SANS_SERIF;
        }
        sans = o;
    }

    static String source(String lang, String source) {
        int sp = source.lastIndexOf(' ');
        String book = source.substring(0, sp), num = source.substring(sp + 1);
        String digits = DIGITS.get(lang);
        if (digits != null) {
            StringBuilder b = new StringBuilder();
            for (char ch : num.toCharArray()) b.append(Character.isDigit(ch) ? digits.charAt(ch - '0') : ch);
            num = b.toString();
        }
        String[] keys = BOOKS.get("keys"), names = BOOKS.get(lang);
        int i = Arrays.asList(keys).indexOf(book);
        return (i >= 0 && names != null ? names[i] : book) + " " + num;
    }

    // ---- backgrounds ----
    static Bitmap gradient(int top, int bottom) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 0, H, top, bottom, Shader.TileMode.CLAMP));
        new Canvas(b).drawRect(0, 0, W, H, p);
        return b;
    }

    static Path star8(float cx, float cy, float r) {
        Path p = new Path();
        for (int i = 0; i < 16; i++) {
            double a = Math.PI / 8 * i - Math.PI / 2;
            float rr = i % 2 == 0 ? r : r * 0.72f;
            float x = (float) (cx + rr * Math.cos(a)), y = (float) (cy + rr * Math.sin(a));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    static Path polygon(float cx, float cy, float r, int n, double rotDeg) {
        Path p = new Path();
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(rotDeg) + 2 * Math.PI * i / n - Math.PI / 2;
            float x = (float) (cx + r * Math.cos(a)), y = (float) (cy + r * Math.sin(a));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    static int gold(int alpha) {
        return Color.argb(alpha, 232, 196, 104);
    }

    Bitmap lattice() {
        Bitmap img = gradient(Color.rgb(10, 32, 38), Color.rgb(4, 10, 14));
        Bitmap layer = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(layer);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        int step = 150;
        for (int row = -1; row < H / step + 2; row++) {
            for (int col = -1; col < W / step + 2; col++) {
                float cx = col * step + (row % 2 != 0 ? step / 2f : 0), cy = row * step * 0.87f;
                p.setColor(gold(120));
                p.setStrokeWidth(2);
                c.drawPath(star8(cx, cy, step * 0.42f), p);
                p.setColor(gold(70));
                p.setStrokeWidth(1);
                c.drawPath(polygon(cx, cy, step * 0.20f, 8, 22.5), p);
            }
        }
        // Fade toward the left (the clock) and the bottom (the dock), as fade_mask() does.
        Paint m = new Paint();
        m.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        m.setShader(new LinearGradient(W * 0.30f, 0, W * 0.75f, 0, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, m);
        m.setShader(new LinearGradient(0, H * 0.55f, 0, H * 0.90f, 0xFF000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, m);
        new Canvas(img).drawBitmap(layer, 0, 0, null);
        return img;
    }

    Bitmap arch() {
        Bitmap img = gradient(Color.rgb(26, 18, 34), Color.rgb(6, 5, 10));
        Canvas c = new Canvas(img);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(1420, 450, 380, Color.argb(70, 232, 170, 90), 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, glow);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        float cx = 1525, base = 1040, hw0 = 285, spring = 660;
        int[][] insets = {{0, 150}, {24, 80}};
        for (int[] ia : insets) {
            float hw = hw0 - ia[0], lx = cx - hw, rx = cx + hw, r = 2 * hw;
            p.setColor(gold(ia[1]));
            c.drawArc(new RectF(rx - r, spring - r, rx + r, spring + r), 180, 60, false, p);
            c.drawArc(new RectF(lx - r, spring - r, lx + r, spring + r), 300, 60, false, p);
            c.drawLine(lx, spring, lx, base, p);
            c.drawLine(rx, spring, rx, base, p);
        }
        float top = spring - (float) (hw0 * Math.sqrt(3));
        p.setColor(gold(120));
        p.setStrokeWidth(2);
        c.drawLine(cx, top + 30, cx, 250, p);
        Path lamp = new Path();
        lamp.moveTo(cx - 14, 250);
        lamp.lineTo(cx + 14, 250);
        lamp.lineTo(cx + 20, 282);
        lamp.lineTo(cx, 300);
        lamp.lineTo(cx - 20, 282);
        lamp.close();
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setColor(Color.argb(200, 240, 190, 110));
        c.drawPath(lamp, f);
        return img;
    }

    Bitmap night() {
        int sky = Color.rgb(14, 18, 48);
        Bitmap img = gradient(sky, Color.rgb(4, 6, 16));
        Canvas c = new Canvas(img);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random rnd = new Random(7);
        for (int i = 0; i < 260; i++) {
            int x = rnd.nextInt(W), y = rnd.nextInt((int) (H * 0.75));
            float r = rnd.nextInt(4) == 3 ? 2 : 1;
            p.setColor(Color.argb(60 + rnd.nextInt(140), 255, 255, 255));
            c.drawCircle(x, y, r, p);
        }
        float mx = 1180, my = 95, mr = 40;
        p.setColor(Color.rgb(246, 226, 170));
        c.drawCircle(mx, my, mr, p);
        p.setColor(sky);
        c.drawCircle(mx + 17, my - 8, mr, p);
        p.setColor(Color.rgb(3, 4, 12));
        float y0 = 905;
        c.drawRect(0, y0, W, H, p);
        int[][] domes = {{1180, 120}, {1480, 170}, {1760, 100}, {300, 90}, {620, 130}};
        for (int[] d : domes) {
            float x = d[0], r = d[1];
            c.drawRect(x - r, y0 - r / 2, x + r, y0, p);
            c.drawArc(new RectF(x - r, y0 - r / 2 - r, x + r, y0 - r / 2 + r), 180, 180, true, p);
            p.setStrokeWidth(4);
            c.drawLine(x, y0 - r / 2 - r, x, y0 - r / 2 - r - 40, p);
        }
        int[][] minarets = {{1300, 420}, {1660, 360}, {470, 330}};
        for (int[] m : minarets) {
            float x = m[0], h = m[1];
            c.drawRect(x - 14, y0 - h, x + 14, y0, p);
            Path t = new Path();
            t.moveTo(x - 18, y0 - h);
            t.lineTo(x + 18, y0 - h);
            t.lineTo(x, y0 - h - 60);
            t.close();
            c.drawPath(t, p);
            c.drawRect(x - 22, y0 - h * 0.7f, x + 22, y0 - h * 0.7f + 12, p);
        }
        return img;
    }

    Bitmap photo(String asset) throws IOException {
        Bitmap src;
        try (InputStream in = context.getAssets().open(asset)) {
            src = BitmapFactory.decodeStream(in);
        }
        Bitmap img = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(img);
        c.drawBitmap(src, null, new RectF(0, 0, W, H), new Paint(Paint.FILTER_BITMAP_FLAG));
        src.recycle();
        // Darker on the left and along the bottom (bg_photo's mask), drawn small and scaled up.
        Bitmap mask = Bitmap.createBitmap(192, 108, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 108; y++) {
            for (int x = 0; x < 192; x++) {
                double a = Math.max(0.72 * Math.pow(Math.max(0.0, 1 - x / 150.0), 0.9), 0.6 * Math.pow(Math.max(0.0, (y - 60) / 48.0), 1.3));
                mask.setPixel(x, y, Color.argb((int) Math.round(255 * Math.min(1.0, a)), 0, 0, 0));
            }
        }
        c.drawBitmap(mask, null, new RectF(0, 0, W, H), new Paint(Paint.FILTER_BITMAP_FLAG));
        mask.recycle();
        return img;
    }

    // ---- the words ----
    /** Wrapped lines, each drawn on its own at a fixed line height (size x gap), as make_wallpapers.py spaces them. */
    static final class Block {
        StaticLayout wrap;
        TextPaint paint;
        Layout.Alignment align;
        boolean rtl;
        float lh, size;

        int lines() {
            return wrap.getLineCount();
        }

        float height() {
            return lines() * lh;
        }

        void draw(Canvas c, float left, float top, int width) {
            for (int i = 0; i < lines(); i++) {
                CharSequence line = wrap.getText().subSequence(wrap.getLineStart(i), wrap.getLineEnd(i)).toString().trim();
                StaticLayout one = StaticLayout.Builder.obtain(line, 0, line.length(), paint, width)
                        .setAlignment(align)
                        .setTextDirection(rtl ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                        .setIncludePad(false).setMaxLines(1).build();
                // The line's baseline sits one text size below its top, whatever the font's own (tall) metrics say.
                c.save();
                c.translate(left, top + i * lh + size - one.getLineBaseline(0));
                one.draw(c);
                c.restore();
            }
        }
    }

    Block layout(String text, Typeface tf, int width, int[] sizes, int maxLines, float gap, boolean rtlText, int color, boolean center) {
        Block bl = new Block();
        for (int size : sizes) {
            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            tp.setTypeface(tf);
            tp.setTextSize(size);
            tp.setColor(color);
            bl.paint = tp;
            bl.size = size;
            bl.lh = size * gap;
            bl.rtl = rtlText;
            bl.align = center ? Layout.Alignment.ALIGN_CENTER : rtlText ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE;
            bl.wrap = StaticLayout.Builder.obtain(text, 0, text.length(), tp, width)
                    .setAlignment(bl.align)
                    .setTextDirection(rtlText ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                    .setIncludePad(false)
                    .build();
            if (bl.lines() <= maxLines) break;
        }
        return bl;
    }

    static int[] scaled(double s, int... sizes) {
        int[] out = new int[sizes.length];
        for (int i = 0; i < sizes.length; i++) out[i] = (int) Math.round(sizes[i] * s);
        return out;
    }

    void draw(Bitmap img, JSONObject item, String lang, int boxL, int boxR, int boxT, boolean center) {
        int width = boxR - boxL;
        List<Block> blocks = new ArrayList<>();
        int height = 0;
        for (double scale : new double[] {1.0, 0.9, 0.8, 0.72, 0.64}) {
            blocks.clear();
            blocks.add(layout(item.optString("ar"), naskh, width, scaled(scale, 60, 56, 52, 48, 44), 3, 1.55f, true, GOLD_LIGHT, center));
            if (!lang.equals("ar")) {
                String meaning = item.optString(lang);
                String quoted = shaped(lang) ? meaning : "\u201c" + meaning + "\u201d";
                Typeface tf = lang.equals("ur") ? nastaliq : lang.equals("bn") ? bengali : serif;
                int[] sizes;
                float gap;
                if (lang.equals("ur")) {
                    sizes = scaled(scale, 36, 34, 32, 30);
                    gap = 2.0f;
                } else if (lang.equals("bn")) {
                    sizes = scaled(scale, 40, 38, 36, 34);
                    gap = 1.55f;
                } else {
                    sizes = scaled(scale, 44, 42, 40, 38, 36);
                    gap = 1.35f;
                }
                blocks.add(layout(quoted, tf, width, sizes, 4, gap, rtl(lang), TEXT, center));
            }
            height = 70 * (blocks.size() - 1) + 70;
            for (Block l : blocks) height += (int) l.height();
            if (boxT + height <= BOTTOM) break;
        }
        int bottom = boxT + height;
        // The shade behind the words: a soft box on a dark picture, an evening fade toward the corner on a bright one.
        long sum = 0;
        int n = 0;
        for (int y = boxT; y < Math.min(H, bottom); y += 8) {
            for (int x = boxL; x < boxR; x += 8) {
                int px = img.getPixel(x, y);
                sum += (299 * Color.red(px) + 587 * Color.green(px) + 114 * Color.blue(px)) / 1000;
                n++;
            }
        }
        double lum = n == 0 ? 0 : (double) sum / n;
        int alpha = 160 + (int) Math.max(0, Math.min(70, Math.round((lum - 60) * 1.2)));
        Canvas c = new Canvas(img);
        if (lum < 60) {
            Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
            s.setColor(Color.argb(alpha, 0, 0, 0));
            s.setMaskFilter(new BlurMaskFilter(40, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(new RectF(boxL - 60, boxT - 50, boxR + 60, bottom + 50), 60, 60, s);
        } else {
            float far = (float) Math.hypot(1920 * 0.80, 1080 * 1.25);
            Paint s = new Paint();
            RadialGradient g = new RadialGradient(W, 0, far, new int[] {Color.argb(Math.min(alpha + 25, 235), 0, 0, 0), 0x00000000},
                    null, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(1f, 1f / 0.85f, W, 0);
            g.setLocalMatrix(m);
            s.setShader(g);
            c.drawRect(0, 0, W, H, s);
        }
        float y = boxT;
        Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG);
        rule.setColor(GOLD);
        rule.setStrokeWidth(2);
        for (int i = 0; i < blocks.size(); i++) {
            if (i > 0) {
                float ry = y + 22;
                if (center) c.drawLine((boxL + boxR) / 2f - 60, ry, (boxL + boxR) / 2f + 60, ry, rule);
                else c.drawLine(boxR - 120, ry, boxR, ry, rule);
                y += 60;
            }
            blocks.get(i).draw(c, boxL, y, width);
            y += blocks.get(i).height();
        }
        String src = source(lang, item.optString("source"));
        src = rtl(lang) ? src + " \u2014" : "\u2014 " + src;
        TextPaint sp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        sp.setTypeface(lang.equals("bn") ? bengali : rtl(lang) ? naskh : sans);
        sp.setTextSize(26);
        sp.setColor(GOLD);
        StaticLayout sl = StaticLayout.Builder.obtain(src, 0, src.length(), sp, width)
                .setAlignment(center ? Layout.Alignment.ALIGN_CENTER : rtl(lang) ? Layout.Alignment.ALIGN_NORMAL : Layout.Alignment.ALIGN_OPPOSITE)
                .setTextDirection(rtl(lang) ? TextDirectionHeuristics.RTL : TextDirectionHeuristics.LTR)
                .setIncludePad(false).build();
        c.save();
        c.translate(boxL, y + 18);
        sl.draw(c);
        c.restore();
    }

    interface Background {
        Bitmap make() throws IOException;
    }

    /** How many pictures {@link #all} makes for a language. */
    int count(String lang) throws IOException {
        JSONArray hadith = list();
        int n = 0;
        for (int k = 0; k < hadith.length(); k++) {
            JSONObject item = hadith.optJSONObject(k);
            if (item != null && !item.optString("ar").isEmpty() && (lang.equals("ar") || !item.optString(lang).isEmpty())) n++;
        }
        return n;
    }

    private JSONArray list() throws IOException {
        try (InputStream in = context.getAssets().open("art/hadith.json")) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int k; (k = in.read(b)) > 0; ) o.write(b, 0, k);
            return new JSONObject(new String(o.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("hadith");
        } catch (org.json.JSONException e) {
            throw new IOException("The hadith list in the app cannot be read.");
        }
    }

    /** All the pictures for a language, as numbered JPEGs (the names make_wallpapers.py gives them). */
    Map<String, byte[]> all(String lang, Runnable tick) throws IOException {
        JSONArray hadith = list();
        List<Object[]> backgrounds = new ArrayList<>();   // {Background, left, right, top, center}
        String[] photos = context.getAssets().list("art/backgrounds");
        List<String> ps = new ArrayList<>();
        if (photos != null) for (String p : photos) if (p.toLowerCase().matches(".*\\.(jpg|jpeg|png)$")) ps.add(p);
        java.util.Collections.sort(ps);
        Object[][] drawn = {{(Background) this::lattice, 1250, 1800, 280, false}, {(Background) this::arch, 1290, 1760, 340, true},
                {(Background) this::night, 1250, 1800, 280, false}};
        Map<Integer, Object[]> after = new HashMap<>();
        for (int k = 0; k < drawn.length; k++) after.put((int) Math.round((k + 1) * ps.size() / (double) (drawn.length + 1)) - 1, drawn[k]);
        for (int k = 0; k < ps.size(); k++) {
            String asset = "art/backgrounds/" + ps.get(k);
            backgrounds.add(new Object[] {(Background) () -> photo(asset), 1250, 1800, 280, false});
            if (after.containsKey(k)) backgrounds.add(after.get(k));
        }
        for (Object[] d : drawn) if (!backgrounds.contains(d)) backgrounds.add(d);
        Map<String, byte[]> out = new LinkedHashMap<>();
        int i = 0;
        for (int k = 0; k < hadith.length(); k++) {
            JSONObject item = hadith.optJSONObject(k);
            if (item == null || item.optString("ar").isEmpty() || (!lang.equals("ar") && item.optString(lang).isEmpty())) continue;
            Object[] bg = backgrounds.get(i % backgrounds.size());
            i++;
            Bitmap img = ((Background) bg[0]).make();
            draw(img, item, lang, (int) bg[1], (int) bg[2], (int) bg[3], (boolean) bg[4]);
            ByteArrayOutputStream jpg = new ByteArrayOutputStream();
            img.compress(Bitmap.CompressFormat.JPEG, 86, jpg);
            img.recycle();
            out.put(String.format(java.util.Locale.ROOT, "%02d.jpg", i), jpg.toByteArray());
            if (tick != null) tick.run();
        }
        return out;
    }
}
