#!/usr/bin/env python3
"""Draws the README's pictures: placeholders until 1.0.

    python3 tools/readme_shots.py <schoolbag-art checkout> <out folder>

schoolbag-banner.png is the top of the page: a title card on the game's
parchment beside a handheld showing a real screenshot (the art repo's
readme/schoolbag-planetarium.png, also copied out as it is). The others are the
bottom screen at a moment of a made-up run. Each
moment is one entry in SHOTS: readme_moment.lua plays it through the real mod,
and the app's own renderer (app/dev/Render.java) draws the state that comes out.

The pictures hold game art, so they go on a GitHub release (the README pictures
workflow does it), never into this repo. The handheld is our own drawing:
readme_handheld.svg, exported to readme_handheld.png (a browser at 1640 x 2030
with a clear background). Needs javac, lua5.3 with lua-socket, and Pillow.

Keep the runs believable: items from pools they really come from, numbers that
match the items, and floors the game could make (floor() refuses one with a loop).
"""
import json
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TOP, BOTTOM = (156, 112, 1328, 747), (444, 1092, 752, 655)  # the screens in readme_handheld.png: x, y, w, h
SHOT_TOP, SHOT_BOTTOM = (0, 0, 1920, 1080), (340, 1088, 1580, 2168)  # and in the real screenshot: left, top, right, bottom
INK = (55, 43, 45, 255)
MARKS = "momsHeart isaac satan blueBaby lamb bossRush hush megaSatan delirium mother beast greed"
CHEST, COIN, HEART, BATTERY, PILL = ({"v": v, "s": s} for v, s in ((60, 1), (20, 1), (10, 1), (90, 1), (70, 5)))
SLOTS, BLOOD, BEGGAR = {"slot": 1}, {"slot": 2}, {"slot": 4}


def item(n, price=None):
    return {"v": 100, "s": n, **({"price": price} if price else {})}


def person(kind, name, items, hearts, actives=(), trinkets=(), pockets=(), **stats):
    base = {"speed": 1.0, "tears": 2.73, "damage": 3.5, "range": 6.5, "shotSpeed": 1.0, "luck": 0}
    most, now, soul, *black = hearts  # halves; black marks which soul hearts are black, a bit each
    return {"type": kind, "name": name, "items": items, "hp": {"max": most, "hearts": now, "soul": soul, "black": sum(black)}, "actives": actives,
            "trinkets": trinkets, "pockets": pockets, "stats": {**base, **stats}}


# Pencil strokes on the 1240 x 1080 screen: "Bomb!", an arrow, and a circle where three rooms meet. Drawn large for the blocky lines.
NOTE = ("400,311 400,185;400,185 474,195 467,244 400,248;400,248 488,260 480,311 400,311;547,252 516,286 547,315 581,286 547,252;"
        "620,315 623,252;623,269 656,252 669,277 669,315;669,273 702,252 719,277 717,315;770,185 765,315;"
        "765,282 799,256 828,286 799,315 768,307;883,181 877,273;875,309 879,315;760,335 718,385 668,440;668,440 670,392;668,440 714,424;"
        "552,369 647,346 725,403 728,496 666,555 571,551 516,490 527,403 603,354")

# A floor is drawn a letter a room: n plain, s shop, t treasure, b boss, q secret, u super secret, a arcade, c curse,
# k sacrifice, m the mirror's room; a capital has been visited, @ is the room he's in (its type is `here`), = is the rest of a wide room.
# `top` is the first row's place on the game's 13 x 13 grid; `hidden` rooms are there but not on the map yet.
SHOTS = {
    "map": dict(  # Isaac has just picked up Curved Horn
        stage=3, stageType=0, backdrop=4, floor="Caves I", seed="T3RS B4GS", time=701, coins=12, bombs=3, keys=0, deal=0.26, here=1, top=3,
        map=[".........b...", ".....T@n=n...", ".....qN......", "...nSNNNn....", "......N......", "......n......"],
        hidden=[(9, 4), (5, 5), (6, 8)], path=[(6, 6), (5, 6), (4, 6), (5, 6), (6, 6), (7, 6), (6, 6), (6, 7), (6, 6), (6, 5), (6, 4), (5, 4), (6, 4)],
        left={(7, 6): [CHEST], (5, 6): [SLOTS], (4, 6): [item(54, 15), item(63, 15)], (6, 7): [PILL], (5, 4): [item(111)]},
        people=[person(0, "Isaac", [1, 25, 21, 46, 28], (8, 7, 2), [(105, 4)], [], [{"card": 8}], speed=1.3, tears=3.43, damage=5.5, luck=1)],
        event={"kind": "hold", "trinket": 35}, page=["map", "decals=5a17"]),
    "item": dict(  # Judas reads what Tech X does
        stage=3, stageType=1, backdrop=5, floor="Catacombs I", seed="JUD4 SKSS", time=654, coins=26, bombs=4, keys=1, here=4, top=4,
        map=["......N......", "...@NNNn.....", "......N......", "......s......"], path=[(6, 4), (6, 5), (6, 6), (6, 5), (5, 5), (4, 5), (3, 5)],
        people=[person(3, "Judas", [3, 27, 21, 142], (4, 4, 4), [(34, 3)], [36], [{"card": 20}], speed=1.3)],
        event={"kind": "hold", "item": 395}, page=["items", "-", "-", "open"]),
    "notes": dict(  # Isaac takes Wire Coat Hanger from the boss
        stage=2, stageType=0, backdrop=1, floor="Basement II", seed="H4NG 3RYY", time=497, coins=14, bombs=3, keys=2, deal=0.42, here=5, top=4,
        map=["......N......", "...TNNNs.....", "......N......", "......N@....."],
        path=[(6, 5), (6, 4), (6, 5), (5, 5), (4, 5), (3, 5), (4, 5), (5, 5), (6, 5), (6, 6), (6, 7), (7, 7)],
        people=[person(0, "Isaac", [48, 25, 46], (8, 7, 0), [(105, 6)], [], [{"card": 6}], tears=3.43, luck=1)],
        event={"kind": "hold", "item": 32}, page=["notes", "change=tears:0.7", "marks"]),
    "draw": dict(  # Lazarus marks where he thinks the secret room is
        stage=5, stageType=2, backdrop=9, floor="Dank Depths I", seed="B0MB HERE", time=1173, coins=8, bombs=3, keys=0, here=1, top=3,
        map=["...TNNNA.....", "....Nq@......", "...NN.Nn.....", "...s..n......", "......nb....."], hidden=[(5, 4), (6, 7), (7, 7)],
        path=[(4, 3), (4, 4), (4, 5), (3, 5), (4, 5), (4, 4), (4, 3), (3, 3), (4, 3), (5, 3), (6, 3), (7, 3), (6, 3), (6, 4), (6, 5), (6, 4)],
        left={(6, 4): [CHEST, COIN, COIN], (4, 5): [HEART], (7, 3): [SLOTS, BLOOD], (3, 5): [PILL]},
        people=[person(8, "Lazarus", [214, 46, 25, 72], (8, 8, 2), [(97, 2)], [36], [{"card": 5}], luck=1)],
        page=["map", "mapzoom=full", "draw=1", "color=C4262E", f"ink={NOTE}"]),
    "reveal": dict(  # Cain takes I can see forever!
        stage=2, stageType=1, backdrop=2, floor="Cellar II", seed="C4NT S33M", time=470, coins=9, bombs=2, keys=4, here=1, top=3,
        map=["........u....", "......@qn....", ".....sNNN....", ".......N.....", "......TNn....", "........b...."],
        hidden=[(8, 3), (7, 4), (8, 8)], path=[(7, 6), (7, 7), (6, 7), (7, 7), (7, 6), (7, 5), (8, 5), (7, 5), (6, 5), (6, 4)],
        left={(8, 5): [BATTERY], (7, 7): [HEART]}, identified=[4], pillEffects={"4": 23},
        people=[person(2, "Cain", [46, 25, 48], (6, 6, 0), [(66, 2)], [19], luck=1)],
        event={"kind": "pill", "effect": 23, "reveals": [(8, 3), (7, 4)]}, page=["map"]),
    "actives": dict(  # Magdalene in a Sacrifice Room, with the Schoolbag and Starter Deck
        stage=5, stageType=1, backdrop=30, floor="Necropolis I", seed="M4GG 13HP", time=1266, coins=11, bombs=1, keys=2, here=13, top=2,
        map=["....t........", "....NNNNN....", "....N.@.N....", "...NNN..n....", "...S.n......."],
        path=[(4, 5), (5, 5), (4, 5), (3, 5), (3, 6), (3, 5), (4, 5), (4, 4), (4, 3), (5, 3), (6, 3), (7, 3), (8, 3), (8, 4), (8, 3), (7, 3), (6, 3), (6, 4)],
        left={(5, 5): [HEART, HEART], (8, 4): [BLOOD], (5, 3): [PILL], (3, 6): [item(63, 15)]},
        people=[person(1, "Magdalene", [534, 22, 251, 72, 28], (14, 9, 0), [(45, 4), (58, 1)], [34], [{"card": 6}, {"card": 51}])], page=["map"]),
    "floor": dict(  # Samson arrives on an XL floor with the Compass and Treasure Map
        stage=5, stageType=0, backdrop=7, floor="Depths XL", curses=2, seed="8K2V 0PXM", time=1456, coins=23, bombs=5, keys=2, here=1, top=2,
        map=[".t....t......", ".n=...n..s...", "..n...n..n.k.", "..nnn.@nnnn=.", "..c.nnn.a.n..", "......n...b..", "......n...b.."],
        people=[person(6, "Samson", [157, 25, 54, 14, 21, 28], (8, 8, 2), [(65, 3)], [1], [{"card": 4}])],
        event={"kind": "floor"}, page=["map", "mapzoom=full"]),
}
TYPES = {"n": 1, "s": 2, "t": 4, "b": 5, "q": 7, "u": 8, "a": 9, "c": 10, "k": 13, "m": 1}


def names(art_repo):
    """What the game calls every item, trinket, card and pill, from its own files."""
    items = (art_repo / "extraction/items.xml").read_text(encoding="utf8")
    pockets = (art_repo / "extraction/pocketitems.xml").read_text(encoding="utf8")
    out = {}
    for kind, tags, source in (("items", "passive|active|familiar", items), ("trinkets", "trinket", items),
                               ("cards", "card|rune", pockets), ("pills", "pilleffect", pockets)):
        out[kind] = {}
        for tag in re.findall(rf"<(?:{tags})\s[^>]*>", source):
            a = dict(re.findall(r'\b(\w+)="([^"]*)"', tag))
            name = a["name"].strip("#").removesuffix("_NAME")
            out[kind][a["id"]] = {"name": name, "charges": int(a.get("maxcharges", 0))} if kind == "items" else name
    return out


def floor(shot):
    """The shot's rooms, checked: every room but the secret ones is joined to the rest one way only, as in the game."""
    grid = {(x, shot["top"] + dy): ch for dy, row in enumerate(shot["map"]) for x, ch in enumerate(row) if ch != "."}
    rooms, at = [], {}
    for (x, y), ch in sorted(grid.items(), key=lambda c: (c[0][1], c[0][0])):
        if ch == "=":
            continue
        kind = shot["here"] if ch == "@" else TYPES[ch.lower()]
        wide = grid.get((x + 1, y)) == "="
        rooms.append({"index": y * 13 + x, "shape": 6 if wide else 1, "type": kind, "subtype": 34 if ch in "mM" else 0,
                      "seen": 0 if (x, y) in shot.get("hidden", ()) else 5 if kind != 1 or ch in "mM" else 1, "left": shot.get("left", {}).get((x, y), [])})
        at[x, y] = len(rooms)
        if wide:
            at[x + 1, y] = len(rooms)
    plain = {c: i for c, i in at.items() if rooms[i - 1]["type"] not in (7, 8)}
    links = {tuple(sorted((i, plain[n]))) for (x, y), i in plain.items() for n in ((x + 1, y), (x, y + 1)) if plain.get(n, i) != i}
    if len(links) != len(set(plain.values())) - 1:
        raise SystemExit(f"{shot['floor']}: the floor has a loop or a gap")
    here = next(c for c, ch in grid.items() if ch == "@")
    path = shot.get("path", [here])
    if path[-1] != here or set(path) != {c for c, ch in grid.items() if ch.isupper() or ch == "@"}:
        raise SystemExit(f"{shot['floor']}: the path doesn't match the visited rooms")
    if any(abs(a[0] - b[0]) + abs(a[1] - b[1]) != 1 for a, b in zip(path, path[1:])):
        raise SystemExit(f"{shot['floor']}: the path jumps")
    return rooms, [at[c] for c in path]


def spec(shot, data, words):
    s = {k: v for k, v in shot.items() if k not in ("map", "top", "here", "hidden", "left", "page")}
    s["rooms"], s["path"] = floor(shot)
    if "reveals" in s.get("event", {}):
        s["event"] = {**s["event"], "reveals": [y * 13 + x for x, y in s["event"]["reveals"]]}
    held = s.get("event", {})  # the banner's words, which the app hands the mod
    key = data["trinkets"].get(str(held.get("trinket"))) or data["items"].get(str(held.get("item")), {"name": "THE_D6"})["name"]
    return json.dumps({**s, "data": data, "words": {k: words[k] for k in (f"{key}_NAME", f"{key}_DESCRIPTION")}})


def renderer(tmp):
    """The app's own Render, with one more option: ink=<pencil strokes>, drawn through the same touches as strokes=mock."""
    source = (ROOT / "app/dev/Render.java").read_text()
    hook = '            if ("eraser".equals(opt.get("tool")))'
    if source.count(hook) != 1:
        raise SystemExit("Render.java has changed: ink= can't be added")
    source = source.replace(hook, """            if (opt.containsKey("ink")) for (String line : opt.get("ink").split(";")) {
                String[] at = line.split(" ");
                float[][] pts = new float[at.length][];
                for (int i = 0; i < at.length; i++) { String[] c = at[i].split(","); pts[i] = new float[]{Float.parseFloat(c[0]), Float.parseFloat(c[1])}; }
                stroke(ink, pts);
            }
""" + hook)
    (tmp / "Render.java").write_text(source)
    sources = [*(ROOT / "app/src/main/java").rglob("core/*.java"), ROOT / "app/dev/DesktopPainter.java", tmp / "Render.java"]
    subprocess.run(["javac", "-d", str(tmp / "classes"), *map(str, sources)], check=True)


def page(art_repo, tmp, state, args):
    png = tmp / "page.png"
    args = [f"progress={tmp / 'progress.json'}" if a == "marks" else a for a in args]
    subprocess.run(["java", "-cp", str(tmp / "classes"), "Render", str(art_repo / "art"), str(state), str(png), *args], check=True)
    return Image.open(png).convert("RGB")


def framed(shot):
    """The bottom screen in a rounded frame like the handheld's, clear outside it."""
    k, edge = 4, 26  # drawn at 4x for smooth corners
    w, h = shot.width + 2 * edge, shot.height + 2 * edge
    big = Image.new("RGBA", (w * k, h * k), (0, 0, 0, 0))
    ImageDraw.Draw(big).rounded_rectangle((0, 0, w * k - 1, h * k - 1), 46 * k, fill=(20, 19, 23, 255), outline=(85, 83, 92, 255), width=3 * k)
    im = big.resize((w, h), Image.LANCZOS)
    hole = Image.new("L", (shot.width * k, shot.height * k), 0)
    ImageDraw.Draw(hole).rounded_rectangle((0, 0, shot.width * k - 1, shot.height * k - 1), 22 * k, fill=255)
    im.paste(shot, (edge, edge), hole.resize(shot.size, Image.LANCZOS))
    return im


def handheld(above, below):
    im = Image.open(ROOT / "tools/readme_handheld.png").convert("RGBA")
    for shot, (x, y, w, h) in ((above, TOP), (below, BOTTOM)):
        im.paste(shot.resize((w, h), Image.LANCZOS), (x, y))
    return im


def lettering(card, art_repo, centre, text, k):
    """Text in the game's Team Meat font, hard-edged, k times its size, centred."""
    font = ImageFont.truetype(str(art_repo / "art/fonts/isaac-teammeat20.ttf"), 20)
    left, top, right, bottom = font.getbbox(text)
    mask = Image.new("1", (right - left + 2, bottom - top + 2), 0)
    ImageDraw.Draw(mask).text((1 - left, 1 - top), text, font=font, fill=1)
    mask = mask.convert("L").resize((mask.width * k, mask.height * k), Image.NEAREST)
    card.paste(INK, (centre[0] - mask.width // 2, centre[1] - mask.height // 2), mask)


def banner(art_repo):
    """The top of the page: the app's doodle, name and line on the parchment, beside the handheld."""
    size = (1760, 760)
    card = Image.new("RGBA", size, (0, 0, 0, 0))
    round_ = Image.new("L", size, 0)
    ImageDraw.Draw(round_).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), 36, fill=255)
    card.paste((207, 195, 189, 255), (0, 0), round_)
    paper = Image.open(art_repo / "art/sheets/paper3ds.png").convert("RGBA")
    card.alpha_composite(paper.crop(paper.getbbox()).resize((940, 660), Image.NEAREST), (50, 50))
    # the app icon's dark lines, in ink
    icon = Image.new("RGBA", (190, 190), "white")
    icon.alpha_composite(Image.open(ROOT / "docs/readme/icon.png").convert("RGBA").resize(icon.size, Image.LANCZOS))
    card.paste(INK, (425, 110), ImageChops.invert(icon.convert("L").point(lambda v: 255 if v > 130 else 0)))
    # "SCHOOLBAG", lettered in the game's menu words
    word = Image.open(art_repo / "art/sheets/menuwords.png").convert("RGBA").crop((59, 54, 166, 71))
    word = word.crop(word.getbbox())
    word = word.resize((word.width * 8, word.height * 8), Image.NEAREST)
    card.alpha_composite(word, (520 - word.width // 2, 335))
    lettering(card, art_repo, (520, 540), "Isaac on two screens.", 3)
    lettering(card, art_repo, (520, 625), "Your stuff below. The game on top.", 2)
    real = Image.open(art_repo / "readme/schoolbag-planetarium.png").convert("RGB")
    held = handheld(real.crop(SHOT_TOP), real.crop(SHOT_BOTTOM))
    held = held.crop(held.getbbox())
    held = held.resize((int(held.width * 736 / held.height), 736), Image.LANCZOS)
    card.alpha_composite(held, (1030 + (700 - held.width) // 2, 12))
    return card


def main():
    art_repo, out = Path(sys.argv[1]).resolve(), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    data, words = names(art_repo), json.loads((art_repo / "art/strings/en.json").read_text())
    with tempfile.TemporaryDirectory() as folder:
        tmp = Path(folder)
        renderer(tmp)
        # the stand-in game has no save to read, so Next goal's marks are made up here
        (tmp / "progress.json").write_text(json.dumps({"character": 0, "marks": dict.fromkeys(MARKS.split(), 0), "achievements": "0" * 641}))
        for name, shot in SHOTS.items():
            (tmp / "spec.json").write_text(spec(shot, data, words))
            subprocess.run(["lua5.3", "tools/readme_moment.lua", str(tmp / "spec.json"), str(tmp / "state.json"), str(tmp / "calls.json")], cwd=ROOT, check=True, timeout=120)
            below = page(art_repo, tmp, tmp / "state.json", shot["page"])
            framed(below).save(out / f"schoolbag-{name}.png")
    banner(art_repo).save(out / "schoolbag-banner.png")
    shutil.copy(art_repo / "readme/schoolbag-planetarium.png", out)


if __name__ == "__main__":
    main()
