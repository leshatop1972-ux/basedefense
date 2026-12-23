"""
Текстуры системы навыков (рисуются кодом, PNG вручную не правим). Запуск: python tools/skill_textures.py [--preview]
  → textures/gui/skill/block.png, block_tremor.png (16×16, навыки «Блок» и «Блок‑Тремор»)
  → textures/mob_effect/{damage_up,damage_down,oppression,rush,binding,daze,vulnerable,tremor_burn}.png (18×18)
--preview — ещё /tmp/skill_icons.png (увеличенный лист).
"""
import math
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "basedefense", "textures")
WHITE = (244, 244, 250, 255)
DARK = (22, 18, 28, 255)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)


def badge(base):
    """18×18: тёмная рамка, градиентный фон, светлая кромка."""
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((0, 0, 17, 17), 3, fill=DARK)
    for y in range(1, 17):
        k = 1.15 - 0.45 * (y - 1) / 15
        d.line((1, y, 16, y), fill=shade(base, k))
    d.rounded_rectangle((1, 1, 16, 16), 2, outline=shade(base, 1.35))
    return img, d


def poly(d, pts, fill):
    d.polygon(pts, fill=fill)


# --------------------------------------------------------------- эффекты
def damage_up():
    img, d = badge((200, 70, 50))
    poly(d, [(9, 3), (14, 9), (11, 9), (11, 14), (7, 14), (7, 9), (4, 9)], WHITE)
    d.line((6, 15, 11, 15), fill=shade((255, 200, 120), 1))
    return img


def damage_down():
    img, d = badge((90, 105, 125))
    poly(d, [(9, 15), (14, 9), (11, 9), (11, 4), (7, 4), (7, 9), (4, 9)], WHITE)
    d.line((6, 2, 11, 2), fill=shade((190, 200, 215), 1))
    return img


def oppression():
    img, d = badge((88, 60, 112))
    poly(d, [(3, 6), (7, 9), (3, 12)], WHITE)             # стрелки сжимают
    poly(d, [(15, 6), (11, 9), (15, 12)], WHITE)
    d.rectangle((8, 4, 9, 13), fill=shade((190, 150, 230), 1))
    return img


def rush():
    img, d = badge((60, 170, 205))
    for off in (0, 5):
        poly(d, [(3 + off, 4), (8 + off, 9), (3 + off, 14), (3 + off, 11), (5 + off, 9), (3 + off, 7)], WHITE)
    return img


def binding():
    img, d = badge((125, 125, 80))
    d.ellipse((2, 5, 10, 13), outline=WHITE)
    d.ellipse((7, 5, 15, 13), outline=WHITE)
    d.ellipse((3, 6, 9, 12), outline=shade((125, 125, 80), 0.8))
    d.point([(8, 5), (9, 13)], fill=WHITE)
    return img


def daze():
    img, d = badge((190, 160, 50))
    for i in range(3):                                      # три звёздочки по кругу
        a = math.radians(90 + 120 * i)
        cx, cy = 9 + 5 * math.cos(a), 9 - 5 * math.sin(a)
        d.line((cx - 2, cy, cx + 2, cy), fill=WHITE)
        d.line((cx, cy - 2, cx, cy + 2), fill=WHITE)
    d.point((9, 9), fill=WHITE)
    return img


def vulnerable():
    img, d = badge((170, 50, 90))
    poly(d, [(4, 4), (14, 4), (14, 10), (9, 15), (4, 10)], WHITE)              # щит
    poly(d, [(5, 5), (13, 5), (13, 10), (9, 14), (5, 10)], shade((170, 50, 90), 0.85))
    d.line((9, 5, 8, 8), fill=WHITE)                                           # трещина
    d.line((8, 8, 10, 10), fill=WHITE)
    d.line((10, 10, 9, 13), fill=WHITE)
    return img


def tremor_burn():
    img, d = badge((205, 100, 40))
    poly(d, [(9, 2), (13, 8), (13, 12), (9, 15), (5, 12), (5, 8), (7, 6)], WHITE)         # пламя
    poly(d, [(9, 5), (11, 9), (11, 12), (9, 14), (7, 12), (7, 9)], shade((205, 100, 40), 0.95))
    poly(d, [(9, 9), (10, 11), (9, 13), (8, 11)], (255, 226, 130, 255))
    return img


# --------------------------------------------------------------- значки
def spirit():
    """Пламя духа: золотое сердце огня."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    outer = [(8, 0), (11, 4), (13, 7), (13, 11), (11, 14), (8, 15), (5, 14), (3, 11), (3, 8), (5, 5), (6, 3)]
    poly(d, outer, (60, 32, 20, 255))
    inner = [(8, 1), (10, 5), (12, 8), (12, 11), (10, 13), (8, 14), (6, 13), (4, 11), (4, 8), (6, 6), (7, 3)]
    poly(d, inner, (226, 140, 40, 255))
    core = [(8, 5), (10, 8), (10, 11), (8, 13), (6, 11), (6, 8)]
    poly(d, core, (255, 214, 96, 255))
    poly(d, [(8, 8), (9, 10), (8, 12), (7, 10)], (255, 250, 220, 255))
    return img


def block_icon():
    """«Блок»: жёлтый щит и скрещённые руки-полосы."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    poly(d, [(2, 1), (13, 1), (13, 8), (7, 15), (2, 8)], (40, 30, 14, 255))
    poly(d, [(3, 2), (12, 2), (12, 8), (7, 13), (3, 8)], (232, 194, 58, 255))
    poly(d, [(3, 2), (7, 2), (7, 13), (3, 8)], (196, 158, 40, 255))
    d.line((4, 5, 11, 10), fill=(70, 48, 16, 255), width=2)         # скрещённые руки
    d.line((4, 10, 11, 5), fill=(255, 238, 170, 255), width=2)
    return img


def block_tremor_icon():
    """«Блок‑Тремор»: красный кулак (вид спереди: четыре костяшки, большой палец сбоку) и штрихи дрожи."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    O, R, L, S = (52, 10, 16, 255), (224, 66, 72, 255), (255, 150, 140, 255), (140, 26, 36, 255)
    d.rectangle((3, 2, 12, 13), fill=O)                         # контур
    d.rectangle((4, 3, 11, 12), fill=R)
    d.rectangle((4, 3, 11, 4), fill=L)                          # верх костяшек
    for x in (6, 8, 10):                                        # щели между пальцами
        d.line((x, 4, x, 7), fill=S)
    d.line((4, 8, 11, 8), fill=S)                               # сгиб
    d.rectangle((4, 9, 8, 11), fill=(238, 100, 98, 255))        # ладонь светлее
    d.rectangle((9, 9, 11, 11), fill=S)                         # тень
    d.rectangle((2, 8, 4, 10), fill=O)                          # большой палец
    d.rectangle((3, 9, 4, 9), fill=L)
    d.point([(0, 4), (0, 9), (15, 4), (15, 9), (1, 13), (14, 13)], fill=(255, 190, 160, 255))   # дрожь
    return img


EFFECTS = dict(damage_up=damage_up, damage_down=damage_down, oppression=oppression, rush=rush,
               binding=binding, daze=daze, vulnerable=vulnerable, tremor_burn=tremor_burn)


def main():
    os.makedirs(os.path.join(ROOT, "gui", "skill"), exist_ok=True)
    block_icon().save(os.path.join(ROOT, "gui", "skill", "block.png"))
    block_tremor_icon().save(os.path.join(ROOT, "gui", "skill", "block_tremor.png"))
    os.makedirs(os.path.join(ROOT, "fx"), exist_ok=True)
    Image.new("RGBA", (2, 2), (255, 255, 255, 255)).save(os.path.join(ROOT, "fx", "skill_white.png"))   # белый пиксель для светящихся лент
    imgs = [block_icon(), block_tremor_icon()]
    for name, fn in EFFECTS.items():
        im = fn()
        im.save(os.path.join(ROOT, "mob_effect", name + ".png"))
        imgs.append(im)
    if "--preview" in sys.argv:
        sheet = Image.new("RGBA", (len(imgs) * 80, 80), (96, 120, 150, 255))
        for i, im in enumerate(imgs):
            sheet.alpha_composite(im.resize((im.width * 4, im.height * 4), Image.NEAREST), (i * 80 + 4, 4))
        sheet.convert("RGB").save("/tmp/skill_icons.png")


if __name__ == "__main__":
    main()
