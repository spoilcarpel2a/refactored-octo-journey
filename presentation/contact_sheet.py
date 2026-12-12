"""Tile rendered slide PNGs (preview/s-NN.png) into contact sheets of six."""
import glob
import pathlib

from PIL import Image

here = pathlib.Path(__file__).parent / "preview"
files = sorted(glob.glob(str(here / "s-*.png")))
for n in range(0, len(files), 6):
    ims = [Image.open(f).convert("RGB") for f in files[n:n + 6]]
    w, h = ims[0].size
    sheet = Image.new("RGB", (w * 2 + 30, (h + 10) * 3 + 10), (90, 90, 90))
    for i, im in enumerate(ims):
        sheet.paste(im, (10 + (i % 2) * (w + 10), 10 + (i // 2) * (h + 10)))
    sheet.save(here / f"sheet-{n // 6 + 1}.png")
    print("sheet", n // 6 + 1, sheet.size)
