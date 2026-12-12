"""Download the photographs used in the deck from Wikimedia Commons (originals)."""
import json
import pathlib
import time
import urllib.parse
import urllib.request

OUT = pathlib.Path(__file__).parent / "images"
UA = {"User-Agent": "TsvetaevaDeck/1.0 (educational presentation)"}
FILES = {
    "cover_1925.jpg": "Марина Цветаева (1925).jpg",
    "sisters_1905.jpg": "Анастасия и Марина Цветаевы, 1905.jpg",
    "koktebel_1911.jpg": "Marina Tsvetaeva by Max Voloshin 1911.jpeg",
    "portrait_1913.jpg": "Marina Tsvetaeva (1913).jpg",
    "portrait_1917.jpg": "Марина Цветаева 1917.jpg",
    "kruglikova_1922.jpg": "Елизавета Кругликова. Марина Цветаева. 1922.jpg",
    "paris_1926.jpg": "Tsvetaeva Chomoff 1926.jpg",
    "portrait_1939.jpg": "Марина Цветаева (1939).jpg",
}


def get(url):
    for attempt in range(5):
        try:
            return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read()
        except urllib.error.HTTPError as err:
            if err.code != 429:
                raise
            time.sleep(15 * (attempt + 1))
    raise RuntimeError("rate limited: " + url)


OUT.mkdir(exist_ok=True)
for name, title in FILES.items():
    target = OUT / name
    if target.exists():
        continue
    api = ("https://commons.wikimedia.org/w/api.php?action=query&format=json&prop=imageinfo"
           "&iiprop=url&titles=" + urllib.parse.quote("File:" + title))
    pages = json.loads(get(api))["query"]["pages"]
    url = next(iter(pages.values()))["imageinfo"][0]["url"]
    time.sleep(3)
    data = get(url)
    target.write_bytes(data)
    print(name, len(data))
    time.sleep(3)
