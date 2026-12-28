package io.github.seandettmann.schoolbag.core;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * T207: the pocket, pocket actives included (core/Pockets). It lists the order for each mix, then checks the large active's
 * size and its corner, its bar, the large pill or card's corner, the row under it, the passive icons' top and the actives whose
 * picture changes.
 *
 *   java -cp <classes> io.github.seandettmann.schoolbag.core.PocketsCheck <art bundle>
 */
public final class PocketsCheck {
    static int bad = 0;
    static Painter p;

    static void ok(boolean c, String what) {
        if (!c) { bad++; System.out.println("FAIL " + what); }
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) <= 0.51f; }

    // ---- states ----

    static String card(int slot, int id) { return "{\"slot\":" + slot + ",\"kind\":\"card\",\"id\":" + id + "}"; }
    static String pill(int slot, int color) { return "{\"slot\":" + slot + ",\"kind\":\"pill\",\"color\":" + color + "}"; }
    static String active(int slot, int id, int max) { return "{\"slot\":" + slot + ",\"id\":" + id + ",\"charge\":1,\"maxCharge\":" + max + "}"; }

    static Json.J player(String pockets, String actives) {
        return Json.parse("{\"pockets\":[" + pockets + "],\"actives\":[" + actives + "]}");
    }

    static List<Pockets.Place> layout(String pockets, String actives) {
        return Pockets.layout(p, Pockets.list(player(pockets, actives)));
    }

    /** "active 45, pill 3, card 1" */
    static String order(Json.J player) {
        StringBuilder s = new StringBuilder();
        for (Json.J it : Pockets.list(player)) {
            String kind = it.get("kind").str();
            if (s.length() > 0) s.append(", ");
            s.append(kind).append(' ').append(it.get(kind.equals("pill") ? "color" : "id").integer());
        }
        return s.toString();
    }

    static void orders() {
        String yum = active(2, 45, 4), die = active(3, 105, 0), held = active(0, 36, 6) + "," + active(1, 34, 6);
        String[][] cases = {
            {"active alone", "", yum, "active 45"},
            {"active + 1 pill, the active first", pill(1, 3), yum, "active 45, pill 3"},
            {"active + 1 pill, the pill first (after Drop)", pill(0, 3), yum, "pill 3, active 45"},
            {"active + 2, the active first", pill(1, 3) + "," + card(2, 1), yum, "active 45, pill 3, card 1"},
            {"active + 2, the active second", pill(0, 3) + "," + card(2, 1), yum, "pill 3, active 45, card 1"},
            {"active + 2, the active last", pill(0, 3) + "," + card(1, 1), yum, "pill 3, card 1, active 45"},
            {"the list sent out of order", card(1, 1) + "," + pill(0, 3), yum, "pill 3, card 1, active 45"},
            {"die beside an active", "", yum + "," + die, "active 45, active 105"},
            {"die beside an active, a pill between", pill(1, 3), die + "," + yum, "active 45, pill 3, active 105"},
            {"die beside an active, a pill first", pill(0, 3), yum + "," + die, "pill 3, active 45, active 105"},
            {"die alone, a pill first", pill(0, 3), die, "pill 3, active 105"},
            {"no active: two cards", card(0, 1) + "," + card(1, 2), "", "card 1, card 2"},
            {"no active: one pill", pill(0, 3), "", "pill 3"},
            {"nothing", "", "", ""}
        };
        for (String[] c : cases) {
            String got = order(player(c[1], held + (c[2].isEmpty() ? "" : "," + c[2])));
            System.out.println("order, " + c[0] + ": " + (got.isEmpty() ? "(empty)" : got));
            ok(got.equals(c[3]), c[0] + ": " + got + " (want " + c[3] + ")");
        }
    }

    /** The large active's size, bar and corner for one item. */
    static void corner(int id, int max, int wantZoom, String name) {
        Pockets.Place pl = layout("", active(2, id, max)).get(0);
        int zoom = Math.round(pl.art.z);
        boolean bar = id != 710 && id != 715 && max > 0;
        int[] b = Hud.activeBounds(p, id);
        ok(zoom == wantZoom, name + ": " + zoom + "x, want " + wantZoom + "x");
        ok(near(pl.top, 18) && near(pl.h, b[3] * zoom), name + ": top " + pl.top + ", height " + pl.h);
        if (bar) {
            ok(near(pl.barX + Pockets.BAR_W * pl.barZoom, 1228), name + ": the bar's right edge at " + (pl.barX + Pockets.BAR_W * pl.barZoom));
            ok(near(Hud.BAR_INK_H * pl.barZoom, pl.h), name + ": the bar " + Hud.BAR_INK_H * pl.barZoom + " tall beside an item " + pl.h);
            ok(near(pl.barX - (pl.left + pl.w), 8), name + ": " + (pl.barX - (pl.left + pl.w)) + " px to the bar");
        } else {
            ok(pl.barZoom == 0 && near(pl.left + pl.w, 1228), name + ": no bar, the item's right edge at " + (pl.left + pl.w));
        }
        System.out.println("size, " + name + ": " + zoom + "x, " + pl.w + " x " + pl.h + " at " + pl.left + "," + pl.top
                + (bar ? ", bar at " + pl.barX : ", no bar") + (Pockets.clear(p, id, zoom, bar) ? "" : " (laps the parchment's 10 px)"));
    }

    public static void main(String[] args) throws Exception {
        File art = new File(args[0]);
        // DesktopPainter is outside the package (the default one), so it is made by name
        p = (Painter) Class.forName("DesktopPainter").getConstructor(File.class, java.awt.Graphics2D.class)
                .newInstance(art, new BufferedImage(Hud.W, Hud.H, BufferedImage.TYPE_INT_ARGB).createGraphics());

        orders();

        // the picked sizes
        int[][] picked = {{45, 4, 7}, {706, 6, 7}, {722, 4, 7}, {712, 6, 7}, {705, 6, 8}, {711, 1, 8}, {710, 0, 8}, {713, 3, 9}, {715, 0, 9}};
        String[] names = {"Yum Heart", "Abyss", "Anima Sola", "Lemegeton", "Dark Arts", "Flip", "Bag of Crafting", "Sumptorium", "Hold"};
        for (int i = 0; i < picked.length; i++) corner(picked[i][0], picked[i][1], picked[i][2], names[i]);
        ok(layout("", active(2, 710, 4)).get(0).barZoom == 0 && layout("", active(2, 715, 4)).get(0).barZoom == 0, "710 and 715 never have a bar");
        ok(layout("", active(3, 105, 6)).get(0).barZoom == 0, "the die (slot 3) has no bar");
        ok(layout("", active(2, 105, 0)).get(0).barZoom == 0, "an active without charges has no bar");

        // the parchment's edge was measured, and every other picture gets the largest of 9x to 6x that stays clear of it
        float[] edge = Pockets.parchmentRight(p);
        ok(edge[200] > 1000 && edge[200] < 1084 && edge[20] < 0, "the parchment ends at x " + edge[200] + " at y 200, and isn't there at y 20");
        int[] at = new int[10];
        int items = 0, lapping = 0;
        for (int id = 1; id < 1000; id++) {
            if (p.pictureBounds("items", id) == null || id == 45 || id == 705 || id == 706 || (id >= 710 && id <= 713) || id == 715 || id == 722) continue;
            for (boolean bar : new boolean[]{true, false}) {
                Json.J a = Json.parse(active(2, id, bar ? 4 : 0));
                int z = Pockets.bigZoom(p, a);
                items++;
                at[z]++;
                boolean clear = Pockets.clear(p, id, z, bar);
                ok(z >= 6 && z <= 9 && (clear || z == 6), "item " + id + ": " + z + "x laps the parchment");
                ok(z == 9 || !Pockets.clear(p, id, z + 1, bar), "item " + id + ": " + (z + 1) + "x would be clear too");
                if (!clear) lapping++;
            }
        }
        ok(items > 1400, "item pictures found: " + items / 2);
        System.out.println("unlisted (" + items + " with and without a bar): 9x " + at[9] + ", 8x " + at[8] + ", 7x " + at[7] + ", 6x " + at[6] + " of which not clear " + lapping);

        // a large pill, card, rune, soul stone or Cracked Key: in the corner only with a pocket active or a die, else where it was
        String[][] big = {{"card", card(0, 4)}, {"pill", pill(0, 3)}, {"rune", card(0, 32)}, {"soul stone", card(0, 81)}, {"Cracked Key", card(0, 78)}};
        for (String[] c : big)
            for (String act : new String[]{"", active(2, 45, 4), active(3, 105, 0)}) {
                Pockets.Place pl = layout(c[1], act).get(0);
                String what = c[0] + (act.isEmpty() ? " without a pocket active" : act.contains("\"slot\":3") ? " with a die" : " with an active");
                float right = act.isEmpty() ? 1218 : 1228, top = act.isEmpty() ? 22 : 18;
                ok(Math.round(pl.art.z) >= Hud.POCKET_ZOOM, what + ": at today's size (" + pl.art.z + "x)");
                ok(near(pl.pose.cx + pl.art.w / 2f, right) && near(pl.pose.cy - pl.art.h / 2f, top),
                        what + ": right " + (pl.pose.cx + pl.art.w / 2f) + ", top " + (pl.pose.cy - pl.art.h / 2f));
            }
        ok(Pockets.solidHeight(p, layout(pill(0, 3), "").get(0)) < layout(pill(0, 3), "").get(0).h, "a pill's soft shadow doesn't count in its height");

        // without an active or die: today's arrangement, place for place, and today's passive icon tops
        List<Pockets.Place> two = layout(card(0, 1) + "," + card(1, 2), "");
        Switch.Art pa = Switch.art(p, two.get(0).item, Hud.POCKET_ZOOM), sa = Switch.art(p, two.get(1).item, Hud.POCKET2_ZOOM);
        Switch.Pose tuck = Hud.pocketPose(p, sa, 1, pa);
        ok(two.size() == 2 && two.get(1).pose.tilt == Hud.POCKET2_TILT && two.get(1).pose.cx == tuck.cx && two.get(1).pose.cy == tuck.cy,
                "two cards: the second tilted and tucked as before");
        float twoTop = Hud.passiveTop(p, Pockets.list(player(card(0, 1) + "," + card(1, 2), "")), false),
                oneTop = Hud.passiveTop(p, Pockets.list(player(card(0, 1), "")), false),
                noneTop = Hud.passiveTop(p, Pockets.list(player("", "")), false);
        ok(Math.abs(twoTop - 320) <= 3 && oneTop == 218 && noneTop == 218, "passive icons without an active: two cards " + twoTop + ", one " + oneTop + ", none " + noneTop);

        // the row: 24 under the large thing's solid height, 4x, 14 apart, its right edge at 1228, next in line leftmost
        String[][] rows = {
            {pill(1, 3) + "," + card(2, 32), active(2, 45, 4)},
            {card(0, 4), active(2, 45, 4) + "," + active(3, 105, 0)},
            {pill(0, 3) + "," + card(1, 81), active(2, 705, 6)},
            {card(0, 78), active(2, 710, 0)},
            {"", active(2, 706, 6) + "," + active(3, 105, 0)}
        };
        for (String[] c : rows) {
            Json.J who = player(c[0], c[1]);
            List<Pockets.Place> l = Pockets.layout(p, Pockets.list(who));
            String what = "row of " + order(who);
            float top = 18 + Pockets.solidHeight(p, l.get(0)) + 24, h = 0, rowTop = Float.MAX_VALUE, x = 0;
            for (int i = 1; i < l.size(); i++) h = Math.max(h, l.get(i).h);
            for (int i = 1; i < l.size(); i++) {
                Pockets.Place r = l.get(i);
                float right = r.barZoom > 0 ? r.barX + Pockets.BAR_W * r.barZoom : r.left + r.w;
                int z = Math.round(r.art.z), want = Pockets.isActive(r.item) || r.item.get("kind").str().equals("pill") ? 4 : 0;
                ok(want == 0 || z == want, what + ": entry " + i + " at " + z + "x");
                ok(r.pose.tilt == 0, what + ": upright");
                if (i > 1) ok(near(r.left - x, 14), what + ": " + (r.left - x) + " apart");
                if (i == l.size() - 1) ok(near(right, 1228), what + ": right edge " + right);
                if (r.barZoom > 0) ok(near(Hud.BAR_INK_H * r.barZoom, r.h) && near(r.barX - (r.left + r.w), 8), what + ": the small bar beside its item");
                ok(Pockets.isActive(r.item) && Pockets.hasBar(r.item) == (r.barZoom > 0) || !Pockets.isActive(r.item) && r.barZoom == 0, what + ": bars on charged actives only");
                rowTop = Math.min(rowTop, r.top);
                ok(Math.abs((r.top + r.h / 2f) - (top + h / 2f)) <= 1f, what + ": centred in the row");
                x = right;
            }
            ok(near(rowTop, top), what + ": starts at " + rowTop + ", want " + top);
            float passive = Hud.passiveTop(p, Pockets.list(who), false);
            ok(passive >= rowTop + h + Hud.PASSIVE_GAP - 0.5f, what + ": passive icons from " + passive + ", below the row's " + (rowTop + h));
        }
        for (int id : new int[]{45, 713, 715}) {
            List<Pockets.Place> l = layout("", active(2, id, 4));
            float passive = Hud.passiveTop(p, Pockets.list(player("", active(2, id, 4))), false);
            ok(passive >= l.get(0).top + l.get(0).h + Hud.PASSIVE_GAP_MIN && passive >= Hud.passiveTop(p, Pockets.list(player(card(0, 1), "")), false),
                    "item " + id + " alone: passive icons from " + passive);
        }

        // HUD gaps 9: the actives whose picture changes, and the item's own where the bundle has no frame
        Json.J jar = Json.parse("{\"id\":720,\"charge\":20}"), flip = Json.parse("{\"id\":711}"), mama = Json.parse("{\"id\":483}"),
                necro = Json.parse("{\"id\":35,\"powered\":true}"), plain = Json.parse("{\"type\":0}");
        ok(ActiveLook.picture(p, jar, plain) == 172013, "Everything Jar at its fullest");
        ok(ActiveLook.picture(p, flip, plain) == 711 && ActiveLook.picture(p, flip, Json.parse("{\"type\":38}")) == 171101, "Flip turns for the dead Tainted Lazarus");
        ok(ActiveLook.picture(p, mama, plain) == 483 && ActiveLook.picture(p, mama, Json.parse("{\"pickups\":{\"goldenBomb\":true}}")) == 148301, "Mama Mega is gold with a golden bomb");
        ok(ActiveLook.picture(p, necro, plain) == 103501 && ActiveLook.picture(p, Json.parse("{\"id\":35}"), plain) == 35, "the powered Necronomicon");
        ok(ActiveLook.picture(p, Json.parse("{\"id\":105,\"powered\":true}"), plain) == 105, "anything else keeps its picture");

        System.out.println(bad + " failures");
        if (bad > 0) System.exit(1);
    }
}
