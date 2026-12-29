package io.github.seandettmann.schoolbag.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * T208, T213: a change to damage, tears, speed, range, shot speed or luck takes over the time line under the sheet for a moment:
 * icon, new total and signed change (green up, red down), outlined in black. At most two at once; any more wait their turn.
 * Jacob's changes only for the twins (Esau's stay on Notes), and no deal or Planetarium chances. Chances.track feeds it.
 */
final class TimeNotice {
    static final long SHOW_MS = 4800, FADE_MS = 800;   // the game's: 4 s solid, then the fade
    static final long LIFT_MS = 180, CLOCK_IN_MS = 300;
    static final int MOST = 2;
    static final int ZOOM = Hud.CLOCK_ZOOM;          // never larger than the time line's lettering
    static final float MAX_W = 790;                  // wider than this drops a zoom step
    static final float LIFT = 8;
    static final float ICON_GAP = 3, TOTAL_GAP = 3, GAP = 6;   // times the zoom

    private final Map<String, Double> shown = new LinkedHashMap<>(), waiting = new LinkedHashMap<>(); // key -> change, hundredths
    private long since;
    private long gone;   // when the last one faded out, for the time's return; 0 for none

    void clear() { shown.clear(); waiting.clear(); gone = 0; }

    /** A tracked change: id is Chances' key, so only the six stats' own (not Esau's "key/1", not a chance) get in. */
    void add(String id, double change, long now) {
        int i = 0;
        while (i < Chances.MARKED && !Chances.STATS[i][1].equals(id)) i++;
        if (i == Chances.MARKED) return;
        turn(now);
        if (shown.containsKey(id) || shown.size() < MOST) {
            shown.put(id, change);
            since = now;
        } else waiting.put(id, change);
    }

    /** Once the ones showing have had their time, the next two. */
    private void turn(long now) {
        if (shown.isEmpty() || now - since < SHOW_MS) return;
        shown.clear();
        if (waiting.isEmpty()) {
            gone = since + SHOW_MS;
            return;
        }
        List<String> next = new ArrayList<>(waiting.keySet());
        for (int i = 0; i < Math.min(MOST, next.size()); i++) shown.put(next.get(i), waiting.remove(next.get(i)));
        since = now;
    }

    /** The time's opacity: it fades back in after a notice. */
    float clockAlpha(Hud h) {
        long t = h.now() - gone;
        if (gone == 0 || t >= CLOCK_IN_MS) return 1f;
        h.ui().wake(h.now() + 30);
        return Math.max(0, t) / (float) CLOCK_IN_MS;
    }

    private static String icon(String key) {
        for (String[] r : Chances.STATS) if (r[1].equals(key)) return r[0];
        return null;
    }

    private static String total(double value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }

    private static String change(double change) { return String.format(Locale.ROOT, "%+.2f", change / 100.0); }

    private static float iconW(Painter p, String key, int z) {
        int[] s = p.size(icon(key));
        return s == null ? 0 : (s[0] + ICON_GAP) * z;
    }

    /** The change's zoom beside a total at z. */
    static int changeZoom(int count, int z) { return count == 1 ? z - 1 : Math.max(2, z - 2); }

    private static float entryW(Painter p, BitmapFont f, String key, double value, double change, int z, int dz) {
        return iconW(p, key, z) + f.width(total(value), z, 0) + TOTAL_GAP * z + f.width(change(change), dz, 0);
    }

    /** The line's width at a zoom; totals has the current value of each of its keys. */
    static float width(Painter p, BitmapFont f, Map<String, Double> line, Map<String, Double> totals, int z) {
        float w = -GAP * z;
        int dz = changeZoom(line.size(), z);
        for (Map.Entry<String, Double> e : line.entrySet())
            w += entryW(p, f, e.getKey(), totals.get(e.getKey()), e.getValue(), z, dz) + GAP * z;
        return w;
    }

    static int zoom(Painter p, BitmapFont f, Map<String, Double> line, Map<String, Double> totals) {
        int z = ZOOM;
        while (z > 2 && width(p, f, line, totals, z) > MAX_W) z--;
        return z;
    }

    /** Draws it where the clock goes, if one is showing (false: the clock's turn). */
    boolean draw(Hud h) {
        long now = h.now();
        turn(now);
        BitmapFont f = h.clockFont();
        if (shown.isEmpty() || f == null) return false;   // an old bundle without the font: the clock stays
        Painter p = h.p();
        long age = now - since;
        float alpha = Math.min(1f, (SHOW_MS - age) / (float) FADE_MS);
        h.ui().wake(age < LIFT_MS ? since + LIFT_MS : age < SHOW_MS - FADE_MS ? since + SHOW_MS - FADE_MS : now + 50);
        Map<String, Double> totals = h.ui().lastStats;   // the values now, also for one that waited
        int z = zoom(p, f, shown, totals), dz = changeZoom(shown.size(), z);
        float x = (Hud.SHEET_LEFT + Hud.SHEET_RIGHT) / 2f - width(p, f, shown, totals, z) / 2f;
        float lift = age < LIFT_MS ? LIFT : 0;
        float cy = Hud.CLOCK_BM_TOP + 26 - lift, top = cy - 26f * z / 4f;   // the 4x line's middle, kept at every zoom
        if (alpha < 1f) p.group(alpha);   // as one piece, so the outlines don't show through while fading
        for (Map.Entry<String, Double> e : shown.entrySet()) {
            double value = totals.get(e.getKey());
            Chances.icon(p, icon(e.getKey()), x, cy, z);
            float tx = x + iconW(p, e.getKey(), z);
            outlined(p, f, total(value), tx, top, z, Style.NOTICE_TOTAL);
            outlined(p, f, change(e.getValue()), tx + f.width(total(value), z, 0) + TOTAL_GAP * z, top + (z - dz) * 8, dz,
                    e.getValue() > 0 ? Style.NOTICE_UP : Style.NOTICE_DOWN);
            x += entryW(p, f, e.getKey(), value, e.getValue(), z, dz) + GAP * z;
        }
        if (alpha < 1f) p.endGroup();
        return true;
    }

    /** Lettering with an outline one font pixel wide. */
    private static void outlined(Painter p, BitmapFont f, String t, float x, float y, int z, int color) {
        for (int ox = -1; ox <= 1; ox++)
            for (int oy = -1; oy <= 1; oy++)
                if (ox != 0 || oy != 0) f.draw(p, t, x + ox * z, y + oy * z, z, 0, 1f, Style.NOTICE_EDGE & 0xFFFFFF);
        f.draw(p, t, x, y, z, 0, 1f, color & 0xFFFFFF);
    }
}
