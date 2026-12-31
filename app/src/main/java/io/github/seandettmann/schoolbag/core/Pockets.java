package io.github.seandettmann.schoolbag.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * T207: everything in the pocket, pocket actives included, in the order it is used, and where each goes in the top-right
 * corner. The order is docs/spec-hud-gaps.md item 4: pocket slots 0 to 3, each the pockets[] entry with that slot, else the
 * next pocket active (actives[] slot 2, then 3). A pocket active's entry is its actives[] one with kind "active".
 *
 * <p>With no pocket active or die it is the pills and cards as ever: the first large, the second tilted under it, where they
 * have always been. With one, the first entry is large, tucked further into the corner (Hud.CORNER_RIGHT, CORNER_TOP), and
 * the rest are in a row under it, the next in line leftmost.
 */
final class Pockets {
    private Pockets() {}

    /** actives[] slot 3 is the single-use slot (the Dice Bag's die): never a bar or a charged outline. */
    static final int SINGLE_USE = 3;
    static final float ROW_UNDER = 24, ROW_APART = 14, BAR_GAP = 8;
    static final int ROW_ZOOM = 4, MIN_ZOOM = 6, MAX_ZOOM = 9;
    /** Clear space to the parchment's outline for a pocket active without a size of its own. */
    static final float CLEAR = 10;
    /** The 3DS bar's drawn width in its cells, its soft shadow included: that edge ends at the corner. Its solid ink is 50 tall. */
    static final int BAR_W = 10;

    /** The sizes picked from the mock-ups (these may lap the parchment). */
    private static final Map<Integer, Integer> SIZES = new HashMap<>();
    static {
        for (int id : new int[]{45, 706, 722, 712}) SIZES.put(id, 7);
        for (int id : new int[]{705, 711, 710}) SIZES.put(id, 8);
        for (int id : new int[]{713, 715}) SIZES.put(id, 9);
    }

    static boolean isActive(Json.J it) {
        return it.get("kind").str().equals("active");
    }

    static boolean hasActive(List<Json.J> items) {
        for (Json.J it : items) if (isActive(it)) return true;
        return false;
    }

    /** The pocket in the order it is used; the first is the one in use. */
    static List<Json.J> list(Json.J player) {
        Json.J[] bySlot = new Json.J[4], act = new Json.J[2];
        for (Json.J it : player.get("pockets").items()) {
            int s = it.get("slot").integer();
            if (s >= 0 && s < 4) bySlot[s] = it;
        }
        for (Json.J a : player.get("actives").items()) {
            int s = a.get("slot").integer();
            if ((s == 2 || s == SINGLE_USE) && a.get("id").integer() > 0) act[s - 2] = a;
        }
        List<Json.J> queue = new ArrayList<>(), out = new ArrayList<>();
        for (Json.J a : act) {
            if (a == null) continue;
            Map<String, Object> m = new HashMap<>(a.map());
            m.put("kind", "active");
            queue.add(new Json.J(m));
        }
        int next = 0;
        for (int slot = 0; slot < 4; slot++) {
            if (bySlot[slot] != null) out.add(bySlot[slot]);
            else if (next < queue.size()) out.add(queue.get(next++));
        }
        return out;
    }

    /** Whether a pocket active shows a charge bar: not the Bag of Crafting, Hold or a single-use die. */
    static boolean hasBar(Json.J active) {
        int id = active.get("id").integer();
        return id != 710 && id != 715 && active.get("slot").integer() != SINGLE_USE && active.get("maxCharge").integer() > 0;
    }

    /** One entry's place: its art and pose; its drawn box; its bar's ink left edge and zoom (zoom 0: no bar). */
    static final class Place {
        Json.J item;
        Switch.Art art;   // null: the bundle has no picture, so nothing is drawn
        Switch.Pose pose;
        float left, top, w, h, barX, barZoom;
    }

    /** Where each entry that shows goes, in list order. */
    static List<Place> layout(Painter p, List<Json.J> items) {
        List<Place> out = new ArrayList<>();
        if (items.isEmpty()) return out;
        boolean stack = hasActive(items);
        Json.J first = items.get(0);
        Place big = new Place();
        big.item = first;
        int zoom = isActive(first) ? bigZoom(p, first) : Hud.POCKET_ZOOM;
        big.art = Switch.art(p, first, zoom);
        big.w = big.art == null ? 16 * zoom : big.art.w;
        big.h = big.art == null ? 24 * zoom : big.art.h;
        float right = stack ? Hud.CORNER_RIGHT : Hud.COL_RIGHT, top = stack ? Hud.CORNER_TOP : Hud.POCKET_TOP;
        if (isActive(first) && hasBar(first)) {
            big.barZoom = big.h / Hud.BAR_INK_H;
            big.barX = Math.round(right - BAR_W * big.barZoom);
            right = big.barX - BAR_GAP;
        }
        put(big, right - big.w, top);
        out.add(big);
        if (!stack) {
            // today's two: the second tilted 30 degrees and tucked under the first
            if (items.size() > 1) {
                Place s = new Place();
                s.item = items.get(1);
                s.art = Switch.art(p, s.item, Hud.POCKET2_ZOOM);
                if (s.art != null)
                    s.pose = big.art != null ? Hud.pocketPose(p, s.art, 1, big.art)
                            : new Switch.Pose(Hud.COL_RIGHT - s.art.w / 2f, Hud.POCKET_TOP + big.h, s.art.z, Hud.POCKET2_TILT);
                out.add(s);
            }
            return out;
        }
        float rowH = 0;
        for (int i = 1; i < items.size(); i++) {
            Place r = new Place();
            r.item = items.get(i);
            r.art = Switch.art(p, r.item, ROW_ZOOM);
            r.w = r.art == null ? 16 * ROW_ZOOM : r.art.w;
            r.h = r.art == null ? 24 * ROW_ZOOM : r.art.h;
            if (isActive(r.item) && hasBar(r.item)) r.barZoom = r.h / Hud.BAR_INK_H;
            rowH = Math.max(rowH, r.h);
            out.add(r);
        }
        float rowTop = Hud.CORNER_TOP + solidHeight(p, big) + ROW_UNDER, x = Hud.CORNER_RIGHT;
        for (int i = out.size() - 1; i >= 1; i--) {
            Place r = out.get(i);
            float bar = r.barZoom > 0 ? BAR_GAP + BAR_W * r.barZoom : 0;
            x = Math.round(x - r.w - bar);
            put(r, x, rowTop + (float) Math.floor((rowH - r.h) / 2f));
            if (r.barZoom > 0) r.barX = x + r.w + BAR_GAP;
            x -= ROW_APART;
        }
        return out;
    }

    private static void put(Place pl, float left, float top) {
        pl.left = left;
        pl.top = top;
        if (pl.art != null) pl.pose = new Switch.Pose(left + pl.w / 2f, top + pl.h / 2f, pl.art.z, 0);
    }

    /** How far down the large entry is solid: a pill's soft shadow doesn't count. */
    static float solidHeight(Painter p, Place pl) {
        Switch.Art a = pl.art;
        if (a == null || a.region == null) return pl.h;
        for (int y = a.sh - 1; y >= 0; y--)
            for (int x = 0; x < a.sw; x++)
                if ((p.regionArgb(a.region, a.sx + x, a.sy + y) >>> 24) > 200) return (y + 1) * a.z;
        return pl.h;
    }

    // ---- the large pocket active's size ----

    private static final Map<Painter, Map<String, Integer>> ZOOMS = new WeakHashMap<>();
    private static final Map<Painter, float[]> EDGES = new WeakHashMap<>();
    /** The screen rows the parchment is measured over: past anything a 32 x 32 picture at 9x reaches. */
    private static final int ROWS = 360;

    /** Its picked size, else the largest from 9x to 6x that stays CLEAR of the parchment's outline (6x if none does). */
    static int bigZoom(Painter p, Json.J active) {
        int id = active.get("id").integer();
        Integer picked = SIZES.get(id);
        if (picked != null) return picked;
        boolean bar = hasBar(active);
        Map<String, Integer> cache = ZOOMS.get(p);
        if (cache == null) ZOOMS.put(p, cache = new HashMap<>());
        String key = id + (bar ? "b" : "") + Hud.side;
        Integer hit = cache.get(key);
        if (hit != null) return hit;
        int z = MAX_ZOOM;
        while (z > MIN_ZOOM && !clear(p, id, z, bar)) z--;
        cache.put(key, z);
        return z;
    }

    /** Whether the active, large at zoom z, keeps CLEAR points from every pixel of the parchment and its outline. */
    static boolean clear(Painter p, int id, int z, boolean bar) {
        int[] b = Hud.activeBounds(p, id);
        float right = Hud.CORNER_RIGHT;
        if (bar) right = Math.round(right - BAR_W * b[3] * z / Hud.BAR_INK_H) - BAR_GAP;
        float x = right - b[2] * z;
        boolean[][] drawn = Hud.drawnMask(p, id, b);
        float[] edge = parchmentRight(p);
        float nearer = Hud.side - (Hud.right - Hud.W);   // on a wider page the parchment ends this much nearer to the corner
        for (int j = 0; j < b[3]; j++) {
            int i = 0;
            while (i < b[2] && !drawn[j][i]) i++;
            if (i == b[2]) continue;
            float left = x + i * z, top = Hud.CORNER_TOP + j * z;
            for (int y = Math.max(0, (int) Math.floor(top - CLEAR)); y < Math.min(ROWS, (int) Math.ceil(top + z + CLEAR)); y++)
                if (left - nearer - edge[y] < CLEAR) return false;
        }
        return true;
    }

    /** Per screen row, where the parchment's opaque art (its black outline; not its shadow) ends on the right. */
    static float[] parchmentRight(Painter p) {
        float[] edge = EDGES.get(p);
        if (edge != null) return edge;
        edge = new float[ROWS];
        for (int y = 0; y < ROWS; y++) {
            edge[y] = -10000;
            int a = Math.floorDiv(y - Hud.SHEET_Y, Hud.SHEET_ZOOM);
            if (a < 0) continue;
            int row = ParchmentMask.sourceRow(a);
            for (int c = 256 - Hud.SLIM_COLS - 1; c >= 0; c--)
                if ((p.regionArgb("paper3ds", ParchmentMask.sourceCol(c), row) >>> 24) == 255) {
                    edge[y] = Hud.SHEET_X + (c + 1) * Hud.SHEET_ZOOM;
                    break;
                }
        }
        EDGES.put(p, edge);
        return edge;
    }
}
