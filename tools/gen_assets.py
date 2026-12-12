#!/usr/bin/env python3
"""Generates every texture, sound and data file of Iron Path. Run from the repository root:

    python3 tools/gen_assets.py

Needs Pillow, numpy, ffmpeg (libvorbis) and, for the judge's voice commands, espeak-ng.
"""
import json
import os
import random
import shutil
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/ironpath")
DATA = os.path.join(ROOT, "src/main/resources/data")
rng = random.Random(7)
nrng = np.random.default_rng(7)


def path(base, *parts):
    p = os.path.join(base, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def write_json(base, rel, obj):
    with open(path(base, rel), "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(c, k):
    return tuple(clamp(v * k) for v in c[:3]) + ((c[3],) if len(c) > 3 else ())


# --- equipment materials ---------------------------------------------------------------------------------

def noise_tile(size, base, jitter, streak=None):
    img = Image.new("RGBA", (size, size))
    px = img.load()
    for y in range(size):
        row = rng.uniform(-1, 1) if streak == "h" else 0
        for x in range(size):
            col = 0
            n = rng.uniform(-jitter, jitter) + row * jitter * 1.5 + col
            px[x, y] = tuple(clamp(v + n) for v in base) + (255,)
    return img


def material_textures():
    out = lambda name: path(ASSETS, "textures/equipment", name + ".png")

    frame = noise_tile(32, (34, 35, 40), 3)
    d = ImageDraw.Draw(frame)
    for i in range(0, 32, 8):
        d.line([(i, 0), (i, 31)], fill=(46, 47, 53, 255))
        d.point((i + 4, 4 + (i % 16)), fill=(20, 20, 24, 255))
    frame.save(out("frame"))

    red = noise_tile(32, (178, 30, 34), 5)
    d = ImageDraw.Draw(red)
    for i in range(0, 32, 8):
        d.line([(i, 0), (i, 31)], fill=(205, 48, 50, 255))
    red.save(out("frame_red"))

    chrome = Image.new("RGBA", (32, 32))
    px = chrome.load()
    for y in range(32):
        for x in range(32):
            knurl = ((x + y) % 4 == 0) or ((x - y) % 4 == 0)
            band = 205 + 30 * np.sin(y / 32 * 2 * np.pi)
            v = band - (38 if knurl else 0) + rng.uniform(-4, 4)
            px[x, y] = (clamp(v), clamp(v + 2), clamp(v + 6), 255)
    chrome.save(out("chrome"))

    noise_tile(32, (168, 172, 178), 5, "h").save(out("steel"))

    rubber = noise_tile(32, (24, 24, 26), 3)
    px = rubber.load()
    for _ in range(46):
        x, y = rng.randrange(32), rng.randrange(32)
        px[x, y] = rng.choice([(70, 70, 76, 255), (120, 40, 40, 255), (52, 52, 58, 255), (90, 90, 96, 255)])
    rubber.save(out("rubber"))

    pad = noise_tile(32, (28, 28, 31), 2)
    d = ImageDraw.Draw(pad)
    for i in (3, 28):
        for x in range(0, 32, 3):
            d.point((x, i), fill=(170, 40, 40, 255))
    for y in range(0, 32, 2):
        for x in range(y % 4, 32, 4):
            d.point((x, y), fill=(36, 36, 40, 255))
    pad.save(out("pad"))

    wood = Image.new("RGBA", (32, 32))
    px = wood.load()
    for y in range(32):
        for x in range(32):
            grain = 10 * np.sin(x * 0.9 + 3 * np.sin(y * 0.17)) + rng.uniform(-5, 5)
            seam = -30 if y % 16 == 0 else 0
            px[x, y] = (clamp(196 + grain + seam), clamp(158 + grain * 0.8 + seam), clamp(104 + grain * 0.5 + seam), 255)
    wood.save(out("wood"))

    stack = noise_tile(32, (52, 54, 60), 3)
    d = ImageDraw.Draw(stack)
    for y in range(0, 32, 4):
        d.line([(0, y), (31, y)], fill=(18, 18, 20, 255))
        d.line([(0, y + 1), (31, y + 1)], fill=(84, 86, 94, 255))
    for x in range(4, 32, 16):
        d.rectangle([x, 10, x + 5, 13], fill=(226, 226, 226, 255))
    stack.save(out("stack"))

    noise_tile(32, (18, 18, 20), 3).save(out("cable"))
    noise_tile(32, (238, 238, 232), 9).save(out("chalk"))

    grip = noise_tile(32, (16, 16, 18), 2)
    px = grip.load()
    for y in range(32):
        for x in range(32):
            if (x + y) % 4 == 0 and (x - y) % 4 == 0:
                px[x, y] = (58, 58, 62, 255)
    grip.save(out("grip"))

    db = noise_tile(32, (30, 30, 33), 3)
    d = ImageDraw.Draw(db)
    for y in range(0, 32, 8):
        d.line([(0, y), (31, y)], fill=(66, 66, 72, 255))
    d.rectangle([12, 12, 19, 19], fill=(150, 152, 158, 255))
    db.save(out("dumbbell"))

    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 11)
    except OSError:
        font = ImageFont.load_default()
    plates = {
        "plate_25": ((196, 30, 34), "25"), "plate_20": ((30, 72, 190), "20"), "plate_15": ((232, 190, 34), "15"),
        "plate_10": ((38, 146, 64), "10"), "plate_5": ((232, 232, 232), "5"), "plate_2_5": ((44, 44, 48), "2.5"),
        "plate_1_25": ((176, 180, 186), "1.25"),
    }
    for name, (color, label) in plates.items():
        s = 64
        img = Image.new("RGBA", (s, s), color + (255,))
        d = ImageDraw.Draw(img)
        d.ellipse([3, 3, s - 4, s - 4], outline=shade(color, 0.62) + (255,), width=2)
        d.ellipse([9, 9, s - 10, s - 10], outline=shade(color, 1.25) + (255,), width=1)
        d.ellipse([19, 19, s - 20, s - 20], fill=shade(color, 0.8) + (255,), outline=shade(color, 0.55) + (255,))
        d.ellipse([24, 24, s - 25, s - 25], fill=(188, 190, 196, 255), outline=(120, 122, 128, 255))
        d.ellipse([29, 29, s - 30, s - 30], fill=(70, 72, 78, 255))
        ink = (20, 20, 22, 255) if sum(color) > 480 else (245, 245, 245, 255)
        for cy in (13, 51):
            w = d.textlength(label, font=font)
            d.text((s / 2 - w / 2, cy - 7), label, font=font, fill=ink)
        px = img.load()
        for y in range(s):
            for x in range(s):
                r, g, b, a = px[x, y]
                n = rng.uniform(-5, 5)
                px[x, y] = (clamp(r + n), clamp(g + n), clamp(b + n), 255)
        img.save(out(name))


# --- NPC skins -------------------------------------------------------------------------------------------

def box_faces(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h),
    }


def fill(img, rect, color, rows=None):
    x0, y0, w, h = rect
    px = img.load()
    for y in range(h):
        if rows and not (rows[0] <= y < rows[1]):
            continue
        for x in range(w):
            k = 1.0 + rng.uniform(-0.035, 0.035) - 0.05 * (x in (0, w - 1))
            px[x0 + x, y0 + y] = shade(color, k)[:3] + (255,)


def skin(name, tone, hair, top, top_style, bottom, bottom_len, shoes, hair_len=3, beard=None, accent=None):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    head = box_faces(0, 0, 8, 8, 8)
    for f in head.values():
        fill(img, f, tone)
    fill(img, head["top"], hair)
    fill(img, head["back"], hair, (0, min(8, hair_len + 3)))
    fill(img, head["left"], hair, (0, hair_len))
    fill(img, head["right"], hair, (0, hair_len))
    fill(img, head["front"], hair, (0, max(1, hair_len - 1)))
    px = img.load()
    fx, fy = head["front"][0], head["front"][1]
    for ex in (1, 5):
        px[fx + ex, fy + 4] = (240, 240, 240, 255)
        px[fx + ex + 1, fy + 4] = (48, 36, 30, 255)
        px[fx + ex, fy + 3] = shade(hair, 0.8)[:3] + (255,)
        px[fx + ex + 1, fy + 3] = shade(hair, 0.8)[:3] + (255,)
    px[fx + 3, fy + 5] = shade(tone, 0.86)[:3] + (255,)
    px[fx + 4, fy + 5] = shade(tone, 0.86)[:3] + (255,)
    px[fx + 3, fy + 6] = (150, 80, 76, 255)
    px[fx + 4, fy + 6] = (150, 80, 76, 255)
    if beard:
        for x in range(1, 7):
            px[fx + x, fy + 7] = beard + (255,)
        for x in (1, 2, 5, 6):
            px[fx + x, fy + 6] = beard + (255,)

    body = box_faces(16, 16, 8, 12, 4)
    for key, f in body.items():
        fill(img, f, top)
    fill(img, body["bottom"], bottom)
    for key in ("front", "back", "left", "right"):
        fill(img, body[key], bottom, (10, 12))
    bx, by = body["front"][0], body["front"][1]
    if top_style == "tank":
        for key in ("front", "back"):
            x0, y0 = body[key][0], body[key][1]
            for y in range(3):
                for x in (0, 7):
                    px[x0 + x, y0 + y] = tone + (255,)
            for x in (3, 4):
                px[x0 + x, y0] = tone + (255,)
        for key in ("left", "right"):
            fill(img, body[key], tone, (0, 4))
    if top_style == "blazer":
        for y in range(8):
            px[bx + 3, by + y] = (238, 238, 238, 255)
            px[bx + 4, by + y] = (238, 238, 238, 255)
        for y in range(1, 6):
            px[bx + 3 + (y % 2), by + y] = (150, 26, 30, 255)
    if accent:
        for x in range(2, 6):
            px[bx + x, by + 4] = accent + (255,)
            px[bx + x, by + 5] = accent + (255,)

    sleeve = {"tank": 0, "tee": 4, "polo": 4, "blazer": 11, "long": 11}[top_style]
    for u, v in ((40, 16), (32, 48)):
        arm = box_faces(u, v, 4, 12, 4)
        for f in arm.values():
            fill(img, f, tone)
        if sleeve:
            fill(img, arm["top"], top)
            for key in ("front", "back", "left", "right"):
                fill(img, arm[key], top, (0, sleeve))
        if top_style == "blazer":
            for key in ("front", "back", "left", "right"):
                fill(img, arm[key], (238, 238, 238), (11, 12))
    for u, v in ((0, 16), (16, 48)):
        leg = box_faces(u, v, 4, 12, 4)
        for f in leg.values():
            fill(img, f, tone)
        fill(img, leg["top"], bottom)
        for key in ("front", "back", "left", "right"):
            fill(img, leg[key], bottom, (0, bottom_len))
            fill(img, leg[key], (236, 236, 236), (9, 10))
            fill(img, leg[key], shoes, (10, 12))
        fill(img, leg["bottom"], shade(shoes, 0.6))
    img.save(path(ASSETS, "textures/entity/npc", name + ".png"))


def npc_skins():
    light, tan, brown, dark, pale = (236, 188, 160), (214, 160, 122), (150, 100, 70), (98, 64, 46), (244, 206, 184)
    skin("coach", tan, (60, 60, 64), (176, 30, 34), "polo", (26, 26, 30), 12, (240, 240, 240), 2, beard=(70, 70, 74), accent=(240, 240, 240))
    skin("reception", light, (120, 70, 36), (30, 30, 34), "polo", (30, 30, 34), 12, (200, 40, 44), 5, accent=(200, 40, 44))
    skin("judge_a", dark, (20, 20, 22), (28, 34, 64), "blazer", (28, 34, 64), 12, (20, 20, 22), 2)
    skin("judge_b", pale, (214, 196, 150), (28, 34, 64), "blazer", (28, 34, 64), 12, (20, 20, 22), 4)
    skin("judge_c", light, (24, 24, 28), (28, 34, 64), "blazer", (28, 34, 64), 12, (20, 20, 22), 3)
    skin("lifter_ron", tan, (40, 30, 26), (22, 22, 24), "tank", (60, 60, 66), 5, (30, 30, 32), 1, beard=(40, 30, 26))
    skin("lifter_lena", pale, (226, 190, 110), (150, 40, 110), "tank", (26, 26, 30), 10, (240, 240, 240), 6)
    skin("lifter_dmitri", light, (150, 110, 70), (200, 30, 34), "tee", (22, 22, 26), 6, (250, 250, 250), 2, beard=(130, 95, 60))
    skin("lifter_jax", brown, (20, 20, 22), (40, 170, 200), "tee", (40, 40, 46), 5, (230, 120, 30), 3)
    skin("lifter_sora", light, (18, 18, 22), (240, 240, 240), "tank", (30, 60, 140), 5, (20, 20, 22), 4)
    skin("lifter_hank", pale, (190, 190, 194), (110, 110, 116), "tee", (40, 60, 40), 6, (90, 60, 40), 2, beard=(200, 200, 204))
    skin("lifter_priya", brown, (22, 18, 18), (240, 150, 30), "tank", (60, 30, 90), 10, (240, 240, 240), 7)
    skin("spectator_a", light, (110, 70, 40), (60, 110, 60), "long", (50, 70, 120), 12, (60, 50, 40), 3)
    skin("spectator_b", dark, (20, 20, 22), (230, 200, 60), "long", (40, 40, 44), 12, (240, 240, 240), 2)


# --- item and block textures -----------------------------------------------------------------------------

def item_textures():
    def canvas():
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        return img, ImageDraw.Draw(img)

    img, d = canvas()
    d.rectangle([5, 4, 10, 14], fill=(226, 226, 232, 255), outline=(60, 60, 66, 255))
    d.rectangle([6, 8, 9, 13], fill=(228, 196, 150, 255))
    d.rectangle([4, 2, 11, 4], fill=(190, 30, 34, 255), outline=(110, 16, 20, 255))
    d.rectangle([7, 0, 8, 1], fill=(110, 16, 20, 255))
    d.line([(6, 6), (9, 6)], fill=(190, 30, 34, 255))
    img.save(path(ASSETS, "textures/item/protein_shake.png"))

    img, d = canvas()
    d.rectangle([2, 1, 13, 14], fill=(44, 44, 50, 255), outline=(16, 16, 18, 255))
    d.rectangle([2, 1, 4, 14], fill=(176, 30, 34, 255))
    d.rectangle([6, 4, 11, 6], fill=(232, 232, 232, 255))
    d.line([(6, 9), (11, 9)], fill=(120, 120, 128, 255))
    d.line([(6, 11), (10, 11)], fill=(120, 120, 128, 255))
    img.save(path(ASSETS, "textures/item/training_log.png"))

    for name, c in (("medal_bronze", (184, 112, 60)), ("medal_silver", (196, 200, 208)), ("medal_gold", (242, 196, 48))):
        img, d = canvas()
        d.polygon([(4, 0), (7, 0), (9, 7), (6, 7)], fill=(176, 30, 34, 255))
        d.polygon([(11, 0), (8, 0), (6, 7), (9, 7)], fill=(30, 60, 160, 255))
        d.ellipse([3, 6, 12, 15], fill=c + (255,), outline=shade(c, 0.55) + (255,))
        d.ellipse([5, 8, 10, 13], outline=shade(c, 1.25) + (255,))
        d.point((7, 10), fill=shade(c, 0.6) + (255,))
        d.point((8, 11), fill=shade(c, 0.6) + (255,))
        img.save(path(ASSETS, "textures/item", name + ".png"))

    img, d = canvas()
    gold, dark = (242, 196, 48, 255), (150, 110, 20, 255)
    d.rectangle([4, 1, 11, 7], fill=gold, outline=dark)
    d.rectangle([1, 2, 3, 5], outline=dark)
    d.rectangle([12, 2, 14, 5], outline=dark)
    d.rectangle([7, 8, 8, 11], fill=gold)
    d.rectangle([4, 12, 11, 14], fill=(60, 40, 30, 255), outline=(30, 20, 14, 255))
    d.line([(6, 3), (6, 5)], fill=(255, 240, 170, 255))
    img.save(path(ASSETS, "textures/item/champion_trophy.png"))

    floor = noise_tile(16, (30, 30, 33), 3)
    px = floor.load()
    for _ in range(22):
        px[rng.randrange(16), rng.randrange(16)] = rng.choice([(74, 74, 80, 255), (120, 44, 44, 255), (56, 56, 62, 255)])
    floor.save(path(ASSETS, "textures/block/rubber_floor.png"))

    side = noise_tile(16, (70, 84, 104), 3)
    side.save(path(ASSETS, "textures/block/locker_side.png"))
    front = noise_tile(16, (84, 100, 124), 3)
    d = ImageDraw.Draw(front)
    d.rectangle([0, 0, 15, 15], outline=(44, 54, 70, 255))
    d.line([(8, 0), (8, 15)], fill=(44, 54, 70, 255))
    for x0 in (2, 10):
        for y in (3, 5, 7):
            d.line([(x0, y), (x0 + 3, y)], fill=(40, 48, 62, 255))
        d.rectangle([x0 + 3, 10, x0 + 4, 12], fill=(210, 210, 216, 255))
    front.save(path(ASSETS, "textures/block/locker_front.png"))
    noise_tile(16, (34, 35, 40), 3).save(path(ASSETS, "textures/block/equipment_particle.png"))

    icon = Image.new("RGBA", (128, 128), (24, 24, 28, 255))
    d = ImageDraw.Draw(icon)
    d.rectangle([0, 0, 127, 10], fill=(176, 30, 34, 255))
    d.rectangle([14, 60, 114, 68], fill=(200, 204, 210, 255))
    for x, w, h, c in ((22, 10, 64, (196, 30, 34)), (34, 8, 52, (30, 72, 190)), (96, 10, 64, (196, 30, 34)), (86, 8, 52, (30, 72, 190))):
        d.rectangle([x, 64 - h // 2, x + w, 64 + h // 2], fill=c + (255,), outline=shade(c, 0.6) + (255,))
    icon.save(path(ASSETS, "icon.png"))


# --- sounds ----------------------------------------------------------------------------------------------

SR = 44100


def t(seconds):
    return np.arange(int(SR * seconds)) / SR


def bandpass(x, lo, hi):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    mask = 1 / (1 + (lo / np.maximum(f, 1)) ** 6) * 1 / (1 + (f / hi) ** 6)
    return np.fft.irfft(spec * mask, len(x))


def metal(dur, partials, decay, click=0.4):
    x = t(dur)
    y = np.zeros_like(x)
    for i, f in enumerate(partials):
        y += np.sin(2 * np.pi * f * x + nrng.uniform(0, 6)) * np.exp(-x / (decay / (1 + i * 0.35))) / (1 + i * 0.5)
    n = nrng.normal(0, 1, len(x)) * np.exp(-x / 0.008) * click
    return y + bandpass(n, 1500, 9000) * 4


def place(total, parts):
    y = np.zeros(int(SR * total))
    for offset, sig, gain in parts:
        i = int(SR * offset)
        seg = sig[: len(y) - i]
        y[i:i + len(seg)] += seg * gain
    return y


def thud(dur, freq, decay):
    x = t(dur)
    return np.sin(2 * np.pi * freq * x * (1 + 0.6 * np.exp(-x / 0.03))) * np.exp(-x / decay)


def voice(dur, f0, f1, formants, breath=0.25):
    x = t(dur)
    pitch = f0 + (f1 - f0) * x / dur + 3 * np.sin(2 * np.pi * 5.5 * x)
    phase = 2 * np.pi * np.cumsum(pitch) / SR
    src = sum(np.sin(phase * k) / k for k in range(1, 30))
    src += nrng.normal(0, 1, len(x)) * breath
    y = sum(bandpass(src, f * 0.8, f * 1.25) * g for f, g in formants)
    env = np.minimum(1, x / 0.05) * np.minimum(1, (dur - x) / (dur * 0.45))
    return y * env


def save(name, y, peak=0.85):
    y = y / (np.max(np.abs(y)) + 1e-9) * peak
    fade = min(len(y) // 4, 400)
    y[-fade:] *= np.linspace(1, 0, fade)
    tmp = tempfile.NamedTemporaryFile(suffix=".wav", delete=False).name
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((y * 32767).astype(np.int16).tobytes())
    out = path(ASSETS, "sounds", name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    os.remove(tmp)


def speak(name, text):
    if not shutil.which("espeak-ng"):
        save(name, metal(0.5, [660, 990], 0.2))
        return
    tmp = tempfile.NamedTemporaryFile(suffix=".wav", delete=False).name
    subprocess.run(["espeak-ng", "-v", "en-us", "-s", "135", "-p", "28", "-a", "200", "-w", tmp, text], check=True)
    out = path(ASSETS, "sounds", name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-af",
                    "highpass=f=180,lowpass=f=3800,aecho=0.8:0.7:55|110:0.32|0.2,volume=2.2", "-ac", "1", "-ar", "44100",
                    "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    os.remove(tmp)


def sounds():
    iron = [412, 987, 1630, 2475, 3320, 4410]
    save("plate_clank1", metal(0.6, iron, 0.22))
    save("plate_clank2", metal(0.6, [f * 1.12 for f in iron], 0.18))
    save("plate_rattle1", place(0.7, [(0, metal(0.4, iron, 0.1), 0.7), (0.07, metal(0.4, [f * 1.2 for f in iron], 0.08), 0.5),
                                      (0.16, metal(0.4, [f * 0.9 for f in iron], 0.07), 0.3)]), 0.6)
    save("plate_rattle2", place(0.7, [(0, metal(0.4, [f * 1.1 for f in iron], 0.09), 0.6), (0.1, metal(0.4, iron, 0.08), 0.45)]), 0.6)
    save("bar_rack", place(0.8, [(0, thud(0.4, 95, 0.07), 1.0), (0.005, metal(0.6, [310, 760, 1340, 2100], 0.16), 0.8),
                                 (0.09, metal(0.4, iron, 0.09), 0.35)]))
    save("bar_unrack", place(0.7, [(0, bandpass(nrng.normal(0, 1, int(SR * 0.18)), 900, 5000) * np.linspace(1, 0, int(SR * 0.18)), 0.25),
                                   (0.1, metal(0.5, [340, 820, 1500, 2300], 0.14), 0.7)]), 0.7)
    drop_noise = bandpass(nrng.normal(0, 1, int(SR * 0.5)), 40, 600) * np.exp(-t(0.5) / 0.06)
    save("bar_drop", place(1.1, [(0, thud(0.6, 58, 0.14), 1.2), (0, drop_noise, 0.9), (0.02, metal(0.7, iron, 0.2), 0.45),
                                 (0.21, thud(0.3, 62, 0.08), 0.35), (0.22, metal(0.4, iron, 0.1), 0.2)]), 0.95)
    for i, (f0, f1) in enumerate(((128, 100), (112, 92), (140, 104))):
        save("grunt%d" % (i + 1), voice(0.55 + 0.1 * i, f0, f1, [(640, 1.0), (1090, 0.6), (2400, 0.2)], 0.5), 0.8)
    for i in range(2):
        x = t(0.7)
        save("exhale%d" % (i + 1), bandpass(nrng.normal(0, 1, len(x)), 700 + 200 * i, 3600) * np.minimum(1, x / 0.06) * np.exp(-x / 0.22), 0.5)
    save("fail", place(1.5, [(0, voice(1.1, 150, 84, [(600, 1.0), (1000, 0.7), (2300, 0.2)], 0.7), 1.0),
                             (0.8, bandpass(nrng.normal(0, 1, int(SR * 0.6)), 600, 3200) * np.exp(-t(0.6) / 0.2), 0.3)]), 0.85)
    puff = bandpass(nrng.normal(0, 1, int(SR * 0.5)), 2500, 9000) * np.minimum(1, t(0.5) / 0.03) * np.exp(-t(0.5) / 0.12)
    save("chalk", place(0.9, [(0, puff, 0.6), (0.2, thud(0.15, 180, 0.03), 0.5), (0.33, thud(0.15, 170, 0.03), 0.45), (0.33, puff, 0.4)]), 0.6)
    save("stack_clack", place(0.5, [(0, metal(0.3, [290, 730, 1280, 1900], 0.06, 0.8), 1.0), (0.05, metal(0.3, [330, 800, 1400], 0.05, 0.5), 0.5)]), 0.75)
    x = t(3.2)
    crowd = bandpass(nrng.normal(0, 1, len(x)), 350, 3200)
    swell = np.minimum(1, x / 0.35) * np.exp(-np.maximum(0, x - 1.2) / 0.9)
    wobble = 1 + 0.35 * np.sin(2 * np.pi * 7 * x + 3 * np.sin(2 * np.pi * 0.8 * x))
    claps = np.zeros_like(x)
    for _ in range(260):
        i = nrng.integers(0, len(x) - 400)
        claps[i:i + 300] += nrng.normal(0, 1, 300) * np.exp(-np.arange(300) / 40) * swell[i]
    whoop = voice(0.9, 380, 620, [(700, 1.0), (1400, 0.6)], 0.2)
    save("crowd_cheer", place(3.2, [(0, crowd * swell * wobble, 1.0), (0, bandpass(claps, 900, 6000), 0.5), (0.25, whoop, 0.35)]), 0.8)
    x = t(1.8)
    aww = sum(voice(1.6, f, f * 0.72, [(520, 1.0), (900, 0.5)], 0.6) for f in (150, 190, 232, 121))
    save("crowd_aww", place(1.8, [(0, aww, 1.0), (0, bandpass(nrng.normal(0, 1, len(x)), 300, 1800) * np.exp(-x / 0.6), 2.0)]), 0.7)
    x = t(1.4)
    save("good_lift_bell", sum(np.sin(2 * np.pi * f * x) * np.exp(-x / d) * g for f, d, g in ((880, 0.5, 1), (1760, 0.3, 0.5), (2640, 0.2, 0.3), (3520, 0.1, 0.2))), 0.7)
    x = t(0.7)
    buzz = np.sign(np.sin(2 * np.pi * 148 * x)) + 0.5 * np.sign(np.sin(2 * np.pi * 222 * x))
    save("no_lift_buzzer", bandpass(buzz, 100, 2600) * np.minimum(1, x / 0.01) * np.minimum(1, (0.7 - x) / 0.05), 0.6)
    for name, text in (("cmd_squat", "Squat!"), ("cmd_start", "Start!"), ("cmd_press", "Press!"), ("cmd_rack", "Rack!"),
                       ("cmd_down", "Down!"), ("voice_good_lift", "Good lift!"), ("voice_no_lift", "No lift.")):
        speak(name, text)

    def ev(files, subtitle):
        return {"subtitle": subtitle, "sounds": ["ironpath:" + f for f in files]}

    write_json(ASSETS, "sounds.json", {
        "plate_clank": ev(["plate_clank1", "plate_clank2"], "Plates clank"),
        "plate_rattle": ev(["plate_rattle1", "plate_rattle2"], "Plates rattle"),
        "bar_rack": ev(["bar_rack"], "Bar racked"),
        "bar_unrack": ev(["bar_unrack"], "Bar unracked"),
        "bar_drop": ev(["bar_drop"], "Barbell hits the floor"),
        "grunt": ev(["grunt1", "grunt2", "grunt3"], "Lifter grunts"),
        "exhale": ev(["exhale1", "exhale2"], "Lifter exhales"),
        "fail": ev(["fail"], "Lifter fails a rep"),
        "chalk": ev(["chalk"], "Hands chalked"),
        "stack_clack": ev(["stack_clack"], "Weight stack clacks"),
        "crowd_cheer": ev(["crowd_cheer"], "Crowd cheers"),
        "crowd_aww": ev(["crowd_aww"], "Crowd groans"),
        "good_lift_bell": ev(["good_lift_bell"], "White lights"),
        "no_lift_buzzer": ev(["no_lift_buzzer"], "Red lights"),
        "cmd_squat": ev(["cmd_squat"], "Judge: Squat"),
        "cmd_start": ev(["cmd_start"], "Judge: Start"),
        "cmd_press": ev(["cmd_press"], "Judge: Press"),
        "cmd_rack": ev(["cmd_rack"], "Judge: Rack"),
        "cmd_down": ev(["cmd_down"], "Judge: Down"),
        "voice_good_lift": ev(["voice_good_lift"], "Judge: Good lift"),
        "voice_no_lift": ev(["voice_no_lift"], "Judge: No lift"),
    })


# --- json ------------------------------------------------------------------------------------------------

STATIONS = {
    "power_rack": "Power Rack", "bench_press": "Bench Press Station", "deadlift_platform": "Deadlift Platform",
    "power_tower": "Power Tower", "dumbbell_rack": "Dumbbell Rack", "cable_tower": "Cable Tower",
    "lat_machine": "Lat Pulldown Machine", "competition_rack": "Competition Rack",
}
DECOR = {"chalk_bowl": "Chalk Bowl", "plate_tree": "Plate Tree"}
ITEMS = {"protein_shake": "Protein Shake", "training_log": "Training Log", "medal_bronze": "Bronze Medal",
         "medal_silver": "Silver Medal", "medal_gold": "Gold Medal", "champion_trophy": "World Champion Trophy"}


def display(scale, drop):
    s = [scale] * 3
    small = [scale * 0.7] * 3
    return {
        "gui": {"rotation": [30, 225, 0], "translation": [0, drop, 0], "scale": s},
        "ground": {"translation": [0, 2, 0], "scale": small},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, drop, 0], "scale": s},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": small},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": small},
    }


def json_files():
    lang = {"itemGroup.ironpath": "Iron Path", "entity.ironpath.gym_npc": "Gym Member", "key.ironpath.log": "Open Training Log",
            "key.categories.ironpath": "Iron Path", "block.ironpath.rubber_floor": "Rubber Gym Floor",
            "block.ironpath.locker": "Locker", "block.ironpath.station_part": "Gym Equipment"}
    write_json(ASSETS, "models/block/equipment.json", {"textures": {"particle": "ironpath:block/equipment_particle"}})
    for name, label in {**STATIONS, **DECOR, "station_part": "Gym Equipment"}.items():
        lang["block.ironpath." + name] = label
        write_json(ASSETS, "blockstates/%s.json" % name, {"variants": {"": {"model": "ironpath:block/equipment"}}})
        if name == "station_part":
            continue
        big = name in STATIONS
        write_json(ASSETS, "models/item/%s.json" % name, {"parent": "minecraft:builtin/entity",
                   "textures": {"particle": "ironpath:block/equipment_particle"}, "display": display(0.3 if big else 0.62, -4 if big else -2)})
    write_json(ASSETS, "blockstates/rubber_floor.json", {"variants": {"": {"model": "ironpath:block/rubber_floor"}}})
    write_json(ASSETS, "models/block/rubber_floor.json", {"parent": "minecraft:block/cube_all", "textures": {"all": "ironpath:block/rubber_floor"}})
    write_json(ASSETS, "models/item/rubber_floor.json", {"parent": "ironpath:block/rubber_floor"})
    write_json(ASSETS, "blockstates/locker.json", {"variants": {
        "facing=north": {"model": "ironpath:block/locker"}, "facing=east": {"model": "ironpath:block/locker", "y": 90},
        "facing=south": {"model": "ironpath:block/locker", "y": 180}, "facing=west": {"model": "ironpath:block/locker", "y": 270}}})
    write_json(ASSETS, "models/block/locker.json", {"parent": "minecraft:block/orientable", "textures": {
        "top": "ironpath:block/locker_side", "front": "ironpath:block/locker_front", "side": "ironpath:block/locker_side"}})
    write_json(ASSETS, "models/item/locker.json", {"parent": "ironpath:block/locker"})
    for name, label in ITEMS.items():
        lang["item.ironpath." + name] = label
        write_json(ASSETS, "models/item/%s.json" % name, {"parent": "minecraft:item/generated", "textures": {"layer0": "ironpath:item/" + name}})
    adv = {
        "root": ("Iron Path", "Walk into the gym", "ironpath:power_rack", None, "task"),
        "first_set": ("First Set", "Finish a set of any exercise", "ironpath:training_log", "root", "task"),
        "bench_100": ("Two Plates", "Bench press 100 kg", "ironpath:bench_press", "first_set", "goal"),
        "deadlift_200": ("Four Plates", "Deadlift 200 kg", "ironpath:deadlift_platform", "first_set", "goal"),
        "podium": ("On the Podium", "Finish a meet in the top three", "ironpath:medal_bronze", "first_set", "goal"),
        "world_champion": ("World Champion", "Win the World Championship", "ironpath:champion_trophy", "podium", "challenge"),
    }
    for name, (title, desc, icon, parent, frame) in adv.items():
        lang["advancement.ironpath.%s.title" % name] = title
        lang["advancement.ironpath.%s.description" % name] = desc
        obj = {"display": {"icon": {"id": icon}, "title": {"translate": "advancement.ironpath.%s.title" % name},
                           "description": {"translate": "advancement.ironpath.%s.description" % name}, "frame": frame},
               "criteria": {"done": {"trigger": "minecraft:impossible" if parent else "minecraft:tick"}}}
        if parent:
            obj["parent"] = "ironpath:" + parent
        else:
            obj["display"]["background"] = "minecraft:textures/block/black_concrete.png"
        write_json(DATA, "ironpath/advancement/%s.json" % name, obj)
    write_json(ASSETS, "lang/en_us.json", lang)
    drops = list(STATIONS) + list(DECOR) + ["rubber_floor", "locker"]
    for name in drops:
        write_json(DATA, "ironpath/loot_table/blocks/%s.json" % name, {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:item", "name": "ironpath:" + name}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(DATA, "minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": ["ironpath:" + n for n in drops]})


if __name__ == "__main__":
    material_textures()
    npc_skins()
    item_textures()
    json_files()
    sounds()
    print("assets written to", os.path.normpath(ASSETS))
