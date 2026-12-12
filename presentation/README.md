# Marina Tsvetaeva — presentation

`Marina_Tsvetaeva.pptx` is a 19-slide deck on Tsvetaeva's life and work, laid out as
book spreads (ivory page, centre seam, olive rules, slab-serif headings, monochrome photos).

Rebuild it with:

```sh
pip install python-pptx pillow
python fetch_images.py   # photographs from Wikimedia Commons into images/
python build_deck.py     # writes Marina_Tsvetaeva.pptx
```

The deck names the fonts Rockwell, Georgia and Courier New, which ship with PowerPoint
and Keynote. Photo credits are on the last slide.
