"""Render a built deck to PNG contact sheets and check the layout (preview only).

Usage: preview.py <lang>. Needs LibreOffice and poppler-utils. Reports text that
runs past the bottom margin, crosses the centre seam, or overlaps other text.
"""
import pathlib
import re
import subprocess
import sys

from PIL import Image

lang = sys.argv[1]
here = pathlib.Path(__file__).parent
out = here / "preview" / lang
out.mkdir(parents=True, exist_ok=True)
for old in out.glob("*"):
    old.unlink()
deck = here / f"Marina_Tsvetaeva_{lang}.pptx"
subprocess.run(["soffice", "--headless", "--convert-to", "pdf", "--outdir", str(out), str(deck)],
               check=True, capture_output=True)
pdf = out / (deck.stem + ".pdf")
subprocess.run(["pdftoppm", "-r", "80", "-png", str(pdf), str(out / "s")], check=True)

files = sorted(out.glob("s-*.png"))
for n in range(0, len(files), 6):
    ims = [Image.open(f).convert("RGB") for f in files[n:n + 6]]
    w, h = ims[0].size
    sheet = Image.new("RGB", (w * 2 + 30, (h + 10) * 3 + 10), (90, 90, 90))
    for i, im in enumerate(ims):
        sheet.paste(im, (10 + (i % 2) * (w + 10), 10 + (i // 2) * (h + 10)))
    sheet.save(out / f"sheet-{n // 6 + 1}.png")

# layout check on the PDF text geometry (points; page is 960 x 540)
xml = subprocess.run(["pdftotext", "-bbox-layout", str(pdf), "-"], check=True, capture_output=True,
                     text=True).stdout
problems = 0
for num, page in enumerate(xml.split("<page ")[1:], 1):
    lines = []
    for m in re.finditer(r'<line xMin="([\d.]+)" yMin="([\d.]+)" xMax="([\d.]+)" yMax="([\d.]+)">(.*?)</line>',
                         page, re.S):
        x0, y0, x1, y1 = map(float, m.groups()[:4])
        words = " ".join(re.findall(r">([^<]+)</word>", m.group(5)))
        lines.append((x0, y0, x1, y1, words))
    for x0, y0, x1, y1, words in lines:
        if y0 < 494 and y1 > 494:
            print(f"slide {num}: past bottom margin: {words[:50]}")
            problems += 1
        if x0 < 478 and x1 > 482:
            print(f"slide {num}: crosses seam: {words[:50]}")
            problems += 1
        if x1 > 924 or (x0 < 480 and x1 > 444 and x0 < 444):
            print(f"slide {num}: past side margin: {words[:50]}")
            problems += 1
    for i, a in enumerate(lines):
        for b in lines[i + 1:]:
            ox = min(a[2], b[2]) - max(a[0], b[0])
            oy = min(a[3], b[3]) - max(a[1], b[1])
            # stacked headings are set tight, so allow a shallow vertical overlap
            if ox > 2 and oy > 0.3 * min(a[3] - a[1], b[3] - b[1]):
                print(f"slide {num}: overlap: {a[4][:35]} / {b[4][:35]}")
                problems += 1
print(lang, "slides:", len(files), "layout problems:", problems)
