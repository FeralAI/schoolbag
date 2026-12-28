package io.github.seandettmann.schoolbag.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * T208: a change to damage, tears, speed, range, shot speed or luck takes over the time line under the sheet for a moment:
 * icon and signed change, up in the clock's ink and down in red. At most three at once; any more wait their turn.
 * Jacob's changes only for the twins (Esau's stay on Notes), and no deal or Planetarium chances. Chances.track feeds it.
 */
final class TimeNotice {
    static final long SHOW_MS = 2500, FADE_MS = 500;
    static final int MOST = 3, ZOOM = 4, SMALL_ZOOM = 3;
    static final float MAX_W = 700;                 // wider than this at 4x drops to 3x
    static final float ICON_GAP = 3, GAP = 14;      // times the zoom

    private final Map<String, Double> shown = new LinkedHashMap<>(), waiting = new LinkedHashMap<>(); // key -> change, hundredths
    private long since;

    void clear() { shown.clear(); waiting.clear(); }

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

    /** Once the ones showing have had their time, the next three. */
    private void turn(long now) {
        if (shown.isEmpty() || now - since < SHOW_MS) return;
        shown.clear();
        List<String> next = new ArrayList<>(waiting.keySet());
        for (int i = 0; i < Math.min(MOST, next.size()); i++) shown.put(next.get(i), waiting.remove(next.get(i)));
        since = now;
    }

    private static String icon(String key) {
        for (String[] r : Chances.STATS) if (r[1].equals(key)) return r[0];
        return null;
    }

    private static String text(double change) { return String.format(java.util.Locale.ROOT, "%+.2f", change / 100.0); }

    private static float iconW(Painter p, String key, int z) {
        int[] s = p.size(icon(key));
        return s == null ? 0 : (s[0] + ICON_GAP) * z;
    }

    /** The line's width at a zoom. */
    static float width(Painter p, BitmapFont f, Map<String, Double> line, int z) {
        float w = -GAP * z;
        for (Map.Entry<String, Double> e : line.entrySet()) w += iconW(p, e.getKey(), z) + f.width(text(e.getValue()), z, 0) + GAP * z;
        return w;
    }

    static int zoom(Painter p, BitmapFont f, Map<String, Double> line) {
        return width(p, f, line, ZOOM) > MAX_W ? SMALL_ZOOM : ZOOM;
    }

    /** Draws it where the clock goes, if one is showing (false: the clock's turn). */
    boolean draw(Hud h) {
        long now = h.now();
        turn(now);
        BitmapFont f = h.clockFont();
        if (shown.isEmpty() || f == null) return false;   // an old bundle without the font: the clock stays
        Painter p = h.p();
        float alpha = Math.min(1f, (SHOW_MS - (now - since)) / (float) FADE_MS);
        h.ui().wake(now - since < SHOW_MS - FADE_MS ? since + SHOW_MS - FADE_MS : now + 50);
        int z = zoom(p, f, shown);
        float x = (Hud.SHEET_LEFT + Hud.SHEET_RIGHT) / 2f - width(p, f, shown, z) / 2f;
        for (Map.Entry<String, Double> e : shown.entrySet()) {
            String region = icon(e.getKey()), t = text(e.getValue());
            int[] s = p.size(region);
            // the icon centred on the 4x line's middle, the smaller lettering kept on the same middle
            if (s != null) p.sprite(region, x, Hud.CLOCK_BM_TOP + 26 - s[1] * z / 2f, z, alpha);
            x += iconW(p, e.getKey(), z);
            f.draw(p, t, x, Hud.CLOCK_BM_TOP + (ZOOM - z) * 6, z, 0, alpha, (e.getValue() > 0 ? Style.CLOCK_INK : Style.CLOCK_DOWN) & 0xFFFFFF);
            x += f.width(t, z, 0) + GAP * z;
        }
        return true;
    }
}
