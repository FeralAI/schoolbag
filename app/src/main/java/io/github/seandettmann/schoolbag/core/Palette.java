package io.github.seandettmann.schoolbag.core;

import java.util.ArrayList;
import java.util.List;

/**
 * T187: the paint scrap shown in draw mode, its popup for any colour, and the tinted pencil, all drawn in code (our own shapes) in
 * the HUD's points. The choice itself is Ink's.
 *
 * The scrap has six blots in two columns (black, red, blue, green, white, any colour); each cell is one tap target, and no mark
 * says which is chosen (the pencil icon shows the colour). The popup is a square of SV_W x SV_H cells of one hue (saturation left
 * to right, brightness top to bottom), a strip of HUES hues at its right and a bar of the colour.
 */
public final class Palette {
    private Palette() {}

    /** The scrap's box. */
    static final int X0 = 1074, Y0 = 316, X1 = 1234, Y1 = 522;
    /** The popup's box. */
    static final int PX0 = 640, PY0 = 250, PX1 = 1056, PY1 = 590;
    /** The square's cells and the strip's. */
    static final int SV_X = 665, SV_Y = 277, CELL = 20, SV_W = 15, SV_H = 12;
    static final int HUE_X = 988, HUE_Y = 272, HUE_STEP = 21, HUES = 12;
    /** The popup's parts a finger can go down in. */
    static final int SQUARE = 1, HUE = 2, BAR = 3;

    /** The any-colour blot's number; the five before it are COLOURS'. */
    static final int ANY = 5;
    static final int[] COLOURS = {Style.INK_1, Style.BLOT_RED, Style.BLOT_BLUE, Style.BLOT_GREEN, Style.BLOT_WHITE};
    static final int[][] CENTRES = {{1114, 354}, {1192, 354}, {1114, 420}, {1192, 420}, {1114, 486}, {1192, 486}};
    /** Between the two columns, and between the rows. */
    private static final int MID_X = 1153;
    private static final int[] ROWS = {Y0, 387, 453, Y1};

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
    static boolean inPopup(float x, float y) { return x >= PX0 && x < PX1 && y >= PY0 && y < PY1; }

    /** The part of the popup at a point inside it. */
    static int part(float x, float y) {
        if (x >= HUE_X - 8 && y < HUE_Y + HUES * HUE_STEP + 4) return HUE;
        return x >= SV_X - 5 && x < SV_X + SV_W * CELL + 5 && y >= SV_Y - 5 && y < SV_Y + SV_H * CELL + 5 ? SQUARE : BAR;
    }

    static int hueAt(float y) { return clamp((int) Math.floor((y - HUE_Y) / HUE_STEP), HUES); }
    static int cellI(float x) { return clamp((int) Math.floor((x - SV_X) / CELL), SV_W); }
    static int cellJ(float y) { return clamp((int) Math.floor((y - SV_Y) / CELL), SV_H); }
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

    /** The scrap with its blots and tap targets, and the popup if it is open. */
    static void draw(Painter p, Ui ui) {
        Ink ink = ui.ink;
        paper(p, SCRAP);
        for (int k = 0; k < CENTRES.length; k++) {
            blot(p, k, CENTRES[k][0] - BLOT[0].length() * BLOT_ZOOM / 2, CENTRES[k][1] - BLOT.length * BLOT_ZOOM / 2);
            final int which = k;
            float x = k % 2 == 0 ? X0 : MID_X, y = ROWS[k / 2];
            ui.hit(x, y, k % 2 == 0 ? MID_X - X0 : X1 - MID_X, ROWS[k / 2 + 1] - y, () -> ink.pickBlot(which));
        }
        if (ink.popup) popup(p, ink);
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

    private static void popup(Painter p, Ink ink) {
        paper(p, POPUP);
        p.rect(660, 272, 310, 250, Style.BLACK);
        for (int i = 0; i < SV_W; i++)
            for (int j = 0; j < SV_H; j++) p.rect(SV_X + i * CELL, SV_Y + j * CELL, CELL, CELL, cell(ink.hue, i, j));
        for (int h = 0; h < HUES; h++) {
            p.rect(HUE_X, HUE_Y + h * HUE_STEP, 44, HUE_STEP, Style.BLACK);
            p.rect(HUE_X + 4, HUE_Y + h * HUE_STEP, 36, HUE_STEP, hsv(h / (float) HUES, 0.85f, 0.9f));
        }
        outline(p, HUE_X - 1, HUE_Y + ink.hue * HUE_STEP - 1, 47, 24);
        outline(p, SV_X + ink.cellI * CELL - 2, SV_Y + ink.cellJ * CELL - 2, 25, 25);
        p.rect(660, 534, 372, 42, Style.BLACK);
        p.rect(665, 539, 362, 32, ink.custom);
    }

    /** A pale 4 point outline inside the box. */
    private static void outline(Painter p, float x, float y, float w, float h) {
        p.rect(x, y, w, 4, Style.INK_PALE);
        p.rect(x, y + h - 4, w, 4, Style.INK_PALE);
        p.rect(x, y + 4, 4, h - 8, Style.INK_PALE);
        p.rect(x + w - 4, y + 4, 4, h - 8, Style.INK_PALE);
    }

    private static final List<int[]> SCRAP = torn(X0, Y0, X1, Y1), POPUP = torn(PX0, PY0, PX1, PY1);

    private static void paper(Painter p, List<int[]> runs) {
        for (int[] r : runs) p.rect(r[0], r[1], r[2], 1, r[3]);
    }

    /** A torn scrap in a box, a point-high run at a time {x, y, width, colour}: paper with a 5 point black edge inside its outline. */
    private static List<int[]> torn(int x0, int y0, int x1, int y1) {
        double[][] v = {{x0, y0 + 6}, {x0 + 54, y0}, {x1, y0 + 8}, {x1 - 4, (y0 + y1) / 2}, {x1 - 8, y1 - 4}, {(x0 + x1) / 2, y1},
                {x0 + 2, y1 - 8}, {x0 + 6, (y0 + y1) / 2}};
        List<int[]> runs = new ArrayList<>();
        for (int y = y0; y < y1; y++) {
            int start = x0, was = 0;
            for (int x = x0; x <= x1; x++) {
                int c = x == x1 ? 0 : paperAt(v, x + 0.5, y + 0.5);
                if (c == was) continue;
                if (was != 0) runs.add(new int[]{start, y, x - start, was});
                start = x; was = c;
            }
        }
        return runs;
    }

    private static int paperAt(double[][] v, double x, double y) {
        boolean in = false;
        double near = Double.MAX_VALUE;
        for (int i = 0, j = v.length - 1; i < v.length; j = i++) {
            double ax = v[j][0], ay = v[j][1], ux = v[i][0] - ax, uy = v[i][1] - ay;
            if (ay > y != v[i][1] > y && x < ax + (y - ay) * ux / uy) in = !in;
            double t = Math.max(0, Math.min(1, ((x - ax) * ux + (y - ay) * uy) / (ux * ux + uy * uy)));
            near = Math.min(near, Math.hypot(x - ax - t * ux, y - ay - t * uy));
        }
        return !in ? 0 : near < 5 ? Style.BLACK : Style.PAPER;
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
