# Marina Tsvetaeva — presentation

A 19-slide deck on Tsvetaeva's life and work, laid out as book spreads (ivory page,
centre seam, olive rules, slab-serif headings, monochrome photos), in four languages:
`Marina_Tsvetaeva_en.pptx`, `_ru.pptx`, `_fr.pptx` and `_de.pptx`.

Rebuild with:

```sh
pip install python-pptx pillow
python fetch_images.py      # photographs from Wikimedia Commons into images/
python build_deck.py ru     # en (default), ru, fr or de
python preview.py ru        # optional: PNG contact sheets + layout check (LibreOffice, poppler)
```

The English text lives in `build_deck.py`; each string is a key into `i18n/<lang>.json`.
To add a language, run `python build_deck.py en --keys` to refresh `i18n/en.json`, copy
it to `i18n/<lang>.json` and translate the values. Heading keys contain `|` as a line
break; keep each line to about 16 characters.

The decks name the fonts Rockwell, Georgia and Courier New, which ship with PowerPoint.
The Russian deck uses Bookman Old Style for headings because Rockwell has no Cyrillic.
Photo credits are on the last slide.
