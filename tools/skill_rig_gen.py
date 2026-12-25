"""
Позы навыков на суставных руках (ArmRig): наклон корпуса, расстановка ног, руки с локтями — от 3‑го и 1‑го лица.
Источник правды — этот файл: он рисует превью и пишет client/skill/SkillRigKeys.java.

    python tools/skill_rig_gen.py            — записать SkillRigKeys.java
    python tools/skill_rig_gen.py --preview  — ещё /tmp/rig_tp.png и /tmp/rig_fp.png

3‑е лицо: px модели от шеи (до наклона), y вниз, вперёд −z (как CleaverKeys). 1‑е лицо: блоки в камере (x вправо, y вверх, вперёд −z).
Вектор позы (3‑е лицо, 26): gR(3) hR(3) bR(3) gL(3) hL(3) bL(3) lean twist legLpitch legRpitch legLroll legRroll drop pad
  g — середина кулака, h — ось кисти (куда смотрят костяшки), b — куда смотрит тыл кисти.
Вектор позы (1‑е лицо, 18): gR hR bR gL hL bL.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import fpview as fv  # noqa: E402
import box_arm as BA  # noqa: E402
from fpview import nrm, v3  # noqa: E402

JAVA = os.path.join(os.path.dirname(__file__), "..", "src", "client", "java", "com", "lesha_top1972", "basedefense",
                    "client", "skill", "SkillRigKeys.java")

# ----------------------------------------------------------------------------- общие числа
SH_R, SH_L = v3(-6.0, 2.0, 0.0), v3(6.0, 2.0, 0.0)
POLE_R, POLE_L = v3(-0.45, 1.0, 0.15), v3(0.45, 1.0, 0.15)          # локти: вниз и чуть наружу
FP_ANCHOR_R, FP_ANCHOR_L = v3(0.40, -0.50, 0.12), v3(-0.40, -0.50, 0.12)
FP_POLE_R, FP_POLE_L = v3(0.55, -1.0, 0.45), v3(-0.55, -1.0, 0.45)
FP_UNIT = 0.94 / 16.0
FP_LM = 1.2
FP_WIDTH = 0.72
TIP = 1.5      # px от середины кулака до конца руки
HIP_DROP = 12.0


def P(gR, hR, bR, gL, hL, bL, lean=0.0, twist=0.0, ll=0.0, lr=0.0, lroll=0.0, rroll=0.0, drop=0.0):
    return list(gR) + list(nrm(v3(hR))) + list(nrm(v3(bR))) + list(gL) + list(nrm(v3(hL))) + list(nrm(v3(bL))) \
        + [lean, twist, ll, lr, lroll, rroll, drop, 0.0]


# ----------------------------------------------------------------------------- позы 3‑е лицо
TP = {
    # руки вдоль тела
    "REST": P((-6.6, 11.3, -0.8), (0, 1, 0), (-1, 0, 0), (6.6, 11.3, -0.8), (0, 1, 0), (1, 0, 0)),
    # «Блок»: руки сложены крест‑накрест у груди
    "BLOCK": P((0.6, 0.4, -4.6), (-0.9, -0.5, -0.25), (0, -1, -0.3),
               (-0.8, -1.1, -5.6), (0.9, -0.5, -0.25), (0, -1, -0.3),
               lean=0.10, drop=0.5),
    # «Блок‑Тремор»: боксёрская стойка — кулаки у лица, локти вниз, корпус вперёд, ноги вразброс
    "BT_GUARD": P((-3.4, -1.8, -5.2), (0.0, -1.0, -0.40), (-0.55, 0.0, -1.0),
                  (3.2, -2.4, -6.2), (0.0, -1.0, -0.40), (0.55, 0.0, -1.0),
                  lean=0.22, twist=0.22, ll=-0.40, lr=0.32, lroll=-0.10, rroll=0.10, drop=1.4),
    # замах: правый кулак у рёбер, плечо назад
    "BT_WIND": P((-6.7, 3.4, -2.3), (0.0, -0.12, -1.0), (0.0, -1.0, 0.0),
                 (3.0, -2.2, -6.0), (0.0, -1.0, -0.4), (0.55, 0.0, -1.0),
                 lean=0.09, twist=0.84, ll=-0.45, lr=0.38, lroll=-0.12, rroll=0.12, drop=2.45),
    # середина замаха: управляющая точка дуги кулака (рука идёт по дуге наружу, а не по прямой)
    "BT_MID": P((-6.4, 3.4, -6.8), (0.0, -0.10, -1.0), (0.0, -1.0, 0.0), (3.2, -2.2, -5.6), (0.0, -1.0, -0.4), (0.55, 0.0, -1.0),
                lean=0.26, twist=0.05, ll=-0.48, lr=0.40, lroll=-0.12, rroll=0.12, drop=1.9),
    # удар: плечо вперёд, рука прямая, корпус на цели
    "BT_STRIKE": P((-2.2, -1.2, -11.2), (0.0, -0.05, -1.0), (0.0, -1.0, 0.0),
                   (3.4, -1.6, -4.6), (0.0, -1.0, -0.3), (0.55, 0.0, -1.0),
                   lean=0.425, twist=-0.68, ll=-0.50, lr=0.42, lroll=-0.12, rroll=0.12, drop=2.0),
}

# ----------------------------------------------------------------------------- позы 1‑е лицо
FP = {
    "REST": list(v3(0.42, -0.62, -0.42)) + list(nrm(v3(0, 0.35, -1))) + list(nrm(v3(-0.6, 0.8, 0)))
            + list(v3(-0.42, -0.62, -0.42)) + list(nrm(v3(0, 0.35, -1))) + list(nrm(v3(0.6, 0.8, 0))),
    "BLOCK": list(v3(-0.06, -0.12, -0.50)) + list(nrm(v3(-0.9, 0.5, -0.5))) + list(nrm(v3(0, 0.8, 0.5)))
             + list(v3(0.08, -0.22, -0.55)) + list(nrm(v3(0.9, 0.5, -0.5))) + list(nrm(v3(0, 0.8, 0.5))),
    "BT_GUARD": list(v3(0.13, -0.10, -0.60)) + list(nrm(v3(-0.05, 0.9, -0.4))) + list(nrm(v3(0.85, 0.1, -0.5)))
                + list(v3(-0.13, -0.11, -0.62)) + list(nrm(v3(0.05, 0.9, -0.4))) + list(nrm(v3(-0.85, 0.1, -0.5))),
    "BT_WIND": list(v3(0.405, 0.045, -0.355)) + list(nrm(v3(0, 0.1, -1))) + list(nrm(v3(0, 1, 0)))
               + list(v3(-0.13, -0.11, -0.62)) + list(nrm(v3(0.05, 0.9, -0.4))) + list(nrm(v3(-0.85, 0.1, -0.5))),
    "BT_MID": list(v3(0.365, 0.092, -0.59)) + list(nrm(v3(0, 0.08, -1))) + list(nrm(v3(0, 1, 0)))
              + list(v3(-0.13, -0.11, -0.62)) + list(nrm(v3(0.05, 0.9, -0.4))) + list(nrm(v3(-0.85, 0.1, -0.5))),
    "BT_STRIKE": list(v3(0.062, 0.012, -0.795)) + list(nrm(v3(0, 0.05, -1))) + list(nrm(v3(0, 1, 0)))
                 + list(v3(-0.26, -0.225, -0.49)) + list(nrm(v3(0.05, 0.9, -0.4))) + list(nrm(v3(-0.85, 0.1, -0.5))),
}


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def blend(a, b, t):
    return [x + (y - x) * t for x, y in zip(a, b)]


def ease_out(p):
    p = min(1.0, max(0.0, p))
    return 1 - (1 - p) * (1 - p)


def ease_in(p):
    p = min(1.0, max(0.0, p))
    return p * p * p


def bez(a, c, b, p):
    return (1 - p) * (1 - p) * a + 2 * (1 - p) * p * c + p * p * b


def lerp(a, b, t):
    return a + (b - a) * t


def bt_pose(table, w, ct):
    """«Блок‑Тремор»: стойка + контратака по времени ct (тики с её начала, −1 — нет). Как Java SkillRig.btPose.
    Руки (0..17) и тело (18..) идут по своим кривым: тело ведёт, рука запаздывает и «хлещет» по дуге; после удара — перелёт и возврат.
    0–2 реакция (отшатывание), 2–8 замах (нагрузка), 8–8.6 пик, 8.6–11.5 разгон, 11.5–16 удержание с перелётом, 16–30 возврат."""
    rest, g0, wi, mi, st = (table[k] for k in ("REST", "BT_GUARD", "BT_WIND", "BT_MID", "BT_STRIKE"))
    n = len(rest)
    G = [rest[i] + (g0[i] - rest[i]) * w for i in range(n)]
    if ct < 0:
        return G
    v = []
    for i in range(n):
        if i < 18:                                      # рука
            if ct < 2:
                x = G[i]
            elif ct < 8.6:
                x = lerp(G[i], wi[i], smooth((ct - 2) / 6))
            elif ct < 11.5:
                x = bez(wi[i], mi[i], st[i], ease_in((ct - 8.6) / 2.9))
            elif ct < 16:
                x = st[i] + (st[i] - mi[i]) * 0.12 * math.exp(-(ct - 11.5) * 0.9)
            else:
                x = lerp(st[i], G[i], smooth((ct - 16) / 14))
        else:                                           # тело
            if ct < 2:
                x = G[i]
            elif ct < 7.8:
                x = lerp(G[i], wi[i], smooth((ct - 2) / 5.8))
            elif ct < 11.4:
                x = lerp(wi[i], st[i], ease_out((ct - 7.8) / 3.6))
            elif ct < 15.5:
                x = st[i] + (st[i] - wi[i]) * 0.08 * math.exp(-(ct - 11.4) * 0.8)
            else:
                x = lerp(st[i], G[i], smooth((ct - 15.5) / 14.5))
        v.append(x)
    if n > 18:
        v[18] -= 0.16 * math.sin(math.pi * min(1.0, max(0.0, ct / 3.5)))     # отшатывание от удара
        v[24] += 1.1 * min(1.0, max(0.0, 1 - abs(ct - 11.8) / 2.5))          # проседание в момент удара
    return v


# ----------------------------------------------------------------------------- 3‑е лицо: решение (как Java SkillRig.applyModel)
def rot_x(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def rot_y(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rot_z(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def tp_solve(v):
    g_r, h_r, b_r = v3(v[0:3]), v3(v[3:6]), v3(v[6:9])
    g_l, h_l, b_l = v3(v[9:12]), v3(v[12:15]), v3(v[15:18])
    lean, twist, ll, lr, lroll, rroll, extra = v[18:25]
    drop = HIP_DROP * (1 - math.cos((abs(ll) + abs(lr)) * 0.5)) + extra
    R = rot_y(twist) @ rot_x(lean)
    hip = v3(0, 12 + drop, 0)
    neck = hip + R @ v3(0, -12, 0)
    sR, sL = neck + R @ SH_R, neck + R @ SH_L
    right = BA.solve(sR, neck + R @ (g_r + h_r * TIP), R @ POLE_R, 1.0, 1.0, R @ v3(0, 0, -1))
    left = BA.solve(sL, neck + R @ (g_l + h_l * TIP), R @ POLE_L, 1.0, 1.0, R @ v3(0, 0, -1))
    return dict(R=R, neck=neck, hip=hip, right=right, left=left, bn_r=R @ b_r, bn_l=R @ b_l, out_r=R @ v3(-1, 0, 0),
                out_l=R @ v3(1, 0, 0), ll=ll, lr=lr, lroll=lroll, rroll=rroll)


def render_tp(vec, skin, yaw=0.5, size=(240, 300)):
    rend = fv.Renderer(*size)
    rend.f = size[1] / 2 / math.tan(math.radians(15))
    Ry = fv.rot_axis((0, 1, 0), yaw)

    def W(p):
        p = v3(p)
        return Ry @ (v3(p[0], -p[1], -p[2]) / 16.0) + v3(0, 0.45, -5.6)
    p = tp_solve(vec)
    bs = []
    tw_, th_ = skin.size

    def part(cubes, origin, Rm):
        b = fv.Batch(skin)
        for cb in cubes:
            for verts, u1, v1, u2, v2 in fv.sp.cuboid_quads(cb):
                V = [W(v3(origin) + Rm @ v3(vv)) for vv in verts]
                b.add(V, [(u2 / tw_, v1 / th_), (u1 / tw_, v1 / th_), (u1 / tw_, v2 / th_), (u2 / tw_, v2 / th_)])
        bs.append(b)
    part([(0, 0, -4, -8, -4, 8, 8, 8, 0), (32, 0, -4, -8, -4, 8, 8, 8, 0.5)], p["neck"], np.eye(3))
    part([(16, 16, -4, 0, -2, 8, 12, 4, 0), (16, 32, -4, 0, -2, 8, 12, 4, 0.25)], p["neck"], p["R"])
    hz = p["hip"]
    for (u, vv, px_, pitch, roll) in ((0, 16, -1.9, p["lr"], p["rroll"]), (16, 48, 1.9, p["ll"], p["lroll"])):
        part([(u, vv, -2, 0, -2, 4, 12, 4, 0)], [px_, hz[1], 0.1], rot_z(roll) @ rot_x(pitch))
    for sol, bn, outv, rgt in ((p["right"], p["bn_r"], p["out_r"], True), (p["left"], p["bn_l"], p["out_l"], False)):
        b = fv.Batch(skin)
        for V, UV in BA.mesh(sol, outv, 1.0, rgt):
            b.add([W(q) for q in V][::-1], [(u / 64.0, w_ / 64.0) for u, w_ in UV][::-1])
        bs.append(b)
    gb = fv.Batch(None, color=(0.25, 0.32, 0.22, 1), lit=False)
    gb.add([W((-16, 24, -22)), W((16, 24, -22)), W((16, 24, 12)), W((-16, 24, 12))], [(0, 0)] * 4)
    bs.append(gb)
    return rend.render(bs, bg=False)


# ----------------------------------------------------------------------------- 1‑е лицо
def render_fp(vec, skin, size=(640, 360)):
    rend = fv.Renderer(*size)
    g_r, h_r, b_r = v3(vec[0:3]), v3(vec[3:6]), v3(vec[6:9])
    g_l, h_l, b_l = v3(vec[9:12]), v3(vec[12:15]), v3(vec[15:18])
    right = BA.solve(FP_ANCHOR_R, g_r + h_r * TIP * FP_UNIT * FP_LM, FP_POLE_R, FP_UNIT, FP_LM)
    left = BA.solve(FP_ANCHOR_L, g_l + h_l * TIP * FP_UNIT * FP_LM, FP_POLE_L, FP_UNIT, FP_LM)
    bs = []
    for sol, bn, outv, rgt in ((right, b_r, v3(1, 0, 0), True), (left, b_l, v3(-1, 0, 0), False)):
        b = fv.Batch(skin)
        for V, UV in BA.mesh(sol, outv, FP_UNIT, rgt, wscale=FP_WIDTH, lm=FP_LM):
            b.add(list(V)[::-1], [(u / 64.0, w_ / 64.0) for u, w_ in UV][::-1])
        bs.append(b)
    return rend.render(bs)


# ----------------------------------------------------------------------------- Java
def jarr(v):
    return "{" + ", ".join("%.3ff" % x for x in v) + "}"


def write_java():
    s = ["package com.lesha_top1972.basedefense.client.skill;", "",
         "/**", " * Позы навыков на блочных руках (BlockyArm). АВТОГЕНЕРАЦИЯ: tools/skill_rig_gen.py — правь там.",
         " * 3‑е лицо: px модели от шеи, y вниз, вперёд −z; вектор: gR hR bR gL hL bL (по 3), lean, twist, legLpitch, legRpitch,",
         " * legLroll, legRroll, drop, 0. 1‑е лицо: блоки в камере; вектор: gR hR bR gL hL bL.", " */",
         "final class SkillRigKeys {", "", "    private SkillRigKeys() {", "    }", ""]
    names = ["REST", "BLOCK", "BT_GUARD", "BT_WIND", "BT_STRIKE", "BT_MID"]
    for i, n in enumerate(names):
        s.append("    static final int %s = %d;" % (n, i))
    s.append("")
    s.append("    static final float[][] TP = {")
    for n in names:
        s.append("            " + jarr(TP[n]) + ",   // " + n)
    s.append("    };")
    s.append("    static final float[][] FP = {")
    for n in names:
        s.append("            " + jarr(FP[n]) + ",   // " + n)
    s.append("    };")
    s.append("")
    for nm, vv in (("SH_R", SH_R), ("SH_L", SH_L), ("POLE_R", POLE_R), ("POLE_L", POLE_L), ("FP_ANCHOR_R", FP_ANCHOR_R),
                   ("FP_ANCHOR_L", FP_ANCHOR_L), ("FP_POLE_R", FP_POLE_R), ("FP_POLE_L", FP_POLE_L)):
        s.append("    static final float[] %s = %s;" % (nm, jarr(vv)))
    s.append("    static final float FP_UNIT = %.6ff;" % FP_UNIT)
    s.append("    static final float FP_LM = %.3ff;" % FP_LM)
    s.append("    static final float FP_WIDTH = %.3ff;" % FP_WIDTH)
    s.append("    /** px от середины кулака до конца руки. */")
    s.append("    static final float TIP = %.3ff;" % TIP)
    s.append("}")
    open(JAVA, "w", encoding="utf-8").write("\n".join(s) + "\n")


def main():
    write_java()
    if "--preview" not in sys.argv:
        return
    skin = fv.make_skin()
    cts = [-1, 5, 8.3, 10.0, 11.6, 14.0, 22.0]
    tp_vecs = [bt_pose(TP, 1.0, c) for c in cts]
    sheet = Image.new("RGBA", (240 * len(cts), 300 * 2), (120, 160, 200, 255))
    for i, v in enumerate(tp_vecs):
        sheet.alpha_composite(render_tp(v, skin, yaw=0.0).convert("RGBA"), (i * 240, 0))
        sheet.alpha_composite(render_tp(v, skin, yaw=math.radians(-75)).convert("RGBA"), (i * 240, 300))
    sheet.convert("RGB").save("/tmp/rig_tp.png")
    frames = [render_fp(bt_pose(FP, 1.0, c), skin) for c in cts]
    fv.sheet(frames, 4, label=["guard", "t5", "t8.3", "t10", "t11.6", "t14", "t22"], scale=0.5).save("/tmp/rig_fp.png")


main()
