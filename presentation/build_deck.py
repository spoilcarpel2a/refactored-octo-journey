"""Build the Marina Tsvetaeva deck in the "book spread" template.

Template: ivory 16:9 spread split by a centre seam, thin olive top rules,
heavy slab-serif headlines, serif body, letter-spaced monospace labels,
monochrome photographs.
"""
import json
import pathlib
import sys

from PIL import Image, ImageOps
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_CONNECTOR
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.oxml.ns import qn
from pptx.util import Emu, Inches, Pt

HERE = pathlib.Path(__file__).parent
IMG = HERE / "images"
CACHE = HERE / "build"

# Usage: build_deck.py [lang] [--keys]. English strings in this file are the
# translation keys; i18n/<lang>.json maps them to the target language.
ARGS = [a for a in sys.argv[1:] if not a.startswith("--")]
LANG = ARGS[0] if ARGS else "en"
OUT = HERE / f"Marina_Tsvetaeva_{LANG}.pptx"
T = {} if LANG == "en" else json.loads((HERE / "i18n" / f"{LANG}.json").read_text(encoding="utf-8"))
SEEN, MISSING = [], []
# translated text runs longer than English, so body type is set slightly smaller
SCALE = {"en": 1.0, "ru": 0.95}.get(LANG, 0.93)


def tr(s):
    if s not in SEEN:
        SEEN.append(s)
    if s in T:
        return T[s]
    if LANG != "en" and any(c.isalpha() for c in s):
        MISSING.append(s)
    return s


W, H = 13.333, 7.5
IVORY = RGBColor(0xF8, 0xF1, 0xE7)
INK = RGBColor(0x19, 0x19, 0x14)
SEAM = RGBColor(0xD8, 0xD1, 0xBE)
OLIVE = RGBColor(0x8D, 0xAF, 0x49)
MUTED = RGBColor(0x6B, 0x67, 0x5C)
# Rockwell has no Cyrillic; Bookman Old Style is the closest Office font that does
SLAB = "Bookman Old Style" if LANG == "ru" else "Rockwell"
SERIF, MONO = "Georgia", "Courier New"

MARGIN = W * 0.04
PAGE_W = W * 0.42
PAGE_X = {"L": MARGIN, "R": W * 0.54}
RULE_Y = H * 0.08

prs = Presentation()
prs.slide_width, prs.slide_height = Inches(W), Inches(H)
BLANK = prs.slide_layouts[6]
folio = 0


def line(slide, x1, y1, x2, y2, color, weight):
    ln = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1), Inches(x2), Inches(y2))
    ln.line.color.rgb = color
    ln.line.width = Pt(weight)


def text(slide, x, y, w, h, paras, anchor=MSO_ANCHOR.TOP):
    """paras: list of dicts with 'runs' [(text, overrides)] or 't', plus style keys."""
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.word_wrap = True
    tf.vertical_anchor = anchor
    tf.margin_left = tf.margin_right = tf.margin_top = tf.margin_bottom = Emu(0)
    for i, p in enumerate(paras):
        para = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        para.alignment = p.get("align", PP_ALIGN.LEFT)
        para.line_spacing = p.get("line", 1.0)
        para.space_after = Pt(p.get("after", 0))
        para.space_before = Pt(p.get("before", 0))
        if "hang" in p:
            ppr = para._p.get_or_add_pPr()
            ppr.set("marL", str(Inches(p["hang"])))
            ppr.set("indent", str(-Inches(p["hang"])))
        for content, over in p.get("runs", [(p.get("t", ""), {})]):
            st = {**p, **over}
            run = para.add_run()
            run.text = content
            f = run.font
            f.name = st.get("font", SERIF)
            f.size = Pt(st.get("size", 14))
            f.bold = st.get("bold", False)
            f.italic = st.get("italic", False)
            f.color.rgb = st.get("color", INK)
            rpr = run._r.get_or_add_rPr()
            if st.get("spc"):
                rpr.set("spc", str(st["spc"]))
            # same face for Cyrillic and other complex-script text
            for tag in ("a:ea", "a:cs"):
                el = rpr.makeelement(qn(tag), {"typeface": f.name})
                rpr.append(el)
    return box


def label(t, **kw):
    return {"t": tr(t).upper(), "font": MONO, "size": 9.5, "spc": 160, "color": INK, **kw}


def photo(slide, name, x, y, w, h, focus=(0.5, 0.35)):
    """Greyscale cover-crop of an image into the given box."""
    CACHE.mkdir(exist_ok=True)
    target = CACHE / f"{pathlib.Path(name).stem}_{int(w * 100)}x{int(h * 100)}.jpg"
    im = ImageOps.grayscale(Image.open(IMG / name))
    px_w = min(2400, max(im.width, 1200))
    im = ImageOps.fit(im, (px_w, round(px_w * h / w)), Image.LANCZOS, centering=focus)
    im.save(target, quality=90)
    slide.shapes.add_picture(str(target), Inches(x), Inches(y), Inches(w), Inches(h))


def spread(bleed=None):
    """New slide with the template furniture. bleed: side taken by a full-page photo."""
    global folio
    folio += 1
    slide = prs.slides.add_slide(BLANK)
    bg = slide.background.fill
    bg.solid()
    bg.fore_color.rgb = IVORY
    if bleed is None:
        line(slide, W / 2, 0, W / 2, H, SEAM, 0.75)
    for side in "LR":
        if side != bleed:
            line(slide, PAGE_X[side], RULE_Y, PAGE_X[side] + PAGE_W, RULE_Y, OLIVE, 0.75)
    return slide


def footer(slide, side, caption=None):
    x = PAGE_X[side]
    left = caption or "Marina Tsvetaeva · 1892–1941"
    text(slide, x, 6.9, PAGE_W - 0.6, 0.2, [label(left, size=8, color=MUTED, spc=120)])
    text(slide, x + PAGE_W - 0.6, 6.9, 0.6, 0.2,
         [label(f"{folio:02d}", size=8, color=MUTED, spc=120, align=PP_ALIGN.RIGHT)])


def heading(slide, side, kicker, title_lines, size=32):
    """Kicker + stacked slab heading. Returns the y where body text can start."""
    x = PAGE_X[side]
    text(slide, x, 0.86, PAGE_W, 0.22, [label(kicker)])
    # a heading is one key, its lines joined with "|"
    title_lines = tr("|".join(title_lines)).split("|")
    size = max(20, min(size, int(size * 16 / max(len(ln) for ln in title_lines))))
    lh = size * 1.02 / 72
    text(slide, x, 1.2, PAGE_W, lh * len(title_lines),
         [{"t": ln.upper(), "font": SLAB, "size": size, "bold": True, "line": 0.92} for ln in title_lines])
    return 1.2 + lh * len(title_lines) + 0.32


def body(slide, side, y, paras, size=14, h=None):
    styled = []
    for p in paras:
        p = dict(p) if isinstance(p, dict) else {"t": p}
        p["t"] = tr(p["t"])
        styled.append({"size": size * SCALE, "line": 1.28, "after": 9, **p})
    return text(slide, PAGE_X[side], y, PAGE_W, h or (6.7 - y), styled)


def rows(slide, side, y, items, key_w=0.8, size=13, after=8):
    """Hanging list: monospace key, serif text."""
    paras = []
    size *= SCALE
    for key, value in items:
        paras.append({"hang": key_w, "size": size, "line": 1.22, "after": after,
                      "runs": [(tr(key) + "\t", {"font": MONO, "bold": True, "size": size - 1.5}),
                               (tr(value), {})]})
    return text(slide, PAGE_X[side], y, PAGE_W, 6.7 - y, paras)


def quote(slide, side, y, ru, en, source):
    paras = [{"t": ln, "italic": True, "size": 17, "line": 1.25} for ln in ru]
    paras[-1]["after"] = 12
    if LANG != "ru":  # the original needs no gloss in Russian
        paras += [{"t": tr(ln), "size": 13 * SCALE, "line": 1.25, "color": MUTED} for ln in en]
        paras[-1]["after"] = 12
    paras.append(label(source, size=8.5, color=MUTED))
    line(slide, PAGE_X[side], y, PAGE_X[side] + 0.9, y, OLIVE, 0.75)
    return text(slide, PAGE_X[side], y + 0.22, PAGE_W, 3, paras)


def inset(slide, side, name, caption, w=3.9, h=5.25, y=1.0, focus=(0.5, 0.35)):
    x = PAGE_X[side] + (PAGE_W - w) / 2
    photo(slide, name, x, y, w, h, focus)
    text(slide, x, y + h + 0.12, w, 0.2, [label(caption, size=8, color=MUTED, spc=120)])


# 01 — cover -----------------------------------------------------------------
s = spread()
body(s, "L", H * 0.12, [
    "Marina Tsvetaeva wrote as she lived: at full pitch and with no margin of safety. In "
    "forty-eight years she passed through a Moscow childhood among music and museums, "
    "revolution and famine, seventeen years of exile in Berlin, Bohemia and Paris, and a "
    "return that cost her everything. This presentation follows the life and then the work — "
    "the lyric books, the long poems, the plays and the prose."], size=15)
text(s, MARGIN, H * 0.795, PAGE_W, 1.3, [
    label("Marina Tsvetaeva · 1892–1941", after=11),
    label("Biography and body of work", after=11),
    label("Moscow · Prague · Paris · Yelabuga")])
text(s, PAGE_X["R"], H * 0.125, PAGE_W, 0.22, [label("The life and work of a Russian poet")])
text(s, PAGE_X["R"], H * 0.165, PAGE_W, 1.1,
     [{"t": tr("TSVETAEVA"), "font": SLAB, "size": min(54, 54 * 9 // len(tr("TSVETAEVA"))), "bold": True,
       "align": PP_ALIGN.CENTER}])
photo(s, "cover_1925.jpg", PAGE_X["R"], H * 0.39, PAGE_W, H * 0.54, focus=(0.5, 0.5))

# 02 — contents ----------------------------------------------------------------
s = spread()
text(s, MARGIN, 0.86, PAGE_W, 0.8, [{"t": tr("Contents"), "font": SLAB, "size": 32, "bold": True}])
body(s, "L", 1.95, [
    "The first half is a biography told in seven stations, from the house in Tryokhprudny "
    "Lane to the last ten days in Yelabuga.",
    "The second half surveys what she wrote: eleven books of lyric verse, more than a dozen "
    "long poems, eight verse plays, and the memoir and critical prose of the 1930s — followed "
    "by how the verse works, which poems to begin with, and what happened to the work after "
    "her death."])
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("I · The life")])
rows(s, "R", 1.2, [
    ("03", "A life in dates"),
    ("04", "Moscow and Tarusa, 1892–1910"),
    ("05", "First books and Koktebel, 1910–1913"),
    ("06", "Finding the voice, 1913–1916"),
    ("07", "Revolution and famine, 1917–1922"),
    ("08", "Berlin and Bohemia, 1922–1925"),
    ("09", "Paris, 1925–1939"),
    ("10", "Rilke, Pasternak and the summer of 1926"),
    ("11", "Return and Yelabuga, 1939–1941"),
], key_w=0.6, size=12.5, after=3.5)
text(s, PAGE_X["R"], 4.42, PAGE_W, 0.22, [label("II · The work")])
rows(s, "R", 4.76, [
    ("12", "The shape of the work"),
    ("13", "The lyric books"),
    ("14", "The long poems"),
    ("15", "Verse drama and prose"),
    ("16", "How the verse works"),
    ("17", "Poems to begin with"),
    ("18", "Afterlife and legacy"),
], key_w=0.6, size=12.5, after=3.5)
footer(s, "L")

# 03 — timeline ----------------------------------------------------------------
s = spread()
y = heading(s, "L", "Chronology · Russia", ["A life", "in dates"])
rows(s, "L", y, [
    ("1892", "Born in Moscow on 8 October (26 September, Old Style)"),
    ("1906", "Her mother dies of tuberculosis at Tarusa"),
    ("1910", "Evening Album, her first book, printed at her own expense"),
    ("1912", "Marries Sergei Efron; daughter Ariadna is born"),
    ("1916", "The Moscow, Blok and Akhmatova cycles: the mature voice"),
    ("1917", "Daughter Irina is born; Efron joins the White Army"),
    ("1920", "Irina dies of hunger in the Kuntsevo orphanage"),
], size=12.5, after=6)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("Chronology · Exile and return")])
rows(s, "R", 1.3, [
    ("1922", "Leaves Soviet Russia: Berlin, then Czechoslovakia"),
    ("1924", "Poem of the Mountain and Poem of the End"),
    ("1925", "Son Georgy is born; the family moves to Paris"),
    ("1926", "Three-way correspondence with Rilke and Pasternak"),
    ("1928", "After Russia, the last book published in her lifetime"),
    ("1937", "Ariadna returns to the USSR; Efron flees France"),
    ("1939", "Returns to Moscow; daughter and husband are arrested"),
    ("1941", "Evacuated to Yelabuga; dies there on 31 August"),
], size=12.5, after=11)
footer(s, "L")
footer(s, "R", " ")

# 04 — childhood ---------------------------------------------------------------
s = spread()
inset(s, "L", "sisters_1905.jpg", "Anastasia and Marina Tsvetaeva, 1905", w=PAGE_W, h=PAGE_W * 577 / 750,
      y=1.25, focus=(0.5, 0.5))
y = heading(s, "R", "1892–1910", ["Moscow", "and Tarusa"])
body(s, "R", y, [
    "Her father, Ivan Tsvetaev, was a professor of art history at Moscow University and the "
    "founder of the Museum of Fine Arts, today the Pushkin Museum. Her mother, Maria Meyn, was "
    "a gifted pianist who wanted her elder daughter to be a musician.",
    "Winters were spent in the house on Tryokhprudny Lane, summers at Tarusa on the Oka. From "
    "1902 the mother's tuberculosis took the family to Italy, Switzerland and Germany; Marina "
    "grew up reading and writing in Russian, German and French.",
    "Maria Meyn died at Tarusa in 1906. Three years later, at sixteen, Marina went alone to "
    "Paris to hear lectures on Old French literature at the Sorbonne."], size=13)
footer(s, "R")

# 05 — first books -------------------------------------------------------------
s = spread()
y = heading(s, "L", "1910–1913", ["First books", "and Koktebel"])
body(s, "L", y, [
    "Evening Album appeared in 1910, while she was still at school: 111 poems printed "
    "privately, without her family's knowledge. Valery Bryusov, Nikolai Gumilyov and "
    "Maximilian Voloshin all reviewed it, and Voloshin came to the house to meet its author.",
    "At Voloshin's home in Koktebel, on the Crimean coast, she met Sergei Efron in May 1911. "
    "They married in January 1912; their daughter Ariadna (Alya) was born that September.",
    "The Magic Lantern followed in 1912 and From Two Books in 1913, the year her father died. "
    "The early verse is domestic and romantic — the nursery, the sisters, first love — but "
    "already unmistakably her own in intonation."], size=13)
inset(s, "R", "koktebel_1911.jpg", "Koktebel, 1911 · Photograph by Max Voloshin", w=3.9, h=5.35, y=0.95)
footer(s, "L")

# 06 — finding the voice ---------------------------------------------------------
s = spread()
inset(s, "L", "portrait_1913.jpg", "Marina Tsvetaeva, 1913", w=3.9, h=5.35, y=0.95)
y = heading(s, "R", "1913–1916", ["Finding", "the voice"])
body(s, "R", y, [
    "Between 1913 and 1915 she wrote the poems later gathered as Juvenilia, unpublished in "
    "her lifetime. Out of her relationship with the poet Sophia Parnok (1914–16) came the "
    "cycle The Girlfriend.",
    "A winter visit to Petrograd in 1915–16 set her beside the poets of the capital, and a "
    "brief, intense friendship with Osip Mandelstam followed. In answer she claimed Moscow as "
    "her own poetic territory.",
    "The poems of 1916 — Poems about Moscow, Insomnia, the cycles to Alexander Blok and Anna "
    "Akhmatova — are the first in her mature manner: folk intonation, incantatory rhythm, "
    "abrupt syntax. They were collected as Mileposts."], size=13)
footer(s, "R")

# 07 — revolution ----------------------------------------------------------------
s = spread(bleed="L")
photo(s, "portrait_1917.jpg", 0, 0, W / 2, H, focus=(0.5, 0.0))
y = heading(s, "R", "1917–1922", ["Revolution", "and famine"])
body(s, "R", y, [
    "Her second daughter, Irina, was born in April 1917. After the October fighting in "
    "Moscow, Efron left to join the White Army; for nearly four years she did not know "
    "whether he was alive.",
    "She stayed in the flat on Borisoglebsky Lane with two children and no income. In the "
    "winter of 1919–20 she placed them in the Kuntsevo orphanage, hoping they would be fed. "
    "Alya fell ill and was brought home; Irina died there of hunger in February 1920.",
    "These were also years of extraordinary output: the lyrics of The Swans' Encampment, six "
    "romantic verse plays written for actors of the Vakhtangov studio, and the folk-tale poem "
    "The Tsar-Maiden. In 1921 she learned that Efron was alive in Prague."], size=13)
footer(s, "R", "Photograph: Marina Tsvetaeva, 1917")

# 08 — Berlin and Bohemia ----------------------------------------------------------
s = spread()
y = heading(s, "L", "1922–1925", ["Berlin", "and Bohemia"])
body(s, "L", y, [
    "She left Moscow with Alya in May 1922. Ten weeks in Berlin, then the capital of Russian "
    "publishing, brought four books into print and the start of her correspondence with "
    "Boris Pasternak.",
    "From August 1922 the family lived on a Czech government stipend in villages outside "
    "Prague — Mokropsy, Všenory — while Efron studied at Charles University.",
    "The Czech years were her most productive. She wrote most of the lyrics of After Russia, "
    "the folk poem The Swain, and, out of a love affair with Konstantin Rodzevich, Poem of "
    "the Mountain and Poem of the End (1924). Her son Georgy, known as Mur, was born on "
    "1 February 1925; The Ratcatcher was begun that spring."], size=13)
inset(s, "R", "kruglikova_1922.jpg", "Portrait by Elizaveta Kruglikova, 1922", w=3.9, h=5.2, y=0.95,
      focus=(0.5, 0.5))
footer(s, "L")

# 09 — Paris -----------------------------------------------------------------------
s = spread()
inset(s, "R", "paris_1926.jpg", "Paris, 1926 · Photograph by Pierre Choumoff", w=3.6, h=5.28, y=0.95)
y = heading(s, "L", "1925–1939", ["Paris"])
body(s, "L", y, [
    "The family moved to France in November 1925 and lived for fourteen years in the poorer "
    "suburbs — Meudon, Clamart, Vanves. Her first Paris reading, in February 1926, was a "
    "triumph; it was not repeated.",
    "She fitted no émigré camp. Her praise of Soviet poets, and her public welcome of "
    "Mayakovsky in 1928, closed the main émigré newspaper to her. After Russia (1928) was "
    "her last book. Verse sold badly, so in the 1930s she turned largely to prose.",
    "Efron, homesick, came to work for Soviet intelligence. Ariadna left for Moscow in March "
    "1937; that autumn, implicated in the murder of the defector Ignace Reiss, Efron fled "
    "too. Tsvetaeva was questioned by the French police and shunned by the emigration."],
     size=13)
footer(s, "L")

# 10 — 1926 ------------------------------------------------------------------------
s = spread()
y = heading(s, "L", "The summer of 1926", ["Rilke,", "Pasternak,", "Tsvetaeva"])
body(s, "L", y, [
    "In the spring of 1926 Pasternak, in Moscow, wrote to Rainer Maria Rilke and asked him to "
    "send his books to Tsvetaeva in France. For four months letters passed between the three "
    "poets — none of whom met the others that year.",
    "For Tsvetaeva it was the fullest expression of a lifelong pattern: her deepest "
    "attachments were conducted on paper, at a distance, and she distrusted meetings."],
     size=13)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("What came of it")])
body(s, "R", 1.3, [
    "Rilke dedicated an elegy to her, the Elegie an Marina Zwetajewa-Efron. He died on "
    "29 December 1926; she answered with New Year's Letter (1927), a poem addressed to him "
    "after death, and the prose piece Your Death.",
    "From the Sea, Attempt at a Room and Poem of the Air (1927) belong to the same moment — "
    "her most abstract, metaphysical writing.",
    "The correspondence with Pasternak ran from 1922 to 1936 and is among the great "
    "exchanges between poets in any language."], size=13, h=3.3)
quote(s, "R", 4.75,
      ["Поэт — издалека заводит речь.", "Поэта — далеко заводит речь."],
      ["A poet starts his speech from far away.", "A poet's speech carries him far away."],
      "“Poets”, 1923")
footer(s, "L")
footer(s, "R", " ")

# 11 — return ------------------------------------------------------------------------
s = spread()
inset(s, "L", "portrait_1939.jpg", "Marina Tsvetaeva, 1939", w=3.9, h=5.28, y=0.95)
y = heading(s, "R", "1939–1941", ["Return and", "Yelabuga"])
body(s, "R", y, [
    "She followed her family to the USSR with Mur in June 1939. Within months Ariadna "
    "(27 August) and Efron (10 October) were arrested at the dacha in Bolshevo.",
    "She lived in rented rooms, queued at prisons with parcels and earned a living by "
    "translating — Lorca, Baudelaire, Vazha-Pshavela. A volume of her own verse prepared in "
    "1940 was rejected.",
    "After the German invasion she was evacuated with Mur to Yelabuga, on the Kama, arriving "
    "on 18 August 1941. A journey to Chistopol in search of work and a residence permit "
    "settled nothing. On 31 August she hanged herself. She is buried in the Yelabuga "
    "cemetery; the exact grave is unknown."], size=13)
footer(s, "R")

# 12 — the work: overview ----------------------------------------------------------------
s = spread()
y = heading(s, "L", "Part II", ["The shape", "of the work"])
body(s, "L", y, [
    "Tsvetaeva is usually met as a lyric poet, but the lyric is less than half of what she "
    "wrote. She worked in four forms, and moved between them as her life changed: short "
    "poems in Russia, long poems in Bohemia, prose in Paris.",
    "The constant is the voice. Whatever the genre, the writing is driven by sound and "
    "argument at once, and it is always addressed to someone: a lover, a dead poet, a city, "
    "a child, the reader of a hundred years on."], size=13)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("Four forms")])
rows(s, "R", 1.3, [
    ("LYRIC", "Eleven books and more than a thousand short poems, 1908–1941, most of them "
              "organised into cycles."),
    ("POEMA", "Over a dozen long poems: folk-tale epics, the two love poems of 1924, the "
              "satire The Ratcatcher, the metaphysical poems of 1926–27."),
    ("DRAMA", "Six romantic verse plays of 1918–19 and two classical tragedies, Ariadne and "
              "Phaedra."),
    ("PROSE", "Family memoir, portraits of fellow poets, criticism, diaries — and several "
              "thousand letters, a body of work in themselves."),
], key_w=1.0, size=13, after=14)
footer(s, "L")
footer(s, "R", " ")

# 13 — lyric books ----------------------------------------------------------------------
s = spread()
y = heading(s, "L", "The work · Lyric", ["The lyric", "books"])
rows(s, "L", y, [
    ("1910", "Evening Album (Вечерний альбом)"),
    ("1912", "The Magic Lantern (Волшебный фонарь)"),
    ("1913", "From Two Books (Из двух книг)"),
    ("1913–15", "Juvenilia (Юношеские стихи), unpublished in her lifetime"),
    ("1921–22", "Mileposts (Вёрсты), two books: the poems of 1916 and of 1917–20"),
    ("1917–21", "The Swans' Encampment (Лебединый стан), first printed in Munich in 1957"),
], key_w=1.15, size=12.5, after=7)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("Exile")])
rows(s, "R", 1.3, [
    ("1922", "Separation (Разлука) and Poems to Blok (Стихи к Блоку), Berlin"),
    ("1923", "Psyche (Психея) and Craft (Ремесло), Berlin"),
    ("1928", "After Russia (После России), Paris: the lyrics of 1922–25, her summit as a "
             "lyric poet"),
    ("1930s", "Uncollected cycles: Poems to Pushkin, The Desk, Poems to an Orphan, "
              "Homesickness"),
    ("1938–39", "Poems to Czechia (Стихи к Чехии), her last cycle, written as Czechoslovakia "
                "was dismembered"),
], key_w=1.15, size=12.5, after=10)
footer(s, "L")
footer(s, "R", " ")

# 14 — long poems -------------------------------------------------------------------------
s = spread()
y = heading(s, "L", "The work · Poema", ["The long", "poems"])
body(s, "L", y, [
    "The poema — a long narrative or lyric poem — became her central form in the 1920s. The "
    "early ones are built from Russian folklore: fairy tale, lament, spell and street song, "
    "driven almost wholly by rhythm.",
    "The poems of 1924 turn that energy on a single love affair; those of 1926–27 leave "
    "story behind altogether."], size=13, h=2.3)
rows(s, "L", y + 2.45, [
    ("1920", "The Tsar-Maiden"),
    ("1921", "On a Red Steed"),
    ("1922", "Side Streets; The Swain"),
], size=12.5, after=5)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("Bohemia and France")])
rows(s, "R", 1.3, [
    ("1924", "Poem of the Mountain and Poem of the End — the height and the last hour of a "
             "love affair, set in Prague"),
    ("1925", "The Ratcatcher, a “lyrical satire” on the Pied Piper of Hamelin and on "
             "well-fed complacency of every kind"),
    ("1926", "From the Sea; Attempt at a Room; Poem of the Staircase"),
    ("1927", "New Year's Letter, the elegy for Rilke; Poem of the Air"),
    ("1928–29", "Perekop, on the White Army's last stand in the Crimea"),
    ("1929–36", "Poem about the Tsar's Family (largely lost); The Bus"),
], key_w=1.15, size=12.5, after=10)
footer(s, "L")
footer(s, "R", " ")

# 15 — drama and prose ------------------------------------------------------------------------
s = spread()
y = heading(s, "L", "The work · Stage", ["Verse", "drama"])
body(s, "L", y, [
    "In 1918–19, in hungry Moscow, she wrote a cycle of romantic plays set in the eighteenth "
    "century for her friends at the Vakhtangov studio: Knave of Hearts, The Snowstorm, "
    "Fortuna, The Stone Angel, An Adventure and The Phoenix — the last two about Casanova.",
    "In exile she turned to Greek myth. Ariadne (1924) and Phaedra (1927) were planned as "
    "parts of a trilogy, The Wrath of Aphrodite; the third play was never written."], size=13)
y = heading(s, "R", "The work · Prose", ["Prose of", "the 1930s"])
body(s, "R", y, [
    "“Emigration is making me a prose writer,” she wrote. The prose is a poet's: "
    "compressed, digressive, argued through the sound of words."], size=13, h=1.1)
rows(s, "R", y + 1.2, [
    ("MEMOIR", "Mother and Music; The House at Old Pimen; My Pushkin; The Devil"),
    ("PORTRAITS", "A Living Word about a Living Man (Voloshin); A Captive Spirit (Bely); "
                  "An Otherworldly Evening (Kuzmin); The Tale of Sonechka"),
    ("CRITICISM", "The Poet on the Critic; The Poet and Time; Art in the Light of "
                  "Conscience; Epic and Lyric of Contemporary Russia"),
], key_w=1.35, size=12.5, after=8)
footer(s, "L")
footer(s, "R", " ")

# 16 — poetics ------------------------------------------------------------------------------
s = spread()
y = heading(s, "L", "Reading her", ["How the", "verse works"])
rows(s, "L", y, [
    ("—", "The dash is her signature. It breaks the line, marks a leap of thought and stands "
          "in for the words she leaves out — often the verb."),
    ("—", "Rhythm comes first. Lines are built from heavy stresses and monosyllables, the "
          "metre shifting within a stanza; sentences run over line and stanza breaks."),
    ("—", "Sound makes meaning. Words that share a root or a sound are set side by side until "
          "the likeness becomes an argument."),
    ("—", "Registers collide: church Slavonic and street speech, lullaby and spell, the "
          "high ode and the proverb."),
], key_w=0.45, size=12.5, after=8)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("What she returns to")])
rows(s, "R", 1.3, [
    ("POET", "The poet as a being apart, answerable to the gift and to no camp, party or "
             "period."),
    ("LOVE", "Love as separation: the meeting that fails, the absent addressee, the letter "
             "in place of the person."),
    ("BEING", "Bytie against byt — being against the grind of daily life, which she knew "
              "at its hardest."),
    ("PLACE", "Moscow, Russia lost, and the homelessness of exile."),
    ("MYTH", "Psyche, Orpheus and Eurydice, the Sibyl, Phaedra — and the poets she "
             "addressed: Pushkin, Blok, Akhmatova, Pasternak, Rilke."),
], key_w=0.95, size=12.5, after=9)
footer(s, "L")
footer(s, "R", " ")

# 17 — poems to begin with ------------------------------------------------------------------
s = spread()
y = heading(s, "L", "A short reading list", ["Poems to", "begin with"])
rows(s, "L", y, [
    ("1913", "“To my poems, written so early…”"),
    ("1915", "“I like it that you are not sick with me”"),
    ("1916", "Poems about Moscow; Insomnia; Poems to Blok"),
    ("1920", "“Some are made of stone, some of clay…”"),
    ("1923", "Wires; Poets"),
    ("1924", "An Attempt at Jealousy; Poem of the End"),
    ("1934", "“Homesickness! That long-exposed fraud…”"),
    ("1939", "Poems to Czechia: “I refuse to be”"),
], size=12.5, after=5)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("In her own words")])
quote(s, "R", 1.4,
      ["Моим стихам, как драгоценным винам,", "Настанет свой черёд."],
      ["For my poems, as for precious wines,", "the time will come."],
      "Koktebel, May 1913 · written at twenty")
body(s, "R", 3.75, [
    "The prophecy took half a century to come true. The same poem describes verses "
    "“scattered in the dust of bookshops, where no one bought them and no one buys them” "
    "— an exact account of her standing at her death.",
    "The 1915 lyric, set to music by Mikael Tariverdiev for the film The Irony of Fate "
    "(1975), is today one of the best-known songs in Russian."], size=13)
footer(s, "L")
footer(s, "R", " ")

# 18 — legacy ------------------------------------------------------------------------------
s = spread()
y = heading(s, "L", "After 1941", ["Afterlife", "and legacy"])
body(s, "L", y, [
    "Sergei Efron was shot in October 1941. Mur was killed at the front in 1944, aged "
    "nineteen. Ariadna survived sixteen years of camps and exile, was rehabilitated in 1955, "
    "and gave the rest of her life to her mother's archive.",
    "Anastasia Tsvetaeva, also a survivor of the camps, lived until 1993 and wrote the "
    "family's memoirs.",
    "Joseph Brodsky, who devoted two major essays to her, held that she was the foremost "
    "poet of the twentieth century."], size=13)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("The return of the work")])
rows(s, "R", 1.3, [
    ("1956", "Her poems reappear in the USSR, in the almanac Literary Moscow"),
    ("1961", "First Soviet volume of selected poems"),
    ("1965", "The large scholarly edition in the Poet's Library series"),
    ("1971", "Elaine Feinstein's Selected Poems brings her into English"),
    ("1973", "Shostakovich, Six Poems of Marina Tsvetaeva, Op. 143"),
    ("1982", "Minor planet 3511 Tsvetaeva is discovered and named for her"),
    ("1992", "Centenary; the house-museum opens on Borisoglebsky Lane, Moscow"),
], size=12.5, after=9)
footer(s, "L")
footer(s, "R", " ")

# 19 — further reading and credits -----------------------------------------------------------
s = spread()
text(s, MARGIN, 0.86, PAGE_W, 0.22, [label("Further reading")])
body(s, "L", 1.3, [
    "Simon Karlinsky, Marina Tsvetaeva: The Woman, Her World and Her Poetry (Cambridge, 1985)",
    "Viktoria Schweitzer, Tsvetaeva (1992)",
    "Lily Feiler, Marina Tsvetaeva: The Double Beat of Heaven and Hell (1994)",
    "Irma Kudrova, The Death of a Poet: The Last Days of Marina Tsvetaeva (2004)",
    "Anna Saakyants, Марина Цветаева: Жизнь и творчество (1997)",
    "Joseph Brodsky, “A Poet and Prose” and “Footnote to a Poem”, in Less Than One (1986)",
    "Марина Цветаева, Собрание сочинений в семи томах (Москва, 1994–95)",
], size=12)
text(s, PAGE_X["R"], 0.86, PAGE_W, 0.22, [label("Photographs")])
body(s, "R", 1.3, [
    "Cover: Marina Tsvetaeva, 1925, by Pierre Choumoff (Pyotr Shumov)",
    "04: Anastasia and Marina Tsvetaeva, 1905, photographer unknown",
    "05: Koktebel, 1911, by Maximilian Voloshin",
    "06: Marina Tsvetaeva, 1913, photographer unknown",
    "07: Marina Tsvetaeva, 1917, photographer unknown",
    "08: Portrait by Elizaveta Kruglikova, 1922",
    "09: Marina Tsvetaeva, 1926, by Pierre Choumoff",
    "11: Marina Tsvetaeva, 1939, photographer unknown",
    {"t": "All images are in the public domain and were taken from Wikimedia Commons. "
          "Translations of quoted lines are the compiler's own.", "color": MUTED, "before": 8},
], size=12)
footer(s, "L")
footer(s, "R", " ")

prs.save(OUT)
print("saved", OUT.name, "slides:", len(prs.slides))
if "--keys" in sys.argv:
    keys = {k: k for k in SEEN if any(c.isalpha() for c in k)}
    (HERE / "i18n").mkdir(exist_ok=True)
    (HERE / "i18n" / "en.json").write_text(json.dumps(keys, ensure_ascii=False, indent=1), encoding="utf-8")
    print("keys:", len(keys))
for s in MISSING:
    print("UNTRANSLATED:", s[:70])
