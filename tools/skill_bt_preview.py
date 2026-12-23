"""
«Блок-Тремор»: превью поз 1‑го и 3‑го лица (числа совпадают с client/skill/SkillPose.java, секция BLOCK_TREMOR).
  python tools/skill_bt_preview.py [out_prefix]   → <prefix>_fp.png, <prefix>_tp.png
"""
import math, os, sys
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import fpview as fv  # noqa: E402
import settler_preview as sp  # noqa: E402

# ---------- 1‑е лицо (камера, блоки)
SCALE, WIDTH = 1.0, 0.62
ANCHOR_R = (0.38, -0.46, 0.10)
ANCHOR_L = (-0.38, -0.46, 0.10)
REST_R = (0.42, -0.50, -0.46)
REST_L = (-0.42, -0.50, -0.46)
GUARD_R = (0.15, -0.10, -0.52)
GUARD_L = (-0.15, -0.10, -0.52)
WIND_R = (0.34, -0.26, -0.26)
STRIKE_R = (0.05, -0.12, -0.95)
BLADE_R = (-0.6, 0.8, 0.0)
BLADE_L = (0.6, 0.8, 0.0)

# ---------- 3‑е лицо (рад): pitch, yaw, roll
TP_GUARD_R = (-2.05, -0.30, 0.0)
TP_GUARD_L = (-2.05, 0.30, 0.0)
TP_WIND_R = (-1.25, -0.55, 0.15)
TP_STRIKE_R = (-1.57, 0.12, 0.0)


def mix(a, b, c, u, e):
    return tuple(a[i] + (b[i] - a[i]) * u + (c[i] - a[i]) * e for i in range(len(a)))


def fp_frame(w, u=0.0, e=0.0):
    skin = fv.make_skin()
    hr = np.array(mix(lerp(REST_R, GUARD_R, w), WIND_R, STRIKE_R, u, e))
    hl = np.array(lerp(REST_L, GUARD_L, w))
    rend = fv.Renderer(640, 360)
    bs = []
    for hand, blade, anchor, right in ((hr, BLADE_R, ANCHOR_R, True), (hl, BLADE_L, ANCHOR_L, False)):
        b, _ = fv.arm_batches(skin, hand, blade, anchor, right=right, slim=False, scale=SCALE, width=WIDTH)
        bs += b
    return rend.render(bs)


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def tp_frame(w, u=0.0, e=0.0, view=0.0):
    skin = Image.open(os.path.join(os.path.dirname(__file__), "ref", "player_skin.png")).convert("RGBA")
    r = mix(tuple(x * w for x in TP_GUARD_R), TP_WIND_R, TP_STRIKE_R, u, e)
    for p in sp.PARTS:
        if p["name"] == "right_arm":
            p["rot"] = r
        if p["name"] == "left_arm":
            p["rot"] = tuple(x * w for x in TP_GUARD_L)
    return sp.render(skin, dict(female=False), view, scale=8, size=(220, 300))


def main():
    pre = sys.argv[1] if len(sys.argv) > 1 else "/tmp/bt"
    steps = [(0.5, 0, 0), (1, 0, 0), (1, 1, 0), (1, 0, 1), (1, 0, 0.5)]
    labels = ["w.5", "guard", "windup", "strike", "recover"]
    fv.sheet([fp_frame(*s) for s in steps], 3, label=labels, scale=0.6).save(pre + "_fp.png")
    sheet = Image.new("RGBA", (220 * 5, 300 * 2), (120, 160, 200, 255))
    for i, s in enumerate(steps):
        sheet.alpha_composite(tp_frame(*s, view=0.0), (i * 220, 0))
        sheet.alpha_composite(tp_frame(*s, view=math.radians(-80)), (i * 220, 300))
    sheet.convert("RGB").save(pre + "_tp.png")


main()
