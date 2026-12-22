package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * game_day's optional day_line: a day's stops (a prayer add-on's five prayers) as one line under the panel, with
 * the names above and the times below, the current stop lit and the line filled up to now. Drawn once a minute
 * with the clock; nothing animates.
 */
public final class DayTimeline extends View {
    /** One stop: its name, its time as the add-on wrote it, when it is, and whether it is the current one. */
    static final class Stop {
        final String name;
        final String time;
        final long atMs;
        final boolean now;

        Stop(String name, String time, long atMs, boolean now) {
            this.name = name;
            this.time = time;
            this.atMs = atMs;
            this.now = now;
        }
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint time = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private List<Stop> stops = Collections.emptyList();
    private long nowMs;
    private int accent = 0xFFE8C468;
    /** day_card: one cell per stop (name over a larger time, the current one framed) instead of the line. */
    private boolean cells;
    private final Paint cellTime = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF box = new android.graphics.RectF();

    public DayTimeline(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        density = getResources().getDisplayMetrics().density;
        float sp = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f,
                getResources().getDisplayMetrics());
        Typeface medium;
        try {
            medium = getResources().getFont(R.font.outfit_medium);
        } catch (RuntimeException missing) {
            medium = Typeface.DEFAULT;
        }
        line.setColor(0x33FFFFFF);
        line.setStrokeWidth(2 * density);
        line.setStrokeCap(Paint.Cap.ROUND);
        fill.setStrokeWidth(2 * density);
        fill.setStrokeCap(Paint.Cap.ROUND);
        name.setTypeface(medium);
        name.setTextSize(12 * sp);
        name.setTextAlign(Paint.Align.CENTER);
        name.setLetterSpacing(0.06f);
        time.setTypeface(medium);
        time.setTextSize(12 * sp);
        time.setTextAlign(Paint.Align.CENTER);
        cellTime.setTypeface(medium);
        cellTime.setTextSize(17 * sp);
        cellTime.setTextAlign(Paint.Align.CENTER);
        frame.setStrokeWidth(1.5f * density);
    }

    void setCells(boolean on) {
        cells = on;
        requestLayout();
        invalidate();
    }

    /** The stops to draw, the time now, and the panel's colour for the lit part. */
    void set(List<Stop> stops, long nowMs, int accent) {
        this.stops = stops;
        this.nowMs = nowMs;
        this.accent = accent | 0xFF000000;
        invalidate();
    }

    /**
     * Where the fill ends, from 0 (the first stop) to 1 (the last): between the two stops now lies between, in
     * proportion to the time; 0 before the first and 1 after the last.
     */
    static float progress(List<Stop> stops, long nowMs) {
        int n = stops.size();
        if (n < 2 || nowMs <= stops.get(0).atMs) return 0f;
        if (nowMs >= stops.get(n - 1).atMs) return 1f;
        for (int i = 0; i < n - 1; i++) {
            long a = stops.get(i).atMs, b = stops.get(i + 1).atMs;
            if (nowMs >= a && nowMs < b) {
                float within = b > a ? (nowMs - a) / (float) (b - a) : 0f;
                return (i + within) / (n - 1);
            }
        }
        return 0f;
    }

    /** day_line as the add-on writes it: one stop a line, "name TAB time TAB epoch ms TAB now". Bad lines are skipped. */
    static List<Stop> parse(String dayLine) {
        if (dayLine == null || dayLine.isEmpty()) return Collections.emptyList();
        List<Stop> out = new ArrayList<>();
        for (String row : dayLine.split("\n")) {
            String[] f = row.split("\t");
            if (f.length < 3 || f[0].trim().isEmpty()) continue;
            long at;
            try {
                at = Long.parseLong(f[2].trim());
            } catch (NumberFormatException bad) {
                continue;
            }
            out.add(new Stop(f[0].trim(), f[1].trim(), at, f.length > 3 && "now".equals(f[3].trim())));
        }
        // Two to eight stops make a line; anything else is not one.
        return out.size() >= 2 && out.size() <= 8 ? out : Collections.emptyList();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = Math.round((cells ? 430 : 540) * density);
        int h = Math.round((cells ? 66 : 62) * density);
        setMeasuredDimension(resolveSize(w, widthSpec), resolveSize(h, heightSpec));
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = stops.size();
        if (n < 2) return;
        if (cells) {
            drawCells(c, n);
            return;
        }
        // The labels are centred on their dots, so the line starts and ends half a label in.
        float side = 30 * density;
        float left = side, right = getWidth() - side;
        float y = getHeight() / 2f;
        float step = (right - left) / (n - 1);
        c.drawLine(left, y, right, y, line);
        float end = left + (right - left) * progress(stops, nowMs);
        if (end > left) {
            fill.setColor(accent);
            c.drawLine(left, y, end, y, fill);
        }
        Paint.FontMetrics fm = name.getFontMetrics();
        for (int i = 0; i < n; i++) {
            Stop s = stops.get(i);
            float x = left + step * i;
            boolean past = s.atMs <= nowMs && !s.now;
            if (s.now) {
                dot.setColor((accent & 0x00FFFFFF) | 0x40000000);
                c.drawCircle(x, y, 9 * density, dot);
                dot.setColor(accent);
                c.drawCircle(x, y, 5.5f * density, dot);
            } else {
                dot.setColor(past ? accent : 0x66FFFFFF);
                c.drawCircle(x, y, 3.5f * density, dot);
            }
            name.setColor(s.now ? accent : past ? 0x99FFFFFF : 0xDDFFFFFF);
            time.setColor(s.now ? 0xFFFFFFFF : past ? 0x80FFFFFF : 0xB3FFFFFF);
            c.drawText(s.name, x, y - 14 * density - fm.descent, name);
            c.drawText(s.time, x, y + 14 * density - fm.ascent, time);
        }
    }

    /** day_card: the stops side by side, each a name over its time; the current one in a framed, tinted box. */
    private void drawCells(Canvas c, int n) {
        float w = getWidth() / (float) n;
        float h = getHeight();
        Paint.FontMetrics nf = name.getFontMetrics();
        Paint.FontMetrics tf = cellTime.getFontMetrics();
        float nameY = h * 0.36f - (nf.ascent + nf.descent) / 2f;
        float timeY = h * 0.70f - (tf.ascent + tf.descent) / 2f;
        for (int i = 0; i < n; i++) {
            Stop s = stops.get(i);
            float cx = w * i + w / 2f;
            boolean past = s.atMs <= nowMs && !s.now;
            if (s.now) {
                box.set(w * i + 3 * density, 1 * density, w * (i + 1) - 3 * density, h - 1 * density);
                frame.setStyle(Paint.Style.FILL);
                frame.setColor((accent & 0x00FFFFFF) | 0x2E000000);
                c.drawRoundRect(box, 10 * density, 10 * density, frame);
                frame.setStyle(Paint.Style.STROKE);
                frame.setColor(accent);
                c.drawRoundRect(box, 10 * density, 10 * density, frame);
            }
            name.setColor(s.now ? accent : past ? 0x80FFFFFF : 0xCCFFFFFF);
            cellTime.setColor(s.now ? 0xFFFFFFFF : past ? 0x80FFFFFF : 0xE6FFFFFF);
            c.drawText(s.name, cx, nameY, name);
            c.drawText(s.time, cx, timeY, cellTime);
        }
    }
}
