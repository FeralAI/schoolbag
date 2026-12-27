package io.github.seandettmann.schoolbag.core;

/**
 * T187: the paint scrap shown in draw mode, its popup for any colour, and the tinted pencil, in the HUD's points. The choice itself
 * is Ink's. The two papers are the art bundle's paint_scrap and paint_popup (T188, cut_paint.py); the blots and picker are our own.
 *
 * The scrap has six blots in two columns (black, red, blue, green, white, any colour); each cell is one tap target, and no mark
 * says which is chosen (the pencil icon shows the colour). The popup is a square of SV_W x SV_H cells of one hue (saturation left
 * to right, brightness top to bottom), a strip of HUES hues at its right and a bar of the colour. While it is open a veil dims all
 * but it and the scrap.
 */
public final class Palette {
    private Palette() {}

    /** The papers' art is drawn at this zoom. */
    private static final int PAPER_ZOOM = 4;
    /** The scrap's box: its sprite without the shadow (45 x 56 art pixels). */
    static final int X0 = 1052, Y0 = 294, X1 = X0 + 45 * PAPER_ZOOM, Y1 = Y0 + 56 * PAPER_ZOOM;
    /** The popup's box (124 x 100 art pixels). */
    static final int PX0 = 553, PY0 = 232, PX1 = PX0 + 124 * PAPER_ZOOM, PY1 = PY0 + 100 * PAPER_ZOOM;
    /** The square's cells and the strip's. */
    static final int SV_X = 615, SV_Y = 286, CELL = 20, SV_W = 15, SV_H = 12;
    static final int HUE_X = 938, HUE_Y = 281, HUE_STEP = 21, HUES = 12;
    /** The colour bar's black box's top, and how far the veil reaches past the screen. */
    private static final int BAR_Y = 543, VEIL_OVER = 200;
    /** The popup's parts a finger can go down in. */
    static final int SQUARE = 1, HUE = 2, BAR = 3;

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
        // reaching past the screen, so the pixel shift leaves no undimmed edge
        if (ink.popup) p.rect(-VEIL_OVER, -VEIL_OVER, Hud.W + 2 * VEIL_OVER, Hud.H + 2 * VEIL_OVER, Style.VEIL);
        p.sprite("paint_scrap", X0, Y0, PAPER_ZOOM, 1f);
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
        p.sprite("paint_popup", PX0, PY0, PAPER_ZOOM, 1f);
        p.rect(SV_X - 5, SV_Y - 5, SV_W * CELL + 10, SV_H * CELL + 10, Style.BLACK);
        for (int i = 0; i < SV_W; i++)
            for (int j = 0; j < SV_H; j++) p.rect(SV_X + i * CELL, SV_Y + j * CELL, CELL, CELL, cell(ink.hue, i, j));
        for (int h = 0; h < HUES; h++) {
            p.rect(HUE_X, HUE_Y + h * HUE_STEP, 44, HUE_STEP, Style.BLACK);
            p.rect(HUE_X + 4, HUE_Y + h * HUE_STEP, 36, HUE_STEP, hsv(h / (float) HUES, 0.85f, 0.9f));
        }
        outline(p, HUE_X - 1, HUE_Y + ink.hue * HUE_STEP - 1, 47, 24);
        outline(p, SV_X + ink.cellI * CELL - 2, SV_Y + ink.cellJ * CELL - 2, 25, 25);
        p.rect(SV_X - 5, BAR_Y, 372, 42, Style.BLACK);
        p.rect(SV_X, BAR_Y + 5, 362, 32, ink.custom);
    }

    /** A pale 4 point outline inside the box. */
    private static void outline(Painter p, float x, float y, float w, float h) {
        p.rect(x, y, w, 4, Style.INK_PALE);
        p.rect(x, y + h - 4, w, 4, Style.INK_PALE);
        p.rect(x, y + 4, 4, h - 8, Style.INK_PALE);
        p.rect(x + w - 4, y + 4, 4, h - 8, Style.INK_PALE);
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
