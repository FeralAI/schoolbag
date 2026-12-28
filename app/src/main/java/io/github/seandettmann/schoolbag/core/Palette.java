package io.github.seandettmann.schoolbag.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/**
 * T187: the paint scrap shown in draw mode, its picker for any colour, and the tinted pencil, in the HUD's points. The choice itself
 * is Ink's. The scrap's paper is the art bundle's paint_scrap (T188, cut_paint.py); the blots and picker are our own.
 *
 * The scrap has six blots in two columns (black, red, blue, green, white, any colour); each cell is one tap target, and no mark
 * says which is chosen (the pencil icon shows the colour). The picker (T209) is drawn on the parchment like a filled-in doodle: a
 * square of SV_W x SV_H cells of one hue (saturation left to right, brightness top to bottom), a strip of HUES hues at its right
 * and a bar of the colour, each filled to a hand-wobbled pencil outline. The page's contents fade out under it (Ink.stepPicker).
 */
public final class Palette {
    private Palette() {}

    /** The paper's art is drawn at this zoom. */
    private static final int PAPER_ZOOM = 4;
    /** The scrap's box: its sprite without the shadow (45 x 56 art pixels). */
    static final int X0 = 1052, Y0 = 294, X1 = X0 + 45 * PAPER_ZOOM, Y1 = Y0 + 56 * PAPER_ZOOM;
    /** The picker's three boxes, as x0, y0, x1, y1: the square, the hue strip and the colour bar. */
    private static final int[][] BOXES = {{300, 288, 840, 762}, {888, 288, 960, 762}, {348, 810, 816, 870}};
    /** The fills' cells start this far outside their box and end as far past it; the outline cuts them. */
    private static final int BLEED = 12;
    static final int SV_W = 18, SV_H = 16, HUES = 12;
    /** How far round a box a finger still counts as on it. */
    private static final int REACH = 24;
    /** The picker's parts a finger can go down in. */
    static final int SQUARE = 1, HUE = 2, BAR = 3;
    /** The pencil's block, its overshoot past the first corner, and the markers' inner sizes. */
    private static final int BLOCK = 6, OVER = 30, MARK = 30, STRIP_MARK_W = 84, STRIP_MARK_H = 34;

    /** Each box's two pencil passes, their corners clockwise as x, y (the picked mock-up's own, so nothing moves between frames). */
    private static final float[][][] PASSES = {
            {
                    {300.0f, 287.5f, 377.1f, 288.6f, 454.3f, 292.2f, 531.4f, 287.7f, 608.6f, 288.1f, 685.7f, 288.9f, 762.9f, 284.8f, 839.9f, 288.0f, 838.7f, 367.0f, 837.1f, 446.0f, 844.1f, 525.0f, 842.0f, 604.0f, 844.1f, 683.0f, 840.0f, 758.9f, 762.9f, 760.1f, 685.7f, 766.6f, 608.6f, 757.2f, 531.4f, 757.4f, 454.3f, 760.5f, 377.1f, 760.8f, 296.6f, 762.0f, 295.2f, 683.0f, 300.3f, 604.0f, 295.6f, 525.0f, 296.9f, 446.0f, 297.4f, 367.0f},
                    {300.0f, 289.4f, 377.1f, 283.3f, 454.3f, 285.8f, 531.4f, 285.2f, 608.6f, 290.4f, 685.7f, 289.8f, 762.9f, 291.9f, 844.1f, 288.0f, 840.8f, 367.0f, 844.7f, 446.0f, 842.8f, 525.0f, 839.9f, 604.0f, 844.7f, 683.0f, 840.0f, 765.0f, 762.9f, 760.5f, 685.7f, 761.6f, 608.6f, 764.8f, 531.4f, 761.1f, 454.3f, 758.9f, 377.1f, 766.9f, 303.1f, 762.0f, 302.0f, 683.0f, 298.4f, 604.0f, 296.6f, 525.0f, 304.6f, 446.0f, 298.4f, 367.0f},
            },
            {
                    {888.0f, 284.8f, 924.0f, 289.6f, 961.7f, 288.0f, 963.0f, 367.0f, 960.1f, 446.0f, 960.1f, 525.0f, 960.2f, 604.0f, 960.4f, 683.0f, 960.0f, 764.4f, 924.0f, 764.5f, 889.9f, 762.0f, 886.2f, 683.0f, 889.7f, 604.0f, 890.9f, 525.0f, 891.7f, 446.0f, 892.4f, 367.0f},
                    {888.0f, 283.7f, 924.0f, 287.1f, 963.9f, 288.0f, 957.5f, 367.0f, 959.9f, 446.0f, 964.5f, 525.0f, 964.6f, 604.0f, 957.6f, 683.0f, 960.0f, 765.5f, 924.0f, 759.7f, 889.3f, 762.0f, 888.0f, 683.0f, 891.6f, 604.0f, 889.0f, 525.0f, 888.7f, 446.0f, 887.0f, 367.0f},
            },
            {
                    {348.0f, 808.8f, 426.0f, 814.3f, 504.0f, 813.4f, 582.0f, 807.1f, 660.0f, 813.7f, 738.0f, 811.4f, 820.6f, 810.0f, 811.5f, 840.0f, 816.0f, 872.4f, 738.0f, 871.9f, 660.0f, 870.8f, 582.0f, 869.1f, 504.0f, 873.8f, 426.0f, 868.1f, 351.3f, 870.0f, 348.1f, 840.0f},
                    {348.0f, 814.7f, 426.0f, 810.6f, 504.0f, 809.7f, 582.0f, 810.2f, 660.0f, 812.7f, 738.0f, 814.9f, 816.8f, 810.0f, 818.7f, 840.0f, 816.0f, 871.3f, 738.0f, 874.3f, 660.0f, 868.6f, 582.0f, 865.1f, 504.0f, 872.9f, 426.0f, 867.4f, 345.1f, 870.0f, 352.3f, 840.0f},
            },
    };
    /** Each box's inside (the first pass's polygon) as rects for Painter.clipRects, and both passes' pencil blocks. */
    private static final float[][] INSIDE = new float[3][], PENCIL = new float[3][];
    static {
        for (int k = 0; k < BOXES.length; k++) {
            INSIDE[k] = inside(PASSES[k][0]);
            PENCIL[k] = blocks(PASSES[k]);
        }
    }

    /** The any-colour blot's number; the five before it are COLOURS'. */
    static final int ANY = 5;
    static final int[] COLOURS = {Style.INK_1, Style.BLOT_RED, Style.BLOT_BLUE, Style.BLOT_GREEN, Style.BLOT_WHITE};
    static final int[][] CENTRES = {{1110, 342}, {1182, 342}, {1110, 408}, {1182, 408}, {1110, 474}, {1182, 474}};
    /** Between the two columns, and between the rows. */
    private static final int MID_X = 1146;
    private static final int[] ROWS = {Y0, 375, 441, Y1};

    /** A blot's art pixels, drawn at BLOT_ZOOM. */
    private static final String[] BLOT = {
            "........###.",
            "....########",
            "...#########",
            ".###########",
            "###########.",
            "##########..",
            "###########.",
            ".###########",
            ".###########",
            ".###########",
            "..###..####.",
    };
    private static final int BLOT_ZOOM = 4;

    /**
     * Whether the scrap shows: draw mode, nothing moving, and in a run the game not paused (the Gamekid has the place until it has
     * faded out), out of one the waiting page.
     */
    static boolean shows(Ui ui, boolean live, long now) {
        if (!ui.ink.settled || !ui.ink.drawing() || ui.ink.inRun != live) return false;
        return live ? !ui.gkShown && ui.gkAlpha(now) == 0f : "none".equals(ui.settings);
    }

    static boolean onScrap(float x, float y) { return x >= X0 && x < X1 && y >= Y0 && y < Y1; }

    /** The picker's part at a point (within REACH of its box), or 0 for none. */
    static int part(float x, float y) {
        for (int k = 0; k < BOXES.length; k++) {
            int[] b = BOXES[k];
            if (x >= b[0] - REACH && x < b[2] + REACH && y >= b[1] - REACH && y < b[3] + REACH) return k + 1;
        }
        return 0;
    }

    /** Where cell n of count starts in box k, across (axis 0) or down (axis 1). */
    private static float edge(int k, int axis, int count, float n) {
        return BOXES[k][axis] - BLEED + n * (BOXES[k][axis + 2] - BOXES[k][axis] + 2 * BLEED) / count;
    }

    private static int at(int k, int axis, int count, float v) {
        float from = edge(k, axis, count, 0), step = edge(k, axis, count, 1) - from;
        return clamp((int) Math.floor((v - from) / step), count);
    }

    static int hueAt(float y) { return at(1, 1, HUES, y); }
    static int cellI(float x) { return at(0, 0, SV_W, x); }
    static int cellJ(float y) { return at(0, 1, SV_H, y); }
    private static int clamp(int v, int n) { return Math.max(0, Math.min(n - 1, v)); }

    /** The colour of the square's cell (i, j) at hue h. */
    static int cell(int h, int i, int j) { return hsv(h / (float) HUES, i / (float) (SV_W - 1), 1 - j / (float) (SV_H - 1) * 0.95f); }

    /** Hue, saturation and value (each 0 to 1) as an opaque colour. */
    static int hsv(float h, float s, float v) {
        float k = h * 6;
        int sector = (int) k % 6;
        float f = k - (int) k, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (sector) {
            case 0: r = v; g = t; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = t; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = t; g = p; b = v; break;
            default: r = v; g = p; b = q;
        }
        return Style.BLACK | (int) (r * 255) << 16 | (int) (g * 255) << 8 | (int) (b * 255);
    }

    // ---- drawing ----

    /** The scrap with its blots and tap targets. */
    static void draw(Painter p, Ui ui) {
        Ink ink = ui.ink;
        p.sprite("paint_scrap", X0, Y0, PAPER_ZOOM, 1f);
        for (int k = 0; k < CENTRES.length; k++) {
            blot(p, k, CENTRES[k][0] - BLOT[0].length() * BLOT_ZOOM / 2, CENTRES[k][1] - BLOT.length * BLOT_ZOOM / 2);
            final int which = k;
            float x = k % 2 == 0 ? X0 : MID_X, y = ROWS[k / 2];
            ui.hit(x, y, k % 2 == 0 ? MID_X - X0 : X1 - MID_X, ROWS[k / 2 + 1] - y, () -> ink.pickBlot(which));
        }
    }

    private static void blot(Painter p, int k, int left, int top) {
        int w = BLOT[0].length(), h = BLOT.length;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (BLOT[y].charAt(x) != '#') continue;
                int c;
                if (k < ANY) c = COLOURS[k];
                else {   // six wedges of hues round the middle
                    double turn = Math.atan2(y - h / 2.0, x - w / 2.0) / (2 * Math.PI);
                    c = hsv((int) ((turn - Math.floor(turn)) * 6) / 6f, 0.75f, 0.85f);
                }
                p.rect(left + x * BLOT_ZOOM, top + y * BLOT_ZOOM, BLOT_ZOOM, BLOT_ZOOM, c);
            }
    }

    /** The picker on the parchment, at an opacity. */
    static void picker(Painter p, Ink ink, float alpha) {
        if (alpha < 1f) p.group(alpha);
        for (int k = 0; k < BOXES.length; k++) {
            p.save();
            p.clipRects(INSIDE[k]);
            if (k == 0)
                for (int i = 0; i < SV_W; i++)
                    for (int j = 0; j < SV_H; j++) fill(p, k, SV_W, i, SV_H, j, cell(ink.hue, i, j));
            else if (k == 1)
                for (int h = 0; h < HUES; h++) fill(p, k, 1, 0, HUES, h, hsv(h / (float) HUES, 0.85f, 0.9f));
            else fill(p, k, 1, 0, 1, 0, ink.custom);
            p.restore();
            float[] r = PENCIL[k];
            for (int n = 0; n < r.length; n += 4) p.rect(r[n], r[n + 1], r[n + 2], r[n + 3], Style.PICKER_PENCIL);
        }
        int mx = Math.round(edge(0, 0, SV_W, ink.cellI + 0.5f)), my = Math.round(edge(0, 1, SV_H, ink.cellJ + 0.5f));
        marker(p, mx - MARK / 2, my - MARK / 2, MARK, MARK);
        int hy = Math.round(edge(1, 1, HUES, ink.hue + 0.5f));
        marker(p, (BOXES[1][0] + BOXES[1][2] - STRIP_MARK_W) / 2, hy - STRIP_MARK_H / 2, STRIP_MARK_W, STRIP_MARK_H);
        if (alpha < 1f) p.endGroup();
    }

    /** Cell (i of across, j of down) of box k, on whole points so no seam shows. */
    private static void fill(Painter p, int k, int across, int i, int down, int j, int color) {
        int x = Math.round(edge(k, 0, across, i)), y = Math.round(edge(k, 1, down, j));
        p.rect(x, y, Math.round(edge(k, 0, across, i + 1)) - x, Math.round(edge(k, 1, down, j + 1)) - y, color);
    }

    /** A marker round a w x h hole: 6 points pale, 4 black outside it. */
    private static void marker(Painter p, int x, int y, int w, int h) {
        frame(p, x - 10, y - 10, w + 20, h + 20, 4, Style.BLACK);
        frame(p, x - 6, y - 6, w + 12, h + 12, 6, Style.PICKER_PALE);
    }

    private static void frame(Painter p, int x, int y, int w, int h, int t, int color) {
        p.rect(x, y, w, t, color);
        p.rect(x, y + h - t, w, t, color);
        p.rect(x, y + t, t, h - 2 * t, color);
        p.rect(x + w - t, y + t, t, h - 2 * t, color);
    }

    /** A polygon (x, y pairs, corners snapped to the pencil's blocks) as one rect per run of equal rows. */
    private static float[] inside(float[] poly) {
        int n = poly.length / 2;
        int[] xs = new int[n], ys = new int[n];
        int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            xs[i] = (int) Math.floor(poly[2 * i] / BLOCK) * BLOCK;
            ys[i] = (int) Math.floor(poly[2 * i + 1] / BLOCK) * BLOCK;
            top = Math.min(top, ys[i]);
            bottom = Math.max(bottom, ys[i]);
        }
        List<float[]> out = new ArrayList<>();
        float[] last = null;
        for (int y = top; y < bottom; y++) {
            float left = Float.MAX_VALUE, right = -Float.MAX_VALUE;   // the outline never folds back on a row
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float mid = y + 0.5f;
                if ((ys[i] < mid) == (ys[j] < mid)) continue;
                float x = xs[i] + (xs[j] - xs[i]) * (mid - ys[i]) / (ys[j] - ys[i]);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            int l = Math.round(left), w = Math.round(right) - l;
            if (last != null && last[0] == l && last[2] == w) last[3]++;
            else out.add(last = new float[]{l, y, w, 1});
        }
        return flat(out);
    }

    /** The pencil's blocks along both passes (each closed, then overshooting its first corner), as rects a row's run long. */
    private static float[] blocks(float[][] passes) {
        TreeSet<Integer> cells = new TreeSet<>();   // row * 1000 + column, in blocks
        for (float[] c : passes) {
            int n = c.length / 2;
            float[] pts = Arrays.copyOf(c, c.length + 4);
            pts[2 * n] = c[0];
            pts[2 * n + 1] = c[1];
            pts[2 * n + 2] = c[2];
            pts[2 * n + 3] = c[3] - OVER;
            for (int s = 0; s + 3 < pts.length; s += 2) {
                float ax = pts[s], ay = pts[s + 1], bx = pts[s + 2], by = pts[s + 3];
                int steps = (int) (Math.hypot(bx - ax, by - ay) / 3) + 1;
                for (int i = 0; i <= steps; i++) {
                    int gx = (int) Math.floor((ax + (bx - ax) * i / steps - BLOCK / 2f) / BLOCK);
                    int gy = (int) Math.floor((ay + (by - ay) * i / steps - BLOCK / 2f) / BLOCK);
                    cells.add(gy * 1000 + gx);
                }
            }
        }
        List<float[]> out = new ArrayList<>();
        float[] last = null;
        int before = -2;
        for (int c : cells) {
            if (c == before + 1) last[2] += BLOCK;
            else out.add(last = new float[]{c % 1000 * BLOCK, c / 1000 * BLOCK, BLOCK, BLOCK});
            before = c;
        }
        return flat(out);
    }

    private static float[] flat(List<float[]> rects) {
        float[] out = new float[rects.size() * 4];
        for (int i = 0; i < rects.size(); i++) System.arraycopy(rects.get(i), 0, out, 4 * i, 4);
        return out;
    }

    /** The lit pencil in a colour: its wood and lead take the colour at their own shade, its dark outline stays. */
    static void pencil(Painter p, int color, float left, float top, int zoom) {
        int[] size = p.size("draw_pencil3ds");
        if (size == null) return;
        for (int y = 0; y < size[1]; y++)
            for (int x = 0; x < size[0]; x++) {
                int q = p.regionArgb("draw_pencil3ds", x, y);
                if (q >>> 24 == 0) continue;
                float light = ((q >> 16 & 255) + (q >> 8 & 255) + (q & 255)) / 3f;
                if (light > 70) {
                    float f = Math.min(1.3f, light / 190);
                    q = q & Style.BLACK | Math.min(255, (int) ((color >> 16 & 255) * f)) << 16
                            | Math.min(255, (int) ((color >> 8 & 255) * f)) << 8 | Math.min(255, (int) ((color & 255) * f));
                }
                p.rect(left + x * zoom, top + y * zoom, zoom, zoom, q);
            }
    }
}
