"""Adds the paint scrap's and the colour popup's papers (T188) to an art bundle.

    python3 tools/artbundle/cut_paint.py --paint <the art repo's tools/mockups/3dsplus/paint-scrap-art-2026-12-26/out> --out <art bundle>

Adds to the bundle (replacing what an earlier run added):
    sheets/paint.png    the two finished papers side by side, at their art pixels, the drop shadow included
    regions.json        paint_scrap (48 x 59: a 45 x 56 paper and its shadow), paint_popup (127 x 103: 124 x 100 and its shadow);
                        the app draws both at 4x, nearest neighbour

Game art: the output goes in the private art repo, never here.
"""
import argparse, json, os


def add(paint, bundle):
    from PIL import Image
    papers = [(name, Image.open(os.path.join(paint, name + '_C.png')).convert('RGBA')) for name in ('paint_scrap', 'paint_popup')]
    sheet = Image.new('RGBA', (sum(im.width + 1 for _, im in papers), max(im.height for _, im in papers)), (0, 0, 0, 0))
    rpath = os.path.join(bundle, 'regions.json')
    regions = json.load(open(rpath))
    x = 0
    for name, im in papers:
        sheet.paste(im, (x, 0))
        regions[name] = ['paint.png', x, 0, im.width, im.height]
        x += im.width + 1
    os.makedirs(os.path.join(bundle, 'sheets'), exist_ok=True)
    sheet.save(os.path.join(bundle, 'sheets', 'paint.png'))
    json.dump(regions, open(rpath, 'w'))
    print('paint: scrap and popup papers added')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--paint', required=True)
    ap.add_argument('--out', required=True)
    a = ap.parse_args()
    add(a.paint, a.out)


if __name__ == '__main__':
    main()
