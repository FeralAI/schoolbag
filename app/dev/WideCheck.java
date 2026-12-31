package io.github.seandettmann.schoolbag.core;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;

/**
 * Checks the page on screens wider than the Thor's (Hud.fit), off the device: it is as wide as the screen and drawn to
 * its edges, the parchment grows both ways, what is beside it keeps its distance from the screen's edges, and every tap
 * area is on the page.
 *
 *   java -cp <classes> io.github.seandettmann.schoolbag.core.WideCheck <art bundle> <state.json>
 */
public final class WideCheck {
    static final int[][] SCREENS = {{1240, 1080, 1240}, {1280, 960, 1440}, {1920, 1080, 1920}, {1080, 1080, 1240}, {3440, 1440, 1960}};   // and the page's width there
    static int bad;

    static void ok(boolean good, String what) {
        if (!good) bad++;
        System.out.println((good ? "ok   " : "FAIL ") + what);
    }

    static BufferedImage img;

    /** A painter on an empty page of the fitted size. */
    static Painter page(File art) throws Exception {
        img = new BufferedImage(Hud.right - Hud.left, Hud.H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.translate(-Hud.left, 0);
        return (Painter) Class.forName("DesktopPainter").getConstructor(File.class, Graphics2D.class).newInstance(art, g);
    }

    /** Drawn pixels from column x0 to x1. */
    static int drawn(int x0, int x1) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) for (int x = x0; x < x1; x++) if (img.getRGB(x, y) >>> 24 != 0) n++;
        return n;
    }

    static boolean has(Ui ui, float x, float y, float w, float h) {
        for (Ui.Hit t : ui.hits) if (t.x == x && t.y == y && t.w == w && t.h == h) return true;
        return false;
    }

    public static void main(String[] a) throws Exception {
        File art = new File(a[0]);
        Json.J run = Json.parse(new String(Files.readAllBytes(new File(a[1]).toPath()), "UTF-8"));
        int beside = 160, left0 = 0, right0 = 0;   // the columns beside the parchment, and the debris in them on the Thor
        for (int[] s : SCREENS) {
            Hud.fit(s[0], s[1]);
            String at = s[0] + "x" + s[1] + ": ";
            int width = Hud.right - Hud.left;
            ok(width == s[2] && Hud.side * 2 == width - Hud.W, at + "the page is " + width + " wide");

            Painter p = page(art);
            float[] in = ParchmentMask.interior(p);
            float l = 9999, r = -9999;
            for (int i = 0; i < in.length; i += 4) { l = Math.min(l, in[i]); r = Math.max(r, in[i] + in[i + 2]); }
            ok(l > Hud.SHEET_LEFT - Hud.side && l < Hud.SHEET_LEFT - Hud.side + 40 && r < Hud.SHEET_RIGHT + Hud.side && r > Hud.SHEET_RIGHT + Hud.side - 100, at + "the parchment is " + l + " to " + r);

            Backdrops.stamp(p, "basement", 7, Decals.SPARSE, Hud.left, 0, width, Hud.H);
            int dl = drawn(0, beside), dr = drawn(width - beside, width);
            if (s == SCREENS[0]) { left0 = dl; right0 = dr; }
            ok(dl + dr > 0 && dl == left0 && dr == right0, at + "the floor's debris beside the parchment is the Thor's: " + dl + ", " + dr);

            for (String tab : new String[]{"map", "items", "notes", null}) {   // null: no run, the waiting page
                Ui ui = new Ui();
                if (tab != null) ui.tab = tab;
                p = page(art);
                for (int t = 0; t <= 8; t++) Hud.draw(p, tab == null ? null : run, ui, new Words(new HashMap<>(), Json.parse("{}")), 1_000 + t * 1_000, true);
                String on = at + (tab == null ? "waiting page" : tab) + ": ";
                ok(drawn(0, 1) == Hud.H && drawn(width - 1, width) == Hud.H, on + "drawn to both edges");
                boolean inside = !ui.hits.isEmpty();
                for (Ui.Hit t : ui.hits) inside &= t.x >= Hud.left && t.x + t.w <= Hud.right && t.y >= 0 && t.y + t.h <= Hud.H;
                ok(inside, on + ui.hits.size() + " tap areas, all on the page");
                float dx = Hud.right - Hud.W;
                boolean column = true;
                for (int i = 0; i < 3; i++) column &= has(ui, Hud.COL_CX - 75 + dx, Hud.TAB_Y0 + i * Hud.TAB_STEP - Hud.TAB_STEP / 2f, 150, Hud.TAB_STEP);
                ok(column && Ink.onControls(Hud.COL_CX + dx, Hud.TAB_Y0) && !Ink.onControls(Hud.COL_CX + dx - 100, Hud.TAB_Y0), on + "the icons keep their distance from the right edge");
                if (tab != null) ok(ui.timeArea[0] == Hud.SHEET_LEFT - Hud.side && ui.timeArea[0] + ui.timeArea[2] == Hud.SHEET_RIGHT + Hud.side, on + "the time line is as wide as the sheet");
            }
        }
        System.out.println(bad == 0 ? "all ok" : bad + " bad");
        if (bad > 0) System.exit(1);
    }
}
