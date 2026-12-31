"""
Генератор босса «Кровожад» (bloodthirster), его выводка — «мелкого кровожада» (bloodling),
«яйца кровожада» (blood_egg) и текстуры блока «кровавая лужа» (blood_pool).

Запуск:  python tools/bloodthirster_gen.py
Проверка без игры:
    python tools/mob_preview.py bloodthirster swing 0.5,0.95,1.3
    python tools/mob_preview.py bloodling attack
    python tools/mob_preview.py blood_egg

Высокий босс с разрезной маской, костяными рёбрами, красным глазом и веерной мантией.
Исходная основа: высокое (≈3.5 блока) худое чудовище из голой алой плоти — длинные руки
с когтями, рёбра под чёрными лакированными пластинами, гладкая бордовая маска вместо лица
с щелями горящих глаз и огромной челюстью, длинные чёрные волосы, лоскуты кожи вместо юбки.
1‑я фаза — сгорбленный голодный зверь; 2‑я — выпрямляется, за головой венец из шипов,
в руках два красно‑чёрных меча (текстура *_p2 — больше чёрного лака и светящихся прожилок).

Анимации: ключевые позы (keyframes с плавностью) + обратная кинематика (ноги стоят на земле,
кисти тянутся к точкам, мечи — по вектору), см. mobgen.Model.two_bone.
"""
import math
import os

from PIL import Image

from mobgen import (FACE_LIGHT, Model, Painter, add, bake, clamp, cross, dot, ease, ease_in, ease_out, faces, length,
                    lerp, look_R, mix, mm, mul, mv, norm, rx_m, ry_m, scl, sub, tr, write_anims)
import asset_groups  # noqa: E402  (папки мобов: geo/animations/textures)

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "basedefense")

# =====================================================================
# Палитра: алый, бордовый, красный, немного чёрного
# =====================================================================
SCARLET = (196, 30, 36)
SCARLET_L = (228, 74, 66)
RED = (150, 16, 28)
CRIMSON = (112, 10, 24)
BORDEAUX = (76, 6, 20)
BORDEAUX_D = (48, 4, 14)
BLACK = (20, 10, 14)
BLACK_L = (46, 22, 30)
LACQUER_HI = (110, 52, 62)
IVORY = (222, 196, 186)
IVORY_D = (168, 136, 128)
GLOW = (255, 72, 56)
GLOW_HOT = (255, 170, 140)


# =====================================================================
# 1. Босс: модель (Bedrock: y вверх, лицо в −z, правая сторона — −x)
# =====================================================================
NAME = "bloodthirster"
M = Model(NAME, 256, 256)
bone, cube = M.bone, M.cube
THIGH, SHIN = 13.0, 11.0
UPPER, FORE = 13.0, 12.0

bone("root", None, (0, 0, 0))
bone("body", "root", (0, 27, 0))
cube("body", (-4, 24.5, -2.6), (8, 4, 5.2), "flesh", face="pelvis")
cube("body", (-4.4, 27.2, -2.9), (8.8, 1.6, 5.8), "lacquer", face="belt")
cube("body", (-1.2, 23.4, -3.3), (2.4, 4.6, 1.0), "lacquer", face="buckle")

# лоскуты кожи вместо юбки (следуют за ногами)
for nm, x, z, w, h in (("ribbon_fr", -4.0, -2.9, 3.6, 15), ("ribbon_fl", 0.4, -2.9, 3.6, 13),
                       ("ribbon_br", -4.2, 2.3, 4.0, 17), ("ribbon_bl", 0.2, 2.3, 4.0, 16)):
    bone(nm, "body", (x + w / 2, 27.5, z + 0.3))
    cube(nm, (x, 27.5 - h, z), (w, h, 0.6), "ribbon", face="ribbon")

# ноги: бедро → голень → стопа (длинные, тонкие, с когтями на пальцах)
bone("right_leg", "body", (-2.6, 26, 0))
cube("right_leg", (-4.2, 13, -1.6), (3.2, 13, 3.2), "flesh", face="thigh")
cube("right_leg", (-4.5, 12.6, -2.3), (3.8, 3.2, 1.2), "lacquer", face="kneecap")
bone("right_shin", "right_leg", (-2.6, 13, 0))
cube("right_shin", (-3.95, 2, -1.35), (2.7, 11, 2.7), "flesh", face="shin")
cube("right_shin", (-4.1, 5, -1.9), (3.0, 7, 0.8), "lacquer", face="greave")
bone("right_foot", "right_shin", (-2.6, 2, 0))
cube("right_foot", (-4.0, 0, -3.6), (2.8, 2, 5.0), "flesh", face="foot")
for k, dx in enumerate((-3.9, -2.9, -1.9)):
    cube("right_foot", (dx - 0.1 + 0.15 * k, 0, -5.4), (0.8, 0.9, 1.9), "claw", face="toe")
cube("right_foot", (-3.0, 0.4, 1.0), (0.8, 0.8, 1.6), "claw", face="toe")
M.mirror_x("right_leg", "left_leg")
M.mirror_x("right_shin", "left_shin", parent="left_leg")
M.mirror_x("right_foot", "left_foot", parent="left_shin")

# корпус: тонкий живот‑позвоночник, широкая грудная клетка под лаковыми пластинами
bone("torso", "body", (0, 28, 0))
cube("torso", (-2.6, 28, -1.8), (5.2, 6.5, 3.6), "flesh", face="abdomen")
cube("torso", (-5, 34, -3), (10, 10, 6), "flesh", face="ribcage")
cube("torso", (-1.4, 34.5, -3.7), (2.8, 9, 1.0), "lacquer", face="sternum")
cube("torso", (-7.3, 43.4, -0.5), (1.0, 3.2, 1.0), "claw", face="spike", rot=(0, 0, 22), pivot=(-6.8, 43.4, 0))
cube("torso", (6.3, 43.4, -0.5), (1.0, 3.2, 1.0), "claw", face="spike", rot=(0, 0, -22), pivot=(6.8, 43.4, 0))
for k, y in enumerate((31.0, 35.0, 38.6, 42.0)):            # гребень позвоночника
    cube("torso", (-0.5, y, 2.4), (1.0, 2.4 + 0.3 * k, 1.0), "claw", face="spike", rot=(-40, 0, 0),
         pivot=(0, y, 2.8))

bone("neck", "torso", (0, 44, 0))
cube("neck", (-1.6, 44, -1.6), (3.2, 4, 3.2), "flesh", face="neck")
bone("head", "neck", (0, 47.5, -0.4))
bone("jaw", "head", (0, 49.5, 1.0))                        # пустые кости — их используют анимации
FACE_S = 0.25
bone("face", "head", (0, 49, -4.2))
bone("jaw_face", "jaw", (0, 46.2, -4.5))
# костяной воротник‑ореол вокруг шара: подкова из пластин с шипами (открыта снизу) и рога‑серпы
OC = (0, 52.6, 2.0)
bone("collar", "neck", OC)
bone("horn_l", "collar", (5.6, 50.8, OC[2]))
px, py = 5.6, 50.8
for ln, th, ang in ((5.0, 2.4, 6), (4.6, 2.0, 26), (4.2, 1.5, 52), (3.4, 1.0, 80), (2.2, 0.6, 108)):
    cube("horn_l", (px, py - th / 2, OC[2] - th / 2), (ln, th, th), "bone", face="horn",
         rot=(0, 0, -ang), pivot=(px, py, OC[2]))
    px += ln * math.cos(math.radians(ang)) * 0.92
    py += ln * math.sin(math.radians(ang)) * 0.92
M.mirror_x("horn_l", "horn_r")
bone("hair", "head", (0, 55.5, 3.0))
bone("hair_tip", "hair", (0, 43.5, 3.3))
# большой широкий плащ: широкие прямоугольники сзади + крылья, загнутые вокруг тела
bone("cloak", "torso", (0, 44, 3.6))
cube("cloak", (-12, 29, 3.3), (24, 15, 0.8), "cloak", face="cloak_top")
cube("cloak", (12, 29, 3.3), (5.5, 15, 0.8), "cloak", face="cloak_top", rot=(0, 55, 0), pivot=(12, 36, 3.7))
cube("cloak", (-17.5, 29, 3.3), (5.5, 15, 0.8), "cloak", face="cloak_top", rot=(0, -55, 0), pivot=(-12, 36, 3.7))
cube("cloak", (-14, 6, 3.7), (28, 23.5, 0.8), "cloak", face="cloak_low", rot=(10, 0, 0), pivot=(0, 29.5, 3.7))
cube("cloak", (14, 6, 3.7), (7, 23.5, 0.8), "cloak", face="cloak_low", rot=(10, 50, 0), pivot=(14, 29.5, 4.1))
cube("cloak", (-21, 6, 3.7), (7, 23.5, 0.8), "cloak", face="cloak_low", rot=(10, -50, 0), pivot=(-14, 29.5, 4.1))
cube("torso", (-11.5, 41.2, -3.6), (23, 3.8, 8.0), "cloak", face="mantle")
cube("torso", (-4.4, 44.2, 1.2), (8.8, 5.6, 1.0), "cloak", face="collar", rot=(-14, 0, 0), pivot=(0, 44.2, 1.7))
cube("torso", (-5.2, 44.2, -2.2), (1.0, 5.0, 3.6), "cloak", face="collar", rot=(0, 0, 12), pivot=(-4.7, 44.2, 0))
cube("torso", (4.2, 44.2, -2.2), (1.0, 5.0, 3.6), "cloak", face="collar", rot=(0, 0, -12), pivot=(4.7, 44.2, 0))
# (венец 2‑й фазы заменён воротником; кость оставлена пустой)
bone("halo", "head", (0, 56, 4.6))

# руки: длинные, кисти с тремя когтями
bone("right_arm", "torso", (-6.6, 42, 0))
cube("right_arm", (-8.2, 29, -1.6), (3.2, 13, 3.2), "flesh", face="upper")
cube("right_arm", (-8.4, 35.5, -1.8), (3.6, 1.2, 3.6), "lacquer", face="band")
bone("right_fore", "right_arm", (-6.6, 29, 0))
cube("right_fore", (-8.1, 17, -1.5), (3.0, 12, 3.0), "flesh", face="fore")
cube("right_fore", (-8.2, 17.2, -1.6), (3.2, 3.2, 3.2), "lacquer", face="bracer")
cube("right_fore", (-7.2, 28.0, 1.0), (1.0, 1.0, 2.4), "claw", face="spike", rot=(30, 0, 0), pivot=(-6.7, 28.5, 1.2))
bone("right_hand", "right_fore", (-6.6, 17, 0))
cube("right_hand", (-8.0, 14, -1.7), (2.8, 3, 3.4), "flesh", face="palm")
bone("right_claws", "right_hand", (-6.6, 14.2, -0.3))
for k, (dx, ln) in enumerate(((-8.0, 9.0), (-7.0, 10.5), (-6.0, 9.0))):
    cube("right_claws", (dx, 14.2 - ln, -1.9), (0.95, ln, 0.95), "claw", face="finger",
         rot=(-12, 0, (k - 1) * 6), pivot=(dx + 0.47, 14.2, -1.4))
cube("right_claws", (-7.0, 9.4, 0.4), (0.9, 4.8, 0.9), "claw", face="finger", rot=(25, 0, 0), pivot=(-6.6, 14.2, 0.8))
# меч в правой руке: ось вдоль −z, рукоять в кулаке (только 2‑я фаза — прячется кодом)
SG = (-6.6, 15.4, -0.2)
bone("sword_r", "right_hand", SG)          # пустая кость: по ней считается поворот меча для дорожки оружия


def add_sword(m, b, sx, sy, sz):
    """Меч: ось вдоль −z, рукоять в кулаке; отдельная модель bloodthirster_sword (оружие не «вертится»)."""
    m.cube(b, (sx - 0.55, sy - 0.55, sz - 1.2), (1.1, 1.1, 5.0), "sword", face="grip")
    m.cube(b, (sx - 0.9, sy - 0.9, sz + 3.6), (1.8, 1.8, 1.6), "sword", face="pommel")
    m.cube(b, (sx - 0.3, sy - 0.3, sz + 5.0), (0.6, 0.6, 1.6), "sword", face="pommel_spike")
    # крестовина: широкая, концы загнуты к клинку
    m.cube(b, (sx - 0.65, sy - 4.2, sz - 2.4), (1.3, 8.4, 1.2), "sword", face="guard")
    m.cube(b, (sx - 0.5, sy + 3.6, sz - 4.6), (1.0, 1.0, 2.6), "sword", face="guard_tip", rot=(-25, 0, 0),
         pivot=(sx, sy + 4.0, sz - 2.0))
    m.cube(b, (sx - 0.5, sy - 4.6, sz - 4.6), (1.0, 1.0, 2.6), "sword", face="guard_tip", rot=(25, 0, 0),
         pivot=(sx, sy - 4.0, sz - 2.0))
    m.cube(b, (sx - 0.8, sy - 0.8, sz - 3.4), (1.6, 1.6, 1.2), "gem", face="sword_gem")
    # клинок: широкий у основания, сужается к острию (4 части), зубцы по обуху
    m.cube(b, (sx - 0.35, sy - 1.8, sz - 13.4), (0.7, 3.6, 10.2), "sword", face="blade")
    m.cube(b, (sx - 0.3, sy - 1.45, sz - 25.4), (0.6, 2.9, 12.0), "sword", face="blade")
    m.cube(b, (sx - 0.25, sy - 0.95, sz - 31.4), (0.5, 1.9, 6.0), "sword", face="blade")
    m.cube(b, (sx - 0.2, sy - 0.45, sz - 34.4), (0.4, 0.9, 3.0), "sword", face="point")
    for z in (-8.0, -14.0, -20.0):
        m.cube(b, (sx - 0.2, sy + 1.2, sz + z), (0.4, 1.4, 1.4), "sword", face="serration", rot=(45, 0, 0),
             pivot=(sx, sy + 1.6, sz + z + 0.7))


SWORD_TIP = 34.4
M.mirror_x("right_arm", "left_arm")
M.mirror_x("right_fore", "left_fore", parent="left_arm")
M.mirror_x("right_hand", "left_hand", parent="left_fore")
M.mirror_x("right_claws", "left_claws", parent="left_hand")
M.mirror_x("sword_r", "sword_l", parent="left_hand")

# Маска из двух створок, красный глаз в разрезе и вытянутый подбородок.
cube("head", (-3.1, 48, -3.3), (6.2, 8.5, 6.3), "lacquer", face="hood")
cube("head", (-.55, 49.7, -4.1), (1.1, 5.8, .8), "ruby")
cube("head", (-.35, 46.6, -4.5), (.7, 3, .7), "silver")
for sign in (-1, 1):
    def plate(parent, x, y, z, w, h, d, angle, mat="silver"):
        cube(parent, (sign*x-w/2, y, z), (w,h,d), mat, rot=(0,0,sign*angle), pivot=(sign*x,y,z+d/2))
    plate("head", .94, 48, -4.55, 1.5, 8.4, 1, -13)
    plate("head", 2.45, 51, -4.1, 1.35, 7.5, 1.3, -20)
    plate("head", 3.1, 50, -3.8, 1.3, 5, 1.2, -42, "lacquer")
    plate("head", 1.5, 51.5, -4.85, .6, 3.8, .5, -43, "ruby")
    plate("head", 2.3, 49, -3.45, .75, 3.5, .8, -27)
    # Нагрудник с расходящимися рёбрами и каплей в центре.
    for k in range(5):
        plate("torso", .55, 30.5+k*2.8, -3.95, .85, 4.6+k*.68, .85, -53, "silver")
    limb = "right" if sign < 0 else "left"
    for k in range(3):
        plate(limb+"_fore", 7.95, 18+k*3, -1.8, .78, 4, 1, -24)
        plate(limb+"_shin", 3.3, 5+k*2.6, -2.2, .74, 2.9, .8, -39)
    name = "fan_" + limb
    bone(name, "torso", (sign*7, 43, 2))
    plate(name, 7, 42, 1, 2.6, 12, 2.5, -66, "lacquer")
    plate(name, 7, 43, .4, .8, 13, .9, -66)
    plate(name, 16, 47, .2, 1.6, 5, 1.4, -25)
    # Каждый край мантии качается на отдельном шарнире.
    for k in range(4):
        x, y, h = 9.5+3*k, 44+1.25*k, 32+1.4*k
        n = name + str(k)
        bone(n, name, (sign*x, y, 1.5))
        cube(n, (sign*x-1.65,y-h,1.3), (3.3,h,.8), "velvet")
        plate(n, x, y-h+3, .88, .62, h-3, .5, 0)
        for l in (4, h-5):
            plate(n, x, y-l, .48, 1.55, 1.55, .7, 45)
        plate(n, x, y-h-2, .95, .85, 5, .9, 0)
cube("torso", (-.85, 37, -4.6), (1.7,5,1), "ruby")

M.pack()
M.finalize()

# отдельная модель меча: кость «sword» в начале координат = точка хвата (кость sword_r / sword_l)
SWN = "bloodthirster_sword"
SWORD = Model(SWN, 64, 64)
SWORD.bone("sword", None, (0, 0, 0))
add_sword(SWORD, "sword", 0.0, 0.0, 0.0)
SWORD.pack()
SWORD.finalize()


# =====================================================================
# 2. Текстуры: фаза 1 (голая плоть) и фаза 2 (чёрный лак, светящиеся прожилки)
# =====================================================================
def side(fname):
    return fname not in ("top", "bottom")


def sh(col, k):
    return tuple(clamp(ch * k) for ch in col[:3])


BONE_W = (232, 206, 200)          # бледная кость с розовым отливом (рога, кольцо, узоры маски)
BONE_S = (178, 136, 134)
BONE_D = (120, 78, 80)


def face_pixel(face, i, j, phase):
    """Маска‑лицо 24×32 и подбородок 22×13 в духе скрина пользователя: тёмно‑алая маска,
    бледные костяные узоры (дуги над глазами, гребень от камня ко лбу, скуловые пластины),
    узкие горящие глаза под тяжёлыми надбровьями, оскал с клыками. Мягкая светотень."""
    if face == "faceplate":
        u = (i + 0.5) / 24 * 2 - 1
        v = (j + 0.5) / 32
    else:
        u = (i + 0.5) / 22 * 2 - 1
        v = 1.0 + (j + 0.5) / 13 * 0.42
    x = abs(u)
    base = mix(CRIMSON, RED, 0.45) if phase == 1 else mix(BLACK, CRIMSON, 0.45)
    shade = 0.8 + 0.3 * (1.0 - 0.6 * x ** 2) - 0.2 * max(0.0, v - 0.9)
    col = sh(base, shade)
    glow2 = phase == 2

    def bone(k=1.0):
        return sh(mix(BONE_S, BONE_W, 0.5 + 0.5 * (1 - x)), k)

    if face == "faceplate":
        # центральный гребень от камня вниз по переносице
        if x < 0.07 and v < 0.62:
            return ("glow", GLOW) if (glow2 and v < 0.3) else bone(1.0 if x < 0.04 else 0.85)
        # костяные дуги: от центра вверх‑вбок (как рога), две параллельные
        for off, wdt in ((0.0, 0.022), (0.075, 0.016)):
            yy = 0.30 - 0.32 * x ** 1.3 - off
            if 0.08 < x < 0.98 and abs(v - yy) < wdt + 0.01 * (1 - x):
                return bone(1.0 - 0.2 * x)
        # надбровья — тяжёлые тёмные дуги, под ними глаза
        brow = 0.36 + 0.07 * x
        if 0.1 < x < 0.86 and brow - 0.03 < v < brow + 0.012:
            return sh(BLACK, 1.0)
        ex, ey = 0.46, 0.415 + 0.05 * (x - 0.46)
        dx, dy = (x - ex) / 0.30, (v - ey) / 0.04
        if dx * dx + dy * dy < 1.0:
            if dx * dx + (dy * 2.2) ** 2 < 0.3:
                return ("glow", GLOW_HOT)
            return ("glow", GLOW)
        if dx * dx * 0.7 + ((v - ey) / 0.07) ** 2 < 1.0:
            return sh(BLACK, 0.9)                         # тёмная глазница вокруг огня
        # скуловые костяные пластины с канавкой
        cheek_y = 0.56 + 0.08 * x
        if 0.3 < x < 0.95 and abs(v - cheek_y) < 0.05:
            if abs(v - cheek_y) < 0.012:
                return sh(BONE_D, 0.9)
            return bone(0.95)
        # кровавая слеза из левого глаза
        if u < 0 and abs(x - 0.33 - 0.015 * math.sin(v * 40)) < 0.03 and 0.46 < v < 0.84:
            return ("glow", mix(GLOW, RED, 0.4)) if glow2 else mix(SCARLET, RED, (v - 0.46) / 0.4)
        # нос: две тёмные щели
        if 0.66 < v < 0.72 and 0.07 < x < 0.15:
            return sh(BLACK, 1.0)
        # оскал: тёмный рот с верхними клыками
        if v > 0.84 and x < 0.62 - 0.4 * (v - 0.84):
            tooth = (i % 3 != 2) and v > 0.88 and (v < 0.97 - 0.03 * (i % 3))
            if x > 0.12 and (i * 7) % 5 == 0 and v > 0.86:
                tooth = True                              # длинные клыки
            return bone(1.05) if tooth else sh(BLACK, 1.0)
        # мелкая филигрань на лбу (2‑я фаза светится)
        if v < 0.2 and abs((u * 8) % 1 - 0.5) < 0.06 and x < 0.5:
            return ("glow", mix(GLOW, RED, 0.3)) if glow2 else sh(BORDEAUX_D, 1.0)
        return col
    # подбородок: нижние клыки, костяная пластина‑«жвало»
    if v < 1.16 and x < 0.6:
        tooth = (i % 3 != 1) and v < 1.12 - 0.02 * (i % 2)
        return bone(1.0) if tooth else sh(BLACK, 1.0)
    if x < 0.08:
        return ("glow", mix(GLOW, RED, 0.4)) if glow2 else bone(0.9)
    if abs(v - (1.25 + 0.2 * x)) < 0.025 and x < 0.8:
        return bone(0.9)
    return col


def orb_pixel(face, fname, i, j, w, h, phase):
    """Светящийся красный шар: яркий блик сверху‑слева, к краям темнее, тёмные «прожилки» внутри."""
    if fname == "bottom":
        return mul(BORDEAUX if phase == 1 else CRIMSON, 0.9)
    u = (i + 0.5) / w * 2 - 1
    v = (j + 0.5) / h * 2 - 1
    if fname == "top":
        r = math.hypot(u, v)
        k = 1.0 - 0.45 * r
    else:
        r = math.hypot(u * 0.9, v)
        k = 1.0 - 0.5 * r ** 1.5 - 0.15 * max(0.0, v)
    hot = math.exp(-(((u + 0.35) / 0.3) ** 2 + ((v + 0.4) / 0.28) ** 2))
    if fname not in ("front", "top"):
        hot *= 0.4
    vein = abs(math.sin(u * 4.2 + v * 2.3 + (1.3 if face == "orb_mid" else 0))) < 0.12
    col = mix(CRIMSON, SCARLET, max(0.0, k))
    if vein and r < 0.9:
        col = mix(col, BORDEAUX, 0.55)
    col = mix(col, GLOW_HOT, hot * (0.9 if phase == 2 else 0.75))
    if phase == 2:
        col = mix(col, GLOW, 0.25)
    return ("glow", col)


def cloak_pixel(c, face, fname, i, j, w, h, phase, R):
    """Плащ: снаружи бархат с мягкими складками, внутри алая подкладка, рваный низ (во 2‑й фазе
    подол ровнее и с алой каймой)."""
    outer = BLACK if phase == 2 else mix(BLACK, BORDEAUX, 0.45)
    lining = SCARLET if phase == 1 else RED
    fold = 0.82 + 0.22 * math.sin(i * 0.9) + 0.06 * math.sin(i * 2.3 + 1)
    if face in ("cloak_top", "cloak_low"):
        low = face == "cloak_low"
        if fname in ("front", "back"):
            if low and j >= h - 3:
                tear = (i * 7 + 3) % 5 if phase == 1 else (i * 3) % 2
                if j >= h - 1 - tear * (1 if phase == 1 else 0):
                    return None                            # рваный край
            if phase == 1 and R.random() < 0.025 and 2 < j < h - 3:
                return None                                # прорехи
            if fname == "front":
                return mul(lining, (0.75 + 0.2 * math.sin(i * 0.9)) * (1 - 0.25 * j / h))
            col = mul(outer, fold * (1 - 0.15 * j / h))
            if phase == 2 and low and j in (h - 3, h - 4):
                return ("glow", mix(GLOW, RED, 0.35))      # алая кайма подола
            return mul(col, FACE_LIGHT[fname])
        return mul(BLACK_L if phase == 1 else BLACK, FACE_LIGHT[fname])
    if face == "mantle":
        # мантия: плотный мех/бархат, тёмный, с алой оторочкой снизу
        if side(fname) and j == h - 1:
            return mul(lining if phase == 1 else GLOW, 0.8) if phase == 1 else ("glow", mix(GLOW, RED, 0.4))
        col = mul(mix(BLACK, BORDEAUX, 0.35 if phase == 1 else 0.15), (0.85 + 0.3 * R.random()) * FACE_LIGHT[fname])
        return col
    if face == "collar":
        if fname == "front":
            return mul(lining, 0.85)
        if side(fname) and j == 0:
            return ("glow", GLOW) if phase == 2 else mul(BORDEAUX, FACE_LIGHT[fname])
        return mul(outer, FACE_LIGHT[fname] * 0.95)
    return mul(outer, FACE_LIGHT[fname])


def make_painter(model, phase, seed):
    PT = Painter(model.tex_w, model.tex_h, seed=seed)
    R = PT.rnd

    def lit(fname, col, k=1.0):
        return mul(col, FACE_LIGHT[fname] * k * PT.noise(0.035))

    def flesh(fname, i, j, w, h, face):
        # мышечные волокна: вертикальные тяжи, впадины темнее, редкие блики «влажной» плоти
        fiber = (i * 5 + (j // 3) * 2) % 4
        col = RED if fiber else CRIMSON
        if (i + j * 3) % 11 == 0:
            col = SCARLET
        if (i * 7 + j * 5) % 23 == 0:
            col = SCARLET_L
        t = j / max(1, h - 1)
        col = mix(col, BORDEAUX, 0.35 * t)                  # к низу темнее
        if side(fname) and i in (0, w - 1):
            col = mix(col, BORDEAUX_D, 0.4)                 # края — тень
        if phase == 2:
            col = mix(col, BORDEAUX, 0.25)                  # во 2‑й фазе плоть темнее и глаже
            if face in ("thigh", "upper", "fore", "shin") and fname in ("front", "left", "right"):
                vein = (w // 2 + int(round(1.1 * math.sin(j * 0.7 + len(fname))))) % w
                if i == vein and j % 5 != 4:
                    return ("glow", mix(GLOW, RED, 0.35))  # светящиеся прожилки
        return lit(fname, col)

    def paint(c):
        mat, face = c["mat"], c.get("face")
        F = faces(c)
        for fname, rect in F.items():
            def fn(i, j, w, h, fname=fname):
                if mat == "ruby":
                    return ("glow", GLOW_HOT if i == 0 and j == 1 else (236, 14, 47))
                if mat == "silver":
                    col = (255, 233, 212) if (i+j)%7 == 0 else (219, 192, 180) if i == 0 else (146, 109, 118)
                    return lit(fname, col, 1 if phase == 1 else 1.1)
                if mat == "velvet":
                    u = j / max(1,h-1)
                    col = mix((28,9,23), (170,9,38) if phase == 2 else (113,7,27), u**.8)
                    if i == 0 or j > h-3: col = BLACK
                    if j in (7,h-7) and phase == 2: return ("glow", (201, 20, 50))
                    return lit(fname,col)
                if mat == "flesh":
                    if face == "ribcage" and fname in ("front", "back", "left", "right"):
                        # рёбра: светлые дуги на тёмной плоти, во 2‑й фазе — чёрные лаковые
                        rib = j % 2 == 1 and j < h - 1 and 0 < i < w - 1
                        if fname == "front" and i in (w // 2 - 1, w // 2):
                            rib = False
                        if rib:
                            return lit(fname, IVORY_D if phase == 1 else BLACK_L)
                        if phase == 2 and fname == "front" and 3 <= j <= 6 and 3 <= i <= 6:
                            # сердце горит сквозь рёбра
                            return ("glow", GLOW_HOT if (i, j) in ((4, 4), (5, 4), (4, 5)) else GLOW)
                        return lit(fname, mix(BORDEAUX, CRIMSON, 0.4 * PT.noise(0.4)))
                    if face == "abdomen" and fname == "front" and j % 2 == 0:
                        return lit(fname, mix(RED, BORDEAUX, 0.5))
                    if face == "pelvis" and phase == 2:
                        return lit(fname, BLACK if (i + j) % 5 else BLACK_L)
                    if face == "palm" and fname == "bottom":
                        return lit(fname, BORDEAUX_D)
                    return flesh(fname, i, j, w, h, face)
                if mat == "lacquer":
                    col = BLACK
                    if fname == "top" or (side(fname) and j == 0):
                        col = LACQUER_HI                         # блик лака
                    elif side(fname) and j == h - 1:
                        col = BORDEAUX
                    elif (i + j) % 7 == 0:
                        col = BLACK_L
                    if phase == 2 and side(fname) and face in ("pauldron", "sternum", "greave", "bracer", "belt"):
                        if (face == "belt" and j == 1 and i % 3 == 0) or (face != "belt" and i == w // 2 and 0 < j < h - 1):
                            return ("glow", GLOW)                    # алая филигрань
                    return lit(fname, col)
                if mat == "ribbon":
                    # лоскуты кожи: рваный низ, тёмная изнанка, во 2‑й фазе — чёрно‑алый шлейф
                    if fname in ("front", "back"):
                        tear = (i * 7 + 3) % 5
                        if j >= h - 1 - tear // 2:
                            return None
                        col = mix(RED, BORDEAUX, j / max(1, h)) if phase == 1 else (BLACK if j > 2 else BORDEAUX)
                        if phase == 2 and i in (0, w - 1):
                            col = CRIMSON
                        if fname == "back" and c["origin"][2] < 0 or fname == "front" and c["origin"][2] > 0:
                            col = mul(col, 0.7)
                        return lit(fname, col)
                    return lit(fname, BORDEAUX_D)
                if mat == "claw":
                    t = j / max(1, h - 1)
                    if face in ("finger", "toe"):
                        # бледные костяные когти, к концу — тёмно‑алые
                        col = mix(BONE_W, BONE_S, t * 0.7)
                        if t > 0.75:
                            col = mix(col, CRIMSON if phase == 1 else BLACK, (t - 0.75) * 3)
                        return lit(fname, col)
                    return lit(fname, mix(BONE_S, BONE_D, t))
                if mat == "mask":
                    if face == "skull" and fname == "front":
                        # гладкая маска: раскосые щели глаз с огнём, кровавые слёзы, разрез рта
                        rows = ["MMMMMM",
                                "MMMMMM",
                                "EkMMkE",
                                "eEkkEe",
                                "kTMMTk",
                                "MTMMTM",
                                "MtMMtM",
                                "MLLLLM"]
                        ch = rows[j][i]
                        base = BORDEAUX if phase == 1 else mix(BLACK, BORDEAUX, 0.35)
                        if ch == "E":
                            return ("glow", GLOW)
                        if ch == "e":
                            return ("glow", GLOW_HOT)
                        if ch == "k" or ch == "L":
                            return lit(fname, BLACK)
                        if ch == "T":
                            return lit(fname, SCARLET if phase == 1 else ("glow", GLOW)[1])
                        if ch == "t":
                            return lit(fname, mix(SCARLET, base, 0.5))
                        if phase == 2 and j == 0 and i in (1, 4):
                            return ("glow", GLOW)
                        col = mul(base, 0.85) if i in (0, w - 1) else base
                        if j <= 1:
                            col = mix(col, LACQUER_HI, 0.25 if j == 0 else 0.1)   # блик на лбу
                        return lit(fname, col)
                    col = BORDEAUX if phase == 1 else mix(BLACK, BORDEAUX, 0.4)
                    return lit(fname, col, 1.0 - 0.1 * j / max(1, h))
                if mat == "jaw":
                    if fname == "front" or (side(fname) and fname != "back"):
                        if j == 0:
                            return lit(fname, IVORY if (i % 2 == 0) else IVORY_D)   # зубы
                        if j == 1 and i % 2 == 0 and fname == "front":
                            return lit(fname, IVORY_D)
                    if fname == "top":
                        if 0 < i < w - 1 and 0 < j < h - 1:
                            return ("glow", mix(GLOW, CRIMSON, 0.5)) if (i + j) % 3 == 0 else lit(fname, SCARLET)
                        return lit(fname, IVORY)
                    return lit(fname, BORDEAUX if phase == 1 else mix(BLACK, BORDEAUX, 0.4))
                if mat == "orb":
                    return orb_pixel(face, fname, i, j, w, h, phase)
                if mat == "bone":
                    t = j / max(1, h - 1)
                    if face == "horn":
                        k = (i * 2 + j) % 7 == 0
                        col = mix(BONE_W, BONE_S, 0.25 + 0.35 * t) if not k else BONE_D
                        if c["size"][0] < 3.0:               # кончик рога краснеет
                            col = mix(col, SCARLET, 0.6) if phase == 1 else mix(col, GLOW, 0.4)
                        return lit(fname, col)
                    if face == "fang":
                        return lit(fname, mix(BONE_W, BORDEAUX, t * 0.8))
                    if phase == 2 and face in ("ring", "collar_spike") and fname in ("front", "top") and j <= 1:
                        return ("glow", mix(GLOW, BONE_W, 0.3))
                    if phase == 2 and face == "ring" and fname in ("front", "top"):
                        return ("glow", mix(GLOW, BONE_W, 0.3))
                    return lit(fname, mix(BONE_W, BONE_S, 0.3 + 0.4 * t))
                if mat == "gem":
                    if fname in ("front", "top") and 0 < i < w - 1 and 0 < j < h - 1:
                        return ("glow", GLOW_HOT)
                    return ("glow", GLOW) if fname == "front" or face == "gem" else lit(fname, CRIMSON)
                if mat == "face_hi":
                    if fname != "front":
                        return lit(fname, BORDEAUX_D)
                    return face_pixel(face, i, j, phase)
                if mat == "cloak":
                    return cloak_pixel(c, face, fname, i, j, w, h, phase, R)
                if mat == "hair":
                    col = BLACK if (i * 3 + 1) % 4 else BLACK_L
                    if (i * 5) % 7 == 0:
                        col = mix(BLACK, CRIMSON, 0.5)                # алые пряди
                    if face in ("hair1", "hair2") and fname in ("front", "back") and j >= h - 1 and i % 2 == 0:
                        return None
                    return lit(fname, col)
                if mat == "halo":
                    t = j / max(1, h - 1)
                    if face == "halo" and side(fname) and t < 0.35:
                        return ("glow", GLOW_HOT if t < 0.15 else GLOW)
                    return lit(fname, mix(BLACK_L, BLACK, t))
                if mat == "sword":
                    if face in ("blade", "point"):
                        if fname in ("left", "right"):
                            # плоскость клинка: чёрная сталь с алыми волнами, светящаяся кромка, дол
                            if j in (0, h - 1):
                                return ("glow", GLOW_HOT if face == "point" else GLOW)
                            if j == h // 2:
                                return ("glow", mix(GLOW, CRIMSON, 0.55))
                            wave = math.sin(i * 0.55 + j * 1.3)
                            col = mix(BLACK, CRIMSON, 0.25 + 0.25 * wave) if wave > 0.3 else BLACK_L if wave > -0.4 else BLACK
                            return lit(fname, col)
                        if fname in ("top", "bottom"):
                            return ("glow", GLOW)
                        return lit(fname, RED)
                    if face == "serration":
                        return ("glow", GLOW) if fname in ("top", "front") else lit(fname, BLACK)
                    if face in ("pommel", "pommel_spike"):
                        return ("glow", GLOW) if face == "pommel" and fname in ("back", "top") else lit(fname, BLACK_L)
                    if face in ("guard", "guard_tip"):
                        if side(fname) and (j in (0, h - 1) or i in (0, w - 1)):
                            return lit(fname, mix(BLACK_L, CRIMSON, 0.5))
                        return lit(fname, BLACK if (i + j) % 3 else BLACK_L)
                    return lit(fname, CRIMSON if (i + j) % 2 else BORDEAUX)   # обмотка рукояти
                return (255, 0, 255)
            PT.fill(rect, fn)
    for c in model.cubes():
        paint(c)
    return PT


P1 = make_painter(M, 1, 71)
P2 = make_painter(M, 2, 71)


# =====================================================================
# 3. Анимации
# =====================================================================
FANS = ["fan_"+s+k for s in ("left","right") for k in ("","0","1","2","3")]
A_BONES = FANS + ["root", "body", "torso", "neck", "head", "jaw", "face", "jaw_face", "cloak", "collar", "hair", "hair_tip", "halo",
           "right_arm", "right_fore", "right_hand", "right_claws", "sword_r",
           "left_arm", "left_fore", "left_hand", "left_claws", "sword_l",
           "right_leg", "right_shin", "right_foot", "left_leg", "left_shin", "left_foot",
           "ribbon_fr", "ribbon_fl", "ribbon_br", "ribbon_bl"]

# Параметры позы. Ступни (rf/lf) — точка лодыжки в системе модели (Java: +y вниз, −z вперёд;
# земля y = 22 для лодыжки), toe_r/toe_l — наклон стопы. Кисти (rh/lh) — точка запястья в системе
# корпуса (от опоры корпуса на поясе). rdir/ldir — направление меча в системе модели (root).
# curl — сжатие когтей, jaw — раскрытие челюсти, sw/halo — масштаб мечей/венца.
DEFAULT = dict(
    root_y=0.0, root_pos=(0, 0, 0), body=(0, 0, 0), body_pos=(0, 0, 0), torso=(0, 0, 0), neck=(0, 0, 0),
    head=(0, 0, 0), jaw=4.0, hair=0.0,
    rf=(-2.8, 22, 0), lf=(2.8, 22, 0), toe_r=0.0, toe_l=0.0,
    rh=(-7.2, 9.5, -1.5), lh=(7.2, 9.5, -1.5), r_pole=(0.3, -0.2, 1), l_pole=(-0.3, -0.2, 1),
    rhand=(0, 0, 0), lhand=(0, 0, 0), rcurl=10.0, lcurl=10.0,
    rdir=(-0.3, 0.8, -0.5), ldir=(0.3, 0.8, -0.5), rroll=0.0, lroll=0.0, sw=1.0, halo=1.0, ribbon=0.0,
)


def P(base=None, **kw):
    d = dict(DEFAULT)
    if base:
        d.update(base)
    d.update(kw)
    return d


def lerp_val(a, b, t):
    if isinstance(a, (list, tuple)):
        return tuple(lerp(a[i], b[i], t) for i in range(len(a)))
    return lerp(a, b, t)


# Мягкие кривые: «in» — тяжёлый разгон (смесь квадрата и плавной S), «out» — тяжёлое торможение.
# Удары остаются весомыми, но без резких рывков.
def _heavy_in(x):
    return 0.55 * x * x + 0.45 * ease(x)


EASES = {"lin": lambda x: x, "ease": ease, "in": _heavy_in, "out": lambda x: 1 - _heavy_in(1 - x),
         "in3": ease_in, "out3": ease_out}

SW = 1.45          # мечи в 1.45 раза крупнее модели (≈4 блока с масштабом босса)

# Атаки растянуты на 20%: движения тяжелее и плавнее (тайминги в BloodthirsterEntity посчитаны так же)
SLOW = 1.2


def warp(keys, segs):
    """Замедлить отдельные участки (t0, t1, во сколько раз) — например, замахи: всё после участка сдвигается."""
    def f(t):
        out = t
        for t0, t1, k in segs:
            out += (k - 1) * max(0.0, min(t, t1) - t0)
        return out
    return [(f(t), d, e) for t, d, e in keys]


def stretch(keys, k=SLOW):
    return [(t * k, d, e) for t, d, e in keys]


# Кисти движутся по дуге вокруг плеча (сферическая интерполяция направления + длины), а направления
# мечей и сгибов — по дуге большого круга. Иначе при линейной интерполяции кисть может пройти
# сквозь плечо (рука «выворачивается» за кадр), а меч — через нулевой вектор (переворот на 180°).
SHOULDER = {"rh": (-6.6, -14.0, 0.0), "lh": (6.6, -14.0, 0.0)}
DIRS = ("rdir", "ldir", "r_pole", "l_pole")


def slerp_dir(a, b, t):
    a, b = norm(list(a)), norm(list(b))
    c = max(-1.0, min(1.0, dot(a, b)))
    ang = math.acos(c)
    if ang < 1e-4:
        return a
    if ang > math.pi - 1e-3:                               # почти противоположные: обход через «вверх»
        mid = norm(add(cross(a, [0, 1, 0]) if abs(a[1]) < 0.9 else cross(a, [1, 0, 0]), [0, 0, 0]))
        return slerp_dir(a, mid, t * 2) if t < 0.5 else slerp_dir(mid, b, t * 2 - 1)
    s0 = math.sin((1 - t) * ang) / math.sin(ang)
    s1 = math.sin(t * ang) / math.sin(ang)
    return [a[i] * s0 + b[i] * s1 for i in range(3)]


def lerp_key(name, a, b, t):
    if name in SHOULDER:
        o = SHOULDER[name]
        va, vb = sub(list(a), list(o)), sub(list(b), list(o))
        la, lb = length(va), length(vb)
        d = slerp_dir(va, vb, t)
        return tuple(add(list(o), scl(d, lerp(la, lb, t))))
    if name in DIRS:
        return tuple(slerp_dir(a, b, t))
    return lerp_val(a, b, t)


# Сколько секунд параметр отстаёт от корпуса (голова чуть опережает): даёт инерцию, захлёст
# и «доводку» после удара — движения тяжелее и мягче, без деревянных одновременных поз.
LAG = {"head": -0.04, "neck": -0.02,
       "rh": 0.06, "lh": 0.06, "r_pole": 0.06, "l_pole": 0.06, "rhand": 0.07, "lhand": 0.07,
       "rcurl": 0.08, "lcurl": 0.08, "rdir": 0.06, "ldir": 0.06, "rroll": 0.06, "lroll": 0.06,
       "ribbon": 0.18, "hair": 0.16, "jaw": 0.03}
TAIL = 0.2          # анимации атак длиннее на столько, чтобы «догоняющие» части успели доехать


def layered(keys, t):
    """Поза по ключам с запаздыванием частей (LAG). Для всех атак."""
    pr = keyed(keys, t)
    cache = {}
    for name, lag in LAG.items():
        tt = max(0.0, t - lag)
        if tt not in cache:
            cache[tt] = keyed(keys, tt)
        pr[name] = cache[tt][name]
    return pr


def keyed(keys, t, base=DEFAULT):
    full = []
    cur = dict(base)
    for tk, delta, e in keys:
        cur = dict(cur)
        cur.update(delta)
        full.append((tk, cur, e))
    if t <= full[0][0]:
        return dict(full[0][1])
    for k in range(1, len(full)):
        t1, p1, e = full[k]
        if t <= t1:
            t0, p0, _ = full[k - 1]
            f = EASES[e]((t - t0) / (t1 - t0)) if t1 > t0 else 1.0
            return {n: lerp_key(n, p0[n], p1[n], f) for n in p1}
    return dict(full[-1][1])


def frame_X(y_axis, x_hint):
    """Поворот, у которого локальная +y (вдоль кости) = y_axis, а локальная +x — по x_hint
    (ось сгиба сустава: одинакова для обоих звеньев, поэтому кости не «прокручиваются»)."""
    y = norm(y_axis)
    x = sub(x_hint, scl(y, dot(x_hint, y)))
    if length(x) < 1e-6:
        x = cross(y, [0, 0, 1]) if abs(y[2]) < 0.9 else cross(y, [1, 0, 0])
    x = norm(x)
    z = cross(x, y)
    return [[x[0], y[0], z[0]], [x[1], y[1], z[1]], [x[2], y[2], z[2]]]


# Непрерывность между кадрами одной анимации: направление сгиба суставов (чтобы локоть/колено не
# перескакивали на другую сторону, когда цель почти на линии сгиба). Сбрасывается в bake_clip.
PREV_PN = {}


def smooth01(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def limb_ik(model, pose, upper, lower, target, pole, a, b, side_sign, fallback=None):
    """IK из двух звеньев без «прокручивания»: обе кости повёрнуты вокруг общей оси сгиба
    n = dn × pn (side_sign: +1 руки, −1 ноги — чтобы в покое совпасть с моделью)."""
    S = model.world(upper, [0, 0, 0], pose)
    d = sub(target, S)
    dist = max(abs(a - b) + 0.05, min(a + b - 0.05, length(d)))
    dn = norm(d)
    al = math.acos(max(-1.0, min(1.0, (a * a + dist * dist - b * b) / (2 * a * dist))))
    pole = norm(pole)
    if fallback is not None:                              # сгиб почти вдоль руки — плавно берём запасной
        k = smooth01(0.8, 0.97, abs(dot(pole, dn)))
        pole = norm(add(scl(pole, 1 - k), scl(norm(fallback), k)))
    p = sub(pole, scl(dn, dot(pole, dn)))
    pn = norm(p) if length(p) > 1e-6 else [0, 0, -1]
    prev = PREV_PN.get(upper)
    if prev is not None:
        pp = sub(prev, scl(dn, dot(prev, dn)))
        if length(pp) > 1e-3:                             # сгиб поворачивается не быстрее 12° за кадр
            pp = norm(pp)
            ang = math.acos(max(-1.0, min(1.0, dot(pp, pn))))
            if ang > math.radians(12):
                ax = cross(pp, pn)
                ax = norm(ax) if length(ax) > 1e-6 else dn
                pn = mv(axis_R(ax, math.radians(12)), pp)
    PREV_PN[upper] = pn
    E = add(S, scl(add(scl(dn, math.cos(al)), scl(pn, math.sin(al))), a))
    T = add(S, scl(dn, dist))
    n = scl(norm(cross(dn, pn)), side_sign)
    model.set_world_rot(pose, upper, frame_X(sub(E, S), n))
    model.set_world_rot(pose, lower, frame_X(sub(T, E), n))


def arc_R(a, b):
    """Кратчайший поворот, переводящий направление a в b."""
    a, b = norm(a), norm(b)
    c = dot(a, b)
    if c > 0.99999:
        return [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
    ax = cross(a, b)
    if length(ax) < 1e-6:
        ax = cross(a, [1, 0, 0]) if abs(a[0]) < 0.9 else cross(a, [0, 1, 0])
    ax = norm(ax)
    ang = math.acos(max(-1.0, min(1.0, c)))
    return axis_R(ax, ang)


def axis_R(k, ang):
    x, y, z = k
    c, s_, v = math.cos(ang), math.sin(ang), 1 - math.cos(ang)
    return [[c + x * x * v, x * y * v - z * s_, x * z * v + y * s_],
            [y * x * v + z * s_, c + y * y * v, y * z * v - x * s_],
            [z * x * v - y * s_, z * y * v + x * s_, c + z * z * v]]


def resolve(pr, model=M, swords=True):
    pose = {}
    pose["root"] = {"rot": (0, pr["root_y"], 0), "pos": pr["root_pos"]}
    pose["body"] = {"rot": pr["body"], "pos": pr["body_pos"]}
    pose["torso"] = {"rot": pr["torso"]}
    pose["neck"] = {"rot": pr["neck"]}
    pose["head"] = {"rot": pr["head"]}
    pose["jaw"] = {"rot": (pr["jaw"], 0, 0)}
    pose["face"] = {"rot": (0, 0, 0), "scale": (FACE_S,) * 3}
    pose["jaw_face"] = {"rot": (0, 0, 0), "scale": (FACE_S,) * 3}
    # Полы раскрываются вслед за плечом. Сдвиг фазы усиливается к внешнему краю.
    for side, sign in (("right", -1), ("left", 1)):
        n = "fan_"+side
        opening = pr.get("spread", 0)
        twist = pr["torso"][1]
        pose[n] = {"rot": (-pr["torso"][0]*.38, sign*(12-opening*.36)-twist*.22, -sign*opening*.3)}
        for k in range(4):
            wave = math.sin(pr.get("flow",pr["ribbon"]*.07) - k*.53 + sign*.6)
            pose[n+str(k)] = {"rot": (8+opening*.38+k*2+wave*(3+opening*.12)-pr["body"][0],
                                     -twist*.15, -sign*(k*1.4+opening*.12))}

    lean = pr["body"][0] + pr["torso"][0]
    pose["cloak"] = {"rot": (-lean * 0.45 + 3 + max(0.0, pr["ribbon"]) * 0.25, 0, 0)}
    pose["halo"] = {"rot": (0, 0, 0), "scale": (pr["halo"],) * 3}
    # волосы висят вниз, что бы ни делала голова
    pitch = pr["body"][0] + pr["torso"][0] + pr["neck"][0] + pr["head"][0]
    pose["hair"] = {"rot": (-pitch * 0.85 + pr["hair"], 0, 0)}
    pose["hair_tip"] = {"rot": (pr["hair"] * 0.6 + max(0.0, -pitch) * 0.1, 0, 0)}

    # ноги: лодыжка в точке rf/lf (система модели), колени вперёд, стопа по земле
    Rroot = model.chain_R("root", pose)
    for s, key, toe in (("right", "rf", "toe_r"), ("left", "lf", "toe_l")):
        tgt = model.world("root", [pr[key][0], pr[key][1] - 24, pr[key][2]], pose)   # опора root — на земле (y 24)
        limb_ik(model, pose, s + "_leg", s + "_shin", tgt, mv(Rroot, [0, -0.3, -1]), THIGH, SHIN, -1)
        model.set_world_rot(pose, s + "_foot", mm(Rroot, rx_m(math.radians(pr[toe]))))
    # лоскуты следуют за бёдрами
    rl = pose["right_leg"]["rot"][0]
    ll = pose["left_leg"]["rot"][0]
    fl = pr["ribbon"] - pr["body"][0] * 0.9                  # лоскуты висят, даже если таз наклонён
    pose["ribbon_fr"] = {"rot": (min(rl, 0) * 0.85 - fl * 0.5, 0, 3)}
    pose["ribbon_fl"] = {"rot": (min(ll, 0) * 0.85 - fl * 0.5, 0, -3)}
    pose["ribbon_br"] = {"rot": (max(rl, 0) * 0.7 + fl + 3, 0, 4)}
    pose["ribbon_bl"] = {"rot": (max(ll, 0) * 0.7 + fl + 3, 0, -4)}

    # руки: запястье в точке (система корпуса)
    Rt = model.chain_R("torso", pose)
    for s, key, pole in (("right", "rh", "r_pole"), ("left", "lh", "l_pole")):
        tgt = model.world("torso", list(pr[key]), pose)
        out = mv(Rt, [-1.0 if s == "right" else 1.0, 0.2, 0.4])   # запасной сгиб: локоть наружу‑назад
        limb_ik(model, pose, s + "_arm", s + "_fore", tgt, mv(Rt, list(pr[pole])), UPPER, FORE, 1, out)
    pose["right_hand"] = {"rot": pr["rhand"]}
    pose["left_hand"] = {"rot": pr["lhand"]}
    pose["right_claws"] = {"rot": (-pr["rcurl"], 0, 0)}
    pose["left_claws"] = {"rot": (-pr["lcurl"], 0, 0)}
    if swords:
        # меч: кратчайший поворот от направления «вперёд из кисти» к нужному + крен вокруг клинка
        # (без внезапных переворотов у вертикали, как было с look_R)
        Rr = model.chain_R("root", pose)
        for b, hand, key, roll in (("sword_r", "right_hand", "rdir", "rroll"), ("sword_l", "left_hand", "ldir", "lroll")):
            d = norm(mv(Rr, list(norm(pr[key]))))
            d = sword_fix(model, pose, b, d, SWORD_TIP * pr["sw"])
            Rh = model.chain_R(hand, pose)
            hx = mv(Rh, [1, 0, 0])                         # ось сгиба кисти — плоскость клинка
            hy = mv(Rh, [0, 1, 0])
            k = smooth01(0.75, 0.95, abs(dot(hx, d)))
            hint = norm(add(scl(hx, 1 - k), scl(hy, k)))
            x = norm(sub(hint, scl(d, dot(hint, d))))
            z = scl(d, -1)
            y = cross(z, x)
            Rw = [[x[0], y[0], z[0]], [x[1], y[1], z[1]], [x[2], y[2], z[2]]]
            Rw = mm(axis_R(d, math.radians(pr[roll])), Rw)
            model.set_world_rot(pose, b, Rw)
            pose.setdefault("_sword", {})[b] = (d, Rw, model.chain_R(model.parent[b], pose))
            pose[b]["scale"] = (pr["sw"],) * 3
    return pose


# Поправки клинка (чтобы не было «кривых» кадров): клинок обходит голову и не уходит под землю —
# остриё упирается в землю (на 1 px «воткнуто»). В прыжке (pounce_air / exec_air) земля не учитывается.
FIX_GROUND = [True]
HEAD_R = 6.5


def sword_fix(model, pose, b, d, L):
    p = model.world(b, [0.0, 0.0, 0.0], pose)
    hc = model.world("head", [0.0, -5.1, -0.4], pose)
    for _ in range(6):
        ap = sub(hc, p)
        s_ = max(0.0, min(L, dot(ap, d)))
        if s_ <= 2.0:
            break
        dv = sub(hc, add(p, scl(d, s_)))
        dist = length(dv)
        if dist >= HEAD_R:
            break
        away = scl(dv, -1.0 / dist) if dist > 1e-6 else norm(cross(d, [0.0, 1.0, 0.0]))
        d = norm(add(d, scl(away, (HEAD_R - dist) / s_ * 1.1)))
    if FIX_GROUND[0]:
        tip_y = p[1] + d[1] * L
        floor = 25.0                                    # земля — y 24 (Java, вниз +), остриё на 1 px в земле
        if tip_y > floor:
            ny = max(-1.0, min(1.0, (floor - p[1]) / L))
            h = [d[0], 0.0, d[2]]
            hl = length(h)
            h = scl(h, 1.0 / hl) if hl > 1e-6 else [0.0, 0.0, -1.0]
            hr = math.sqrt(max(0.0, 1.0 - ny * ny))
            d = [h[0] * hr, ny, h[2] * hr]
    return d


def twist_about(d, Ra, Rb):
    """Угол (рад) поворота вокруг оси d, переводящий Ra в Rb (оба с одной осью клинка d)."""
    xa = [Ra[0][0], Ra[1][0], Ra[2][0]]
    xb = [Rb[0][0], Rb[1][0], Rb[2][0]]
    return math.atan2(dot(cross(xa, xb), d), dot(xa, xb))


def bake_clip(fn, length_s, fps, loop, bones):
    """Как mobgen.bake, но мечи без переворотов: ориентация клинка «переносится» от кадра к кадру
    (кратчайший поворот за направлением), а накопленный крен плавно убирается к концу анимации —
    начало и конец совпадают с обычной позой (для плавного смешивания с покоем)."""
    PREV_PN.clear()
    n = int(round(length_s * fps))
    times = [min(k / fps, length_s) for k in range(n + 1)]
    poses = [fn(t) for t in times]
    for b in ("sword_r", "sword_l"):
        if not all("_sword" in p and b in p["_sword"] for p in poses):
            continue
        Rs = []
        for k, p in enumerate(poses):
            d, Rc, _ = p["_sword"][b]
            if k == 0:
                R = Rc
            else:
                dp = poses[k - 1]["_sword"][b][0]
                R = mm(arc_R(dp, d), Rs[-1])
            Rs.append(R)
        drift = twist_about(poses[-1]["_sword"][b][0], Rs[-1], poses[-1]["_sword"][b][1])
        for k, p in enumerate(poses):
            d, _, Rp = p["_sword"][b]
            R = mm(axis_R(d, drift * k / max(1, n)), Rs[k])
            p[b]["rot"] = to_euler_safe(mm(tr(Rp), R))
    # дорожки оружия: мировой поворот меча (кватернион) и масштаб — для отдельной модели меча
    LAST_TRACKS.clear()
    for b in ("sword_r", "sword_l"):
        q_prev, qs, ss = None, [], []
        for p in poses:
            Rp = p["_sword"][b][2]
            Rw = mm(Rp, euler_R(p[b]["rot"]))
            q = quat(Rw)
            if q_prev is not None and sum(q[i] * q_prev[i] for i in range(4)) < 0:
                q = [-v for v in q]
            q_prev = q
            qs.append([round(v, 5) for v in q])
            ss.append(round(p[b].get("scale", (1.0,))[0], 4))
        LAST_TRACKS[b] = {"fps": fps, "length": length_s, "loop": loop, "q": qs, "s": ss}
    lookup = dict(zip(times, poses))
    out = bake(lambda t: lookup[t], length_s, fps, loop, bones, unwrap=True)
    # Пустые точки хвата не имеют геометрии. Клинки используют отдельные кватернионы.
    for socket in W_TRACKS:
        out["bones"].pop(socket, None)
    anchor_end(out)
    return out


LAST_TRACKS = {}
W_TRACKS = {"sword_r": {}, "sword_l": {}}


def euler_R(rot):
    from mobgen import euler
    return euler(rot)


def quat(R_):
    tr_ = R_[0][0] + R_[1][1] + R_[2][2]
    if tr_ > 0:
        k = math.sqrt(tr_ + 1.0) * 2
        w, x, y, z = 0.25 * k, (R_[2][1] - R_[1][2]) / k, (R_[0][2] - R_[2][0]) / k, (R_[1][0] - R_[0][1]) / k
    elif R_[0][0] > R_[1][1] and R_[0][0] > R_[2][2]:
        k = math.sqrt(1.0 + R_[0][0] - R_[1][1] - R_[2][2]) * 2
        w, x, y, z = (R_[2][1] - R_[1][2]) / k, 0.25 * k, (R_[0][1] + R_[1][0]) / k, (R_[0][2] + R_[2][0]) / k
    elif R_[1][1] > R_[2][2]:
        k = math.sqrt(1.0 + R_[1][1] - R_[0][0] - R_[2][2]) * 2
        w, x, y, z = (R_[0][2] - R_[2][0]) / k, (R_[0][1] + R_[1][0]) / k, 0.25 * k, (R_[1][2] + R_[2][1]) / k
    else:
        k = math.sqrt(1.0 + R_[2][2] - R_[0][0] - R_[1][1]) * 2
        w, x, y, z = (R_[1][0] - R_[0][1]) / k, (R_[0][2] + R_[2][0]) / k, (R_[1][2] + R_[2][1]) / k, 0.25 * k
    return [x, y, z, w]


def B(name, fn, length_s, fps, loop, bones):
    out = bake_clip(fn, length_s, fps, loop, bones)
    for b in W_TRACKS:
        if name == "slash" and b == "sword_r":
            # Разворот над плечом у 2.75 с распределён на соседние отсчёты.
            qs = LAST_TRACKS[b]["q"]
            mid = round(2.75*fps)
            for _ in range(5):
                old = qs[:]
                for k in range(mid-4,mid+5):
                    q = [x+2*y+z for x,y,z in zip(*old[k-1:k+2])]
                    mag = math.sqrt(sum(x*x for x in q))
                    qs[k] = [round(x/mag,5) for x in q]
        W_TRACKS[b][name] = LAST_TRACKS[b]
    return out


def canonical(r):
    """Обычная запись Эйлера того же поворота (|y| ≤ 90°, x, z в −180..180) — такая же, как у покоя."""
    from mobgen import euler, to_euler
    return to_euler(euler(r))


def anchor_end(anim):
    """Непрерывные углы могут «уехать» на ±360° (или в равную запись) к концу анимации — тогда при
    плавном переходе в покой кость прокручивается на оборот (так «багались» мечи и правая рука).
    Здесь вторая половина анимации пересчитывается от обычной записи конечной позы, а в середине —
    мгновенный переход pre/post между двумя равными записями (видимого скачка нет)."""
    from mobgen import euler_near
    for bone, chans in anim["bones"].items():
        rot = chans.get("rotation")
        if not rot or len(rot) < 3:
            continue
        keys = sorted(rot.keys(), key=float)
        F = [rot[k]["post"] if isinstance(rot[k], dict) else rot[k] for k in keys]
        end = canonical(F[-1])
        end = euler_near(end, end)
        if max(abs(end[i] - F[-1][i]) for i in range(3)) < 1.0:
            continue
        B = [None] * len(F)
        B[-1] = end
        for k in range(len(F) - 2, -1, -1):
            B[k] = euler_near(F[k], B[k + 1])
        m = len(F) // 2
        for k in range(m, len(F)):
            if k == m:
                rot[keys[k]] = {"pre": [round(v, 2) for v in F[k]], "post": [round(v, 2) for v in B[k]]}
            else:
                rot[keys[k]] = [round(v, 2) for v in B[k]]


def to_euler_safe(R):
    from mobgen import to_euler
    if abs(R[2][0]) > 0.99999:                            # шарнирный замок: крен в 0, всё в тангаж
        b = -90.0 if R[2][0] > 0 else 90.0
        a = math.degrees(math.atan2(-R[1][2], R[1][1]))
        return [a, b, 0.0]
    return to_euler(R)


def gait(w, stride, lift, base_y=22.0, width=2.8, z0=0.0):
    """Ступни по эллипсу: фаза w, шаг stride (вперёд‑назад), подъём lift."""
    r = (-width, base_y - lift * max(0.0, math.sin(w)), z0 - stride * math.cos(w))
    l = (width, base_y - lift * max(0.0, -math.sin(w)), z0 + stride * math.cos(w))
    return r, l


# ---------- фаза 1: сгорбленный голодный зверь ----------
HUNCH = dict(body=(8, 0, 0), body_pos=(0, 3.2, 0), torso=(34, 0, 0), neck=(-8, 0, 0), head=(-30, 0, 0),
             rf=(-3.2, 22, 1.2), lf=(3.2, 22, -1.2), rh=(-7.8, 9.0, -9.5), lh=(7.8, 9.0, -9.5),
             r_pole=(0.6, -0.3, 1), l_pole=(-0.6, -0.3, 1), rhand=(-20, 0, 0), lhand=(-20, 0, 0),
             rcurl=24.0, lcurl=24.0, jaw=8.0, ribbon=2.0, sw=0.0, halo=0.0)


def idle1(t):
    w = 2 * math.pi * t / 2.6
    pr = P(HUNCH)
    pr["body_pos"] = (0, 3.2 + 0.4 * math.sin(w), 0)
    pr["torso"] = (34 + 2.5 * math.sin(w + 0.4), 0, 0)
    pr["head"] = (-30 + 3 * math.sin(w + 1.0), 6 * math.sin(w * 0.5), 3 * math.sin(w * 0.5 + 1))
    pr["jaw"] = 8 + 6 * max(0.0, math.sin(w * 2))
    pr["rh"] = (-7.8, 9.0 + 0.6 * math.sin(w + 0.6), -9.5)
    pr["lh"] = (7.8, 9.0 + 0.6 * math.sin(w + 0.9), -9.5)
    pr["rcurl"] = 24 + 10 * math.sin(w * 2)
    pr["lcurl"] = 24 + 10 * math.sin(w * 2 + 1.5)
    pr["hair"] = 3 * math.sin(w - 0.8)
    return resolve(pr)


def walk1(t):
    w = 2 * math.pi * t / 1.4
    pr = P(HUNCH)
    pr["rf"], pr["lf"] = gait(w, 4.5, 3.0, width=3.2)
    pr["body_pos"] = (0, 3.4 + 0.8 * abs(math.sin(w)), 0)
    pr["body"] = (8, 6 * math.sin(w), 4 * math.sin(w))
    pr["torso"] = (34, -6 * math.sin(w), -3 * math.sin(w))
    pr["head"] = (-30, 8 * math.sin(w), 4 * math.sin(w + 0.5))
    pr["rh"] = (-7.8, 8.5 + 1.0 * math.sin(w), -9.5 - 3.5 * math.sin(w))
    pr["lh"] = (7.8, 8.5 - 1.0 * math.sin(w), -9.5 + 3.5 * math.sin(w))
    pr["toe_r"] = -12 * max(0.0, math.sin(w))
    pr["toe_l"] = -12 * max(0.0, -math.sin(w))
    pr["jaw"] = 10 + 4 * math.sin(2 * w)
    pr["hair"] = 6 * math.sin(2 * w)
    pr["ribbon"] = 4 + 3 * math.sin(2 * w)
    return resolve(pr)


def run1(t):
    # тяжёлый галоп: корпус низко, когти почти касаются земли
    w = 2 * math.pi * t / 0.8
    pr = P(HUNCH, torso=(46, 0, 0), head=(-44, 0, 0), body_pos=(0, 4.2, 0), body=(12, 0, 0))
    pr["rf"], pr["lf"] = gait(w, 7.5, 4.5, width=3.2)
    pr["body_pos"] = (0, 4.4 + 1.4 * abs(math.sin(w)), 0)
    pr["body"] = (12, 8 * math.sin(w), 0)
    pr["rh"] = (-8.2, 6.5 + 2.0 * math.sin(w + 2.4), -12 - 6 * math.sin(w + 2.4))
    pr["lh"] = (8.2, 6.5 - 2.0 * math.sin(w + 2.4), -12 + 6 * math.sin(w + 2.4))
    pr["toe_r"] = -18 * max(0.0, math.sin(w))
    pr["toe_l"] = -18 * max(0.0, -math.sin(w))
    pr["jaw"] = 18 + 6 * math.sin(2 * w)
    pr["hair"] = 14 + 6 * math.sin(2 * w)
    pr["ribbon"] = 18 + 6 * math.sin(2 * w)
    return resolve(pr)


# «Неуклюжий замах»: разворот и рёв, лапа высоко за головой, пауза‑напряжение — и всем телом обрушивает
# её в землю перед собой (удар на 1.15 с), когти застревают и волочатся назад.
SWING = [
    (0.00, HUNCH, "lin"),
    (0.40, dict(torso=(28, -38, -6), body=(6, -16, 0), body_pos=(0, 4.6, 0), head=(-26, 26, 0), rh=(-11, 8, 6),
                r_pole=(0.6, -0.4, 1), lh=(6, 8, -13), rhand=(10, 0, 0), rcurl=10.0, jaw=24.0,
                rf=(-3.6, 22, 2.6), lf=(3.0, 22, -3.4)), "out"),
    (0.85, dict(torso=(-2, -44, -14), body=(-6, -18, 0), body_pos=(0, 1.2, 0), head=(-6, 30, 0), neck=(-6, 0, 0),
                rh=(-9, -24, 9), r_pole=(0.3, 1, 0.5), rhand=(40, 0, 0), rcurl=-15.0, lh=(9, 2, -12), jaw=44.0,
                ribbon=-4.0), "ease"),
    (1.00, dict(torso=(-4, -46, -15), rh=(-9.5, -25, 10), jaw=48.0), "lin"),
    (1.15, dict(torso=(56, 30, 10), body=(18, 18, 0), body_pos=(0, 7.5, 0), head=(-44, -18, 0), neck=(-10, 0, 0),
                rh=(4, 15, -16), r_pole=(1, 0, 0.6), rhand=(-50, 0, 0), rcurl=45.0, lh=(10, 6, -6),
                rf=(-3.6, 22, 4.2), lf=(3.4, 22, -6.0), jaw=20.0, hair=24.0, ribbon=14.0), "in"),
    (1.35, dict(torso=(60, 32, 11), body_pos=(0, 8.0, 0), rh=(4.5, 16, -15.5), hair=10.0), "out"),
    (1.75, dict(torso=(48, 16, 6), rh=(-3, 13, -10), rcurl=55.0, body_pos=(0, 6.0, 0), jaw=14.0), "ease"),
    (2.20, HUNCH, "ease"),
]


def swing(t):
    return resolve(layered(stretch(SWING), t))


# «Голодный бросок»: распрямляется во весь рост, руки с когтями вскинуты в стороны, вопль;
# резко приседает и прыгает (прыжок на 1.2 с)
UNFURL = dict(body=(-12, 0, 0), body_pos=(0, -0.8, 0), torso=(-16, 0, 0), neck=(-12, 0, 0), head=(-20, 0, 0),
              rh=(-18, -22, 1), lh=(18, -22, 1), r_pole=(0, 0.4, 1), l_pole=(0, 0.4, 1), rhand=(20, 0, -30),
              lhand=(20, 0, 30), rcurl=-25.0, lcurl=-25.0, jaw=48.0, ribbon=-8.0, rf=(-4.2, 22, 0.5),
              lf=(4.2, 22, -0.5), hair=-10.0)
CROUCH = dict(body=(22, 0, 0), body_pos=(0, 8.5, 0), torso=(42, 0, 0), neck=(-14, 0, 0), head=(-42, 0, 0),
              rh=(-9, 5, -8), lh=(9, 5, -8), rhand=(-20, 0, 0), lhand=(-20, 0, 0), rcurl=30.0, lcurl=30.0, jaw=24.0,
              rf=(-3.8, 22, 3.6), lf=(3.8, 22, -2.6), ribbon=6.0)
POUNCE_START = [
    (0.00, HUNCH, "lin"),
    (0.55, UNFURL, "out"),
    (0.85, dict(UNFURL, head=(-28, 0, 0), jaw=56.0, rh=(-19, -23, 2), lh=(19, -23, 2)), "lin"),
    (1.20, CROUCH, "in"),
]
AIR = dict(body=(32, 0, 0), body_pos=(0, 0, 0), torso=(30, 0, 0), neck=(-20, 0, 0), head=(-38, 0, 0),
           rh=(-7, 1, -22), lh=(7, 1, -22), r_pole=(0.4, -1, 0.3), l_pole=(-0.4, -1, 0.3), rhand=(-60, 0, 0),
           lhand=(-60, 0, 0), rcurl=-20.0, lcurl=-20.0, jaw=50.0, rf=(-3.2, 14, 9), lf=(3.2, 12, 7), toe_r=40.0,
           toe_l=40.0, ribbon=40.0, hair=40.0)


def pounce_start(t):
    pr = layered(stretch(POUNCE_START), t)
    if 0.66 < t < 1.02:                                     # дрожь от вопля
        k = math.sin(math.pi * (t - 0.66) / 0.36)
        pr["head"] = add(list(pr["head"]), [4 * math.sin(t * 90) * k, 5 * math.sin(t * 70) * k, 0])
    return resolve(pr)


def pounce_air(t):
    w = 2 * math.pi * t / 0.6
    pr = P(HUNCH, **AIR)
    pr["rcurl"] = -20 + 8 * math.sin(w)
    pr["lcurl"] = -20 + 8 * math.sin(w + 1)
    pr["ribbon"] = 40 + 8 * math.sin(w)
    pr["hair"] = 40 + 6 * math.sin(w + 1)
    pr["jaw"] = 50 + 4 * math.sin(2 * w)
    return resolve(pr)


# приземление: обе лапы впечатываются в землю, низкая поза, медленно поднимается с рыком
POUNCE_LAND = [
    (0.00, dict(HUNCH, body=(30, 0, 0), body_pos=(0, 10.0, 0), torso=(54, 0, 0), head=(-46, 0, 0),
                rh=(-8, 13, -15), lh=(8, 13, -15), rhand=(-40, 0, 0), lhand=(-40, 0, 0), rcurl=45.0, lcurl=45.0,
                jaw=40.0, rf=(-4.2, 22, 3.0), lf=(4.2, 22, -1.0), ribbon=30.0, hair=30.0), "lin"),
    (0.25, dict(body_pos=(0, 9.0, 0), ribbon=6.0, hair=6.0, rh=(-8, 14, -14), lh=(8, 14, -14)), "out"),
    (0.70, dict(body_pos=(0, 8.2, 0), torso=(50, 0, 0), head=(-34, 0, 0), jaw=50.0), "ease"),
    (1.40, HUNCH, "ease"),
]


def pounce_land(t):
    return resolve(layered(stretch(POUNCE_LAND), t))


# «Разрыв земли» (вместо пожирания): встаёт на дыбы, обе лапы высоко над головой, рёв (0–0.8 с) —
# обрушивает когти в землю (1.0 с: от удара вперёд бежит волна кровавых гейзеров) — вырывает когти,
# снова вскидывает — второй, ещё более тяжёлый удар (1.85 с: три волны веером) — медленно поднимается.
RIFT_UP = dict(UNFURL, rh=(-14, -24, -2), lh=(14, -24, -2), rcurl=-25.0, lcurl=-25.0, jaw=50.0, head=(-26, 0, 0))
RIFT_SLAM = dict(HUNCH, body=(28, 0, 0), body_pos=(0, 9.5, 0), torso=(52, 0, 0), neck=(-8, 0, 0), head=(-44, 0, 0),
                 rh=(-7, 14, -15), lh=(7, 14, -15), r_pole=(0.6, -0.3, 1), l_pole=(-0.6, -0.3, 1),
                 rhand=(-40, 0, 0), lhand=(-40, 0, 0), rcurl=45.0, lcurl=45.0, jaw=30.0,
                 rf=(-4.0, 22, 3.0), lf=(4.0, 22, -1.5), ribbon=24.0, hair=24.0)
RIFT = [
    (0.00, HUNCH, "lin"),
    (0.55, RIFT_UP, "out"),
    (0.80, dict(rh=(-13, -25, -1), lh=(13, -25, -1), body_pos=(0, -1.2, 0), jaw=54.0), "lin"),
    (1.00, RIFT_SLAM, "in"),
    (1.20, dict(body_pos=(0, 9.0, 0), ribbon=8.0, hair=8.0), "out"),
    (1.55, dict(body=(6, 0, 0), body_pos=(0, 3.0, 0), torso=(14, 0, 0), head=(-24, 0, 0), rh=(-12, -20, 0),
                lh=(12, -20, 0), r_pole=(0.2, 0.5, 1), l_pole=(-0.2, 0.5, 1), rhand=(10, 0, -20), lhand=(10, 0, 20),
                rcurl=-15.0, lcurl=-15.0, jaw=48.0, ribbon=-4.0, hair=-4.0), "ease"),
    (1.85, dict(RIFT_SLAM, body_pos=(0, 10.5, 0), torso=(58, 0, 0), body=(30, 0, 0)), "in"),
    (2.10, dict(body_pos=(0, 9.8, 0), ribbon=8.0, hair=8.0), "out"),
    (2.90, HUNCH, "ease"),
]


def rift(t):
    pr = layered(RIFT, t)
    if 0.55 < t < 0.8:                                      # дрожь от рёва
        k = math.sin(math.pi * (t - 0.55) / 0.25)
        pr["head"] = add(list(pr["head"]), [4 * math.sin(t * 90) * k, 5 * math.sin(t * 70) * k, 0])
    return resolve(pr)


# ---------- смена фазы: судороги → выпрямляется, мечи и венец появляются ----------
UPRIGHT = dict(body=(0, 0, 0), body_pos=(0, 0.3, 0), torso=(-3, 0, 0), neck=(2, 0, 0), head=(4, 0, 0),
               rf=(-2.9, 22, 0.8), lf=(2.9, 22, -0.8), rh=(-10.0, 3.0, -9.0), lh=(10.0, 3.0, -9.0),
               r_pole=(0.5, -0.2, 1), l_pole=(-0.5, -0.2, 1), rhand=(-10, 0, 0), lhand=(-10, 0, 0),
               rcurl=70.0, lcurl=70.0, rdir=(-0.5, -0.12, -0.86), ldir=(0.5, -0.12, -0.86), rroll=0.0, lroll=0.0,
               jaw=2.0, ribbon=0.0, sw=SW, halo=1.0, hair=0.0)


# Кокон (TRANSFORM, 3.0 с, переход на 2.2 с = серверный тик 44): судороги → сжимается в комок, руки обхватывают
# тело, кокон пульсирует (удары сердца раз в 0.5 с с 0.9 с) → напряжение → вырывается: распрямляется, руки
# с мечами раскинуты, рёв → поза второй фазы.
COCOON_CURL = dict(CROUCH, body=(16, 0, 0), body_pos=(0, 10.5, 0), torso=(40, 0, 0), neck=(8, 0, 0), head=(14, 0, 0),
                   rh=(2.5, 9.5, -7.5), lh=(-2.5, 10.5, -7.0), r_pole=(0.8, -0.6, 0.4), l_pole=(-0.8, -0.6, 0.4),
                   rhand=(-30, 0, 0), lhand=(-30, 0, 0), rcurl=70.0, lcurl=70.0, jaw=0.0, ribbon=12.0, hair=12.0,
                   sw=0.0, halo=0.0)
COCOON_BEAT0, COCOON_BEAT, COCOON_TENSE = 0.9, 0.5, 2.12


def heartbeat(t):
    """Двойной удар сердца раз в COCOON_BEAT с: 0..1."""
    if t < COCOON_BEAT0 - 0.1 or t > COCOON_TENSE:
        return 0.0
    ph = (t - COCOON_BEAT0) % COCOON_BEAT
    return math.exp(-(ph / 0.05) ** 2) + 0.6 * math.exp(-((ph - 0.15) / 0.05) ** 2)


def transform(t):
    keys = [
        (0.00, HUNCH, "lin"),
        (0.25, dict(torso=(54, 10, 8), head=(-50, -20, 0), jaw=40.0, body_pos=(0, 5.0, 0)), "out"),
        (0.50, dict(torso=(40, -14, -10), head=(-20, 24, 10)), "ease"),
        (0.85, COCOON_CURL, "ease"),
        (1.90, dict(COCOON_CURL, body_pos=(0, 11.2, 0), torso=(44, 0, 0)), "lin"),
        (COCOON_TENSE, dict(COCOON_CURL, body_pos=(0, 11.8, 0), torso=(48, 0, 0), head=(20, 0, 0),
                            rh=(3.0, 9.0, -7.0), lh=(-3.0, 10.0, -6.5)), "in"),
        (2.25, dict(UPRIGHT, body=(-6, 0, 0), body_pos=(0, -1.0, 0), torso=(-22, 0, 0), neck=(-12, 0, 0),
                    head=(-34, 0, 0), rh=(-24, -6, 2), lh=(24, -6, 2), r_pole=(0, 0.6, 1), l_pole=(0, 0.6, 1),
                    rhand=(0, 0, -20), lhand=(0, 0, 20), rcurl=70.0, lcurl=70.0, rdir=(-1, -0.2, 0.1),
                    ldir=(1, -0.2, 0.1), jaw=50.0, sw=SW * 0.6, halo=0.6, ribbon=-16.0, hair=-20.0), "out"),
        (2.50, dict(sw=SW, halo=1.0, jaw=40.0, head=(-30, 0, 0), torso=(-16, 0, 0), body_pos=(0, -0.4, 0)), "out"),
        (3.00, UPRIGHT, "ease"),
    ]
    pr = keyed(keys, t)
    if t < 0.85:                                            # судороги
        k = math.sin(math.pi * t / 0.85)
        pr["torso"] = add(list(pr["torso"]), [3 * math.sin(t * 70) * k, 4 * math.sin(t * 53) * k, 0])
        pr["head"] = add(list(pr["head"]), [6 * math.sin(t * 61) * k, 8 * math.sin(t * 47) * k, 0])
    hb = heartbeat(t)
    if hb > 0:                                              # тело вздрагивает с ударами сердца кокона
        pr["body_pos"] = add(list(pr["body_pos"]), [0, -0.7 * hb, 0])
        pr["torso"] = add(list(pr["torso"]), [-4 * hb, 0, 0])
        pr["head"] = add(list(pr["head"]), [-3 * hb, 0, 0])
    if 1.95 < t < 2.2:                                      # напряжение перед разрывом — мелкая дрожь
        k = math.sin(math.pi * (t - 1.95) / 0.25)
        pr["torso"] = add(list(pr["torso"]), [2 * math.sin(t * 120) * k, 2 * math.sin(t * 97) * k, 0])
    return resolve(pr)


# ---------- фаза 2: выпрямленный, изящный мечник ----------
def idle2(t):
    w = 2 * math.pi * t / 3.0
    pr = P(UPRIGHT)
    pr["body_pos"] = (0, 0.3 + 0.3 * math.sin(w), 0)
    pr["torso"] = (-3 + 1.5 * math.sin(w + 0.5), 3 * math.sin(w * 0.5), 0)
    pr["head"] = (4 + 2 * math.sin(w + 1), -4 * math.sin(w * 0.5), 2 * math.sin(w))
    pr["rh"] = (-10.0, 3.0 + 0.4 * math.sin(w + 0.3), -9.0)
    pr["lh"] = (10.0, 3.0 + 0.4 * math.sin(w + 0.6), -9.0)
    pr["rdir"] = (-0.5, -0.12 + 0.04 * math.sin(w), -0.86)
    pr["ldir"] = (0.5, -0.12 + 0.04 * math.sin(w + 1), -0.86)
    pr["hair"] = 2 * math.sin(w - 0.8)
    pr["ribbon"] = 2 * math.sin(w - 0.4)
    return resolve(pr)


def walk2(t):
    w = 2 * math.pi * t / 1.2
    pr = P(UPRIGHT)
    pr["rf"], pr["lf"] = gait(w, 4.0, 2.4, width=2.4)
    pr["body_pos"] = (0, 0.6 + 0.5 * abs(math.sin(w)), 0)
    pr["body"] = (2, 5 * math.sin(w), 0)
    pr["torso"] = (-2, -7 * math.sin(w), 0)
    pr["head"] = (4, 2 * math.sin(w), 0)
    pr["rh"] = (-10.0, 3.0 + 0.5 * abs(math.sin(w)), -9.0 - 1.5 * math.sin(w))
    pr["lh"] = (10.0, 3.0 + 0.5 * abs(math.sin(w)), -9.0 + 1.5 * math.sin(w))
    pr["rdir"] = (-0.5, -0.12 + 0.05 * math.sin(w), -0.86)
    pr["ldir"] = (0.5, -0.12 - 0.05 * math.sin(w), -0.86)
    pr["toe_r"] = -10 * max(0.0, math.sin(w))
    pr["toe_l"] = -10 * max(0.0, -math.sin(w))
    pr["ribbon"] = 6 + 3 * math.sin(2 * w)
    pr["hair"] = 4 * math.sin(2 * w)
    return resolve(pr)


RUN2 = dict(UPRIGHT, body=(14, 0, 0), torso=(8, 0, 0), head=(-14, 0, 0), rh=(-11, 3, -6), lh=(11, 3, -6),
            rdir=(-0.7, 0.3, -0.65), ldir=(0.7, 0.3, -0.65), ribbon=30.0, hair=26.0)


def run2(t):
    w = 2 * math.pi * t / 0.7
    pr = P(RUN2)
    pr["rf"], pr["lf"] = gait(w, 8.0, 4.5, width=2.6)
    pr["body_pos"] = (0, 1.4 + 1.2 * abs(math.sin(w)), 0)
    pr["body"] = (14, 6 * math.sin(w), 0)
    pr["toe_r"] = -20 * max(0.0, math.sin(w))
    pr["toe_l"] = -20 * max(0.0, -math.sin(w))
    pr["ribbon"] = 30 + 6 * math.sin(2 * w)
    pr["hair"] = 26 + 5 * math.sin(2 * w)
    return resolve(pr)


# «Жатва»: тяжёлая серия из трёх ударов, каждый перетекает в следующий.
# 1) правый меч заведён далеко назад‑вправо, корпус скручен — широкий горизонтальный разрез справа налево (≈1.05 с);
# 2) инерция закручивает корпус — левый меч снизу‑слева рассекает вверх наискось направо (≈1.72 с);
# 3) оба меча медленно взлетают над головой — двойной удар сверху в землю (2.45 с), мечи застревают.
REAP = [
    (0.00, UPRIGHT, "lin"),
    (0.60, dict(torso=(4, -58, 0), body=(2, -22, 0), head=(-2, 40, 0), body_pos=(0, 3.0, 0), rh=(-15, -9, 7),
                r_pole=(0.2, 0.6, 1), rdir=(-0.7, -0.2, 0.68), rroll=-30.0, lh=(8, 4, -10), ldir=(0.35, 0.3, -0.9),
                rf=(-3.6, 22, 3.4), lf=(3.4, 22, -3.6), ribbon=-6.0, jaw=20.0), "out"),
    (0.78, dict(torso=(5, -62, 0), rh=(-16, -9, 8)), "lin"),
    (0.92, dict(torso=(8, -30, 0), body=(4, -10, 0), rh=(-11, -7, -12), r_pole=(0.6, 0.3, 1), rdir=(-0.85, -0.05, -0.5),
                rroll=-60.0, body_pos=(0, 3.6, 0)), "in"),
    (1.05, dict(torso=(10, 8, 0), body=(6, 4, 0), head=(-8, -6, 0), rh=(2, -6, -15), r_pole=(1, 0, 0.6),
                rdir=(0.0, -0.02, -1), rroll=-80.0, rf=(-3.6, 22, -1.0), lf=(3.6, 22, 1.5)), "lin"),
    (1.20, dict(torso=(8, 44, 0), body=(6, 18, 0), head=(-6, -32, 0), rh=(9, -5, -10), rdir=(0.9, 0.0, -0.35),
                rroll=-80.0, lh=(12, 4, 6), l_pole=(-0.2, 0.6, 1), ldir=(0.6, 0.35, 0.7), lroll=30.0,
                ribbon=18.0, hair=14.0, rf=(-3.4, 22, -3.0), lf=(3.6, 22, 4.0)), "out"),
    (1.45, dict(torso=(6, 58, 0), body=(4, 22, 0), head=(-4, -40, 0), rh=(8, 3, 2), rdir=(0.75, 0.2, 0.6),
                rroll=-40.0, lh=(13, 5, 7), ldir=(0.55, 0.4, 0.72), body_pos=(0, 3.4, 0)), "ease"),
    (1.62, dict(torso=(2, 30, 0), body=(2, 12, 0), lh=(8, -2, -13), l_pole=(-0.6, 0.4, 1), ldir=(0.75, 0.05, -0.6),
                lroll=60.0), "in"),
    (1.72, dict(torso=(-4, 0, 0), body=(0, 2, 0), head=(-10, 0, 0), lh=(-2, -8, -14), ldir=(0.0, -0.3, -0.95),
                lroll=80.0), "lin"),
    (1.85, dict(torso=(-8, -40, 0), body=(-2, -14, 0), head=(-14, 26, 0), lh=(-9, -14, -6), l_pole=(-1, 0.4, 0.6),
                ldir=(-0.75, -0.55, -0.35), lroll=80.0, rh=(-10, 4, -6), rdir=(-0.75, 0.15, -0.64), rroll=0.0,
                ribbon=14.0, hair=12.0, body_pos=(0, 2.4, 0)), "out"),
    (2.05, dict(torso=(-18, 0, 0), body=(-4, 0, 0), head=(-26, 0, 0), body_pos=(0, -0.6, 0), rh=(-8, -23, 3),
                lh=(8, -23, 3), r_pole=(1, 0.3, 0.6), l_pole=(-1, 0.3, 0.6), rdir=(-0.35, -0.7, 0.62),
                ldir=(0.35, -0.7, 0.62), rroll=0.0, lroll=0.0, jaw=44.0, ribbon=-8.0, hair=-6.0,
                rf=(-3.4, 22, 1.0), lf=(3.4, 22, -1.0)), "ease"),
    (2.25, dict(rh=(-8, -24, 4), lh=(8, -24, 4), rdir=(-0.3, -0.62, 0.72), ldir=(0.3, -0.62, 0.72),
                body_pos=(0, -1.0, 0), jaw=50.0), "lin"),
    (2.45, dict(torso=(34, 0, 0), body=(20, 0, 0), head=(-34, 0, 0), body_pos=(0, 8.0, 0), rh=(-5, 12, -14),
                lh=(5, 12, -14), r_pole=(0.6, 0, 1), l_pole=(-0.6, 0, 1), rdir=(-0.1, 0.42, -0.9),
                ldir=(0.1, 0.42, -0.9), rf=(-3.6, 22, 2.8), lf=(3.6, 22, -4.0), jaw=24.0, ribbon=26.0,
                hair=22.0), "in"),
    (2.75, dict(body_pos=(0, 7.4, 0), ribbon=10.0, hair=8.0), "out"),
    (3.05, dict(rdir=(-0.75, 0.05, -0.66), ldir=(0.75, 0.05, -0.66), body_pos=(0, 2.6, 0), body=(4, 0, 0),
                torso=(4, 0, 0), head=(-6, 0, 0)), "ease"),
    (3.40, UPRIGHT, "ease"),
]


# «Жатва» тяжелее: замахи ×1.6–1.7, сами удары ×1.3, удар сверху ×1.9 (не «щелчок», а обрушение)
REAP_W = warp(REAP, [(0.0, 0.78, 1.7), (0.78, 1.20, 1.3), (1.20, 1.45, 1.6), (1.45, 1.85, 1.3),
                     (1.85, 2.25, 1.6), (2.25, 2.45, 1.9), (2.45, 2.75, 1.3)])


def slash(t):
    return resolve(layered(REAP_W, t))


# «Пронзатель»: медленно сжимается, мечи у бёдер остриями вперёд, вес назад (0–0.85 с) —
# длинный выпад‑рывок с двойным уколом (0.9–1.3 с) — мечи вспарывают вверх и в стороны (1.55 с) — выпрямляется.
THRUST = [
    (0.00, UPRIGHT, "lin"),
    (0.75, dict(body=(-6, 0, 0), body_pos=(0, 4.5, 0), torso=(-6, 0, 0), head=(-6, 0, 0), rh=(-12, 4, 9),
                lh=(12, 4, 9), rdir=(-0.12, 0.05, -1), ldir=(0.12, 0.05, -1), rf=(-3.4, 22, -5.0), lf=(3.4, 22, 6.0),
                jaw=24.0, ribbon=-10.0), "out"),
    (0.88, dict(body_pos=(0, 5.0, 0), rh=(-12, 4, 10), lh=(12, 4, 10)), "lin"),
    (1.10, dict(body=(26, 0, 0), body_pos=(0, 3.2, 0), torso=(14, 0, 0), head=(-30, 0, 0), rh=(-4, -4, -19),
                lh=(4, -4, -19), r_pole=(1, 0, 0.2), l_pole=(-1, 0, 0.2), rdir=(0.04, 0.05, -1),
                ldir=(-0.04, 0.05, -1), rf=(-3.2, 22, 7.0), lf=(3.2, 22, -9.0), ribbon=34.0, hair=26.0,
                jaw=40.0), "in"),
    (1.30, dict(body_pos=(0, 3.4, 0), ribbon=28.0), "lin"),
    (1.55, dict(body=(-8, 0, 0), torso=(-18, 0, 0), head=(-22, 0, 0), body_pos=(0, 1.6, 0), rh=(-9, -19, -7),
                lh=(9, -19, -7), r_pole=(0.5, 0.6, 1), l_pole=(-0.5, 0.6, 1), rdir=(-0.45, -0.85, -0.25),
                ldir=(0.45, -0.85, -0.25), rroll=-30.0, lroll=30.0, ribbon=10.0, hair=6.0), "out"),
    (1.85, dict(body_pos=(0, 1.2, 0)), "lin"),
    (2.15, dict(rdir=(-0.75, 0.05, -0.66), ldir=(0.75, 0.05, -0.66), rh=(-10, 3, -6), lh=(10, 3, -6), torso=(0, 0, 0),
                body=(2, 0, 0)), "ease"),
    (2.50, UPRIGHT, "ease"),
]


THRUST_W = warp(THRUST, [(0.0, 0.88, 1.6), (0.88, 1.30, 1.3), (1.30, 1.55, 1.4)])


def thrust(t):
    return resolve(layered(THRUST_W, t))


# «Зов выводка»: скрещённые мечи над головой, вопль, дрожь (из земли бьют фонтаны крови) —
# мечи вонзаются в землю (1.5 с), из фонтанов вылезают мелкие.
SUMMON = [
    (0.00, UPRIGHT, "lin"),
    (0.70, dict(torso=(-14, 0, 0), neck=(-10, 0, 0), head=(-30, 0, 0), rh=(-6, -24, -1), lh=(6, -24, -1),
                r_pole=(1, 0.3, 0.3), l_pole=(-1, 0.3, 0.3), rdir=(0.5, -0.8, 0.32), ldir=(-0.5, -0.8, 0.32),
                jaw=44.0, body_pos=(0, -0.5, 0), ribbon=-8.0), "out"),
    (1.30, dict(jaw=50.0, head=(-34, 0, 0)), "lin"),
    (1.50, dict(body=(18, 0, 0), torso=(24, 0, 0), neck=(-4, 0, 0), head=(-24, 0, 0), body_pos=(0, 7.0, 0),
                rh=(-8, 13, -10), lh=(8, 13, -10), r_pole=(0.6, 0, 1), l_pole=(-0.6, 0, 1),
                rdir=(-0.15, 0.42, -0.9), ldir=(0.15, 0.42, -0.9), rf=(-3.4, 22, 2.4), lf=(3.4, 22, -2.4), jaw=20.0,
                ribbon=16.0), "in"),
    (1.90, dict(body_pos=(0, 6.5, 0)), "lin"),
    (2.25, dict(rdir=(-0.75, 0.05, -0.66), ldir=(0.75, 0.05, -0.66), body_pos=(0, 2.5, 0), body=(4, 0, 0), torso=(2, 0, 0)), "ease"),
    (2.60, UPRIGHT, "ease"),
]


def summon(t):
    pr = layered(stretch(SUMMON), t)
    if 0.84 < t < 1.56:
        k = math.sin(math.pi * (t - 0.84) / 0.72)
        pr["torso"] = add(list(pr["torso"]), [2 * math.sin(t * 80) * k, 3 * math.sin(t * 60) * k, 0])
        pr["head"] = add(list(pr["head"]), [4 * math.sin(t * 70) * k, 5 * math.sin(t * 50) * k, 0])
    return resolve(pr)


# «Кровавая кладка»: руки с мечами раскинуты в стороны и вверх (как на картинке), затем вонзает оба меча
# в землю на колене (1.0 с) — земля вокруг вскипает кровью, вырастают яйца (1.3 с).
EGGS = [
    (0.00, UPRIGHT, "lin"),
    (0.60, dict(torso=(-10, 0, 0), head=(-20, 0, 0), rh=(-21, -14, 0), lh=(21, -14, 0), r_pole=(0, 0.5, 1),
                l_pole=(0, 0.5, 1), rdir=(-0.6, -0.8, 0), ldir=(0.6, -0.8, 0), jaw=36.0, body_pos=(0, -0.3, 0),
                ribbon=-6.0), "out"),
    (0.80, dict(jaw=42.0, head=(-24, 0, 0)), "lin"),
    (1.00, dict(body=(22, 0, 0), body_pos=(0, 10.0, 0), torso=(28, 0, 0), head=(-24, 0, 0), rh=(-8, 15, -10),
                lh=(8, 15, -10), r_pole=(0.6, 0, 1), l_pole=(-0.6, 0, 1), rdir=(-0.1, 0.4, -0.91),
                ldir=(0.1, 0.4, -0.91), rf=(-3.0, 22, -3.5), lf=(3.0, 22, 5.0), toe_l=30.0, jaw=40.0,
                ribbon=12.0), "in"),
    (2.00, dict(body_pos=(0, 9.5, 0), head=(-34, 0, 0)), "lin"),
    (2.40, dict(rdir=(-0.75, 0.05, -0.66), ldir=(0.75, 0.05, -0.66), body_pos=(0, 3.0, 0), body=(6, 0, 0), torso=(4, 0, 0)), "ease"),
    (2.80, UPRIGHT, "ease"),
]


def eggs(t):
    return resolve(layered(stretch(EGGS), t))


# «Багровая казнь» (мощная, вместо вихря): приседает, мечи отведены назад как крылья, взмывает высоко,
# в воздухе вскидывает мечи над головой и обрушивается вниз остриями (удар при приземлении),
# стоит на колене с мечами в земле — и вырывает их широким разрезом в обе стороны (1.15 с после приземления).
EXEC_START = [
    (0.00, UPRIGHT, "lin"),
    (0.60, dict(body=(24, 0, 0), body_pos=(0, 8.0, 0), torso=(20, 0, 0), head=(-30, 0, 0), rh=(-14, -2, 8),
                lh=(14, -2, 8), r_pole=(0.3, 0.5, 1), l_pole=(-0.3, 0.5, 1), rdir=(-0.5, -0.3, 0.8),
                ldir=(0.5, -0.3, 0.8), rf=(-3.6, 22, 2.5), lf=(3.6, 22, -2.5), jaw=30.0, ribbon=10.0), "out"),
    (0.90, dict(body=(-10, 0, 0), body_pos=(0, -2.0, 0), torso=(-10, 0, 0), head=(-10, 0, 0), rh=(-6, -22, 2),
                lh=(6, -22, 2), r_pole=(1, 0.3, 0.6), l_pole=(-1, 0.3, 0.6), rdir=(0.25, -0.95, 0.2),
                ldir=(-0.25, -0.95, 0.2), rf=(-3.0, 16, 3.0), lf=(3.0, 15, -2.0), toe_r=30.0, toe_l=30.0,
                ribbon=-10.0), "in"),
]
AIR_UP = dict(body=(-20, 0, 0), body_pos=(0, 0, 0), torso=(-18, 0, 0), head=(-14, 0, 0), rh=(-5, -21, 4),
              lh=(5, -21, 4), r_pole=(1, 0.3, 0.6), l_pole=(-1, 0.3, 0.6), rdir=(0.2, -0.6, 0.8),
              ldir=(-0.2, -0.6, 0.8), rf=(-3.2, 14, 4), lf=(3.2, 15, 2), toe_r=40.0, toe_l=40.0, ribbon=-20.0,
              hair=-16.0, jaw=30.0)
AIR_DOWN = dict(body=(30, 0, 0), torso=(26, 0, 0), head=(-36, 0, 0), rh=(-4, 6, -14), lh=(4, 6, -14),
                r_pole=(1, 0, 0.4), l_pole=(-1, 0, 0.4), rdir=(0.05, 0.9, -0.45), ldir=(-0.05, 0.9, -0.45),
                rf=(-3.2, 18, -2), lf=(3.2, 17, 3), ribbon=40.0, hair=36.0, jaw=46.0)
EXEC_AIR = [(0.00, dict(EXEC_START[-1][1]), "lin"), (0.45, AIR_UP, "out"), (0.85, AIR_DOWN, "in"),
            (1.30, AIR_DOWN, "lin")]
EXEC_LAND = [
    (0.00, dict(UPRIGHT, body=(30, 0, 0), body_pos=(0, 10.5, 0), torso=(30, 0, 0), head=(-30, 0, 0),
                rh=(-6, 15, -11), lh=(6, 15, -11), r_pole=(0.6, 0, 1), l_pole=(-0.6, 0, 1),
                rdir=(-0.1, 0.4, -0.91), ldir=(0.1, 0.4, -0.91), rf=(-3.4, 22, -3.0), lf=(3.4, 22, 4.5),
                toe_l=30.0, jaw=40.0, ribbon=30.0, hair=26.0), "lin"),
    (0.25, dict(body_pos=(0, 9.8, 0), ribbon=8.0, hair=6.0), "out"),
    (0.80, dict(head=(-40, 0, 0), jaw=50.0), "lin"),
    (0.95, dict(torso=(34, 0, 0), body_pos=(0, 10.2, 0)), "lin"),
    (1.15, dict(body=(4, 0, 0), body_pos=(0, 3.0, 0), torso=(-6, 0, 0), head=(-10, 0, 0), rh=(-18, -2, -8),
                lh=(18, -2, -8), r_pole=(0, 0.5, 1), l_pole=(0, 0.5, 1), rdir=(-0.9, 0.12, -0.4),
                ldir=(0.9, 0.12, -0.4), rroll=-80.0, lroll=80.0, rf=(-4.2, 22, 0.5), lf=(4.2, 22, -0.5), toe_l=0.0,
                ribbon=20.0, hair=16.0, jaw=30.0), "in"),
    (1.50, dict(body_pos=(0, 2.6, 0), ribbon=10.0), "lin"),
    (2.20, UPRIGHT, "ease"),
]


EXEC_START_W = stretch(warp(EXEC_START, [(0.0, 0.6, 1.5)]))


def exec_start(t):
    return resolve(layered(EXEC_START_W, t))


def exec_air(t):
    FIX_GROUND[0] = False
    try:
        return resolve(layered(EXEC_AIR, t))
    finally:
        FIX_GROUND[0] = True


def exec_land(t):
    return resolve(layered(stretch(EXEC_LAND), t))


animations = {
    "idle1": B("idle1", idle1, 2.6, 20, True, A_BONES),
    "walk1": B("walk1", walk1, 1.4, 20, True, A_BONES),
    "run1": B("run1", run1, 0.8, 30, True, A_BONES),
    "swing": B("swing", swing, 2.2 * SLOW + TAIL, 60, False, A_BONES),
    "rift": B("rift", rift, 2.9 + TAIL, 60, False, A_BONES),
    "pounce_start": B("pounce_start", pounce_start, 1.2 * SLOW, 60, False, A_BONES),
    "pounce_air": B("pounce_air", pounce_air, 0.6, 20, True, A_BONES),
    "pounce_land": B("pounce_land", pounce_land, 1.4 * SLOW + TAIL, 60, False, A_BONES),
    "transform": B("transform", transform, 3.0, 60, False, A_BONES),
    "idle2": B("idle2", idle2, 3.0, 20, True, A_BONES),
    "walk2": B("walk2", walk2, 1.2, 20, True, A_BONES),
    "run2": B("run2", run2, 0.7, 30, True, A_BONES),
    "slash": B("slash", slash, REAP_W[-1][0] + TAIL, 60, False, A_BONES),
    "thrust": B("thrust", thrust, THRUST_W[-1][0] + TAIL, 60, False, A_BONES),
    "summon": B("summon", summon, 2.6 * SLOW + TAIL, 60, False, A_BONES),
    "eggs": B("eggs", eggs, 2.8 * SLOW + TAIL, 60, False, A_BONES),
    "exec_start": B("exec_start", exec_start, EXEC_START_W[-1][0], 60, False, A_BONES),
    "exec_air": B("exec_air", exec_air, 1.3, 60, False, A_BONES),
    "exec_land": B("exec_land", exec_land, 2.2 * SLOW + TAIL, 60, False, A_BONES),
}
# Авторские ключи, время в серверных тиках. Направления рук локальные,
# оси клинков мировые. Бёдра начинают перенос веса до распрямления плеча.
def court(yaw, lean, dip, rh, lh, spread, blade=(-.6,-.3,-1), other=(.8,.15,-.7), scale=0,
          foot=(-5,22,-6), rear=(5,22,5), bank=0):
    return P(UPRIGHT, body_pos=(bank*.12,dip,0), body=(lean*.33,yaw*.28,bank*.4),
             torso=(lean*.67,yaw*.72,bank*.6), head=(-lean*.72,-yaw*.72,-bank*.55),
             rh=rh,lh=lh,rf=foot,lf=rear,rdir=blade,ldir=other,sw=scale,
             ribbon=spread*.46,spread=spread,rcurl=68,lcurl=42)

rest = P(UPRIGHT, spread=0, sw=0)
open_hand = court(26,-9,2,(-20,-17,-5),(16,-12,-10),28,bank=6)
coil = court(58,-12,4,(-17,-29,0),(8,-6,-15),48,bank=12)
low = court(-48,32,7,(4,-7,-17),(22,-16,4),17,bank=-12)
hold = court(-65,18,5,(8,-14,-14),(19,-25,2),39,bank=-8)
high = court(-33,-14,2,(-6,-34,-7),(18,-9,1),50,bank=-13)
backhand = court(53,23,6,(-21,-9,-9),(1,-3,-12),25,bank=10)
aim = court(44,6,4,(-12,-13,4),(5,-13,-20),16,bank=-7)
point = court(-21,22,6,(-4,-16,-24),(16,-15,6),42,foot=(-5,22,-10),bank=-9)
pin = court(-5,34,8,(-7,-3,-20),(20,-21,1),32,bank=6)
vault = court(37,-16,2,(-10,-32,1),(15,-6,-9),44,(-.52,-1,.34),(.6,.3,-1),1.75,bank=10)
chop = court(-39,30,7,(3,-9,-18),(19,-18,3),24,(.72,.26,-1),(.95,-.3,.1),1.85,bank=-14)
crossed = court(-29,-6,3,(-5,-25,-10),(4,-22,-12),39,(.4,-1,-.4),(-.5,-1,-.3),1.58)
break_floor = court(26,37,9,(-13,-4,-15),(-3,-7,-18),45,(-.54,.36,-1),(-.08,.31,-1),1.78,bank=7)
sidestep = court(31,16,6,(-18,-11,1),(11,-10,-12),16,
                 foot=(-9,22,-2),rear=(3,17,4),bank=-17)
lunge = court(-26,26,6,(-3,-13,-23),(20,-17,1),36,foot=(-5,22,-11),rear=(4,21,8),bank=-5)
crouch = court(-59,30,10,(6,-4,-13),(14,-23,-8),14,foot=(-6,22,5),rear=(6,22,-6),bank=-14)
rake = court(11,40,10,(-9,2,-16),(15,-27,3),49,foot=(-7,22,1),rear=(5,22,-4),bank=8)
recover = court(64,16,6,(-21,-4,3),(7,-10,-16),30,bank=14)

def recital(name, sequence, turns=()):
    keys = [(t,p,e) for t,p,e in sequence]
    def sample(seconds):
        t = seconds*20
        pr = keyed(keys,t)
        pr["flow"] = t*.31
        pr["spread"] = keyed(keys,max(0,t-1.6))["spread"]
        for start,end,sign in turns:
            if start <= t <= end:
                u = (t-start)/(end-start)
                pr["root_y"] = sign*360*(u-math.sin(2*math.pi*u)*.055)
                pr["lf"] = (5,22-5*math.sin(math.pi*u),5)
        return resolve(pr)
    animations[name] = B(name,sample,keys[-1][0]/20,60,False,A_BONES)

recital("lash",[(0,rest,"ease"),(9,open_hand,"ease"),(16,coil,"out"),(19,high,"in"),
                (24,low,"out"),(30,hold,"ease"),(35,high,"in"),(41,backhand,"out"),
                (46,recover,"ease"),(59,rest,"ease")])
recital("needle",[(0,rest,"ease"),(9,open_hand,"ease"),(16,aim,"in"),(19,pin,"out"),
                  (23,pin,"ease"),(28,aim,"ease"),(31,point,"out"),(36,point,"ease"),(48,rest,"ease")])
recital("revel",[(0,rest,"ease"),(10,open_hand,"ease"),(21,coil,"ease"),(26,high,"in"),
                 (33,low,"out"),(38,hold,"ease"),(43,rake,"in"),(48,recover,"out"),
                 (51,coil,"ease"),(56,high,"in"),(60,low,"out"),(65,hold,"ease"),
                 (71,open_hand,"ease"),(76,aim,"in"),(79,point,"out"),(84,point,"ease"),(98,rest,"ease")],
                 [(22,34,-1),(37,48,1),(50,61,-1)])
armed = P(UPRIGHT,spread=0)
recital("cleave",[(0,armed,"ease"),(10,crossed,"ease"),(20,vault,"ease"),(23,vault,"in"),
                  (27,chop,"out"),(32,chop,"ease"),(40,crossed,"ease"),(42,crossed,"ease"),
                  (46,break_floor,"out"),(51,break_floor,"ease"),(64,armed,"ease")])
recital("flank",[(0,rest,"ease"),(4,aim,"ease"),(8,sidestep,"out"),(14,aim,"ease"),
                 (19,lunge,"out"),(23,low,"ease"),(29,hold,"ease"),(40,rest,"ease")])
recital("return_cut",[(0,rest,"ease"),(6,hold,"ease"),(14,crouch,"ease"),(19,rake,"in"),
                      (23,recover,"out"),(30,backhand,"ease"),(45,rest,"ease")])

def lateral(t, direction, phase):
    w = math.tau*t
    p = P(UPRIGHT if phase==2 else HUNCH)
    for i, key in enumerate(("rf","lf")):
        a = w+i*math.pi
        x = (-4 if i==0 else 4) + 3*direction*math.cos(a)
        p[key] = (x,22-3*max(0,math.sin(a)),(-2 if i==0 else 2))
    p["body_pos"] = (direction*1.1*math.sin(w),p["body_pos"][1]+1+.65*math.cos(2*w),0)
    p["torso"] = (p["torso"][0],9*math.sin(w),direction*6)
    p["head"] = (p["head"][0],-8*math.sin(w),-direction*4)
    p["flow"] = w
    p["ribbon"] = 7+4*math.cos(w)
    return resolve(p)

for ph in (1,2):
    for d, prefix in ((-1,"right"),(1,"left")):
        name = prefix+str(ph)
        animations[name] = B(name,lambda t: lateral(t,d,ph),1,30,True,A_BONES)

animations = {"animation.%s.%s" % (NAME, k): v for k, v in animations.items()}


# =====================================================================
# 4. Мелкий кровожад (bloodling): сгорбленный бесёнок из плоти, 0.7×1.2
# =====================================================================
LN = "bloodling"
L = Model(LN, 64, 64)
lb, lc = L.bone, L.cube
lb("root", None, (0, 0, 0))
lb("body", "root", (0, 9, 0))
lc("body", (-2.5, 8, -1.8), (5, 3, 3.6), "flesh", face="pelvis")
lb("torso", "body", (0, 10, 0))
lc("torso", (-3.2, 10, -2.2), (6.4, 6, 4.4), "flesh", face="ribcage")
lc("torso", (-0.4, 13, 2.0), (0.8, 2.2, 0.8), "claw", face="spike", rot=(-40, 0, 0), pivot=(0, 13, 2.4))
lc("torso", (-0.4, 10.8, 1.9), (0.8, 1.8, 0.8), "claw", face="spike", rot=(-40, 0, 0), pivot=(0, 10.8, 2.3))
lb("head", "torso", (0, 16, -1.0))
lc("head", (-2.5, 16.5, -5.0), (5, 4.5, 5), "mask", face="skull")
lb("jaw", "head", (0, 17.2, -0.5))
lc("jaw", (-2.3, 15.0, -5.2), (4.6, 2.2, 4.6), "jaw", face="jaw")
for nm, px, s in (("right", -3.6, -1), ("left", 3.6, 1)):
    lb(nm + "_arm", "torso", (px, 15.2, -0.5))
    lc(nm + "_arm", (px - 0.9, 8.5, -1.4), (1.8, 6.7, 1.8), "flesh", face="upper")
    lb(nm + "_fore", nm + "_arm", (px, 8.5, -0.5))
    lc(nm + "_fore", (px - 0.8, 3.5, -1.3), (1.6, 5, 1.6), "flesh", face="fore")
    for k in range(3):
        lc(nm + "_fore", (px - 0.75 + 0.55 * k, 0.5, -1.4), (0.5, 3.2, 0.5), "claw", face="finger")
    lb(nm + "_leg", "body", (px * 0.5, 8.5, 0))
    lc(nm + "_leg", (px * 0.5 - 1, 4, -1), (2, 4.5, 2), "flesh", face="thigh")
    lb(nm + "_shin", nm + "_leg", (px * 0.5, 4, 0))
    lc(nm + "_shin", (px * 0.5 - 0.9, 0, -0.9), (1.8, 4, 1.8), "flesh", face="shin")
    lc(nm + "_shin", (px * 0.5 - 1, 0, -2.6), (2, 1, 1.8), "claw", face="toe")
L.pack()
L.finalize()
LP = make_painter(L, 1, 13)

L_BONES = ["root", "body", "torso", "head", "jaw", "right_arm", "right_fore", "left_arm", "left_fore",
           "right_leg", "right_shin", "left_leg", "left_shin"]


def lpose(body=(0, 0, 0), bpos=(0, 0, 0), torso=(30, 0, 0), head=(-30, 0, 0), jaw=8.0, ra=(-30, 0, 10),
          rf=(-30, 0, 0), la=(-30, 0, -10), lf=(-30, 0, 0), rl=(-10, 20), ll=(-10, 20)):
    return {"root": {"rot": (0, 0, 0)}, "body": {"rot": body, "pos": bpos}, "torso": {"rot": torso},
            "head": {"rot": head}, "jaw": {"rot": (jaw, 0, 0)}, "right_arm": {"rot": ra}, "right_fore": {"rot": rf},
            "left_arm": {"rot": la}, "left_fore": {"rot": lf},
            "right_leg": {"rot": (rl[0], 0, 0)}, "right_shin": {"rot": (rl[1], 0, 0)},
            "left_leg": {"rot": (ll[0], 0, 0)}, "left_shin": {"rot": (ll[1], 0, 0)}}


def l_idle(t):
    w = 2 * math.pi * t / 1.6
    return lpose(bpos=(0, 0.6 + 0.3 * math.sin(w), 0), torso=(30 + 3 * math.sin(w), 0, 0),
                 head=(-30 + 5 * math.sin(w + 1), 10 * math.sin(w * 0.5), 0), jaw=8 + 8 * max(0.0, math.sin(2 * w)),
                 ra=(-30 + 6 * math.sin(w), 0, 10), la=(-30 + 6 * math.sin(w + 1), 0, -10), rl=(-14, 26), ll=(-14, 26))


def l_walk(t):
    w = 2 * math.pi * t / 0.6
    s = math.sin(w)
    return lpose(bpos=(0, 0.8 - 0.6 * abs(s), 0), body=(0, 8 * s, 0), torso=(36, -8 * s, 0), head=(-36, 6 * s, 0),
                 jaw=12 + 6 * math.sin(2 * w), ra=(-36 + 30 * s, 0, 10), la=(-36 - 30 * s, 0, -10),
                 rl=(-10 - 32 * s, 20 + 24 * max(0.0, math.sin(w + 0.9))),
                 ll=(-10 + 32 * s, 20 + 24 * max(0.0, -math.sin(w + 0.9))))


def l_attack(t):
    # оба когтя вскидываются и рвут вниз (удар на 0.25 с)
    k = ease_out(min(1.0, t / 0.18)) if t < 0.18 else 1.0 - ease(min(1.0, (t - 0.18) / 0.25))
    hit = ease_in(min(1.0, max(0.0, (t - 0.12) / 0.14)))
    rec = ease(min(1.0, max(0.0, (t - 0.32) / 0.28)))
    a = lerp(-30, -150, k) if t < 0.18 else lerp(lerp(-150, -10, hit), -30, rec)
    return lpose(torso=(lerp(20, 44, hit) if t < 0.32 else lerp(44, 30, rec), 0, 0), jaw=lerp(8, 30, k),
                 ra=(a, 0, 14), la=(a, 0, -14), rf=(-30 + 20 * k, 0, 0), lf=(-30 + 20 * k, 0, 0), rl=(-20, 30),
                 ll=(-4, 14))


l_animations = {
    "animation.%s.idle" % LN: bake(l_idle, 1.6, 20, True, L_BONES),
    "animation.%s.walk" % LN: bake(l_walk, 0.6, 30, True, L_BONES),
    "animation.%s.attack" % LN: bake(l_attack, 0.6, 40, False, L_BONES),
}


# =====================================================================
# 5. Яйцо кровожада (blood_egg): пульсирующий кокон из плоти, 1.0×1.4
# =====================================================================
EN = "blood_egg"
E = Model(EN, 128, 64)
eb, ec = E.bone, E.cube
eb("root", None, (0, 0, 0))
ec("root", (-5, 0, -5), (10, 2, 10), "flesh", face="roots")
eb("egg", "root", (0, 2, 0))
ec("egg", (-5, 2, -5), (10, 5, 10), "egg", face="egg_low")
ec("egg", (-5.5, 6, -5.5), (11, 9, 11), "egg", face="egg_mid")
ec("egg", (-4.5, 14.5, -4.5), (9, 5, 9), "egg", face="egg_top")
ec("egg", (-2.8, 19, -2.8), (5.6, 2.4, 5.6), "egg", face="egg_cap")
for k in range(6):                                         # жилы‑корни, расползающиеся по земле
    a = k * 60 + 15
    ec("root", (-0.6, 0, 5.0), (1.2, 1.0, 4.0), "flesh", face="vein", rot=(0, a, 0), pivot=(0, 0, 0))
E.pack()
E.finalize()


def paint_egg(PT):
    def lit(fname, col, k=1.0):
        return mul(col, FACE_LIGHT[fname] * k * PT.noise(0.04))
    for c in E.cubes():
        F = faces(c)
        face = c.get("face")
        for fname, rect in F.items():
            def fn(i, j, w, h, fname=fname, face=face):
                if face == "vein":
                    return ("glow", mix(GLOW, RED, 0.5)) if (i + j) % 3 == 0 and fname == "top" else lit(fname, RED)
                if face == "roots":
                    if fname == "top":
                        return lit(fname, mix(BORDEAUX, RED, 0.5 * PT.noise(0.6)))
                    return lit(fname, BORDEAUX_D)
                # оболочка: тёмная плёнка, сквозь неё светятся жилы и зародыш
                col = mix(BORDEAUX, CRIMSON, 0.5 + 0.5 * math.sin(i * 1.3 + j * 0.7))
                vein = (i * 2 + j * 3) % 7 == 0 or (i * 5 - j * 2) % 11 == 0
                if vein and side(fname):
                    return ("glow", GLOW if (i + j) % 2 else mix(GLOW, SCARLET, 0.5))
                if face == "egg_mid" and fname == "front" and 3 <= i <= 7 and 2 <= j <= 6:
                    return ("glow", GLOW_HOT if (i, j) in ((5, 4), (5, 3)) else mix(GLOW, CRIMSON, 0.35))
                if (i * 7 + j * 3) % 13 == 0:
                    col = SCARLET_L                                  # влажный блик
                return lit(fname, col)
            PT.fill(rect, fn)


EP = Painter(E.tex_w, E.tex_h, seed=5)
paint_egg(EP)

E_BONES = ["egg"]


def e_idle(t):
    # сердцебиение: два толчка за 1.2 с
    beat = math.exp(-((t - 0.1) / 0.06) ** 2) + 0.6 * math.exp(-((t - 0.32) / 0.07) ** 2)
    s = 1 + 0.07 * beat
    return {"egg": {"rot": (0, 0, 0), "scale": (s, 1 + 0.05 * beat, s)}}


e_animations = {"animation.%s.idle" % EN: bake(e_idle, 1.2, 20, True, E_BONES)}


# =====================================================================
# 6. Текстуры: блок «кровавая лужа», иконка не нужна
# =====================================================================
def pool_texture():
    PT = Painter(16, 16, seed=9)
    for y in range(16):
        for x in range(16):
            v = math.sin(x * 0.9 + y * 0.4) + math.sin(y * 1.1 - x * 0.5) + (PT.rnd.random() - 0.5)
            col = mix(BORDEAUX, RED, 0.5 + 0.25 * v)
            if v > 1.4:
                col = SCARLET_L                                  # блики на поверхности
            elif v < -1.2:
                col = BORDEAUX_D
            PT.put(x, y, col)
    PT.img.save(os.path.join(ROOT, "textures", "block", "blood_pool.png"))


def bleed_icon():
    """Иконка эффекта «Кровотёк» 18×18: алая капля с бликом и брызгами."""
    a = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    p = a.load()
    for y in range(18):
        for x in range(18):
            dx = (x + 0.5 - 9) / 6.0
            dy = (y + 0.5 - 11) / 6.0
            top = y + 0.5 < 11 and abs(x + 0.5 - 9) < (y + 0.5 - 2) * 0.62
            if dx * dx + dy * dy <= 1.0 or top:
                edge = dx * dx + dy * dy > 0.7 and not top
                col = BORDEAUX if edge else (SCARLET if (dx < -0.2 and dy < 0.2) else RED)
                p[x, y] = col + (255,)
    for x, y in ((7, 9), (6, 10), (6, 11), (7, 12)):
        p[x, y] = SCARLET_L + (255,)
    for x, y in ((2, 15), (15, 4), (16, 14), (3, 5)):
        p[x, y] = RED + (255,)
    os.makedirs(os.path.join(ROOT, "textures", "mob_effect"), exist_ok=True)
    a.save(os.path.join(ROOT, "textures", "mob_effect", "bleed.png"))


if __name__ == "__main__":
    import sys
    if "--boss-only" not in sys.argv: bleed_icon()
    M.write_geo(ROOT)
    write_anims(ROOT, NAME, animations)
    SWORD.write_geo(ROOT)
    SP = make_painter(SWORD, 2, 71)
    SP.img.save(asset_groups.tex(SWN + ".png", ROOT))
    SP.glow.save(asset_groups.tex(SWN + "_glowmask.png", ROOT))
    import json
    for b, hand, side in (("sword_r", "right_hand", "r"), ("sword_l", "left_hand", "l")):
        hp, bp = M.by_name[hand]["pivot"], M.by_name[b]["pivot"]
        # точка хвата от запястья (система кисти, Java: y вниз)
        off = [bp[0] - hp[0], -(bp[1] - hp[1]), bp[2] - hp[2]]
        with open(asset_groups.anim("%s_%s.weapon.json" % (NAME, side), ROOT), "w", encoding="utf-8") as f:
            json.dump({"weapon": SWN, "hand": hand, "hand_offset": [round(v, 4) for v in off],
                       "grip_offset": [0.0, 0.0, 0.0], "clips": W_TRACKS[b]}, f, separators=(",", ":"))
    P1.img.save(asset_groups.tex(NAME + ".png", ROOT))
    P1.glow.save(asset_groups.tex(NAME + "_glowmask.png", ROOT))
    P2.img.save(asset_groups.tex(NAME + "_p2.png", ROOT))
    P2.glow.save(asset_groups.tex(NAME + "_p2_glowmask.png", ROOT))
    if "--boss-only" in sys.argv: sys.exit(0)
    L.write_geo(ROOT)
    write_anims(ROOT, LN, l_animations)
    LP.img.save(asset_groups.tex(LN + ".png", ROOT))
    LP.glow.save(asset_groups.tex(LN + "_glowmask.png", ROOT))
    E.write_geo(ROOT)
    write_anims(ROOT, EN, e_animations)
    EP.img.save(asset_groups.tex(EN + ".png", ROOT))
    EP.glow.save(asset_groups.tex(EN + "_glowmask.png", ROOT))
    pool_texture()
    print("готово:", NAME, len(M.cubes()), "кубов;", LN, len(L.cubes()), ";", EN, len(E.cubes()))
