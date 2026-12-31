package io.github.seandettmann.schoolbag.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Draw mode's colour, in the HUD's points: Rainbow Baby (T210), who opens and closes the picker, the picker itself and the crayon
 * the draw icon and the presets are. The choice is Ink's.
 *
 * The picker (T209, T210) is drawn on the parchment like a filled-in doodle: a strip of HUES hues across the top, a square of
 * SV_W x SV_H cells of one hue (saturation left to right, brightness top to bottom), an upright bar of the colour at its right, each
 * filled inside a hand-wobbled pencil outline, and five crayons under them. The page's contents fade out under it
 * (Ink.stepPicker).
 */
public final class Palette {
    private Palette() {}

    /** Rainbow Baby (collectible 174) at this zoom, its drawn pixels centred here. */
    private static final int BABY = 174, BABY_ZOOM = 4;
    static final int BABY_CX = 1160, BABY_CY = 450;
    /** His tap box; the passive icons end above it while drawing. */
    static final int BABY_X0 = BABY_CX - 75, BABY_Y0 = 396, BABY_X1 = BABY_CX + 75, BABY_Y1 = 520;
    /** The picker's three boxes, as x0, y0, x1, y1: the square, the hue strip and the colour bar. */
    private static final int[][] BOXES = {{300, 306, 838, 780}, {384, 186, 856, 246}, {868, 306, 940, 780}};
    /** The preset crayons' centres (COLOURS' order), and each one's tap box round it. */
    static final int CRAYON_X = 340, CRAYON_STEP = 140, CRAYON_Y = 858, CRAYON_HALF = 48;
    private static final int CRAYON_ZOOM = 5;
    /** The fills' end cells reach this far outside their box; the outline cuts them. */
    private static final int BLEED = 12;
    static final int SV_W = 18, SV_H = 16, HUES = 12;
    /** How far round a box a finger still counts as on it. */
    private static final int REACH = 24;
    /** The picker's parts a finger can go down in. */
    static final int SQUARE = 1, HUE = 2, BAR = 3, CRAYONS = 4;
    /** The pencil's block and the markers' inner sizes. */
    private static final int BLOCK = 6, MARK = 30, STRIP_MARK_W = 34, STRIP_MARK_H = 72;

    /** Each box's two pencil passes, their corners clockwise as x, y (the picked mock-up's own, so nothing moves between frames). */
    private static final float[][][] PASSES = {
            {
                    {300.0f, 305.6f, 376.9f, 306.5f, 453.7f, 309.4f, 530.6f, 305.7f, 607.4f, 306.1f, 684.3f, 306.7f, 761.1f, 303.5f, 837.9f, 306.0f, 837.0f, 385.0f, 835.7f, 464.0f, 841.2f, 543.0f, 839.6f, 622.0f, 841.3f, 701.0f, 838.0f, 777.5f, 761.1f, 778.5f, 684.3f, 783.7f, 607.4f, 776.1f, 530.6f, 776.3f, 453.7f, 778.8f, 376.9f, 779.1f, 297.3f, 780.0f, 296.1f, 701.0f, 300.2f, 622.0f, 296.5f, 543.0f, 297.5f, 464.0f, 297.9f, 385.0f},
                    {300.0f, 307.1f, 376.9f, 302.2f, 453.7f, 304.2f, 530.6f, 303.8f, 607.4f, 307.9f, 684.3f, 307.4f, 761.1f, 309.1f, 841.3f, 306.0f, 838.6f, 385.0f, 841.8f, 464.0f, 840.3f, 543.0f, 838.0f, 622.0f, 841.8f, 701.0f, 838.0f, 782.4f, 761.1f, 778.8f, 684.3f, 779.6f, 607.4f, 782.2f, 530.6f, 779.3f, 453.7f, 777.5f, 376.9f, 783.9f, 302.4f, 780.0f, 301.6f, 701.0f, 298.7f, 622.0f, 297.2f, 543.0f, 303.7f, 464.0f, 298.7f, 385.0f},
            },
            {
                    {384.0f, 183.5f, 462.7f, 187.3f, 541.3f, 184.7f, 620.0f, 183.6f, 698.7f, 185.9f, 777.3f, 186.0f, 856.2f, 186.0f, 856.3f, 216.0f, 856.0f, 247.9f, 777.3f, 248.0f, 698.7f, 244.5f, 620.0f, 247.4f, 541.3f, 244.6f, 462.7f, 243.7f, 386.9f, 246.0f, 387.6f, 216.0f},
                    {384.0f, 182.5f, 462.7f, 185.3f, 541.3f, 182.9f, 620.0f, 188.0f, 698.7f, 186.1f, 777.3f, 182.4f, 859.6f, 186.0f, 854.1f, 216.0f, 856.0f, 248.8f, 777.3f, 244.1f, 698.7f, 245.0f, 620.0f, 246.0f, 541.3f, 243.2f, 462.7f, 245.2f, 384.6f, 246.0f, 383.2f, 216.0f},
            },
            {
                    {868.0f, 305.0f, 904.0f, 309.4f, 937.3f, 306.0f, 942.3f, 385.0f, 937.0f, 464.0f, 938.9f, 543.0f, 943.7f, 622.0f, 936.4f, 701.0f, 940.0f, 782.0f, 904.0f, 781.6f, 867.4f, 780.0f, 868.7f, 701.0f, 865.0f, 622.0f, 869.5f, 543.0f, 870.7f, 464.0f, 868.1f, 385.0f},
                    {868.0f, 309.7f, 904.0f, 306.5f, 940.2f, 306.0f, 939.8f, 385.0f, 937.9f, 464.0f, 936.1f, 543.0f, 940.6f, 622.0f, 942.2f, 701.0f, 940.0f, 781.0f, 904.0f, 783.5f, 869.1f, 780.0f, 871.9f, 701.0f, 865.7f, 622.0f, 870.1f, 543.0f, 865.7f, 464.0f, 871.4f, 385.0f},
            },
    };
    /** Each box's inside (within the first pass's blocks) as rects for Painter.clipRects, and both passes' pencil blocks. */
    private static final float[][] INSIDE = new float[3][], PENCIL = new float[3][];
    static {
        for (int k = 0; k < BOXES.length; k++) {
            INSIDE[k] = inside(cells(PASSES[k][0]));
            TreeSet<Integer> both = cells(PASSES[k][0]);
            both.addAll(cells(PASSES[k][1]));
            PENCIL[k] = runs(both);
        }
    }

    static final int[] COLOURS = {Style.INK_1, Style.BLOT_RED, Style.BLOT_BLUE, Style.BLOT_GREEN, Style.BLOT_WHITE};

    /** Whether Rainbow Baby shows: draw mode, nothing moving, in a run (paused too: he has the Gamekid's place) or on the waiting page. */
    static boolean shows(Ui ui, boolean live) {
        if (!ui.ink.settled || !ui.ink.drawing() || ui.ink.inRun != live) return false;
        return live || "none".equals(ui.settings);
    }

    /** Whether a touch is on Rainbow Baby, who keeps his distance from the page's right edge. */
    static boolean onBaby(float touchX, float y) {
        float x = touchX - (Hud.right - Hud.W);
        return x >= BABY_X0 && x < BABY_X1 && y >= BABY_Y0 && y < BABY_Y1;
    }

    /** The picker's part at a point (the nearest box within REACH, or a crayon), or 0 for none. */
    static int part(float x, float y) {
        if (crayonAt(x, y) >= 0) return CRAYONS;
        int best = 0;
        float near = REACH;
        for (int k = 0; k < BOXES.length; k++) {
            int[] b = BOXES[k];
            float far = Math.max(Math.max(b[0] - x, x - b[2]), Math.max(b[1] - y, y - b[3]));   // outside the box by this much
            if (far < near || best == 0 && far == near) { near = far; best = k + 1; }
        }
        return best;
    }

    /** The preset crayon at a point (COLOURS' index), or -1. Their boxes meet side by side. */
    static int crayonAt(float x, float y) {
        int left = CRAYON_X - CRAYON_STEP / 2;
        if (y < CRAYON_Y - CRAYON_HALF || y >= CRAYON_Y + CRAYON_HALF || x < left || x >= left + COLOURS.length * CRAYON_STEP) return -1;
        return (int) ((x - left) / CRAYON_STEP);
    }

    /** Where cell n of count starts in box k, across (axis 0) or down (axis 1). */
    private static float edge(int k, int axis, int count, float n) {
        return BOXES[k][axis] + n * (BOXES[k][axis + 2] - BOXES[k][axis]) / count;
    }

    private static int at(int k, int axis, int count, float v) {
        float from = edge(k, axis, count, 0), step = edge(k, axis, count, 1) - from;
        return clamp((int) Math.floor((v - from) / step), count);
    }

    static int hueAt(float x) { return at(1, 0, HUES, x); }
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

    /** Rainbow Baby and his tap box. */
    static void draw(Painter p, Ui ui) {
        int[] b = p.pictureBounds("items", BABY);
        if (b == null) b = new int[]{0, 0, 32, 32};
        p.picture("items", BABY, BABY_CX - b[2] * BABY_ZOOM / 2f, BABY_CY - b[3] * BABY_ZOOM / 2f, BABY_ZOOM, 1f, true);
        ui.hit(BABY_X0, BABY_Y0, BABY_X1 - BABY_X0, BABY_Y1 - BABY_Y0, ui.ink::tapBaby);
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
                for (int h = 0; h < HUES; h++) fill(p, k, HUES, h, 1, 0, hsv(h / (float) HUES, 0.85f, 0.9f));
            else fill(p, k, 1, 0, 1, 0, ink.color);
            p.restore();
            float[] r = PENCIL[k];
            for (int n = 0; n < r.length; n += 4) p.rect(r[n], r[n + 1], r[n + 2], r[n + 3], Style.PICKER_PENCIL);
        }
        int mx = Math.round(edge(0, 0, SV_W, ink.cellI + 0.5f)), my = Math.round(edge(0, 1, SV_H, ink.cellJ + 0.5f));
        marker(p, mx - MARK / 2, my - MARK / 2, MARK, MARK);
        int hx = Math.round(edge(1, 0, HUES, ink.hue + 0.5f));
        marker(p, hx - STRIP_MARK_W / 2, (BOXES[1][1] + BOXES[1][3] - STRIP_MARK_H) / 2, STRIP_MARK_W, STRIP_MARK_H);
        for (int k = 0; k < COLOURS.length; k++) preset(p, COLOURS[k], CRAYON_X + k * CRAYON_STEP, CRAYON_Y);
        if (alpha < 1f) p.endGroup();
    }

    /** Cell (i of across, j of down) of box k, on whole points so no seam shows. */
    private static void fill(Painter p, int k, int across, int i, int down, int j, int color) {
        int x = Math.round(edge(k, 0, across, i)) - (i == 0 ? BLEED : 0), y = Math.round(edge(k, 1, down, j)) - (j == 0 ? BLEED : 0);
        int x1 = Math.round(edge(k, 0, across, i + 1)) + (i == across - 1 ? BLEED : 0), y1 = Math.round(edge(k, 1, down, j + 1)) + (j == down - 1 ? BLEED : 0);
        p.rect(x, y, x1 - x, y1 - y, color);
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

    /** The pencil blocks along a closed pass, as row * 1000 + column, in blocks. */
    private static TreeSet<Integer> cells(float[] c) {
        TreeSet<Integer> cells = new TreeSet<>();
        for (int s = 0; s < c.length; s += 2) {
            float ax = c[s], ay = c[s + 1], bx = c[(s + 2) % c.length], by = c[(s + 3) % c.length];
            int steps = (int) (Math.hypot(bx - ax, by - ay) / 3) + 1;
            for (int i = 0; i <= steps; i++) {
                int gx = (int) Math.floor((ax + (bx - ax) * i / steps - BLOCK / 2f) / BLOCK);
                int gy = (int) Math.floor((ay + (by - ay) * i / steps - BLOCK / 2f) / BLOCK);
                cells.add(gy * 1000 + gx);
            }
        }
        return cells;
    }

    /**
     * The blocks a closed line holds, itself included, as rects: all that a flood from outside does not reach, so a fill clipped to
     * them never shows past the line.
     */
    private static float[] inside(TreeSet<Integer> line) {
        int x0 = 999, x1 = 0, y0 = line.first() / 1000 - 1, y1 = line.last() / 1000 + 1;
        for (int c : line) { x0 = Math.min(x0, c % 1000 - 1); x1 = Math.max(x1, c % 1000 + 1); }
        Set<Integer> out = new HashSet<>();
        Deque<Integer> todo = new ArrayDeque<>();
        todo.add(y0 * 1000 + x0);
        while (!todo.isEmpty()) {
            int c = todo.pop(), x = c % 1000, y = c / 1000;
            if (x < x0 || x > x1 || y < y0 || y > y1 || line.contains(c) || !out.add(c)) continue;
            todo.add(c - 1); todo.add(c + 1); todo.add(c - 1000); todo.add(c + 1000);
        }
        TreeSet<Integer> in = new TreeSet<>();
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (!out.contains(y * 1000 + x)) in.add(y * 1000 + x);
        return runs(in);
    }

    /** Blocks as rects a row's run long. */
    private static float[] runs(TreeSet<Integer> cells) {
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

    // ---- the crayon (T210): the pencil art's body with a rounded tip, drawn in code ----

    /** The grid's side and the art cell's place in it: the tip and its outline reach past the 16 x 16 cell. */
    private static final int GRID = 22, OFF = 3;
    /** The tip starts this far up the diagonal (x - y in art pixels). */
    private static final int TIP = 6;

    /**
     * The crayon's pixels (0 see-through), or null without the art: lit, the lit pencil's body and a tip in `color`; dim, the dark
     * pencil's body and a tip in its dark tones.
     */
    private static int[][] crayon(Painter p, int color, boolean lit) {
        String region = lit ? "draw_pencil3ds" : "draw_pencil3ds_dark";
        if (p.size(region) == null) return null;
        int[][] g = new int[GRID][GRID];
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int q = p.regionArgb(region, x, y);
                if (x - y < TIP && q >>> 24 != 0) g[y + OFF][x + OFF] = q;
            }
        boolean[][] tip = new boolean[GRID][GRID];
        for (int gy = 0; gy < GRID; gy++)
            for (int gx = 0; gx < GRID; gx++) {
                int a = gx - gy, w = gx - OFF + gy - OFF - 15;
                double u = (a - TIP) / 6.5, v = w / 4.6;
                if (a < TIP || u * u + v * v > 1) continue;
                tip[gy][gx] = true;
                g[gy][gx] = !lit ? (w > 1 ? Style.CRAYON_DIM_SHADE : Style.CRAYON_DIM) : w > 1 ? shade(color) : color;
            }
        for (int gy = 0; gy < GRID; gy++)
            for (int gx = 0; gx < GRID; gx++) {
                if (!tip[gy][gx]) continue;
                for (int y = Math.max(0, gy - 1); y <= Math.min(GRID - 1, gy + 1); y++)
                    for (int x = Math.max(0, gx - 1); x <= Math.min(GRID - 1, gx + 1); x++)
                        if (g[y][x] == 0) g[y][x] = lit ? Style.CRAYON_EDGE : Style.CRAYON_DIM_EDGE;
            }
        return g;
    }

    private static int shade(int c) {
        return Style.BLACK | (int) ((c >> 16 & 255) * 0.72f) << 16 | (int) ((c >> 8 & 255) * 0.72f) << 8 | (int) ((c & 255) * 0.72f);
    }

    private static void paint(Painter p, int[][] g, float left, float top, int zoom) {
        for (int y = 0; y < GRID; y++)
            for (int x = 0; x < GRID; x++)
                if (g[y][x] != 0) p.rect(left + (x - OFF) * zoom, top + (y - OFF) * zoom, zoom, zoom, g[y][x]);
    }

    /** The draw icon: the crayon with the art's 16 x 16 cell at left, top. False without that art. */
    static boolean icon(Painter p, int color, boolean lit, float left, float top, int zoom) {
        int[][] g = crayon(p, color, lit);
        if (g != null) paint(p, g, left, top, zoom);
        return g != null;
    }

    /** A preset: the lit crayon with its drawn pixels centred on cx, cy. */
    private static void preset(Painter p, int color, int cx, int cy) {
        int[][] g = crayon(p, color, true);
        if (g == null) return;
        int x0 = GRID, x1 = 0, y0 = GRID, y1 = 0;
        for (int y = 0; y < GRID; y++)
            for (int x = 0; x < GRID; x++)
                if (g[y][x] != 0) { x0 = Math.min(x0, x); x1 = Math.max(x1, x + 1); y0 = Math.min(y0, y); y1 = Math.max(y1, y + 1); }
        paint(p, g, cx - (x1 - x0) * CRAYON_ZOOM / 2 - (x0 - OFF) * CRAYON_ZOOM, cy - (y1 - y0) * CRAYON_ZOOM / 2 - (y0 - OFF) * CRAYON_ZOOM, CRAYON_ZOOM);
    }
}
